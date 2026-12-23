package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AssistantRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "Bạn cần đăng nhập Google để sử dụng tính năng này." }
        return uid
    }

    fun observeRules(): Flow<List<AutoReplyRule>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/rules"
        emitAll(
            db.collection("users").document(uid).collection("rules")
                .orderBy("priority", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AutoReplyRule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val loggable = firestoreError ?: (error as? Exception)
                    if (loggable != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(loggable, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeReplies(): Flow<List<ReplyHistoryItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/replies"
        emitAll(
            db.collection("users").document(uid).collection("replies")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReplyHistoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val loggable = firestoreError ?: (error as? Exception)
                    if (loggable != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(loggable, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(): Flow<AssistantSettings?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/settings/preferences"
        emitAll(
            db.collection("users").document(uid).collection("settings").document("preferences")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        AssistantSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val loggable = firestoreError ?: (error as? Exception)
                    if (loggable != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(loggable, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveRule(
        existingRuleId: String?,
        title: String,
        keywords: List<String>,
        channel: RuleChannel,
        replyText: String,
        tone: ReplyTone,
        enabled: Boolean,
        aiPolish: Boolean,
        priority: Int
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rules"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(60)
            val cleanReply = replyText.trim().take(500)
            val cleanKeywords = keywords
                .map { it.trim().take(40) }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .take(12)
            val boundedPriority = priority.coerceIn(1, 100)
            require(cleanTitle.isNotEmpty()) { "Vui lòng nhập tên quy tắc." }
            require(cleanReply.isNotEmpty()) { "Vui lòng nhập nội dung trả lời mẫu." }

            val colRef = db.collection("users").document(uid).collection("rules")
            if (existingRuleId.isNullOrBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "keywords" to cleanKeywords,
                    "channel" to channel.name,
                    "replyText" to cleanReply,
                    "tone" to tone.name,
                    "enabled" to enabled,
                    "aiPolish" to aiPolish,
                    "priority" to boundedPriority,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(existingRuleId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "keywords" to cleanKeywords,
                        "channel" to channel.name,
                        "replyText" to cleanReply,
                        "tone" to tone.name,
                        "enabled" to enabled,
                        "aiPolish" to aiPolish,
                        "priority" to boundedPriority,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingRuleId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleRuleEnabled(ruleId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rules/$ruleId"
        return try {
            val uid = requireUserId()
            require(ruleId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("rules").document(ruleId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRule(ruleId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rules/$ruleId"
        return try {
            val uid = requireUserId()
            require(ruleId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("rules").document(ruleId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveReplyHistory(
        channel: MessageChannel,
        senderName: String,
        incomingText: String,
        replyText: String,
        tone: ReplyTone,
        matchedRuleTitle: String,
        source: ReplySource,
        pinned: Boolean = false
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/replies"
        return try {
            val uid = requireUserId()
            val cleanIncoming = incomingText.trim().take(1000)
            val cleanReply = replyText.trim().take(1000)
            require(cleanIncoming.isNotEmpty() && cleanReply.isNotEmpty()) {
                "Nội dung tin nhắn và phản hồi không được để trống."
            }
            val docRef = db.collection("users").document(uid).collection("replies").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "channel" to channel.name,
                "senderName" to senderName.trim().take(60),
                "incomingText" to cleanIncoming,
                "replyText" to cleanReply,
                "tone" to tone.name,
                "matchedRuleTitle" to matchedRuleTitle.trim().take(60),
                "source" to source.name,
                "pinned" to pinned,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleReplyPinned(replyId: String, pinned: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/replies/$replyId"
        return try {
            val uid = requireUserId()
            require(replyId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("replies").document(replyId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReply(replyId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/replies/$replyId"
        return try {
            val uid = requireUserId()
            require(replyId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("replies").document(replyId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSettings(
        hasExistingDoc: Boolean,
        assistantEnabled: Boolean,
        defaultChannel: MessageChannel,
        defaultTone: ReplyTone,
        businessContext: String,
        signature: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("settings").document("preferences")
            docPath = docRef.path
            val cleanContext = businessContext.trim().take(500)
            val cleanSignature = signature.trim().take(120)

            if (hasExistingDoc) {
                docRef.update(
                    mapOf(
                        "assistantEnabled" to assistantEnabled,
                        "defaultChannel" to defaultChannel.name,
                        "defaultTone" to defaultTone.name,
                        "businessContext" to cleanContext,
                        "signature" to cleanSignature,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "assistantEnabled" to assistantEnabled,
                        "defaultChannel" to defaultChannel.name,
                        "defaultTone" to defaultTone.name,
                        "businessContext" to cleanContext,
                        "signature" to cleanSignature,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (hasExistingDoc) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
