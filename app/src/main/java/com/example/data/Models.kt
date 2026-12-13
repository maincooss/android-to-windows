package com.example.data

enum class ProtocolMode(val label: String, val shortLabel: String) {
    UDP("UDP 极速", "UDP"),
    TCP("TCP 可靠", "TCP"),
    HYBRID("智能双通道", "双通道")
}

enum class ThemeMode(val label: String) {
    DARK("深色"),
    LIGHT("浅色"),
    SYSTEM("跟随系统")
}

enum class ActionType(val label: String) {
    HOTKEY("快捷键"),
    TEXT("文本宏"),
    COMMAND("系统命令"),
    MACRO("组合宏")
}

sealed class ConnectionStatus {
    data object Disconnected : ConnectionStatus()
    data object Connecting : ConnectionStatus()
    data class Connected(val rttMs: Float? = null, val mode: ProtocolMode = ProtocolMode.TCP) : ConnectionStatus()
    data class UdpReady(val rttMs: Float? = null) : ConnectionStatus()
    data class Error(val message: String) : ConnectionStatus()
}

data class RemoteSettings(
    val activeHostId: Long = 0L,
    val protocolMode: ProtocolMode = ProtocolMode.HYBRID,
    val cursorSensitivity: Float = 1.6f,
    val scrollSensitivity: Float = 1.2f,
    val zoomSensitivity: Float = 1.0f,
    val cursorAcceleration: Boolean = true,
    val naturalScroll: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val showScrollStrip: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK
)

data class DiscoveredHost(
    val name: String,
    val ipAddress: String,
    val tcpPort: Int = 45678,
    val udpPort: Int = 45679,
    val macAddress: String = "",
    val osInfo: String = "Windows",
    val rttMs: Float? = null
)

enum class PowerAction(val wireCode: String, val label: String, val needsConfirm: Boolean) {
    LOCK("LOCK", "锁屏", false),
    SLEEP("SLEEP", "睡眠", true),
    SHUTDOWN("OFF", "关机", true),
    RESTART("RESTART", "重启", true),
    SCREEN_OFF("SCREENOFF", "息屏", false)
}

enum class MouseButton(val wireCode: String) {
    LEFT("L"),
    RIGHT("R"),
    MIDDLE("M")
}

sealed class RemoteCommand(val isContinuous: Boolean = false) {
    data class MouseMove(val dx: Int, val dy: Int) : RemoteCommand(isContinuous = true)
    data class Scroll(val sx: Int, val sy: Int) : RemoteCommand(isContinuous = true)
    data class Zoom(val delta: Int) : RemoteCommand(isContinuous = true)
    data class Click(val button: MouseButton, val doubleClick: Boolean = false) : RemoteCommand()
    data class ButtonState(val button: MouseButton, val pressed: Boolean) : RemoteCommand()
    data class VolumeStep(val step: String) : RemoteCommand() // UP, DN, MT
    data class VolumeSet(val percent: Int) : RemoteCommand(isContinuous = true)
    data class BrightnessStep(val step: String) : RemoteCommand() // UP, DN
    data class BrightnessSet(val percent: Int) : RemoteCommand(isContinuous = true)
    data class Hotkey(val combo: String) : RemoteCommand()
    data class TextInput(val text: String, val pressEnter: Boolean = false) : RemoteCommand()
    data class Power(val action: PowerAction) : RemoteCommand()
    data object WakeScreen : RemoteCommand()
    data class Unlock(val password: String) : RemoteCommand()
    data class TimerShutdown(val minutes: Int) : RemoteCommand() // 0 = cancel
    data class Command(val commandLine: String) : RemoteCommand()
    data class Macro(val sequence: String) : RemoteCommand()
    data class Media(val key: String) : RemoteCommand() // PLAY, PREV, NEXT, STOP

    fun encode(): String = when (this) {
        is MouseMove -> "M:$dx,$dy"
        is Scroll -> "S:$sx,$sy"
        is Zoom -> "Z:$delta"
        is Click -> {
            val code = if (doubleClick) "D${button.wireCode}" else button.wireCode
            "C:$code"
        }
        is ButtonState -> "D:${button.wireCode}:${if (pressed) 1 else 0}"
        is VolumeStep -> "V:$step"
        is VolumeSet -> "V:SET:${percent.coerceIn(0, 100)}"
        is BrightnessStep -> "B:$step"
        is BrightnessSet -> "B:SET:${percent.coerceIn(0, 100)}"
        is Hotkey -> "K:${combo.trim().uppercase()}"
        is TextInput -> {
            val escaped = text.replace("\\", "\\\\").replace("\r", "").replace("\n", "\\n")
            val suffix = if (pressEnter) "1" else "0"
            "T:$suffix:$escaped"
        }
        is Power -> "P:${action.wireCode}"
        is WakeScreen -> "P:WAKE"
        is Unlock -> {
            val escaped = password.replace("\\", "\\\\").replace("\r", "").replace("\n", "\\n")
            "P:UNLOCK:$escaped"
        }
        is TimerShutdown -> "P:TIMER:${minutes.coerceAtLeast(0)}"
        is Command -> "CMD:${commandLine.replace("\n", " ").trim()}"
        is Macro -> "MACRO:${sequence.replace("\n", "").trim()}"
        is Media -> "K:MEDIA_$key"
    }
}

data class ShortcutTemplate(
    val label: String,
    val subtitle: String,
    val groupName: String,
    val actionType: ActionType,
    val payload: String,
    val iconKey: String,
    val accentKey: String,
    val spanColumns: Int = 1
)

val DefaultShortcutTemplates = listOf(
    ShortcutTemplate("打开终端", "wt", "编程", ActionType.COMMAND, "wt", "terminal", "emerald"),
    ShortcutTemplate("计算器", "calc", "办公", ActionType.COMMAND, "calc", "apps", "slate"),
    ShortcutTemplate("全局搜索", "Win+S", "办公", ActionType.HOTKEY, "WIN+S", "search", "cyan"),
    ShortcutTemplate("新建标签", "Ctrl+T", "办公", ActionType.HOTKEY, "CTRL+T", "add", "sky"),
    ShortcutTemplate("关闭标签", "Ctrl+W", "办公", ActionType.HOTKEY, "CTRL+W", "close", "coral"),
    ShortcutTemplate("刷新页面", "F5", "办公", ActionType.HOTKEY, "F5", "refresh", "indigo"),
    ShortcutTemplate("麦克风静音", "Win+Alt+K", "办公", ActionType.HOTKEY, "WIN+ALT+K", "mic_off", "amber"),
    ShortcutTemplate("代码格式化", "Shift+Alt+F", "编程", ActionType.HOTKEY, "SHIFT+ALT+F", "code", "cyan"),
    ShortcutTemplate("录制/停止", "Win+Alt+R", "游戏", ActionType.HOTKEY, "WIN+ALT+R", "record", "coral"),
    ShortcutTemplate("表情面板", "Win+.", "办公", ActionType.HOTKEY, "WIN+.", "spark", "violet")
)
