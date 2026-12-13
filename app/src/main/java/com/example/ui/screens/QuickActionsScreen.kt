package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ModeStandby
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TvOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.HostEntity
import com.example.data.PowerAction
import com.example.data.RemoteCommand
import com.example.ui.components.SectionHeader
import com.example.ui.components.TactileKeyButton
import com.example.ui.components.rememberHapticSender
import com.example.ui.theme.LocalConsoleColors

@Composable
fun QuickActionsScreen(
    activeHost: HostEntity?,
    hapticsEnabled: Boolean,
    onSendCommand: (RemoteCommand) -> Unit,
    onSendWol: () -> Unit,
    onOpenConnection: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val console = LocalConsoleColors.current
    val haptic = rememberHapticSender(hapticsEnabled)
    val clipboard = LocalClipboardManager.current

    var volume by remember { mutableFloatStateOf(50f) }
    var brightness by remember { mutableFloatStateOf(70f) }
    var isMuted by remember { mutableStateOf(false) }
    var lastVolSentAt by remember { mutableLongStateOf(0L) }
    var lastBrightSentAt by remember { mutableLongStateOf(0L) }

    var inputText by remember { mutableStateOf("") }
    var appendEnter by remember { mutableStateOf(false) }
    var pendingPowerConfirm by remember { mutableStateOf<PowerAction?>(null) }
    var showUnlockDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeHost == null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenConnection)
                            .testTag("setup_host_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiFind,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "尚未连接电脑主机",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "点此扫描局域网、手动添加 IP，或导出 Windows 端配套脚本",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 1. Power & Wake-on-LAN
            item {
                Column {
                    SectionHeader(
                        title = stringResource(R.string.section_power),
                        icon = Icons.Rounded.PowerSettingsNew,
                        trailing = "WOL / ACPI"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileKeyButton(
                            label = stringResource(R.string.action_wol),
                            subtitle = "WOL",
                            icon = Icons.Rounded.PowerSettingsNew,
                            accent = console.onlineGreen,
                            height = 66.dp,
                            onClick = {
                                haptic(true)
                                onSendWol()
                            },
                            modifier = Modifier.weight(1f).testTag("btn_power_wol")
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_unlock),
                            subtitle = "唤醒/PIN",
                            icon = Icons.Rounded.LockOpen,
                            accent = console.onlineGreen,
                            height = 66.dp,
                            onClick = {
                                haptic(false)
                                showUnlockDialog = true
                            },
                            modifier = Modifier.weight(1f).testTag("btn_power_unlock")
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_lock),
                            subtitle = "Win+L",
                            icon = Icons.Rounded.Lock,
                            accent = console.udpCyan,
                            height = 66.dp,
                            onClick = {
                                haptic(false)
                                onSendCommand(RemoteCommand.Power(PowerAction.LOCK))
                            },
                            modifier = Modifier.weight(1f).testTag("btn_power_lock")
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_screen_off),
                            subtitle = "息屏",
                            icon = Icons.Rounded.TvOff,
                            height = 66.dp,
                            onClick = {
                                haptic(false)
                                onSendCommand(RemoteCommand.Power(PowerAction.SCREEN_OFF))
                            },
                            modifier = Modifier.weight(1f).testTag("btn_power_screen_off")
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileKeyButton(
                            label = stringResource(R.string.action_sleep),
                            icon = Icons.Rounded.ModeStandby,
                            accent = console.hybridIndigo,
                            height = 58.dp,
                            onClick = {
                                haptic(true)
                                pendingPowerConfirm = PowerAction.SLEEP
                            },
                            modifier = Modifier.weight(1f).testTag("btn_power_sleep")
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_restart),
                            icon = Icons.Rounded.RestartAlt,
                            accent = console.tcpAmber,
                            height = 58.dp,
                            onClick = {
                                haptic(true)
                                pendingPowerConfirm = PowerAction.RESTART
                            },
                            modifier = Modifier.weight(1f).testTag("btn_power_restart")
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_shutdown),
                            icon = Icons.Rounded.PowerSettingsNew,
                            accent = console.dangerRed,
                            height = 58.dp,
                            onClick = {
                                haptic(true)
                                pendingPowerConfirm = PowerAction.SHUTDOWN
                            },
                            modifier = Modifier.weight(1f).testTag("btn_power_shutdown")
                        )
                    }
                }
            }

            // 2. Volume, Media & Brightness Deck
            item {
                Column {
                    SectionHeader(
                        title = stringResource(R.string.section_audio_display),
                        icon = Icons.AutoMirrored.Rounded.VolumeUp
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Volume Row
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = if (isMuted) console.dangerRed else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.label_volume),
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (isMuted) "MUTE" else "${volume.toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isMuted) console.dangerRed else MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        haptic(false)
                                        volume = (volume - 5f).coerceAtLeast(0f)
                                        onSendCommand(RemoteCommand.VolumeStep("DN"))
                                    },
                                    modifier = Modifier.size(40.dp).testTag("btn_vol_down")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeDown, contentDescription = "音量减")
                                }
                                Slider(
                                    value = volume,
                                    onValueChange = { next ->
                                        volume = next
                                        isMuted = false
                                        val now = System.currentTimeMillis()
                                        if (now - lastVolSentAt > 35L) {
                                            lastVolSentAt = now
                                            onSendCommand(RemoteCommand.VolumeSet(next.toInt()))
                                        }
                                    },
                                    onValueChangeFinished = {
                                        onSendCommand(RemoteCommand.VolumeSet(volume.toInt()))
                                    },
                                    valueRange = 0f..100f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.weight(1f).testTag("slider_volume")
                                )
                                IconButton(
                                    onClick = {
                                        haptic(false)
                                        volume = (volume + 5f).coerceAtMost(100f)
                                        onSendCommand(RemoteCommand.VolumeStep("UP"))
                                    },
                                    modifier = Modifier.size(40.dp).testTag("btn_vol_up")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "音量加")
                                }
                            }

                            // Media Controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TactileKeyButton(
                                    label = stringResource(R.string.action_mute),
                                    icon = Icons.AutoMirrored.Rounded.VolumeOff,
                                    isActive = isMuted,
                                    accent = console.dangerRed,
                                    height = 48.dp,
                                    onClick = {
                                        haptic(false)
                                        isMuted = !isMuted
                                        onSendCommand(RemoteCommand.VolumeStep("MT"))
                                    },
                                    modifier = Modifier.weight(1f).testTag("btn_mute")
                                )
                                TactileKeyButton(
                                    label = "上曲",
                                    icon = Icons.Rounded.SkipPrevious,
                                    height = 48.dp,
                                    onClick = {
                                        haptic(false)
                                        onSendCommand(RemoteCommand.Media("PREV"))
                                    },
                                    modifier = Modifier.weight(1f).testTag("btn_media_prev")
                                )
                                TactileKeyButton(
                                    label = "播/停",
                                    icon = Icons.Rounded.PlayArrow,
                                    accent = MaterialTheme.colorScheme.primary,
                                    height = 48.dp,
                                    onClick = {
                                        haptic(false)
                                        onSendCommand(RemoteCommand.Media("PLAY"))
                                    },
                                    modifier = Modifier.weight(1f).testTag("btn_media_play")
                                )
                                TactileKeyButton(
                                    label = "下曲",
                                    icon = Icons.Rounded.SkipNext,
                                    height = 48.dp,
                                    onClick = {
                                        haptic(false)
                                        onSendCommand(RemoteCommand.Media("NEXT"))
                                    },
                                    modifier = Modifier.weight(1f).testTag("btn_media_next")
                                )
                                TactileKeyButton(
                                    label = "停止",
                                    icon = Icons.Rounded.Stop,
                                    height = 48.dp,
                                    onClick = {
                                        haptic(false)
                                        onSendCommand(RemoteCommand.Media("STOP"))
                                    },
                                    modifier = Modifier.weight(1f).testTag("btn_media_stop")
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(console.subtleDivider)
                            )

                            // Brightness Row
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.BrightnessHigh,
                                    contentDescription = null,
                                    tint = console.tcpAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.label_brightness),
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${brightness.toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = console.tcpAmber
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        haptic(false)
                                        brightness = (brightness - 10f).coerceAtLeast(0f)
                                        onSendCommand(RemoteCommand.BrightnessSet(brightness.toInt()))
                                    },
                                    modifier = Modifier.size(40.dp).testTag("btn_bright_down")
                                ) {
                                    Icon(Icons.Rounded.BrightnessLow, contentDescription = "亮度减")
                                }
                                Slider(
                                    value = brightness,
                                    onValueChange = { next ->
                                        brightness = next
                                        val now = System.currentTimeMillis()
                                        if (now - lastBrightSentAt > 90L) {
                                            lastBrightSentAt = now
                                            onSendCommand(RemoteCommand.BrightnessSet(next.toInt()))
                                        }
                                    },
                                    onValueChangeFinished = {
                                        onSendCommand(RemoteCommand.BrightnessSet(brightness.toInt()))
                                    },
                                    valueRange = 0f..100f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = console.tcpAmber,
                                        activeTrackColor = console.tcpAmber
                                    ),
                                    modifier = Modifier.weight(1f).testTag("slider_brightness")
                                )
                                IconButton(
                                    onClick = {
                                        haptic(false)
                                        brightness = (brightness + 10f).coerceAtMost(100f)
                                        onSendCommand(RemoteCommand.BrightnessSet(brightness.toInt()))
                                    },
                                    modifier = Modifier.size(40.dp).testTag("btn_bright_up")
                                ) {
                                    Icon(Icons.Rounded.BrightnessHigh, contentDescription = "亮度加")
                                }
                            }
                        }
                    }
                }
            }

            // 3. Clipboard & Editing Grid
            item {
                Column {
                    SectionHeader(
                        title = stringResource(R.string.section_clipboard),
                        icon = Icons.Rounded.ContentCopy,
                        trailing = "CTRL 组合键"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileKeyButton(
                            label = stringResource(R.string.action_copy),
                            subtitle = "Ctrl+C",
                            icon = Icons.Rounded.ContentCopy,
                            accent = console.udpCyan,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("CTRL+C")) },
                            modifier = Modifier.weight(1f).testTag("btn_copy")
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_paste),
                            subtitle = "Ctrl+V",
                            icon = Icons.Rounded.ContentPaste,
                            accent = console.udpCyan,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("CTRL+V")) },
                            modifier = Modifier.weight(1f).testTag("btn_paste")
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_cut),
                            subtitle = "Ctrl+X",
                            icon = Icons.Rounded.ContentCut,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("CTRL+X")) },
                            modifier = Modifier.weight(1f).testTag("btn_cut")
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_undo),
                            subtitle = "Ctrl+Z",
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("CTRL+Z")) },
                            modifier = Modifier.weight(1f).testTag("btn_undo")
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileKeyButton(
                            label = stringResource(R.string.action_redo),
                            subtitle = "Ctrl+Y",
                            icon = Icons.AutoMirrored.Rounded.Redo,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("CTRL+Y")) },
                            modifier = Modifier.weight(1f).testTag("btn_redo")
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_select_all),
                            subtitle = "Ctrl+A",
                            icon = Icons.Rounded.SelectAll,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("CTRL+A")) },
                            modifier = Modifier.weight(1f).testTag("btn_select_all")
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_save),
                            subtitle = "Ctrl+S",
                            icon = Icons.Rounded.Save,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("CTRL+S")) },
                            modifier = Modifier.weight(1f).testTag("btn_save")
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_find),
                            subtitle = "Ctrl+F",
                            icon = Icons.Rounded.FindInPage,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("CTRL+F")) },
                            modifier = Modifier.weight(1f).testTag("btn_find")
                        )
                    }
                }
            }

            // 4. Quick Text & Clipboard Push
            item {
                Column {
                    SectionHeader(
                        title = stringResource(R.string.section_text_push),
                        icon = Icons.Rounded.KeyboardReturn
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = { Text(stringResource(R.string.hint_send_text), fontSize = 13.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (inputText.isNotEmpty()) {
                                            haptic(false)
                                            onSendCommand(RemoteCommand.TextInput(inputText, appendEnter))
                                            inputText = ""
                                        }
                                    }
                                ),
                                shape = RoundedCornerShape(12.dp),
                                trailingIcon = {
                                    IconButton(
                                        onClick = {
                                            if (inputText.isNotEmpty()) {
                                                haptic(false)
                                                onSendCommand(RemoteCommand.TextInput(inputText, appendEnter))
                                                inputText = ""
                                            }
                                        },
                                        modifier = Modifier.testTag("btn_send_text")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = stringResource(R.string.btn_send_text),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("input_send_text")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (appendEnter) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                        .border(
                                            1.dp,
                                            if (appendEnter) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { appendEnter = !appendEnter }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                        .testTag("chip_append_enter")
                                ) {
                                    Text(
                                        text = if (appendEnter) "✓ 回车已开启" else "发送后回车",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (appendEnter) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                OutlinedButton(
                                    onClick = {
                                        val clipText = clipboard.getText()?.text
                                        if (clipText.isNullOrEmpty()) {
                                            onShowToast("手机剪贴板为空")
                                        } else {
                                            haptic(false)
                                            onSendCommand(RemoteCommand.TextInput(clipText, appendEnter))
                                            onShowToast("已推送 ${clipText.length} 个字符到电脑")
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(34.dp).testTag("btn_push_clipboard")
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentPaste,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.btn_push_clipboard),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Window & Presentation Controls
            item {
                Column {
                    SectionHeader(
                        title = stringResource(R.string.section_window),
                        icon = Icons.Rounded.DesktopWindows
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileKeyButton(
                            label = stringResource(R.string.action_desktop),
                            subtitle = "Win+D",
                            icon = Icons.Rounded.DesktopWindows,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("WIN+D")) },
                            modifier = Modifier.weight(1f)
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_task_view),
                            subtitle = "Win+Tab",
                            icon = Icons.Rounded.Layers,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("WIN+TAB")) },
                            modifier = Modifier.weight(1f)
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_alt_tab),
                            subtitle = "Alt+Tab",
                            icon = Icons.Rounded.SwapHoriz,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("ALT+TAB")) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileKeyButton(
                            label = stringResource(R.string.action_screenshot),
                            subtitle = "Win+Shift+S",
                            icon = Icons.Rounded.Screenshot,
                            accent = console.hybridIndigo,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("WIN+SHIFT+S")) },
                            modifier = Modifier.weight(1f)
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_task_mgr),
                            subtitle = "Ctrl+Shift+Esc",
                            icon = Icons.Rounded.MonitorHeart,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("CTRL+SHIFT+ESC")) },
                            modifier = Modifier.weight(1f)
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_close_window),
                            subtitle = "Alt+F4",
                            icon = Icons.Rounded.Close,
                            accent = console.dangerRed,
                            onClick = { haptic(true); onSendCommand(RemoteCommand.Hotkey("ALT+F4")) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    // PPT presentation quick row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileKeyButton(
                            label = stringResource(R.string.action_ppt_start),
                            subtitle = "F5",
                            icon = Icons.Rounded.Slideshow,
                            accent = console.tcpAmber,
                            height = 50.dp,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("F5")) },
                            modifier = Modifier.weight(1f)
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_ppt_prev),
                            subtitle = "←",
                            height = 50.dp,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("LEFT")) },
                            modifier = Modifier.weight(1f)
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_ppt_next),
                            subtitle = "→",
                            height = 50.dp,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("RIGHT")) },
                            modifier = Modifier.weight(1f)
                        )
                        TactileKeyButton(
                            label = stringResource(R.string.action_ppt_black),
                            subtitle = "B",
                            icon = Icons.Rounded.DarkMode,
                            height = 50.dp,
                            onClick = { haptic(false); onSendCommand(RemoteCommand.Hotkey("B")) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 6. Scheduled Shutdown Chips
            item {
                Column {
                    SectionHeader(
                        title = stringResource(R.string.section_timer_shutdown),
                        icon = Icons.Rounded.Timer
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30 to "30分", 60 to "60分", 120 to "120分", 0 to "取消").forEach { (min, label) ->
                            TactileKeyButton(
                                label = label,
                                subtitle = if (min == 0) "shutdown /a" else "${min}m 后关机",
                                accent = if (min == 0) console.onlineGreen else console.tcpAmber,
                                height = 46.dp,
                                onClick = {
                                    haptic(false)
                                    onSendCommand(RemoteCommand.TimerShutdown(min))
                                    onShowToast(if (min == 0) "已发送取消定时关机指令" else "已设置 $min 分钟后关机")
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }

    // Power Action Confirmation Dialog
    val confirmAction = pendingPowerConfirm
    if (confirmAction != null) {
        AlertDialog(
            onDismissRequest = { pendingPowerConfirm = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = null,
                    tint = console.dangerRed
                )
            },
            title = { Text("确认对电脑执行「${confirmAction.label}」？") },
            text = {
                Text(
                    "目标主机：${activeHost?.name ?: "当前电脑"} (${activeHost?.ipAddress ?: "-"})\n请确保电脑上未保存的工作已妥善保存。",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendCommand(RemoteCommand.Power(confirmAction))
                        pendingPowerConfirm = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = console.dangerRed)
                ) {
                    Text(stringResource(R.string.dialog_confirm), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPowerConfirm = null }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }

    if (showUnlockDialog) {
        UnlockDialog(
            onWake = {
                haptic(false)
                onSendCommand(RemoteCommand.WakeScreen)
                onShowToast("已发送唤醒屏幕指令")
            },
            onSendUnlock = { password ->
                haptic(true)
                onSendCommand(RemoteCommand.Unlock(password))
                showUnlockDialog = false
                onShowToast("已发送唤醒与解锁序列（需重编 Rust 端）")
            },
            onDismiss = { showUnlockDialog = false }
        )
    }
}

@Composable
private fun UnlockDialog(
    onWake: () -> Unit,
    onSendUnlock: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val console = LocalConsoleColors.current
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val sendIfNotEmpty = {
        val current = password
        if (current.isNotEmpty()) {
            password = ""
            onSendUnlock(current)
        }
    }

    AlertDialog(
        onDismissRequest = {
            password = ""
            onDismiss()
        },
        icon = {
            Icon(
                imageVector = Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = console.onlineGreen
            )
        },
        title = { Text(stringResource(R.string.unlock_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onWake,
                    modifier = Modifier.fillMaxWidth().testTag("btn_unlock_wake")
                ) {
                    Text(stringResource(R.string.unlock_wake_btn))
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.unlock_password_hint)) },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (passwordVisible) "隐藏密码" else "显示密码"
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = { sendIfNotEmpty() }
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("input_unlock_password")
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = console.tcpAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, console.tcpAmber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Windows 锁屏界面运行在独立的 Winlogon 安全桌面，系统默认会拦截普通权限程序的模拟按键。密码仅在内存中发送一次，不会保存到手机或电脑。\n如需稳定解锁带密码的锁屏，建议使用 Windows 远程桌面 (RDP)、将服务端运行在 SYSTEM 服务（切换至 winsta0\\Winlogon），或使用蓝牙 HID / 硬件 KVM。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = sendIfNotEmpty,
                enabled = password.isNotEmpty(),
                modifier = Modifier.testTag("btn_unlock_send")
            ) {
                Text(stringResource(R.string.unlock_send_btn), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    password = ""
                    onDismiss()
                },
                modifier = Modifier.testTag("btn_unlock_cancel")
            ) {
                Text(stringResource(R.string.dialog_cancel))
            }
        }
    )
}
