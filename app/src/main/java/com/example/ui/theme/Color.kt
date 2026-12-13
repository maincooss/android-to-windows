package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Obsidian Dark Console palette
val ObsidianBg = Color(0xFF0D0F12)
val ObsidianSurface = Color(0xFF151920)
val ObsidianSurfaceHigh = Color(0xFF1D232D)
val ObsidianSurfaceHighest = Color(0xFF252D3A)
val ObsidianOutline = Color(0xFF2E3747)
val ObsidianOutlineSubtle = Color(0xFF1F2632)
val ObsidianTextPrimary = Color(0xFFF2F6FA)
val ObsidianTextSecondary = Color(0xFF94A3B8)

// Signal accents
val SignalCyan = Color(0xFF00D4B4)
val SignalCyanBright = Color(0xFF3BF0D5)
val SignalCyanContainer = Color(0xFF0B3530)
val SignalAmber = Color(0xFFF5A623)
val SignalAmberContainer = Color(0xFF3A280A)
val SignalIndigo = Color(0xFF7B93FF)
val SignalIndigoContainer = Color(0xFF1E264A)
val SignalCoral = Color(0xFFFF5C62)
val SignalCoralContainer = Color(0xFF42191C)
val SignalEmerald = Color(0xFF34D399)
val SignalViolet = Color(0xFFB388FF)

// Aluminum Light Console palette
val AlumBg = Color(0xFFF0F3F7)
val AlumSurface = Color(0xFFFFFFFF)
val AlumSurfaceHigh = Color(0xFFE7ECF2)
val AlumSurfaceHighest = Color(0xFFDCE3EC)
val AlumOutline = Color(0xFFCAD3DF)
val AlumOutlineSubtle = Color(0xFFE1E6EE)
val AlumTextPrimary = Color(0xFF10151C)
val AlumTextSecondary = Color(0xFF5A6577)

val AlumTeal = Color(0xFF008A75)
val AlumTealContainer = Color(0xFFCFF4EC)
val AlumAmber = Color(0xFFC87400)
val AlumAmberContainer = Color(0xFFFFEBC8)
val AlumIndigo = Color(0xFF3D5AFE)
val AlumIndigoContainer = Color(0xFFDDE3FF)
val AlumCoral = Color(0xFFD93038)
val AlumCoralContainer = Color(0xFFFFDAD9)

// Custom deck accent presets (indexed cleanly by string key)
val DeckAccentMap = mapOf(
    "cyan" to Color(0xFF00D4B4),
    "amber" to Color(0xFFF5A623),
    "indigo" to Color(0xFF7B93FF),
    "coral" to Color(0xFFFF5C62),
    "emerald" to Color(0xFF34D399),
    "violet" to Color(0xFFB388FF),
    "sky" to Color(0xFF38BDF8),
    "slate" to Color(0xFF94A3B8)
)

fun deckAccentColor(key: String): Color = DeckAccentMap[key] ?: SignalCyan
