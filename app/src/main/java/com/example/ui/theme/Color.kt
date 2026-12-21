package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Brand: Jakarta Commuter Wayfinding palette
val CommuterRed = Color(0xFFD62828)
val CommuterRedBright = Color(0xFFEE3D43)
val CommuterRedDeep = Color(0xFF9B1C1C)
val CommuterRedContainerLight = Color(0xFFFFE6E6)
val CommuterRedContainerDark = Color(0xFF4A1517)

// Neutrals — crisp slate paper & midnight transit board
val Slate950 = Color(0xFF0B1120)
val Slate900 = Color(0xFF0F172A)
val Slate800 = Color(0xFF1E293B)
val Slate700 = Color(0xFF334155)
val Slate500 = Color(0xFF64748B)
val Slate400 = Color(0xFF94A3B8)
val Slate300 = Color(0xFFCBD5E1)
val Slate200 = Color(0xFFE2E8F0)
val Slate100 = Color(0xFFF1F5F9)
val Slate50 = Color(0xFFF8FAFC)

// Accents for transit status & fare badges
val TransitCyan = Color(0xFF25B8EB)
val TransitGreen = Color(0xFF16A34A)
val TransitGreenSoft = Color(0xFFDCFCE7)
val TransitAmber = Color(0xFFF59E0B)
val TransitAmberSoft = Color(0xFFFEF3C7)

fun parseHexColor(hex: String?, fallback: Color = CommuterRedBright): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        Color(android.graphics.Color.parseColor(hex.trim()))
    }.getOrDefault(fallback)
}
