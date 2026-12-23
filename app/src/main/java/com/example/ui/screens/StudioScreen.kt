package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.MessageHandoff
import com.example.data.AiReplySuggestion
import com.example.data.AssistantSettings
import com.example.data.AutoReplyRule
import com.example.data.MessageChannel
import com.example.data.ReplySource
import com.example.data.ReplyTone
import com.example.ui.AiGenerationState
import com.example.ui.DataUiState
import com.example.ui.StudioDraftState
import com.example.ui.components.ChannelSegmentedSelector
import com.example.ui.components.MessageChannelBadge
import com.example.ui.components.SourcePill
import com.example.ui.theme.AiTeal
import com.example.ui.theme.AiTealContainer
import com.example.ui.theme.AiTealOnContainer
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    draft: StudioDraftState,
    aiState: AiGenerationState,
    rulesState: DataUiState<List<AutoReplyRule>>,
    settingsState: DataUiState<AssistantSettings?>,
    onChannelChange: (MessageChannel) -> Unit,
    onSenderChange: (String) -> Unit,
    onIncomingChange: (String) -> Unit,
    onToneChange: (ReplyTone) -> Unit,
    onClearDraft: () -> Unit,
    onGenerateAi: () -> Unit,
    onSaveReply: (text: String, tone: ReplyTone, source: ReplySource, pinned: Boolean) -> Unit,
    onNavigateToRules: () -> Unit
) {
    val context = LocalContext.current
    var editingText by remember { mutableStateOf<String?>(null) }
    var editingTone by remember { mutableStateOf(draft.selectedTone) }
    var editingSource by remember { mutableStateOf(ReplySource.AI) }

    val activeRulesCount = (rulesState as? DataUiState.Success)?.data?.count { it.enabled } ?: 0
    val assistantEnabled = (settingsState as? DataUiState.Success)?.data?.assistantEnabled ?: true

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header & Live Status Banner
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Trợ lý AI",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Dán hoặc chia sẻ tin nhắn để gợi ý trả lời nhanh",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = if (assistantEnabled) SuccessContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (assistantEnabled) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                            Text(
                                text = "$activeRulesCount quy tắc",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (assistantEnabled) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Background auto-reply live control card
            item {
                com.example.ui.components.CompactAutoReplyStatusCard()
            }

            // Channel switcher
            item {
                ChannelSegmentedSelector(
                    selectedChannel = draft.channel,
                    onSelect = onChannelChange
                )
            }

            // Incoming Message Composer Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tin nhắn đến",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        val pasted = MessageHandoff.readFromClipboard(context)
                                        if (pasted != null) {
                                            onIncomingChange(pasted)
                                        } else {
                                            Toast.makeText(context, "Bộ nhớ tạm đang trống", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.testTag("paste_message_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentPaste,
                                        contentDescription = "Dán tin nhắn",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Dán")
                                }
                                if (draft.incomingMessage.isNotEmpty() || draft.senderName.isNotEmpty()) {
                                    IconButton(
                                        onClick = onClearDraft,
                                        modifier = Modifier.testTag("clear_draft_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Clear,
                                            contentDescription = "Xóa nội dung",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = draft.senderName,
                            onValueChange = onSenderChange,
                            label = { Text("Tên người gửi (tùy chọn)") },
                            placeholder = { Text("Ví dụ: Minh Anh, Anh Hùng...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sender_name_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        OutlinedTextField(
                            value = draft.incomingMessage,
                            onValueChange = onIncomingChange,
                            label = { Text("Nội dung tin nhắn từ ${draft.channel.labelVi}") },
                            placeholder = { Text("Ví dụ: Shop ơi mẫu này giá bao nhiêu và còn size M không ạ?") },
                            minLines = 3,
                            maxLines = 6,
                            supportingText = {
                                Text("${draft.incomingMessage.length}/1000")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("incoming_message_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Sắc thái phản hồi",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ReplyTone.entries.forEach { tone ->
                                    val selected = draft.selectedTone == tone
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onToneChange(tone) },
                                        label = { Text(tone.labelVi) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.testTag("tone_chip_${tone.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onGenerateAi,
                            enabled = aiState !is AiGenerationState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("generate_ai_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            if (aiState is AiGenerationState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("AI đang soạn gợi ý...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Gợi ý câu trả lời bằng AI",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Instant Matched Auto-Reply Rule Card
            item {
                AnimatedVisibility(visible = draft.matchedRule != null) {
                    val match = draft.matchedRule
                    if (match != null) {
                        val rule = match.rule
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = AiTealContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, AiTeal.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bolt,
                                            contentDescription = null,
                                            tint = AiTeal,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Khớp quy tắc: ${rule.title}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = AiTealOnContainer
                                        )
                                    }
                                    SourcePill(source = ReplySource.RULE)
                                }

                                if (match.matchedKeyword != null) {
                                    Text(
                                        text = "Từ khóa khớp: \"${match.matchedKeyword}\"",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AiTealOnContainer.copy(alpha = 0.85f)
                                    )
                                } else {
                                    Text(
                                        text = "Áp dụng quy tắc dự phòng (mọi tin nhắn)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AiTealOnContainer.copy(alpha = 0.85f)
                                    )
                                }

                                Text(
                                    text = rule.replyText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val opened = MessageHandoff.copyAndOpenChannel(
                                                context,
                                                draft.channel,
                                                rule.replyText
                                            )
                                            onSaveReply(rule.replyText, rule.toneEnum, ReplySource.RULE, false)
                                            Toast.makeText(
                                                context,
                                                if (opened) "Đã sao chép & mở ${draft.channel.labelVi}" else "Đã sao chép & mở chia sẻ",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("use_matched_rule_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = AiTeal)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Dùng & mở ${draft.channel.labelVi}")
                                    }
                                    IconButton(
                                        onClick = {
                                            MessageHandoff.copyToClipboard(context, rule.replyText)
                                            Toast.makeText(context, "Đã sao chép câu mẫu", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Sao chép câu mẫu",
                                            tint = AiTealOnContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // AI Loading State
            if (aiState is AiGenerationState.Loading) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = AiTeal
                                )
                                Text(
                                    text = if (aiState.streamedChars > 0)
                                        "Đang hoàn thiện 3 gợi ý (${aiState.streamedChars} ký tự)..."
                                    else
                                        "Đang phân tích ngữ cảnh tin nhắn...",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(999.dp)),
                                color = AiTeal
                            )
                        }
                    }
                }
            }

            // AI Error State (transparent, no fake placeholders)
            if (aiState is AiGenerationState.Error) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Chưa thể tạo gợi ý AI",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = onGenerateAi,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Thử lại")
                            }
                        }
                    }
                }
            }

            // AI Results Section
            if (aiState is AiGenerationState.Success) {
                val bundle = aiState.bundle
                val source = if (aiState.usedRule != null) ReplySource.HYBRID else ReplySource.AI
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gợi ý dành cho bạn",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (bundle.intentSummary.isNotBlank()) {
                                Text(
                                    text = "Ý định: ${bundle.intentSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AiTeal,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        SourcePill(source = source)
                    }
                }

                items(bundle.suggestions.size) { index ->
                    val suggestion = bundle.suggestions[index]
                    AiSuggestionCard(
                        suggestion = suggestion,
                        channel = draft.channel,
                        index = index,
                        onCopy = {
                            MessageHandoff.copyToClipboard(context, suggestion.text)
                            onSaveReply(suggestion.text, suggestion.tone, source, false)
                            Toast.makeText(context, "Đã sao chép & lưu lịch sử", Toast.LENGTH_SHORT).show()
                        },
                        onCopyAndOpen = {
                            val opened = MessageHandoff.copyAndOpenChannel(
                                context,
                                draft.channel,
                                suggestion.text
                            )
                            onSaveReply(suggestion.text, suggestion.tone, source, false)
                            Toast.makeText(
                                context,
                                if (opened) "Đã sao chép & mở ${draft.channel.labelVi}" else "Đã sao chép & mở chia sẻ",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onShare = {
                            MessageHandoff.shareText(context, suggestion.text)
                            onSaveReply(suggestion.text, suggestion.tone, source, false)
                        },
                        onPin = {
                            onSaveReply(suggestion.text, suggestion.tone, source, true)
                        },
                        onEdit = {
                            editingText = suggestion.text
                            editingTone = suggestion.tone
                            editingSource = source
                        }
                    )
                }
            }

            // Helpful shortcut card when idle and no rule matches
            if (aiState is AiGenerationState.Idle && draft.incomingMessage.isBlank()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mẹo thao tác cực nhanh",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Ở Zalo hoặc Messenger, chọn Chia sẻ tin nhắn sang \"Phản Hồi AI\" để soạn ngay.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = onNavigateToRules,
                                modifier = Modifier.testTag("shortcut_rules_button")
                            ) {
                                Text("Quy tắc")
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    // Quick Edit Dialog
    val textToEdit = editingText
    if (textToEdit != null) {
        var mutableDraft by remember(textToEdit) { mutableStateOf(textToEdit) }
        AlertDialog(
            onDismissRequest = { editingText = null },
            title = { Text("Chỉnh sửa phản hồi") },
            text = {
                OutlinedTextField(
                    value = mutableDraft,
                    onValueChange = { mutableDraft = it.take(1000) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = mutableDraft.trim()
                        if (cleaned.isNotEmpty()) {
                            val opened = MessageHandoff.copyAndOpenChannel(context, draft.channel, cleaned)
                            onSaveReply(cleaned, editingTone, editingSource, false)
                            Toast.makeText(
                                context,
                                if (opened) "Đã sao chép & mở ${draft.channel.labelVi}" else "Đã sao chép & mở chia sẻ",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        editingText = null
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Sao chép & mở")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingText = null },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Đóng")
                }
            }
        )
    }
}

@Composable
private fun AiSuggestionCard(
    suggestion: AiReplySuggestion,
    channel: MessageChannel,
    index: Int,
    onCopy: () -> Unit,
    onCopyAndOpen: () -> Unit,
    onShare: () -> Unit,
    onPin: () -> Unit,
    onEdit: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_suggestion_card_$index"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = suggestion.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = suggestion.tone.labelVi,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MessageChannelBadge(channel = channel)
            }

            Text(
                text = suggestion.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Button(
                    onClick = onCopyAndOpen,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_channel_button_$index"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Mở ${channel.labelVi}")
                }
                Spacer(Modifier.width(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCopy, modifier = Modifier.testTag("copy_suggestion_$index")) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Sao chép", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_suggestion_$index")) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Chỉnh sửa", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onPin, modifier = Modifier.testTag("pin_suggestion_$index")) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Ghim mẫu", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onShare) {
                        Icon(Icons.Rounded.Share, contentDescription = "Chia sẻ", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
