package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ConnectionStatus
import com.example.data.HostEntity
import com.example.data.ProtocolMode
import com.example.ui.theme.LocalConsoleColors
import kotlinx.coroutines.delay

@Composable
fun rememberHapticSender(enabled: Boolean): (strong: Boolean) -> Unit {
    val context = LocalContext.current
    val vibrator = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
    return remember(vibrator, enabled) {
        { strong: Boolean ->
            if (enabled && vibrator?.hasVibrator() == true) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val dur = if (strong) 22L else 10L
                        val amp = if (strong) 180 else 95
                        vibrator.vibrate(VibrationEffect.createOneShot(dur, amp))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(if (strong) 20L else 10L)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }
}

@Composable
fun TopConsoleBar(
    activeHost: HostEntity?,
    status: ConnectionStatus,
    protocolMode: ProtocolMode,
    rttMs: Float?,
    txPulse: Long,
    onOpenConnection: () -> Unit,
    onCycleProtocol: () -> Unit,
    onPingNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val console = LocalConsoleColors.current
    var pulseActive by remember { mutableStateOf(false) }

    LaunchedEffect(txPulse) {
        if (txPulse > 0L) {
            pulseActive = true
            delay(110)
            pulseActive = false
        }
    }

    val statusColor = when (status) {
        is ConnectionStatus.Connected -> console.onlineGreen
        is ConnectionStatus.UdpReady -> console.udpCyan
        is ConnectionStatus.Connecting -> console.tcpAmber
        is ConnectionStatus.Error -> console.dangerRed
        is ConnectionStatus.Disconnected -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }

    val protocolColor by animateColorAsState(
        targetValue = when (protocolMode) {
            ProtocolMode.UDP -> console.udpCyan
            ProtocolMode.TCP -> console.tcpAmber
            ProtocolMode.HYBRID -> console.hybridIndigo
        },
        label = "protocolColor"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 0.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Active Host + LED status pill
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenConnection)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("header_host_pill"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (pulseActive) 10.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (pulseActive) console.udpCyan else statusColor)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.Computer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeHost?.name ?: stringResource(R.string.status_no_host),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = when {
                            activeHost == null -> "点此添加或扫描电脑"
                            status is ConnectionStatus.Error -> status.message
                            status is ConnectionStatus.Connecting -> "正在连接 ${activeHost.ipAddress}…"
                            else -> activeHost.ipAddress
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (status is ConnectionStatus.Error) console.dangerRed
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // RTT latency badge (tap to ping immediately)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                        .clickable(onClick = onPingNow)
                        .padding(horizontal = 8.dp, vertical = 9.dp)
                        .testTag("header_ping_badge"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = stringResource(R.string.cd_ping_now),
                        tint = when {
                            rttMs == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            rttMs < 10f -> console.onlineGreen
                            rttMs < 35f -> console.tcpAmber
                            else -> console.dangerRed
                        },
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (rttMs != null) "${String.format("%.1f", rttMs)}ms" else "--ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // One-tap TCP / UDP / Hybrid switcher pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(protocolColor.copy(alpha = 0.14f))
                        .border(1.dp, protocolColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onCycleProtocol)
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .testTag("header_protocol_switch"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = protocolMode.shortLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = protocolColor
                    )
                }

                // Connection / settings icon
                IconButton(
                    onClick = onOpenConnection,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("header_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_open_connection),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(console.subtleDivider)
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector? = null,
    trailing: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(LocalConsoleColors.current.subtleDivider)
        )
        if (!trailing.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
fun TactileKeyButton(
    label: String,
    icon: ImageVector? = null,
    subtitle: String? = null,
    accent: Color? = null,
    height: Dp = 58.dp,
    isActive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val console = LocalConsoleColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "keyScale"
    )
    val effectiveAccent = accent ?: MaterialTheme.colorScheme.primary
    val borderColor = when {
        isActive -> effectiveAccent
        pressed -> effectiveAccent.copy(alpha = 0.7f)
        accent != null -> effectiveAccent.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .scale(scale)
            .height(height)
            .clip(shape)
            .background(
                brush = if (isActive) {
                    Brush.verticalGradient(
                        listOf(effectiveAccent.copy(alpha = 0.26f), effectiveAccent.copy(alpha = 0.14f))
                    )
                } else {
                    Brush.verticalGradient(listOf(console.keycapTop, console.keycapBottom))
                }
            )
            .border(BorderStroke(1.dp, borderColor), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = effectiveAccent),
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (accent != null || isActive) effectiveAccent else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.height(3.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
