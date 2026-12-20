package com.clearrupee.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.clearrupee.app.domain.model.ExpenseCategory

// Light Mode Semantic Tokens (Fintech Slate + Crisp Emerald, zero purple defaults)
val EmeraldLightPrimary = Color(0xFF047857)
val EmeraldLightOnPrimary = Color(0xFFFFFFFF)
val EmeraldLightPrimaryContainer = Color(0xFFD1FAE5)
val EmeraldLightOnPrimaryContainer = Color(0xFF064E3B)
val SlateLightBackground = Color(0xFFF6FAF8)
val SlateLightSurface = Color(0xFFFFFFFF)
val SlateLightSurfaceVariant = Color(0xFFF1F5F9)
val SlateLightOutline = Color(0xFFE2E8F0)
val SlateLightOutlineStrong = Color(0xFFCBD5E1)
val SlateLightTextPrimary = Color(0xFF0F172A)
val SlateLightTextSecondary = Color(0xFF475569)
val AmberLightWarning = Color(0xFFD97706)
val CrimsonLightError = Color(0xFFDC2626)

// Subtle gradient tint for the Overview hero card
val EmeraldHeroTintLight = Color(0xFFE6F7F0)
val EmeraldHeroTintDark = Color(0xFF0D2820)

// Soft active tint for segmented controls (matching clean fintech aesthetic)
val SegmentedActiveLight = Color(0xFFDCFCE7)
val SegmentedActiveDark = Color(0xFF064E3B)

// Dark Mode Semantic Tokens
val EmeraldDarkPrimary = Color(0xFF34D399)
val EmeraldDarkOnPrimary = Color(0xFF042F21)
val EmeraldDarkPrimaryContainer = Color(0xFF064E3B)
val EmeraldDarkOnPrimaryContainer = Color(0xFFD1FAE5)
val SlateDarkBackground = Color(0xFF0B1120)
val SlateDarkSurface = Color(0xFF111827)
val SlateDarkSurfaceVariant = Color(0xFF1E293B)
val SlateDarkOutline = Color(0xFF283548)
val SlateDarkTextPrimary = Color(0xFFF1F5F9)
val SlateDarkTextSecondary = Color(0xFF94A3B8)
val AmberDarkWarning = Color(0xFFFBBF24)
val CrimsonDarkError = Color(0xFFF87171)

// Vibrant, distinct category palette for Donut Chart, Icons, Chips & Budget amounts
fun categoryAccentColor(category: ExpenseCategory, isDark: Boolean): Color = when (category) {
    ExpenseCategory.FOOD -> if (isDark) Color(0xFF34D399) else Color(0xFF10B981)
    ExpenseCategory.TRANSPORT -> if (isDark) Color(0xFF38BDF8) else Color(0xFF0EA5E9)
    ExpenseCategory.GROCERIES -> if (isDark) Color(0xFFA3E635) else Color(0xFF65A30D)
    ExpenseCategory.BILLS -> if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    ExpenseCategory.SHOPPING -> if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED)
    ExpenseCategory.HEALTH -> if (isDark) Color(0xFFF472B6) else Color(0xFFDB2777)
    ExpenseCategory.ENTERTAINMENT -> if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
    ExpenseCategory.OTHER -> if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
}
