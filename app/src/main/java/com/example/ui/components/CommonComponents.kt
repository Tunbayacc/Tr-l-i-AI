package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MessageChannel
import com.example.data.ReplySource
import com.example.data.RuleChannel
import com.example.ui.theme.AiTeal
import com.example.ui.theme.AiTealContainer
import com.example.ui.theme.AiTealOnContainer
import com.example.ui.theme.MessengerContainer
import com.example.ui.theme.MessengerIndigo
import com.example.ui.theme.ZaloBlue
import com.example.ui.theme.ZaloContainer

@Composable
fun ChannelBadge(
    channel: RuleChannel,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon) = when (channel) {
        RuleChannel.ZALO -> Triple(ZaloContainer, ZaloBlue, Icons.Rounded.ChatBubbleOutline)
        RuleChannel.MESSENGER -> Triple(MessengerContainer, MessengerIndigo, Icons.Rounded.MarkChatUnread)
        RuleChannel.ALL -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, Icons.Rounded.Forum)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = channel.labelVi,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun MessageChannelBadge(
    channel: MessageChannel,
    modifier: Modifier = Modifier
) {
    ChannelBadge(
        channel = if (channel == MessageChannel.ZALO) RuleChannel.ZALO else RuleChannel.MESSENGER,
        modifier = modifier
    )
}

@Composable
fun SourcePill(
    source: ReplySource,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (source) {
        ReplySource.AI -> AiTealContainer to AiTealOnContainer
        ReplySource.RULE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        ReplySource.HYBRID -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (source != ReplySource.RULE) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = source.labelVi,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun ChannelSegmentedSelector(
    selectedChannel: MessageChannel,
    onSelect: (MessageChannel) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MessageChannel.entries.forEach { channel ->
                val isSelected = selectedChannel == channel
                val accent = if (channel == MessageChannel.ZALO) ZaloBlue else MessengerIndigo
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(channel) }
                        .testTag("channel_tab_${channel.name.lowercase()}"),
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (isSelected) 2.dp else 0.dp,
                    border = if (isSelected) BorderStroke(1.dp, accent.copy(alpha = 0.25f)) else null,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) accent else accent.copy(alpha = 0.45f))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = channel.labelVi,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTestTag: String = "empty_action_button",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_state),
            contentDescription = title,
            modifier = Modifier
                .size(164.dp)
                .clip(RoundedCornerShape(28.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onAction,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(actionTestTag),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun GoogleLogoIcon(size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val strokeWidth = this.size.width * 0.2f
        val inset = strokeWidth / 2f
        val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
        val topLeft = Offset(inset, inset)
        val style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)

        drawArc(Color(0xFFEA4335), -150f, 110f, false, topLeft, arcSize, style = style)
        drawArc(Color(0xFFFBBC05), 150f, 60f, false, topLeft, arcSize, style = style)
        drawArc(Color(0xFF34A853), 45f, 105f, false, topLeft, arcSize, style = style)
        drawArc(Color(0xFF4285F4), -35f, 80f, false, topLeft, arcSize, style = style)
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(this.size.width * 0.52f, this.size.height * 0.5f),
            end = Offset(this.size.width * 0.92f, this.size.height * 0.5f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Square
        )
    }
}
