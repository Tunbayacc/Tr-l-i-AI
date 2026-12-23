package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AutoReplyRule
import com.example.data.ReplyTone
import com.example.data.RuleChannel
import com.example.data.RulePresetCatalog
import com.example.ui.DataUiState
import com.example.ui.components.ChannelBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.AiTeal
import com.example.ui.theme.AiTealContainer
import com.example.ui.theme.AiTealOnContainer
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(
    rulesState: DataUiState<List<AutoReplyRule>>,
    onToggleRule: (ruleId: String, enabled: Boolean) -> Unit,
    onDeleteRule: (ruleId: String) -> Unit,
    onSaveRule: (
        existingRuleId: String?,
        title: String,
        keywords: List<String>,
        channel: RuleChannel,
        replyText: String,
        tone: ReplyTone,
        enabled: Boolean,
        aiPolish: Boolean,
        priority: Int,
        onComplete: (Boolean) -> Unit
    ) -> Unit
) {
    var selectedFilter by remember { mutableStateOf<RuleChannel?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AutoReplyRule?>(null) }
    var ruleToDelete by remember { mutableStateOf<AutoReplyRule?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Quy tắc trả lời",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Tự động khớp từ khóa khi bạn kiểm tra hoặc chia sẻ tin nhắn",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("Tất cả") },
                        modifier = Modifier.testTag("rules_filter_all")
                    )
                    RuleChannel.entries.filter { it != RuleChannel.ALL }.forEach { ch ->
                        FilterChip(
                            selected = selectedFilter == ch,
                            onClick = { selectedFilter = if (selectedFilter == ch) null else ch },
                            label = { Text(ch.labelVi) },
                            modifier = Modifier.testTag("rules_filter_${ch.name.lowercase()}")
                        )
                    }
                }
            }

            when (rulesState) {
                is DataUiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is DataUiState.Error -> {
                    EmptyStatePanel(
                        title = "Chưa tải được quy tắc",
                        subtitle = rulesState.message
                    )
                }
                is DataUiState.Success -> {
                    val filtered = remember(rulesState.data, selectedFilter) {
                        if (selectedFilter == null) rulesState.data
                        else rulesState.data.filter {
                            it.channelEnum == RuleChannel.ALL || it.channelEnum == selectedFilter
                        }
                    }
                    if (filtered.isEmpty()) {
                        EmptyStatePanel(
                            title = "Chưa có quy tắc nào",
                            subtitle = "Tạo quy tắc cho các câu hỏi thường gặp như hỏi giá, đặt lịch, ngoài giờ làm việc.",
                            actionLabel = "Tạo quy tắc đầu tiên",
                            onAction = {
                                editingRule = null
                                showEditor = true
                            },
                            actionTestTag = "empty_create_rule_button"
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filtered, key = { it.id }) { rule ->
                                RuleCard(
                                    rule = rule,
                                    onToggle = { onToggleRule(rule.id, it) },
                                    onEdit = {
                                        editingRule = rule
                                        showEditor = true
                                    },
                                    onDelete = { ruleToDelete = rule }
                                )
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editingRule = null
                showEditor = true
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Tạo quy tắc") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .testTag("create_rule_fab"),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    }

    if (showEditor) {
        RuleEditorSheet(
            initial = editingRule,
            onDismiss = { showEditor = false },
            onSave = { title, keywords, channel, replyText, tone, enabled, aiPolish, priority, done ->
                onSaveRule(
                    editingRule?.id,
                    title,
                    keywords,
                    channel,
                    replyText,
                    tone,
                    enabled,
                    aiPolish,
                    priority
                ) { ok ->
                    done()
                    if (ok) showEditor = false
                }
            }
        )
    }

    val pendingDelete = ruleToDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { ruleToDelete = null },
            title = { Text("Xóa quy tắc?") },
            text = { Text("Quy tắc \"${pendingDelete.title}\" sẽ bị xóa vĩnh viễn khỏi tài khoản của bạn.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRule(pendingDelete.id)
                        ruleToDelete = null
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Xóa")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { ruleToDelete = null },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Hủy")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleCard(
    rule: AutoReplyRule,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rule_card_${rule.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (rule.enabled) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        shadowElevation = if (rule.enabled) 1.dp else 0.dp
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (rule.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChannelBadge(channel = rule.channelEnum)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "Ưu tiên ${rule.priority}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (rule.aiPolish) {
                            Surface(
                                color = AiTealContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = AiTeal,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "AI tinh chỉnh",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AiTealOnContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("rule_toggle_${rule.id}")
                )
            }

            if (rule.keywords.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    rule.keywords.forEach { kw ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = kw,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Áp dụng dự phòng cho mọi tin nhắn khi không khớp từ khóa nào",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = rule.replyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = rule.toneEnum.labelVi,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_rule_${rule.id}")) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Sửa quy tắc", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_rule_${rule.id}")) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Xóa quy tắc",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RuleEditorSheet(
    initial: AutoReplyRule?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        keywords: List<String>,
        channel: RuleChannel,
        replyText: String,
        tone: ReplyTone,
        enabled: Boolean,
        aiPolish: Boolean,
        priority: Int,
        done: () -> Unit
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var replyText by remember { mutableStateOf(initial?.replyText.orEmpty()) }
    var keywordInput by remember { mutableStateOf("") }
    val keywords = remember { mutableStateListOf<String>().apply { addAll(initial?.keywords.orEmpty()) } }
    var channel by remember { mutableStateOf(initial?.channelEnum ?: RuleChannel.ALL) }
    var tone by remember { mutableStateOf(initial?.toneEnum ?: ReplyTone.FRIENDLY) }
    var enabled by remember { mutableStateOf(initial?.enabled ?: true) }
    var aiPolish by remember { mutableStateOf(initial?.aiPolish ?: true) }
    var priority by remember { mutableFloatStateOf((initial?.priority ?: 50L).toFloat()) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "Tạo quy tắc mới" else "Chỉnh sửa quy tắc",
                style = MaterialTheme.typography.headlineSmall
            )

            if (initial == null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Điền nhanh từ mẫu gợi ý",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RulePresetCatalog.presets.forEach { preset ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    title = preset.title
                                    keywords.clear()
                                    keywords.addAll(preset.keywords)
                                    channel = preset.channel
                                    replyText = preset.replyText
                                    tone = preset.tone
                                    aiPolish = preset.aiPolish
                                    priority = preset.priority.toFloat()
                                    validationError = null
                                },
                                label = { Text(preset.title) }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(60)
                    validationError = null
                },
                label = { Text("Tên quy tắc *") },
                placeholder = { Text("Ví dụ: Hỏi giá sản phẩm") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_title_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Áp dụng cho kênh",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RuleChannel.entries.forEach { ch ->
                        FilterChip(
                            selected = channel == ch,
                            onClick = { channel = ch },
                            label = { Text(ch.labelVi) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = keywordInput,
                        onValueChange = { keywordInput = it.take(40) },
                        label = { Text("Từ khóa kích hoạt (${keywords.size}/12)") },
                        placeholder = { Text("Ví dụ: giá, ship...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rule_keyword_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Button(
                        onClick = {
                            val kw = keywordInput.trim()
                            if (kw.isNotEmpty() && keywords.size < 12 && keywords.none { it.equals(kw, ignoreCase = true) }) {
                                keywords.add(kw)
                                keywordInput = ""
                            }
                        },
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Thêm")
                    }
                }
                if (keywords.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        keywords.forEach { kw ->
                            InputChip(
                                selected = false,
                                onClick = { keywords.remove(kw) },
                                label = { Text(kw) },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = "Xóa từ khóa", modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Để trống từ khóa nếu muốn làm quy tắc dự phòng cho mọi tin nhắn.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = replyText,
                onValueChange = {
                    replyText = it.take(500)
                    validationError = null
                },
                label = { Text("Nội dung trả lời mẫu *") },
                minLines = 3,
                maxLines = 5,
                supportingText = { Text("${replyText.length}/500") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_reply_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Sắc thái",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReplyTone.entries.forEach { t ->
                        FilterChip(
                            selected = tone == t,
                            onClick = { tone = t },
                            label = { Text(t.labelVi) }
                        )
                    }
                }
            }

            Column {
                Text(
                    text = "Độ ưu tiên: ${priority.roundToInt()} / 100",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = priority,
                    onValueChange = { priority = it },
                    valueRange = 1f..100f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Cho phép AI tinh chỉnh câu mẫu", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Gemini giữ ý chính nhưng viết lại tự nhiên hơn",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = aiPolish, onCheckedChange = { aiPolish = it })
            }

            if (!validationError.isNullOrBlank()) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    when {
                        title.trim().isEmpty() -> validationError = "Vui lòng nhập tên quy tắc."
                        replyText.trim().isEmpty() -> validationError = "Vui lòng nhập nội dung trả lời mẫu."
                        else -> {
                            saving = true
                            onSave(
                                title,
                                keywords.toList(),
                                channel,
                                replyText,
                                tone,
                                enabled,
                                aiPolish,
                                priority.roundToInt()
                            ) {
                                saving = false
                            }
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_rule_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (initial == null) "Lưu quy tắc" else "Cập nhật quy tắc")
            }
        }
    }
}
