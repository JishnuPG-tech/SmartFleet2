package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ShipmentEventEntity
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalVahanColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class VahanButtonStyle {
    PRIMARY,
    OUTLINE,
    DANGER,
    WARNING,
}

@Composable
fun VahanButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: VahanButtonStyle = VahanButtonStyle.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = LocalVahanColors.current
    val shape = RoundedCornerShape(14.dp)

    if (style == VahanButtonStyle.OUTLINE) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            border = BorderStroke(1.5.dp, if (enabled) colors.brand else colors.border),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.brand),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            modifier = modifier.heightIn(min = 54.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        val bg = when (style) {
            VahanButtonStyle.PRIMARY -> colors.brand
            VahanButtonStyle.DANGER -> colors.statusDanger
            VahanButtonStyle.WARNING -> colors.statusWarning
            VahanButtonStyle.OUTLINE -> colors.brand
        }
        val fg = if (style == VahanButtonStyle.PRIMARY) colors.onBrand else Color.White
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = bg,
                contentColor = fg,
                disabledContainerColor = colors.surfaceSubtle,
                disabledContentColor = colors.inkMuted,
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            modifier = modifier.heightIn(min = 54.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun VahanCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalVahanColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.5.dp, borderColor ?: colors.border),
        tonalElevation = if (colors.isDark) 2.dp else 0.dp,
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun VahanStatusChip(
    label: String,
    tone: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVahanColors.current
    val (bg, fg) = when (tone.lowercase()) {
        "delivered", "available", "active", "success", "live" -> colors.statusSuccessBg to colors.statusSuccess
        "assigned", "loading", "pending", "warning", "queued" -> colors.statusWarningBg to colors.statusWarning
        "sos", "blocked", "declined", "cancelled", "otp_locked", "danger" -> colors.statusDangerBg to colors.statusDanger
        else -> colors.statusInfoBg to colors.statusInfo
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg),
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun VahanKpiTile(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVahanColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.5.dp, colors.border),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = colors.inkPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun VahanErrorBanner(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVahanColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.statusDangerBg,
        border = BorderStroke(1.2.dp, colors.statusDanger),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = colors.statusDanger,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.statusDanger,
                modifier = Modifier.weight(1f),
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = colors.statusDanger, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun ShipmentAuditTimeline(
    events: List<ShipmentEventEntity>,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVahanColors.current
    val timeFmt = SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault())

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        events.reversed().forEachIndexed { idx, ev ->
            val dotColor = when (ev.type.lowercase()) {
                "delivered" -> colors.statusSuccess
                "otp_locked", "declined", "cancelled" -> colors.statusDanger
                "override", "loading", "arriving" -> colors.statusWarning
                else -> colors.brand
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    if (idx < events.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(26.dp)
                                .background(colors.border),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ev.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${ev.actorName} · ${timeFmt.format(Date(ev.timestampMs))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                }
            }
        }
    }
}
