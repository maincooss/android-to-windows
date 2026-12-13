package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.ui.graphics.vector.ImageVector

data class IconOption(val key: String, val label: String, val icon: ImageVector)

val DeckIconOptions: List<IconOption> = listOf(
    IconOption("keyboard", "按键", Icons.Rounded.Keyboard),
    IconOption("code", "代码", Icons.Rounded.Code),
    IconOption("terminal", "终端", Icons.Rounded.Terminal),
    IconOption("play", "运行", Icons.Rounded.PlayArrow),
    IconOption("pause", "暂停", Icons.Rounded.Pause),
    IconOption("zap", "宏", Icons.Rounded.Bolt),
    IconOption("speed", "性能", Icons.Rounded.Speed),
    IconOption("screenshot", "截屏", Icons.Rounded.Screenshot),
    IconOption("folder", "文件", Icons.Rounded.Folder),
    IconOption("refresh", "刷新", Icons.Rounded.Refresh),
    IconOption("history", "恢复", Icons.Rounded.History),
    IconOption("cut", "剪切", Icons.Rounded.ContentCut),
    IconOption("paste", "粘贴", Icons.Rounded.ContentPaste),
    IconOption("movie", "视频", Icons.Rounded.Movie),
    IconOption("music", "音乐", Icons.Rounded.MusicNote),
    IconOption("mic", "麦开", Icons.Rounded.Mic),
    IconOption("mic_off", "麦关", Icons.Rounded.MicOff),
    IconOption("gamepad", "游戏", Icons.Rounded.SportsEsports),
    IconOption("record", "录制", Icons.Rounded.RadioButtonChecked),
    IconOption("brush", "绘图", Icons.Rounded.Brush),
    IconOption("bug", "调试", Icons.Rounded.BugReport),
    IconOption("web", "网页", Icons.Rounded.Language),
    IconOption("search", "搜索", Icons.Rounded.Search),
    IconOption("lock", "锁定", Icons.Rounded.Lock),
    IconOption("edit", "编辑", Icons.Rounded.Edit),
    IconOption("apps", "应用", Icons.Rounded.Apps),
    IconOption("add", "新建", Icons.Rounded.AddCircle),
    IconOption("close", "关闭", Icons.Rounded.Close),
    IconOption("spark", "灵感", Icons.Rounded.AutoAwesome),
    IconOption("settings", "设置", Icons.Rounded.Settings)
)

fun deckIconFor(key: String): ImageVector =
    DeckIconOptions.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Keyboard
