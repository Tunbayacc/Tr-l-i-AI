package com.example.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.core.MessageHandoff
import com.example.data.AiReplyService
import com.example.data.AssistantRepository
import com.example.data.MessageChannel
import com.example.data.ReplySource
import com.example.data.RuleMatcher
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val TAG = "AutoReplyListener"

class AutoReplyNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val aiService = AiReplyService()
    private val lastReplyAtByConversation = ConcurrentHashMap<String, Long>()
    private val lastHandledSignatureAt = ConcurrentHashMap<String, Long>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        AutoReplyConfigStore.load(this)
        Log.d(TAG, "NotificationListener connected.")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        val channel = when (posted.packageName) {
            MessageHandoff.ZALO_PACKAGE -> MessageChannel.ZALO
            MessageHandoff.MESSENGER_PACKAGE -> MessageChannel.MESSENGER
            else -> return
        }

        val notification = posted.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val config = AutoReplyConfigStore.load(this)
        if (!config.autoReplyEnabled) return
        if (channel == MessageChannel.ZALO && !config.zaloEnabled) return
        if (channel == MessageChannel.MESSENGER && !config.messengerEnabled) return

        val extras = notification.extras ?: return
        if (config.ignoreGroups && extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)) {
            return
        }

        val sender = extractSenderName(extras)
        val incomingText = extractLatestMessageText(extras, sender) ?: return
        if (incomingText.isBlank()) return

        val conversationKey = "${posted.packageName}|$sender"
        val signatureKey = "$conversationKey|$incomingText"
        val now = System.currentTimeMillis()

        val lastSigTime = lastHandledSignatureAt[signatureKey] ?: 0L
        if (now - lastSigTime < 15_000L) return
        lastHandledSignatureAt[signatureKey] = now

        val lastReplyTime = lastReplyAtByConversation[conversationKey] ?: 0L
        val cooldownMs = config.cooldownSeconds.coerceIn(5, 300) * 1000L
        if (now - lastReplyTime < cooldownMs) return

        val replyAction = findReplyAction(notification) ?: run {
            Log.d(TAG, "No RemoteInput reply action found for ${posted.packageName}")
            return
        }

        val cachedRules = AutoReplyConfigStore.loadCachedRules(this)
        val match = RuleMatcher.findBestMatch(incomingText, channel, cachedRules)
        if (match == null && !config.aiFallbackEnabled) return

        // Reserve cooldown slot immediately to avoid duplicate replies while AI generates.
        lastReplyAtByConversation[conversationKey] = now

        serviceScope.launch {
            try {
                val matchedRule = match?.rule
                val finalTone = matchedRule?.toneEnum ?: config.defaultTone
                val shouldCallAi = FirebaseApp.getApps(this@AutoReplyNotificationListener).isNotEmpty() &&
                    ((matchedRule == null && config.aiFallbackEnabled) ||
                        (matchedRule != null && matchedRule.aiPolish))

                var replyText: String? = null
                var usedAi = false

                if (shouldCallAi) {
                    try {
                        val bundle = aiService.generateReplySuggestions(
                            channel = channel,
                            senderName = sender,
                            incomingMessage = incomingText,
                            preferredTone = finalTone,
                            matchedRule = matchedRule,
                            businessContext = config.businessContext,
                            signature = config.signature
                        )
                        replyText = bundle.suggestions.firstOrNull()?.text?.trim()
                        if (!replyText.isNullOrEmpty()) {
                            usedAi = true
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Background AI reply failed; falling back to rule template if present.", e)
                    }
                }

                if (replyText.isNullOrBlank()) {
                    replyText = matchedRule?.replyText?.trim()
                }

                if (replyText.isNullOrBlank()) {
                    // Release cooldown if nothing was sent.
                    lastReplyAtByConversation.remove(conversationKey)
                    return@launch
                }

                val sent = sendRemoteInputReply(replyAction, replyText)
                if (!sent) {
                    lastReplyAtByConversation.remove(conversationKey)
                    return@launch
                }

                val source = when {
                    matchedRule != null && usedAi -> ReplySource.HYBRID
                    usedAi -> ReplySource.AI
                    else -> ReplySource.RULE
                }

                AutoReplyConfigStore.recordReply(
                    this@AutoReplyNotificationListener,
                    BackgroundReplyLog(
                        timestampMs = System.currentTimeMillis(),
                        channel = channel,
                        senderName = sender,
                        incomingText = incomingText,
                        replyText = replyText,
                        matchedRuleTitle = matchedRule?.title.orEmpty(),
                        usedAi = usedAi
                    )
                )

                // Sync to Firestore history when user is authenticated.
                if (FirebaseApp.getApps(this@AutoReplyNotificationListener).isNotEmpty() &&
                    Firebase.auth.currentUser != null
                ) {
                    AssistantRepository(this@AutoReplyNotificationListener).saveReplyHistory(
                        channel = channel,
                        senderName = sender,
                        incomingText = incomingText,
                        replyText = replyText,
                        tone = finalTone,
                        matchedRuleTitle = matchedRule?.title.orEmpty(),
                        source = source,
                        pinned = false
                    )
                }

                Log.i(TAG, "Auto-replied on ${channel.labelVi} (source=${source.name})")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastReplyAtByConversation.remove(conversationKey)
                Log.e(TAG, "Error handling notification auto-reply", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private fun extractSenderName(extras: Bundle): String {
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        return convTitle?.takeIf { it.isNotEmpty() }
            ?: title?.takeIf { it.isNotEmpty() }
            ?: "Liên hệ"
    }

    private fun extractLatestMessageText(extras: Bundle, senderFallback: String): String? {
        val messages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelableArray(Notification.EXTRA_MESSAGES, Bundle::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.filterIsInstance<Bundle>()?.toTypedArray()
        }
        val selfName = extras.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME)?.toString()?.trim()
        if (!messages.isNullOrEmpty()) {
            val latest = messages.last()
            val msgSender = latest.getCharSequence("sender")?.toString()?.trim()
            if (!selfName.isNullOrEmpty() && !msgSender.isNullOrEmpty() && msgSender == selfName) {
                return null
            }
            val msgText = latest.getCharSequence("text")?.toString()?.trim()
            if (!msgText.isNullOrEmpty()) return msgText
        }
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        if (!bigText.isNullOrEmpty() && bigText != senderFallback) return bigText
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        return text?.takeIf { it.isNotEmpty() }
    }

    private fun findReplyAction(notification: Notification): ReplyActionTarget? {
        val candidates = mutableListOf<Notification.Action>()
        notification.actions?.let { candidates.addAll(it) }
        val wearableActions = Notification.WearableExtender(notification).actions
        if (wearableActions.isNotEmpty()) candidates.addAll(wearableActions)

        for (action in candidates) {
            val remoteInputs = action.remoteInputs ?: continue
            val textInput = remoteInputs.firstOrNull { input ->
                input.allowFreeFormInput && !input.resultKey.isNullOrEmpty()
            } ?: remoteInputs.firstOrNull { !it.resultKey.isNullOrEmpty() }
            if (textInput != null && action.actionIntent != null) {
                return ReplyActionTarget(action = action, remoteInputs = remoteInputs, primaryInput = textInput)
            }
        }
        return null
    }

    private fun sendRemoteInputReply(target: ReplyActionTarget, replyText: String): Boolean {
        return try {
            val intent = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            val bundle = Bundle().apply {
                putCharSequence(target.primaryInput.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(target.remoteInputs, intent, bundle)
            target.action.actionIntent.send(this, 0, intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send RemoteInput reply", e)
            false
        }
    }

    private data class ReplyActionTarget(
        val action: Notification.Action,
        val remoteInputs: Array<RemoteInput>,
        val primaryInput: RemoteInput
    )
}
