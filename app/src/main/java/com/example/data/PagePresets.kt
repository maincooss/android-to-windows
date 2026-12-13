package com.example.data

data class PagePreset(
    val id: String,
    val title: String,
    val description: String,
    val iconKey: String,
    val accentKey: String,
    val buttons: List<ShortcutTemplate>
)

val BuiltInPagePresets: List<PagePreset> = listOf(
    PagePreset(
        id = "douyin",
        title = "抖音",
        description = "Windows 抖音客户端/网页版刷视频快捷键",
        iconKey = "music",
        accentKey = "coral",
        buttons = listOf(
            ShortcutTemplate("上一个", "↑", "抖音", ActionType.HOTKEY, "UP", "play", "cyan"),
            ShortcutTemplate("下一个", "↓", "抖音", ActionType.HOTKEY, "DOWN", "play", "coral"),
            ShortcutTemplate("播放/暂停", "SPACE", "抖音", ActionType.HOTKEY, "SPACE", "pause", "emerald"),
            ShortcutTemplate("点赞", "Z", "抖音", ActionType.HOTKEY, "Z", "spark", "coral"),
            ShortcutTemplate("评论区", "X", "抖音", ActionType.HOTKEY, "X", "edit", "sky"),
            ShortcutTemplate("收藏", "C", "抖音", ActionType.HOTKEY, "C", "add", "amber"),
            ShortcutTemplate("清屏模式", "J", "抖音", ActionType.HOTKEY, "J", "screenshot", "indigo"),
            ShortcutTemplate("全屏/退出", "H", "抖音", ActionType.HOTKEY, "H", "apps", "violet"),
            ShortcutTemplate("静音", "M", "抖音", ActionType.HOTKEY, "M", "mic_off", "slate"),
            ShortcutTemplate("弹幕开关", "B", "抖音", ActionType.HOTKEY, "B", "zap", "amber"),
            ShortcutTemplate("自动连播", "K", "抖音", ActionType.HOTKEY, "K", "refresh", "emerald"),
            ShortcutTemplate("关注作者", "G", "抖音", ActionType.HOTKEY, "G", "add", "coral")
        )
    ),
    PagePreset(
        id = "bilibili",
        title = "Bilibili",
        description = "B站客户端/网页版常用播放与三连快捷键",
        iconKey = "movie",
        accentKey = "sky",
        buttons = listOf(
            ShortcutTemplate("播放/暂停", "SPACE", "B站", ActionType.HOTKEY, "SPACE", "play", "sky", spanColumns = 2),
            ShortcutTemplate("全屏", "F", "B站", ActionType.HOTKEY, "F", "apps", "indigo"),
            ShortcutTemplate("快退", "←", "B站", ActionType.HOTKEY, "LEFT", "history", "cyan"),
            ShortcutTemplate("快进", "→", "B站", ActionType.HOTKEY, "RIGHT", "speed", "cyan"),
            ShortcutTemplate("弹幕开关", "D", "B站", ActionType.HOTKEY, "D", "zap", "amber"),
            ShortcutTemplate("点赞", "Q", "B站", ActionType.HOTKEY, "Q", "spark", "coral"),
            ShortcutTemplate("投币", "W", "B站", ActionType.HOTKEY, "W", "add", "amber"),
            ShortcutTemplate("收藏", "E", "B站", ActionType.HOTKEY, "E", "folder", "emerald"),
            ShortcutTemplate("音量+", "↑", "B站", ActionType.HOTKEY, "UP", "music", "sky"),
            ShortcutTemplate("音量-", "↓", "B站", ActionType.HOTKEY, "DOWN", "music", "slate"),
            ShortcutTemplate("静音", "M", "B站", ActionType.HOTKEY, "M", "mic_off", "coral"),
            ShortcutTemplate("退出全屏", "ESC", "B站", ActionType.HOTKEY, "ESC", "close", "slate")
        )
    ),
    PagePreset(
        id = "browser",
        title = "浏览器",
        description = "Chrome / Edge 常用标签与导航快捷键",
        iconKey = "web",
        accentKey = "cyan",
        buttons = listOf(
            ShortcutTemplate("新标签页", "Ctrl+T", "浏览", ActionType.HOTKEY, "CTRL+T", "add", "cyan"),
            ShortcutTemplate("关闭标签", "Ctrl+W", "浏览", ActionType.HOTKEY, "CTRL+W", "close", "coral"),
            ShortcutTemplate("恢复关闭", "Ctrl+Shift+T", "浏览", ActionType.HOTKEY, "CTRL+SHIFT+T", "history", "emerald"),
            ShortcutTemplate("后退", "Alt+←", "浏览", ActionType.HOTKEY, "ALT+LEFT", "history", "sky"),
            ShortcutTemplate("前进", "Alt+→", "浏览", ActionType.HOTKEY, "ALT+RIGHT", "play", "sky"),
            ShortcutTemplate("刷新", "F5", "浏览", ActionType.HOTKEY, "F5", "refresh", "indigo"),
            ShortcutTemplate("地址栏", "Ctrl+L", "浏览", ActionType.HOTKEY, "CTRL+L", "search", "amber"),
            ShortcutTemplate("页内查找", "Ctrl+F", "浏览", ActionType.HOTKEY, "CTRL+F", "search", "violet")
        )
    ),
    PagePreset(
        id = "editing",
        title = "剪辑",
        description = "剪映 / PR 常用剪辑与时间轴快捷键",
        iconKey = "cut",
        accentKey = "amber",
        buttons = listOf(
            ShortcutTemplate("播放/暂停", "SPACE", "剪辑", ActionType.HOTKEY, "SPACE", "play", "emerald", spanColumns = 2),
            ShortcutTemplate("分割片段", "Ctrl+B", "剪辑", ActionType.HOTKEY, "CTRL+B", "cut", "amber"),
            ShortcutTemplate("撤销", "Ctrl+Z", "剪辑", ActionType.HOTKEY, "CTRL+Z", "history", "cyan"),
            ShortcutTemplate("删除选中", "DELETE", "剪辑", ActionType.HOTKEY, "DELETE", "close", "coral"),
            ShortcutTemplate("保存", "Ctrl+S", "剪辑", ActionType.HOTKEY, "CTRL+S", "folder", "sky"),
            ShortcutTemplate("放大轴", "Ctrl+=", "剪辑", ActionType.HOTKEY, "CTRL+=", "add", "indigo"),
            ShortcutTemplate("缩小轴", "Ctrl+-", "剪辑", ActionType.HOTKEY, "CTRL+-", "close", "slate"),
            ShortcutTemplate("导出成片", "Ctrl+M", "剪辑", ActionType.HOTKEY, "CTRL+M", "movie", "coral")
        )
    ),
    PagePreset(
        id = "ppt",
        title = "演示",
        description = "PowerPoint / WPS 远程翻页演讲台",
        iconKey = "apps",
        accentKey = "indigo",
        buttons = listOf(
            ShortcutTemplate("从头放映", "F5", "演示", ActionType.HOTKEY, "F5", "play", "emerald", spanColumns = 2),
            ShortcutTemplate("当前页放映", "Shift+F5", "演示", ActionType.HOTKEY, "SHIFT+F5", "play", "cyan"),
            ShortcutTemplate("上一页", "←", "演示", ActionType.HOTKEY, "LEFT", "history", "sky"),
            ShortcutTemplate("下一页", "→", "演示", ActionType.HOTKEY, "RIGHT", "play", "indigo"),
            ShortcutTemplate("黑屏", "B", "演示", ActionType.HOTKEY, "B", "lock", "slate"),
            ShortcutTemplate("白屏", "W", "演示", ActionType.HOTKEY, "W", "spark", "amber"),
            ShortcutTemplate("激光笔", "Ctrl+L", "演示", ActionType.HOTKEY, "CTRL+L", "zap", "coral"),
            ShortcutTemplate("退出放映", "ESC", "演示", ActionType.HOTKEY, "ESC", "close", "coral")
        )
    )
)
