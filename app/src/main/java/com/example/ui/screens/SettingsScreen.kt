package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.AssistantSettings
import com.example.data.MessageChannel
import com.example.data.ReplyTone
import com.example.ui.DataUiState
import com.example.ui.theme.AiTeal
import com.example.ui.theme.AiTealContainer
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userEmail: String,
    userDisplayName: String,
    settingsState: DataUiState<AssistantSettings?>,
    onSaveSettings: (
        assistantEnabled: Boolean,
        defaultChannel: MessageChannel,
        defaultTone: ReplyTone,
        businessContext: String,
        signature: String
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val loadedSettings = (settingsState as? DataUiState.Success)?.data
    val zaloInstalled = remember { MessageHandoff.isPackageInstalled(context, MessageHandoff.ZALO_PACKAGE) }
    val messengerInstalled = remember { MessageHandoff.isPackageInstalled(context, MessageHandoff.MESSENGER_PACKAGE) }

    var assistantEnabled by remember { mutableStateOf(true) }
    var defaultChannel by remember { mutableStateOf(MessageChannel.ZALO) }
    var defaultTone by remember { mutableStateOf(ReplyTone.FRIENDLY) }
    var businessContext by remember { mutableStateOf("") }
    var signature by remember { mutableStateOf("") }
    var initializedFromRemote by remember { mutableStateOf(false) }

    LaunchedEffect(loadedSettings) {
        if (loadedSettings != null && !initializedFromRemote) {
            assistantEnabled = loadedSettings.assistantEnabled
            defaultChannel = loadedSettings.defaultChannelEnum
            defaultTone = loadedSettings.defaultToneEnum
            businessContext = loadedSettings.businessContext
            signature = loadedSettings.signature
            initializedFromRemote = true
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Cài đặt trợ lý",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Account Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName.ifBlank { "Tài khoản Google" },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = userEmail.ifBlank { "Đã đồng bộ đám mây" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sign_out_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Thoát")
                        }
                    }
                }
            }

            // AI Persona Configuration
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AiTealContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AiTeal, modifier = Modifier.size(18.dp))
                                }
                                Text("Cá nhân hóa Gemini AI", style = MaterialTheme.typography.titleMedium)
                            }
                            Switch(
                                checked = assistantEnabled,
                                onCheckedChange = { assistantEnabled = it },
                                modifier = Modifier.testTag("assistant_enabled_switch")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Kênh mặc định", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MessageChannel.entries.forEach { ch ->
                                    FilterChip(
                                        selected = defaultChannel == ch,
                                        onClick = { defaultChannel = ch },
                                        label = { Text(ch.labelVi) }
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Sắc thái mặc định", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReplyTone.entries.forEach { t ->
                                    FilterChip(
                                        selected = defaultTone == t,
                                        onClick = { defaultTone = t },
                                        label = { Text(t.labelVi) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = businessContext,
                            onValueChange = { businessContext = it.take(500) },
                            label = { Text("Ngữ cảnh cá nhân hoặc cửa hàng") },
                            placeholder = { Text("Ví dụ: Shop thời trang nữ tại Quận 1, freeship đơn từ 500k, giờ mở cửa 8h-21h.") },
                            minLines = 3,
                            maxLines = 5,
                            supportingText = { Text("${businessContext.length}/500") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_context_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        OutlinedTextField(
                            value = signature,
                            onValueChange = { signature = it.take(120) },
                            label = { Text("Chữ ký cuối tin (tùy chọn)") },
                            placeholder = { Text("Ví dụ: Cảm ơn bạn đã ủng hộ!") },
                            singleLine = true,
                            supportingText = { Text("${signature.length}/120") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_signature_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Button(
                            onClick = {
                                onSaveSettings(
                                    assistantEnabled,
                                    defaultChannel,
                                    defaultTone,
                                    businessContext,
                                    signature
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_settings_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Lưu cấu hình AI")
                        }
                    }
                }
            }

            // Connected Apps Status (zero-permission targeted package check)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Trạng thái ứng dụng nhắn tin", style = MaterialTheme.typography.titleMedium)
                        AppStatusRow("Zalo", zaloInstalled)
                        AppStatusRow("Messenger", messengerInstalled)
                    }
                }
            }

            // Background Notification Auto-Reply Controls
            item {
                com.example.ui.components.FullAutoReplySettingsCard()
            }

            // 3-Step Guide & Status Notice
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("Hướng dẫn bật trả lời ngầm", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = "1. Nhấn \"Cấp quyền đọc thông báo ngay\" và bật công tắc cho Phản Hồi AI.\n" +
                                "2. Đảm bảo thông báo tin nhắn của Zalo và Messenger có hiển thị nút \"Trả lời\" nhanh.\n" +
                                "3. Bật \"Tự động đọc & trả lời ngầm\" và tạo quy tắc ở tab Quy tắc (hoặc bật AI tự trả lời khi không khớp quy tắc).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Lưu ý: Phiên bản này sử dụng quyền BIND_NOTIFICATION_LISTENER_SERVICE để trả lời ngầm nên không đủ điều kiện đăng lên Google Play Creator Program.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun AppStatusRow(appName: String, installed: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = appName, style = MaterialTheme.typography.bodyLarge)
        Surface(
            color = if (installed) SuccessContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(999.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (installed) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(13.dp))
                }
                Text(
                    text = if (installed) "Đã cài đặt" else "Chuyển qua Chia sẻ",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (installed) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
