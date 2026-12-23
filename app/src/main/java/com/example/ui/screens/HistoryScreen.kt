package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.MessageHandoff
import com.example.data.MessageChannel
import com.example.data.ReplyHistoryItem
import com.example.ui.DataUiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MessageChannelBadge
import com.example.ui.components.SourcePill
import java.text.SimpleDateFormat
import java.util.Locale

private enum class HistoryFilter(val labelVi: String) {
    ALL("Tất cả"),
    PINNED("Đã ghim"),
    ZALO("Zalo"),
    MESSENGER("Messenger")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    repliesState: DataUiState<List<ReplyHistoryItem>>,
    onTogglePin: (replyId: String, pinned: Boolean) -> Unit,
    onDeleteReply: (replyId: String) -> Unit,
    onNavigateToStudio: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    val dateFormat = remember { SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("vi-VN")) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Lịch sử & mẫu đã ghim",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Tìm theo tin nhắn, người gửi...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Xóa tìm kiếm")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input"),
                    shape = RoundedCornerShape(16.dp)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HistoryFilter.entries.forEach { item ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(item.labelVi) },
                            modifier = Modifier.testTag("history_filter_${item.name.lowercase()}")
                        )
                    }
                }
            }

            when (repliesState) {
                is DataUiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is DataUiState.Error -> {
                    EmptyStatePanel(
                        title = "Chưa tải được lịch sử",
                        subtitle = repliesState.message
                    )
                }
                is DataUiState.Success -> {
                    val q = searchQuery.trim().lowercase()
                    val filtered = remember(repliesState.data, filter, q) {
                        repliesState.data.filter { entry ->
                            val matchesFilter = when (filter) {
                                HistoryFilter.ALL -> true
                                HistoryFilter.PINNED -> entry.pinned
                                HistoryFilter.ZALO -> entry.channelEnum == MessageChannel.ZALO
                                HistoryFilter.MESSENGER -> entry.channelEnum == MessageChannel.MESSENGER
                            }
                            val matchesQuery = q.isEmpty() ||
                                entry.incomingText.lowercase().contains(q) ||
                                entry.replyText.lowercase().contains(q) ||
                                entry.senderName.lowercase().contains(q) ||
                                entry.matchedRuleTitle.lowercase().contains(q)
                            matchesFilter && matchesQuery
                        }
                    }

                    if (filtered.isEmpty()) {
                        EmptyStatePanel(
                            title = if (filter == HistoryFilter.PINNED) "Chưa có mẫu nào được ghim" else "Chưa có lịch sử phản hồi",
                            subtitle = "Các câu trả lời bạn sao chép, mở Zalo/Messenger hoặc ghim lại từ Trợ lý AI sẽ xuất hiện tại đây.",
                            actionLabel = "Về Trợ lý AI",
                            onAction = onNavigateToStudio,
                            actionTestTag = "history_go_studio_button"
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = 28.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                val timeLabel = item.createdAt?.toDate()?.let { dateFormat.format(it) }.orEmpty()
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("history_card_${item.id}"),
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                MessageChannelBadge(channel = item.channelEnum)
                                                SourcePill(source = item.sourceEnum)
                                            }
                                            if (timeLabel.isNotEmpty()) {
                                                Text(
                                                    text = timeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        // Incoming bubble
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                val sender = item.senderName.ifBlank { "Tin nhắn đến" }
                                                Text(
                                                    text = sender,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = item.incomingText,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }

                                        // Reply bubble
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = if (item.matchedRuleTitle.isNotBlank())
                                                        "Phản hồi • ${item.matchedRuleTitle}"
                                                    else
                                                        "Phản hồi • ${item.toneEnum.labelVi}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = item.replyText,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    val opened = MessageHandoff.copyAndOpenChannel(
                                                        context,
                                                        item.channelEnum,
                                                        item.replyText
                                                    )
                                                    Toast.makeText(
                                                        context,
                                                        if (opened) "Đã sao chép & mở ${item.channelEnum.labelVi}" else "Đã sao chép & mở chia sẻ",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.OpenInNew,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Dùng lại")
                                            }
                                            IconButton(
                                                onClick = {
                                                    MessageHandoff.copyToClipboard(context, item.replyText)
                                                    Toast.makeText(context, "Đã sao chép phản hồi", Toast.LENGTH_SHORT).show()
                                                }
                                            ) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Sao chép", modifier = Modifier.size(20.dp))
                                            }
                                            IconButton(onClick = { onTogglePin(item.id, !item.pinned) }) {
                                                Icon(
                                                    imageVector = if (item.pinned) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                    contentDescription = if (item.pinned) "Bỏ ghim" else "Ghim mẫu",
                                                    tint = if (item.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            IconButton(onClick = { onDeleteReply(item.id) }) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Xóa lịch sử",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
