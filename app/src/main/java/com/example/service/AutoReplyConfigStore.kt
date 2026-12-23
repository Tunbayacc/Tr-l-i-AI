package com.example.service

import android.content.Context
import com.example.data.AutoReplyRule
import com.example.data.MessageChannel
import com.example.data.ReplyTone
import com.example.data.RuleChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class AutoReplyRuntimeConfig(
    val autoReplyEnabled: Boolean = false,
    val zaloEnabled: Boolean = true,
    val messengerEnabled: Boolean = true,
    val aiFallbackEnabled: Boolean = false,
    val ignoreGroups: Boolean = true,
    val cooldownSeconds: Int = 30,
    val defaultTone: ReplyTone = ReplyTone.FRIENDLY,
    val businessContext: String = "",
    val signature: String = ""
)

data class BackgroundReplyLog(
    val timestampMs: Long,
    val channel: MessageChannel,
    val senderName: String,
    val incomingText: String,
    val replyText: String,
    val matchedRuleTitle: String,
    val usedAi: Boolean
)

/**
 * Lightweight local mirror of auto-reply configuration and active rules so
 * NotificationListenerService works reliably in the background even when the UI is closed.
 */
object AutoReplyConfigStore {
    private const val PREFS_NAME = "phan_hoi_ai_auto_reply_prefs"
    private const val KEY_AUTO_ENABLED = "auto_reply_enabled"
    private const val KEY_ZALO_ENABLED = "zalo_enabled"
    private const val KEY_MESSENGER_ENABLED = "messenger_enabled"
    private const val KEY_AI_FALLBACK = "ai_fallback_enabled"
    private const val KEY_IGNORE_GROUPS = "ignore_groups"
    private const val KEY_COOLDOWN_SEC = "cooldown_seconds"
    private const val KEY_DEFAULT_TONE = "default_tone"
    private const val KEY_BUSINESS_CONTEXT = "business_context"
    private const val KEY_SIGNATURE = "signature"
    private const val KEY_RULES_JSON = "cached_rules_json"
    private const val KEY_SENT_TODAY_COUNT = "sent_today_count"
    private const val KEY_SENT_TODAY_DAY = "sent_today_epoch_day"

    private val _configFlow = MutableStateFlow(AutoReplyRuntimeConfig())
    val configFlow: StateFlow<AutoReplyRuntimeConfig> = _configFlow.asStateFlow()

    private val _recentLogs = MutableStateFlow<List<BackgroundReplyLog>>(emptyList())
    val recentLogs: StateFlow<List<BackgroundReplyLog>> = _recentLogs.asStateFlow()

    private val _sentTodayCount = MutableStateFlow(0)
    val sentTodayCount: StateFlow<Int> = _sentTodayCount.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): AutoReplyRuntimeConfig {
        val p = prefs(context)
        val config = AutoReplyRuntimeConfig(
            autoReplyEnabled = p.getBoolean(KEY_AUTO_ENABLED, false),
            zaloEnabled = p.getBoolean(KEY_ZALO_ENABLED, true),
            messengerEnabled = p.getBoolean(KEY_MESSENGER_ENABLED, true),
            aiFallbackEnabled = p.getBoolean(KEY_AI_FALLBACK, false),
            ignoreGroups = p.getBoolean(KEY_IGNORE_GROUPS, true),
            cooldownSeconds = p.getInt(KEY_COOLDOWN_SEC, 30).coerceIn(5, 300),
            defaultTone = ReplyTone.fromRaw(p.getString(KEY_DEFAULT_TONE, ReplyTone.FRIENDLY.name)),
            businessContext = p.getString(KEY_BUSINESS_CONTEXT, "").orEmpty(),
            signature = p.getString(KEY_SIGNATURE, "").orEmpty()
        )
        _configFlow.value = config
        _sentTodayCount.value = readSentToday(context)
        return config
    }

    fun updateConfig(context: Context, transform: (AutoReplyRuntimeConfig) -> AutoReplyRuntimeConfig): AutoReplyRuntimeConfig {
        val current = _configFlow.value
        val updated = transform(current)
        prefs(context).edit()
            .putBoolean(KEY_AUTO_ENABLED, updated.autoReplyEnabled)
            .putBoolean(KEY_ZALO_ENABLED, updated.zaloEnabled)
            .putBoolean(KEY_MESSENGER_ENABLED, updated.messengerEnabled)
            .putBoolean(KEY_AI_FALLBACK, updated.aiFallbackEnabled)
            .putBoolean(KEY_IGNORE_GROUPS, updated.ignoreGroups)
            .putInt(KEY_COOLDOWN_SEC, updated.cooldownSeconds.coerceIn(5, 300))
            .putString(KEY_DEFAULT_TONE, updated.defaultTone.name)
            .putString(KEY_BUSINESS_CONTEXT, updated.businessContext.take(500))
            .putString(KEY_SIGNATURE, updated.signature.take(120))
            .apply()
        _configFlow.value = updated
        return updated
    }

    fun syncRules(context: Context, rules: List<AutoReplyRule>) {
        val arr = JSONArray()
        rules.forEach { rule ->
            val kwArr = JSONArray()
            rule.keywords.forEach { kwArr.put(it) }
            val obj = JSONObject().apply {
                put("id", rule.id)
                put("userId", rule.userId)
                put("title", rule.title)
                put("keywords", kwArr)
                put("channel", rule.channel)
                put("replyText", rule.replyText)
                put("tone", rule.tone)
                put("enabled", rule.enabled)
                put("aiPolish", rule.aiPolish)
                put("priority", rule.priority)
            }
            arr.put(obj)
        }
        prefs(context).edit().putString(KEY_RULES_JSON, arr.toString()).apply()
    }

    fun loadCachedRules(context: Context): List<AutoReplyRule> {
        val raw = prefs(context).getString(KEY_RULES_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val kwArr = obj.optJSONArray("keywords")
                    val keywords = buildList {
                        if (kwArr != null) {
                            for (j in 0 until kwArr.length()) {
                                val kw = kwArr.optString(j).trim()
                                if (kw.isNotEmpty()) add(kw)
                            }
                        }
                    }
                    add(
                        AutoReplyRule(
                            id = obj.optString("id"),
                            userId = obj.optString("userId"),
                            title = obj.optString("title"),
                            keywords = keywords,
                            channel = RuleChannel.fromRaw(obj.optString("channel")).name,
                            replyText = obj.optString("replyText"),
                            tone = ReplyTone.fromRaw(obj.optString("tone")).name,
                            enabled = obj.optBoolean("enabled", true),
                            aiPolish = obj.optBoolean("aiPolish", true),
                            priority = obj.optLong("priority", 10L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun recordReply(context: Context, log: BackgroundReplyLog) {
        val today = System.currentTimeMillis() / 86_400_000L
        val p = prefs(context)
        val storedDay = p.getLong(KEY_SENT_TODAY_DAY, -1L)
        val nextCount = if (storedDay == today) p.getInt(KEY_SENT_TODAY_COUNT, 0) + 1 else 1
        p.edit()
            .putLong(KEY_SENT_TODAY_DAY, today)
            .putInt(KEY_SENT_TODAY_COUNT, nextCount)
            .apply()
        _sentTodayCount.value = nextCount
        _recentLogs.value = (listOf(log) + _recentLogs.value).take(20)
    }

    private fun readSentToday(context: Context): Int {
        val today = System.currentTimeMillis() / 86_400_000L
        val p = prefs(context)
        return if (p.getLong(KEY_SENT_TODAY_DAY, -1L) == today) {
            p.getInt(KEY_SENT_TODAY_COUNT, 0)
        } else 0
    }
}
