package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiReplyService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiReplyService {
    private val responseSchema = Schema.obj(
        properties = mapOf(
            "intentSummary" to Schema.string(
                description = "Tóm tắt ngắn gọn ý định tin nhắn đến bằng tiếng Việt (tối đa 12 từ)."
            ),
            "suggestions" to Schema.array(
                description = "Đúng 3 phương án trả lời tiếng Việt tự nhiên, sẵn sàng gửi ngay.",
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(
                            description = "Nhãn ngắn gọn mô tả phương án (ví dụ: Nhiệt tình, Ngắn gọn, Lịch sự)."
                        ),
                        "text" to Schema.string(
                            description = "Nội dung tin nhắn trả lời hoàn chỉnh bằng tiếng Việt, không dùng markdown."
                        ),
                        "tone" to Schema.enumeration(
                            values = listOf("FRIENDLY", "PROFESSIONAL", "CONCISE", "WITTY"),
                            description = "Sắc thái của câu trả lời."
                        )
                    )
                )
            )
        )
    )

    private val systemPrompt = content {
        text(
            "Bạn là trợ lý soạn thảo phản hồi tin nhắn thông minh bằng tiếng Việt cho Zalo và Messenger. " +
                "Hãy tạo câu trả lời tự nhiên, đúng văn hoá giao tiếp Việt Nam, xưng hô phù hợp (mình/bạn hoặc em/anh chị tùy ngữ cảnh), " +
                "không chèn dấu ngoặc kép thừa, không markdown, không tự nhận mình là AI. " +
                "Nếu có quy tắc mẫu được cung cấp, hãy giữ đúng ý chính của quy tắc và tinh chỉnh cho mượt mà với tin nhắn đến."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@AiReplyService.responseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateReplySuggestions(
        channel: MessageChannel,
        senderName: String,
        incomingMessage: String,
        preferredTone: ReplyTone,
        matchedRule: AutoReplyRule?,
        businessContext: String,
        signature: String,
        onStreamingProgress: (Int) -> Unit = {}
    ): AiReplyBundle {
        val prompt = buildString {
            appendLine("Kênh nhắn tin: ${channel.labelVi}")
            if (senderName.isNotBlank()) {
                appendLine("Người gửi: ${senderName.trim()}")
            }
            appendLine("Sắc thái ưu tiên: ${preferredTone.labelVi} (${preferredTone.promptHint})")
            if (businessContext.isNotBlank()) {
                appendLine("Ngữ cảnh cá nhân / cửa hàng: ${businessContext.trim()}")
            }
            if (matchedRule != null) {
                appendLine("Quy tắc tự động đã khớp: ${matchedRule.title}")
                appendLine("Nội dung trả lời mẫu cần ưu tiên: ${matchedRule.replyText}")
                if (matchedRule.aiPolish) {
                    appendLine("Yêu cầu: Phương án 1 hãy tinh chỉnh tự nhiên từ mẫu trên; 2 phương án còn lại gợi ý cách trả lời linh hoạt hơn.")
                }
            }
            if (signature.isNotBlank()) {
                appendLine("Chữ ký cuối tin (tùy chọn chèn tự nhiên ở ít nhất 1 phương án): ${signature.trim()}")
            }
            appendLine()
            appendLine("Tin nhắn đến:")
            appendLine(incomingMessage.trim())
            appendLine()
            appendLine("Hãy trả về đúng định dạng JSON với intentSummary và 3 suggestions.")
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamingProgress(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI không trả về nội dung. Vui lòng thử lại.")
        }

        val root = JSONObject(jsonString)
        val intentSummary = root.optString("intentSummary", "Phân tích tin nhắn đến").trim()
        val array = root.getJSONArray("suggestions")
        val suggestions = buildList {
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val text = item.optString("text").trim()
                if (text.isNotEmpty()) {
                    add(
                        AiReplySuggestion(
                            label = item.optString("label", "Phương án ${i + 1}").trim(),
                            text = text,
                            tone = ReplyTone.fromRaw(item.optString("tone"))
                        )
                    )
                }
            }
        }
        if (suggestions.isEmpty()) {
            throw IllegalStateException("Không đọc được danh sách gợi ý từ AI.")
        }
        return AiReplyBundle(intentSummary = intentSummary, suggestions = suggestions)
    }
}
