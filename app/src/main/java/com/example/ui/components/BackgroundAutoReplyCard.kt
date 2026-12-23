package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.AutoReplyConfigStore
import com.example.service.NotificationAccessHelper
import com.example.ui.theme.MessengerIndigo
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.theme.ZaloBlue
import kotlin.math.roundToInt

@Composable
fun rememberNotificationAccessGranted(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(NotificationAccessHelper.isNotificationListenerEnabled(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = NotificationAccessHelper.isNotificationListenerEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return granted
}

@Composable
fun CompactAutoReplyStatusCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hasPermission = rememberNotificationAccessGranted()
    val config by AutoReplyConfigStore.configFlow.collectAsStateWithLifecycle()
    val sentToday by AutoReplyConfigStore.sentTodayCount.collectAsStateWithLifecycle()

    val active = hasPermission && config.autoReplyEnabled
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("auto_reply_status_card"),
        shape = RoundedCornerShape(20.dp),
        color = when {
            active -> SuccessContainer.copy(alpha = 0.6f)
            !hasPermission -> WarningContainer.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                active -> SuccessGreen.copy(alpha = 0.4f)
                !hasPermission -> WarningAmber.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    active -> SuccessGreen.copy(alpha = 0.16f)
                                    !hasPermission -> WarningAmber.copy(alpha = 0.16f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (hasPermission) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = when {
                                active -> SuccessGreen
                                !hasPermission -> WarningAmber
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (active) "Tự động trả lời ngầm: BẬT" else "Tự động trả lời ngầm",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                !hasPermission -> "Cần cấp quyền đọc thông báo để hoạt động"
                                active -> "Đã tự trả lời $sentToday tin hôm nay"
                                else -> "Đã có quyền • Đang tạm tắt"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (hasPermission) {
                    Switch(
                        checked = config.autoReplyEnabled,
                        onCheckedChange = { enabled ->
                            AutoReplyConfigStore.updateConfig(context) {
                                it.copy(autoReplyEnabled = enabled)
                            }
                        },
                        modifier = Modifier.testTag("master_auto_reply_switch")
                    )
                } else {
                    Button(
                        onClick = { NotificationAccessHelper.openNotificationListenerSettings(context) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("grant_notification_access_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WarningAmber)
                    ) {
                        Text("Cấp quyền")
                    }
                }
            }
        }
    }
}

@Composable
fun FullAutoReplySettingsCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hasPermission = rememberNotificationAccessGranted()
    val config by AutoReplyConfigStore.configFlow.collectAsStateWithLifecycle()
    val sentToday by AutoReplyConfigStore.sentTodayCount.collectAsStateWithLifecycle()

    Surface(
        modifier = modifier.fillMaxWidth(),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tự động đọc & trả lời ngầm",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (hasPermission) "Đã cấp quyền đọc thông báo • Hôm nay: $sentToday tin"
                        else "Chưa cấp quyền đọc thông báo",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasPermission) SuccessGreen else WarningAmber
                    )
                }
                Switch(
                    checked = config.autoReplyEnabled,
                    enabled = hasPermission,
                    onCheckedChange = { enabled ->
                        AutoReplyConfigStore.updateConfig(context) {
                            it.copy(autoReplyEnabled = enabled)
                        }
                    },
                    modifier = Modifier.testTag("settings_auto_reply_switch")
                )
            }

            OutlinedButton(
                onClick = { NotificationAccessHelper.openNotificationListenerSettings(context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_notification_settings_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (hasPermission) "Quản lý quyền đọc thông báo" else "Cấp quyền đọc thông báo ngay")
            }

            // Channel switches
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Tự trả lời Zalo", style = MaterialTheme.typography.titleSmall, color = ZaloBlue)
                    Text("com.zing.zalo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = config.zaloEnabled,
                    onCheckedChange = { enabled ->
                        AutoReplyConfigStore.updateConfig(context) { it.copy(zaloEnabled = enabled) }
                    },
                    modifier = Modifier.testTag("auto_reply_zalo_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Tự trả lời Messenger", style = MaterialTheme.typography.titleSmall, color = MessengerIndigo)
                    Text("com.facebook.orca", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = config.messengerEnabled,
                    onCheckedChange = { enabled ->
                        AutoReplyConfigStore.updateConfig(context) { it.copy(messengerEnabled = enabled) }
                    },
                    modifier = Modifier.testTag("auto_reply_messenger_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Dùng AI trả lời khi không khớp quy tắc", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Tự gọi Gemini soạn câu trả lời và gửi ngầm qua thông báo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.aiFallbackEnabled,
                    onCheckedChange = { enabled ->
                        AutoReplyConfigStore.updateConfig(context) { it.copy(aiFallbackEnabled = enabled) }
                    },
                    modifier = Modifier.testTag("auto_reply_ai_fallback_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bỏ qua nhóm chat", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Tránh trả lời nhầm trong nhóm Zalo / Messenger",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.ignoreGroups,
                    onCheckedChange = { enabled ->
                        AutoReplyConfigStore.updateConfig(context) { it.copy(ignoreGroups = enabled) }
                    },
                    modifier = Modifier.testTag("auto_reply_ignore_groups_switch")
                )
            }

            Column {
                Text(
                    text = "Thời gian nghỉ mỗi cuộc trò chuyện: ${config.cooldownSeconds} giây",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = config.cooldownSeconds.toFloat(),
                    onValueChange = { value ->
                        AutoReplyConfigStore.updateConfig(context) {
                            it.copy(cooldownSeconds = value.roundToInt())
                        }
                    },
                    valueRange = 5f..120f
                )
            }
        }
    }
}
