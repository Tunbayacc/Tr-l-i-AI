package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class RuleChannel(val labelVi: String) {
    ALL("Tất cả"),
    ZALO("Zalo"),
    MESSENGER("Messenger");

    companion object {
        fun fromRaw(raw: String?): RuleChannel =
            entries.firstOrNull { it.name == raw } ?: ALL
    }
}

enum class MessageChannel(val labelVi: String) {
    ZALO("Zalo"),
    MESSENGER("Messenger");

    companion object {
        fun fromRaw(raw: String?): MessageChannel =
            entries.firstOrNull { it.name == raw } ?: ZALO
    }
}

enum class ReplyTone(val labelVi: String, val promptHint: String) {
    FRIENDLY("Thân thiện", "thân thiện, ấm áp, tự nhiên kiểu tiếng Việt đời thường, lịch sự"),
    PROFESSIONAL("Chuyên nghiệp", "chuyên nghiệp, lịch sự, rõ ràng, tạo tin cậy"),
    CONCISE("Ngắn gọn", "ngắn gọn, súc tích, đi thẳng vào vấn đề, dễ đọc trên điện thoại"),
    WITTY("Hài hước", "duyên dáng, vui vẻ, nhẹ nhàng, không lố lăng");

    companion object {
        fun fromRaw(raw: String?): ReplyTone =
            entries.firstOrNull { it.name == raw } ?: FRIENDLY
    }
}

enum class ReplySource(val labelVi: String) {
    AI("AI gợi ý"),
    RULE("Quy tắc"),
    HYBRID("AI + Quy tắc");

    companion object {
        fun fromRaw(raw: String?): ReplySource =
            entries.firstOrNull { it.name == raw } ?: AI
    }
}

@Keep
@IgnoreExtraProperties
data class AutoReplyRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val keywords: List<String> = emptyList(),
    val channel: String = RuleChannel.ALL.name,
    val replyText: String = "",
    val tone: String = ReplyTone.FRIENDLY.name,
    val enabled: Boolean = true,
    val aiPolish: Boolean = true,
    val priority: Long = 10L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val channelEnum: RuleChannel get() = RuleChannel.fromRaw(channel)
    val toneEnum: ReplyTone get() = ReplyTone.fromRaw(tone)
}

@Keep
@IgnoreExtraProperties
data class ReplyHistoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val channel: String = MessageChannel.ZALO.name,
    val senderName: String = "",
    val incomingText: String = "",
    val replyText: String = "",
    val tone: String = ReplyTone.FRIENDLY.name,
    val matchedRuleTitle: String = "",
    val source: String = ReplySource.AI.name,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val channelEnum: MessageChannel get() = MessageChannel.fromRaw(channel)
    val toneEnum: ReplyTone get() = ReplyTone.fromRaw(tone)
    val sourceEnum: ReplySource get() = ReplySource.fromRaw(source)
}

@Keep
@IgnoreExtraProperties
data class AssistantSettings(
    val userId: String = "",
    val assistantEnabled: Boolean = true,
    val defaultChannel: String = MessageChannel.ZALO.name,
    val defaultTone: String = ReplyTone.FRIENDLY.name,
    val businessContext: String = "",
    val signature: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val defaultChannelEnum: MessageChannel get() = MessageChannel.fromRaw(defaultChannel)
    val defaultToneEnum: ReplyTone get() = ReplyTone.fromRaw(defaultTone)
}

data class RuleMatchResult(
    val rule: AutoReplyRule,
    val matchedKeyword: String?
)

data class AiReplySuggestion(
    val label: String,
    val text: String,
    val tone: ReplyTone
)

data class AiReplyBundle(
    val intentSummary: String,
    val suggestions: List<AiReplySuggestion>
)

data class RuleDraftTemplate(
    val title: String,
    val keywords: List<String>,
    val channel: RuleChannel,
    val replyText: String,
    val tone: ReplyTone,
    val aiPolish: Boolean,
    val priority: Int
)

/**
 * Optional one-tap presets inside the rule creator sheet so users can populate
 * common Vietnamese Zalo/Messenger rules quickly (never auto-inserted as fake data).
 */
object RulePresetCatalog {
    val presets: List<RuleDraftTemplate> = listOf(
        RuleDraftTemplate(
            title = "Hỏi giá & tư vấn",
            keywords = listOf("giá", "bao nhiêu", "báo giá", "nhiu"),
            channel = RuleChannel.ALL,
            replyText = "Dạ cảm ơn bạn đã quan tâm! Bạn cho mình xin tên mẫu hoặc nhu cầu cụ thể để mình báo giá ưu đãi ngay nhé.",
            tone = ReplyTone.FRIENDLY,
            aiPolish = true,
            priority = 90
        ),
        RuleDraftTemplate(
            title = "Ngoài giờ làm việc",
            keywords = emptyList(),
            channel = RuleChannel.ZALO,
            replyText = "Cảm ơn bạn đã nhắn tin! Hiện tại mình đang ngoài giờ làm việc, sẽ phản hồi bạn sớm nhất vào sáng mai nhé.",
            tone = ReplyTone.PROFESSIONAL,
            aiPolish = true,
            priority = 20
        ),
        RuleDraftTemplate(
            title = "Đang họp / bận",
            keywords = listOf("gấp", "alo", "nghe máy", "có đó không"),
            channel = RuleChannel.MESSENGER,
            replyText = "Mình đang bận họp chút xíu, bạn cứ để lại nội dung nhé. Xong việc mình gọi/nhắn lại ngay!",
            tone = ReplyTone.CONCISE,
            aiPolish = true,
            priority = 80
        ),
        RuleDraftTemplate(
            title = "Xác nhận đặt lịch",
            keywords = listOf("đặt lịch", "hẹn", "lịch trống", "book"),
            channel = RuleChannel.ALL,
            replyText = "Dạ mình đã nhận yêu cầu đặt lịch. Bạn gửi giúp mình ngày giờ mong muốn và số điện thoại liên hệ để mình giữ chỗ nhé!",
            tone = ReplyTone.FRIENDLY,
            aiPolish = true,
            priority = 75
        )
    )
}

/**
 * Local deterministic matcher pairing incoming Zalo/Messenger text with active user rules.
 */
object RuleMatcher {
    fun findBestMatch(
        incomingText: String,
        channel: MessageChannel,
        rules: List<AutoReplyRule>
    ): RuleMatchResult? {
        val normalizedMessage = incomingText.trim().lowercase()
        if (normalizedMessage.isEmpty()) return null

        val eligible = rules
            .filter { rule ->
                rule.enabled && (rule.channelEnum == RuleChannel.ALL || rule.channelEnum.name == channel.name)
            }
            .sortedByDescending { it.priority }

        // Pass 1: exact keyword hit wins by priority
        for (rule in eligible) {
            if (rule.keywords.isNotEmpty()) {
                val hit = rule.keywords.firstOrNull { kw ->
                    val normalizedKw = kw.trim().lowercase()
                    normalizedKw.isNotEmpty() && normalizedMessage.contains(normalizedKw)
                }
                if (hit != null) {
                    return RuleMatchResult(rule = rule, matchedKeyword = hit)
                }
            }
        }

        // Pass 2: fallback rule (empty keywords list)
        val fallback = eligible.firstOrNull { it.keywords.isEmpty() }
        return fallback?.let { RuleMatchResult(rule = it, matchedKeyword = null) }
    }
}
