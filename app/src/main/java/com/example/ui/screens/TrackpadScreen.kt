package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MouseButton
import com.example.data.RemoteCommand
import com.example.data.RemoteSettings
import com.example.ui.components.rememberHapticSender
import com.example.ui.theme.LocalConsoleColors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign

@Composable
fun TrackpadScreen(
    settings: RemoteSettings,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onUpdateSettings: ((RemoteSettings) -> RemoteSettings) -> Unit,
    onSendCommand: (RemoteCommand) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val console = LocalConsoleColors.current
    val context = LocalContext.current
    val haptic = rememberHapticSender(settings.hapticsEnabled)

    var dragLock by remember { mutableStateOf(false) }
    var suppressLeftUp by remember { mutableStateOf(false) }
    var showKeyboard by remember { mutableStateOf(false) }
    var showTuning by remember { mutableStateOf(false) }
    var airMouseEnabled by remember { mutableStateOf(false) }
    var doubleTapAsRightClick by remember { mutableStateOf(true) }
    var keyboardText by remember { mutableStateOf("") }
    var gestureBadge by remember { mutableStateOf<String?>(null) }

    val activePointers = remember { mutableStateMapOf<PointerId, Offset>() }

    // Latest references for zero-allocation gesture coroutine
    val latestSettings by rememberUpdatedState(settings)
    val latestDoubleTapRight by rememberUpdatedState(doubleTapAsRightClick)
    val latestDragLock by rememberUpdatedState(dragLock)
    val latestOnSend by rememberUpdatedState(onSendCommand)
    val latestHaptic by rememberUpdatedState(haptic)

    // Real Gyroscope Air Mouse integration
    DisposableEffect(airMouseEnabled) {
        if (!airMouseEnabled) return@DisposableEffect onDispose { }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        if (sensorManager == null || gyro == null) {
            onShowToast(context.getString(R.string.air_mouse_unavailable))
            airMouseEnabled = false
            return@DisposableEffect onDispose { }
        }
        var accX = 0f
        var accY = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val sens = 16f * latestSettings.cursorSensitivity
                val rotZ = event.values[2] // yaw -> X
                val rotX = event.values[0] // pitch -> Y
                // Dead zone eliminates sensor drift jitter
                val rawDx = if (abs(rotZ) > 0.045f) -rotZ * sens else 0f
                val rawDy = if (abs(rotX) > 0.045f) -rotX * sens else 0f
                accX += rawDx
                accY += rawDy
                val dx = accX.toInt()
                val dy = accY.toInt()
                if (dx != 0 || dy != 0) {
                    accX -= dx
                    accY -= dy
                    latestOnSend(RemoteCommand.MouseMove(dx, dy))
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, gyro, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    // Release drag lock automatically if screen leaves composition
    DisposableEffect(Unit) {
        onDispose {
            if (dragLock) {
                latestOnSend(RemoteCommand.ButtonState(MouseButton.LEFT, false))
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Utility Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PadChip(
                label = stringResource(R.string.trackpad_mode_drag_lock),
                icon = if (dragLock) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                active = dragLock,
                activeColor = console.tcpAmber,
                onClick = {
                    haptic(true)
                    dragLock = !dragLock
                    onSendCommand(RemoteCommand.ButtonState(MouseButton.LEFT, dragLock))
                },
                modifier = Modifier.testTag("pad_drag_lock")
            )
            PadChip(
                label = stringResource(R.string.trackpad_mode_keyboard),
                icon = Icons.Rounded.Keyboard,
                active = showKeyboard,
                activeColor = console.udpCyan,
                onClick = {
                    haptic(false)
                    showKeyboard = !showKeyboard
                    if (showKeyboard) showTuning = false
                },
                modifier = Modifier.testTag("pad_keyboard_toggle")
            )
            PadChip(
                label = stringResource(R.string.trackpad_mode_air_mouse),
                icon = Icons.Rounded.ScreenRotation,
                active = airMouseEnabled,
                activeColor = console.hybridIndigo,
                onClick = {
                    haptic(true)
                    airMouseEnabled = !airMouseEnabled
                },
                modifier = Modifier.testTag("pad_air_mouse")
            )
            PadChip(
                label = stringResource(R.string.trackpad_sensitivity),
                icon = Icons.Rounded.Tune,
                active = showTuning,
                activeColor = console.onlineGreen,
                onClick = {
                    haptic(false)
                    showTuning = !showTuning
                    if (showTuning) showKeyboard = false
                },
                modifier = Modifier.testTag("pad_tuning_toggle")
            )
            PadChip(
                label = stringResource(
                    if (isFullscreen) R.string.trackpad_mode_exit_fullscreen
                    else R.string.trackpad_mode_fullscreen
                ),
                icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                active = isFullscreen,
                activeColor = console.udpCyan,
                onClick = {
                    haptic(false)
                    onToggleFullscreen()
                },
                modifier = Modifier.testTag("pad_fullscreen_toggle")
            )
        }

        // Collapsible Tuning Panel
        AnimatedVisibility(visible = showTuning) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CompactSliderRow(
                        label = "光标",
                        value = settings.cursorSensitivity,
                        range = 0.5f..4.0f,
                        format = { "${String.format("%.1f", it)}x" },
                        onChange = { v -> onUpdateSettings { it.copy(cursorSensitivity = v) } }
                    )
                    CompactSliderRow(
                        label = "滚轮",
                        value = settings.scrollSensitivity,
                        range = 0.4f..3.0f,
                        format = { "${String.format("%.1f", it)}x" },
                        onChange = { v -> onUpdateSettings { it.copy(scrollSensitivity = v) } }
                    )
                    CompactSliderRow(
                        label = "缩放",
                        value = settings.zoomSensitivity,
                        range = 0.4f..2.5f,
                        format = { "${String.format("%.1f", it)}x" },
                        onChange = { v -> onUpdateSettings { it.copy(zoomSensitivity = v) } }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("双击=右键", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(
                            checked = doubleTapAsRightClick,
                            onCheckedChange = { doubleTapAsRightClick = it }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("滚动条", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.showScrollStrip,
                            onCheckedChange = { onUpdateSettings { s -> s.copy(showScrollStrip = it) } }
                        )
                    }
                }
            }
        }

        // Collapsible Inline Keyboard Bar
        AnimatedVisibility(visible = showKeyboard) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = keyboardText,
                        onValueChange = { keyboardText = it },
                        placeholder = { Text(stringResource(R.string.trackpad_keyboard_hint), fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (keyboardText.isNotEmpty()) {
                                    onSendCommand(RemoteCommand.TextInput(keyboardText, pressEnter = false))
                                    keyboardText = ""
                                } else {
                                    onSendCommand(RemoteCommand.Hotkey("ENTER"))
                                }
                            }
                        ),
                        trailingIcon = {
                            IconButton(onClick = {
                                if (keyboardText.isNotEmpty()) {
                                    onSendCommand(RemoteCommand.TextInput(keyboardText, pressEnter = false))
                                    keyboardText = ""
                                } else {
                                    onSendCommand(RemoteCommand.Hotkey("ENTER"))
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "发送")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("pad_keyboard_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "ESC" to "ESC", "TAB" to "TAB", "SPACE" to "空格",
                            "BACKSPACE" to "退格", "ENTER" to "回车",
                            "LEFT" to "←", "UP" to "↑", "DOWN" to "↓", "RIGHT" to "→",
                            "DELETE" to "DEL"
                        ).forEach { (key, label) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                    .clickable {
                                        haptic(false)
                                        onSendCommand(RemoteCommand.Hotkey(key))
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                if (key == "BACKSPACE") {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Backspace,
                                        contentDescription = label,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Main Precision Touchpad Area + Optional Right Scroll Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Precision Trackpad Surface
            val padShape = RoundedCornerShape(20.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(padShape)
                    .background(console.trackpadSurface)
                    .border(
                        BorderStroke(
                            1.2.dp,
                            if (activePointers.isNotEmpty() || airMouseEnabled)
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        padShape
                    )
                    .testTag("trackpad_surface")
                    .pointerInput(Unit) {
                        var lastSingleTapUpTime = 0L
                        var lastSingleTapPos = Offset.Zero

                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val downTime = System.currentTimeMillis()
                            var maxPointers = 1
                            var totalTravel = 0f
                            var moveAccX = 0f
                            var moveAccY = 0f
                            var scrollAccX = 0f
                            var scrollAccY = 0f
                            var zoomAcc = 0f
                            var prevCentroid: Offset? = null
                            var prevSpan: Float? = null
                            var threeFingerTriggered = false
                            var threeFingerStart: Offset? = null

                            activePointers[firstDown.id] = firstDown.position

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    activePointers.clear()
                                    break
                                }

                                // Track active fingers for live visual ripple glow
                                activePointers.clear()
                                pressed.forEach { activePointers[it.id] = it.position }

                                if (pressed.size > maxPointers) {
                                    maxPointers = pressed.size
                                    prevCentroid = null
                                    prevSpan = null
                                }

                                val cfg = latestSettings
                                when (pressed.size) {
                                    1 -> {
                                        val change = pressed[0]
                                        val delta = change.position - change.previousPosition
                                        totalTravel += hypot(delta.x, delta.y)

                                        if (maxPointers == 1 && delta != Offset.Zero) {
                                            gestureBadge = if (latestDragLock) "拖拽移动中" else null
                                            val speed = hypot(delta.x, delta.y)
                                            val accel = if (cfg.cursorAcceleration) {
                                                1f + (speed / 42f).coerceAtMost(1.45f)
                                            } else 1f
                                            moveAccX += delta.x * cfg.cursorSensitivity * accel
                                            moveAccY += delta.y * cfg.cursorSensitivity * accel
                                            val dx = moveAccX.toInt()
                                            val dy = moveAccY.toInt()
                                            if (dx != 0 || dy != 0) {
                                                moveAccX -= dx
                                                moveAccY -= dy
                                                latestOnSend(RemoteCommand.MouseMove(dx, dy))
                                            }
                                            change.consume()
                                        }
                                    }

                                    2 -> {
                                        val p1 = pressed[0].position
                                        val p2 = pressed[1].position
                                        val centroid = Offset((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
                                        val span = hypot(p1.x - p2.x, p1.y - p2.y)

                                        if (prevCentroid != null && prevSpan != null) {
                                            val moveDelta = centroid - prevCentroid
                                            val spanDelta = span - prevSpan
                                            totalTravel += hypot(moveDelta.x, moveDelta.y) + abs(spanDelta)

                                            // Prioritize pinch-zoom when finger distance changes decisively
                                            if (abs(spanDelta) > 2.2f && abs(spanDelta) > moveDelta.getDistance() * 0.65f) {
                                                gestureBadge = if (spanDelta > 0) "双指放大 +" else "双指缩小 −"
                                                zoomAcc += spanDelta * 2.2f * cfg.zoomSensitivity
                                                val z = zoomAcc.toInt()
                                                if (abs(z) >= 20) {
                                                    val step = (z / 20) * 60
                                                    zoomAcc -= (z / 20) * 20
                                                    latestOnSend(RemoteCommand.Zoom(step))
                                                }
                                            } else if (moveDelta.getDistance() > 0.6f) {
                                                gestureBadge = "双指滚轮"
                                                val dir = if (cfg.naturalScroll) 1f else -1f
                                                scrollAccX += moveDelta.x * cfg.scrollSensitivity * 4.2f * (-dir)
                                                scrollAccY += moveDelta.y * cfg.scrollSensitivity * 4.2f * dir
                                                val sx = scrollAccX.toInt()
                                                val sy = scrollAccY.toInt()
                                                if (abs(sx) >= 18 || abs(sy) >= 18) {
                                                    val sendSx = if (abs(sx) >= 18) sx else 0
                                                    val sendSy = if (abs(sy) >= 18) sy else 0
                                                    scrollAccX -= sendSx
                                                    scrollAccY -= sendSy
                                                    latestOnSend(RemoteCommand.Scroll(sendSx, sendSy))
                                                }
                                            }
                                        }
                                        prevCentroid = centroid
                                        prevSpan = span
                                        pressed.forEach { it.consume() }
                                    }

                                    else -> {
                                        val centroid = Offset(
                                            pressed.map { it.position.x }.average().toFloat(),
                                            pressed.map { it.position.y }.average().toFloat()
                                        )
                                        if (threeFingerStart == null) {
                                            threeFingerStart = centroid
                                        } else if (!threeFingerTriggered) {
                                            val d = centroid - threeFingerStart
                                            if (d.getDistance() > 95f) {
                                                threeFingerTriggered = true
                                                latestHaptic(true)
                                                if (abs(d.y) > abs(d.x)) {
                                                    if (d.y < 0) {
                                                        gestureBadge = "三指上滑 · 任务视图"
                                                        latestOnSend(RemoteCommand.Hotkey("WIN+TAB"))
                                                    } else {
                                                        gestureBadge = "三指下滑 · 显示桌面"
                                                        latestOnSend(RemoteCommand.Hotkey("WIN+D"))
                                                    }
                                                } else {
                                                    gestureBadge = "三指横滑 · 切换窗口"
                                                    latestOnSend(RemoteCommand.Hotkey("ALT+TAB"))
                                                }
                                            }
                                        }
                                        pressed.forEach { it.consume() }
                                    }
                                }
                            }

                            // Gesture released — resolve tap clicks!
                            val duration = System.currentTimeMillis() - downTime
                            gestureBadge = null
                            if (totalTravel < 18f && duration < 240L) {
                                if (maxPointers == 1) {
                                    val now = System.currentTimeMillis()
                                    val distFromPrev = (firstDown.position - lastSingleTapPos).getDistance()
                                    val isDoubleTap = (now - lastSingleTapUpTime) < 280L && distFromPrev < 72f
                                    if (isDoubleTap && latestDoubleTapRight) {
                                        latestHaptic(true)
                                        latestOnSend(RemoteCommand.Click(MouseButton.RIGHT))
                                        lastSingleTapUpTime = 0L
                                    } else {
                                        latestHaptic(false)
                                        latestOnSend(RemoteCommand.Click(MouseButton.LEFT))
                                        lastSingleTapUpTime = now
                                        lastSingleTapPos = firstDown.position
                                    }
                                } else if (maxPointers == 2) {
                                    latestHaptic(true)
                                    latestOnSend(RemoteCommand.Click(MouseButton.RIGHT))
                                } else if (maxPointers >= 3) {
                                    latestHaptic(true)
                                    latestOnSend(RemoteCommand.Click(MouseButton.MIDDLE))
                                }
                            }
                        }
                    }
            ) {
                val dotColor = console.trackpadGridDot
                val accentColor = MaterialTheme.colorScheme.primary
                val secondaryColor = console.hybridIndigo

                // Crisp dot-matrix & active touch glow rendering
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 28.dp.toPx()
                    var y = step * 0.6f
                    while (y < size.height) {
                        var x = step * 0.6f
                        while (x < size.width) {
                            drawCircle(
                                color = dotColor.copy(alpha = 0.5f),
                                radius = 1.4.dp.toPx(),
                                center = Offset(x, y)
                            )
                            x += step
                        }
                        y += step
                    }

                    // Subtle hardware corner brackets
                    val bLen = 18.dp.toPx()
                    val pad = 12.dp.toPx()
                    val bracketColor = accentColor.copy(alpha = if (activePointers.isNotEmpty()) 0.65f else 0.22f)
                    val sw = 2.dp.toPx()
                    // Top-left
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad + bLen, pad), sw)
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + bLen), sw)
                    // Top-right
                    drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad - bLen, pad), sw)
                    drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + bLen), sw)
                    // Bottom-left
                    drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad + bLen, size.height - pad), sw)
                    drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad, size.height - pad - bLen), sw)
                    // Bottom-right
                    drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - bLen, size.height - pad), sw)
                    drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - bLen), sw)

                    // Active finger radial touch ripples
                    val points = activePointers.values.toList()
                    if (points.size == 2) {
                        drawLine(
                            color = secondaryColor.copy(alpha = 0.55f),
                            start = points[0],
                            end = points[1],
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                    points.forEach { pt ->
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accentColor.copy(alpha = 0.34f), Color.Transparent),
                                center = pt,
                                radius = 58.dp.toPx()
                            ),
                            radius = 58.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = 0.85f),
                            radius = 16.dp.toPx(),
                            center = pt,
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }
                }

                // Idle or live gesture indicator text
                val hintText = when {
                    gestureBadge != null -> gestureBadge!!
                    airMouseEnabled -> "飞鼠已启用 · 晃动手机控制光标\n触控板仍可同时点击与滑动"
                    dragLock -> "拖拽已锁定 · 单指滑动即可拖拽窗口或框选"
                    else -> if (doubleTapAsRightClick) {
                        "单指移动 · 轻点左键 · 双击右键\n双指轻点右键 · 双指滚轮 · 双指捏合缩放"
                    } else {
                        "单指移动 · 轻点左键 · 双击左键\n双指轻点右键 · 双指滚轮 · 双指捏合缩放"
                    }
                }
                Text(
                    text = hintText,
                    style = if (gestureBadge != null) {
                        MaterialTheme.typography.labelLarge.copy(color = accentColor)
                    } else {
                        MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(if (gestureBadge != null) Alignment.TopCenter else Alignment.Center)
                        .padding(18.dp)
                )
            }

            // Dedicated Right-Edge Vertical Scroll Strip
            if (settings.showScrollStrip) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(console.trackpadSurface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        .testTag("trackpad_scroll_strip")
                        .pointerInput(Unit) {
                            var scrollAcc = 0f
                            awaitEachGesture {
                                awaitFirstDown()
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull() ?: break
                                    if (!ch.pressed) break
                                    val dy = ch.position.y - ch.previousPosition.y
                                    val dir = if (latestSettings.naturalScroll) 1f else -1f
                                    scrollAcc += dy * latestSettings.scrollSensitivity * 5.2f * dir
                                    val send = scrollAcc.toInt()
                                    if (abs(send) >= 18) {
                                        scrollAcc -= send
                                        latestOnSend(RemoteCommand.Scroll(0, send))
                                    }
                                    ch.consume()
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val tickColor = console.trackpadGridDot
                    Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 18.dp)) {
                        val step = 12.dp.toPx()
                        var y = 0f
                        var i = 0
                        while (y < size.height) {
                            val half = if (i % 3 == 0) 8.dp.toPx() else 4.dp.toPx()
                            drawLine(
                                color = tickColor,
                                start = Offset(center.x - half, y),
                                end = Offset(center.x + half, y),
                                strokeWidth = 1.4.dp.toPx()
                            )
                            y += step
                            i++
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = stringResource(R.string.trackpad_scroll_strip),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Physical-feel 3-Button Bar (supports hold-to-drag!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MousePressButton(
                label = stringResource(R.string.trackpad_left_btn),
                activeHighlight = dragLock,
                accent = if (dragLock) console.tcpAmber else MaterialTheme.colorScheme.primary,
                onPressChanged = { pressed ->
                    if (pressed) {
                        if (dragLock) {
                            dragLock = false
                            suppressLeftUp = true
                            onSendCommand(RemoteCommand.ButtonState(MouseButton.LEFT, false))
                        } else {
                            haptic(false)
                            onSendCommand(RemoteCommand.ButtonState(MouseButton.LEFT, true))
                        }
                    } else {
                        if (suppressLeftUp) {
                            suppressLeftUp = false
                        } else if (!dragLock) {
                            onSendCommand(RemoteCommand.ButtonState(MouseButton.LEFT, false))
                        }
                    }
                },
                modifier = Modifier.weight(1.35f).testTag("btn_mouse_left")
            )
            MousePressButton(
                label = stringResource(R.string.trackpad_mid_btn),
                accent = console.hybridIndigo,
                onPressChanged = { pressed ->
                    if (pressed) haptic(false)
                    onSendCommand(RemoteCommand.ButtonState(MouseButton.MIDDLE, pressed))
                },
                modifier = Modifier.weight(0.75f).testTag("btn_mouse_mid")
            )
            MousePressButton(
                label = stringResource(R.string.trackpad_right_btn),
                accent = console.udpCyan,
                onPressChanged = { pressed ->
                    if (pressed) haptic(true)
                    onSendCommand(RemoteCommand.ButtonState(MouseButton.RIGHT, pressed))
                },
                modifier = Modifier.weight(1.35f).testTag("btn_mouse_right")
            )
        }
    }
}

@Composable
private fun MousePressButton(
    label: String,
    accent: Color,
    activeHighlight: Boolean = false,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val console = LocalConsoleColors.current
    var pressed by remember { mutableStateOf(false) }
    val latestOnPressChanged by rememberUpdatedState(onPressChanged)

    DisposableEffect(Unit) {
        onDispose {
            if (pressed) {
                pressed = false
                latestOnPressChanged(false)
            }
        }
    }

    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(
                if (pressed || activeHighlight) accent.copy(alpha = 0.22f)
                else console.keycapTop
            )
            .border(
                BorderStroke(
                    1.dp,
                    if (pressed || activeHighlight) accent else MaterialTheme.colorScheme.outlineVariant
                ),
                shape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    latestOnPressChanged(true)
                    waitForUpOrCancellation()
                    if (pressed) {
                        pressed = false
                        latestOnPressChanged(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (pressed || activeHighlight) accent else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PadChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) activeColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (active) activeColor else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) activeColor else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CompactSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(42.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = format(value),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(42.dp),
            textAlign = TextAlign.End
        )
    }
}
