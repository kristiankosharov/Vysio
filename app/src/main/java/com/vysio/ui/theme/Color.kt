package com.vysio.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Brand colours, taken from the app icon (indigo → violet, gold sparkle) plus bright accents. */
object VysioColors {
    val Indigo = Color(0xFF2E1F9E)
    val Violet = Color(0xFF4A2FD6)
    val Lilac = Color(0xFF8A5CFF)
    val Pink = Color(0xFFFF4F9A)
    val Coral = Color(0xFFFF6B6B)
    val Orange = Color(0xFFFF9F43)
    val Gold = Color(0xFFFFC94D)
    val Teal = Color(0xFF14C3AE)
    val Sky = Color(0xFF3DA9FC)
    val OnGold = Color(0xFF3D2A00)
}

/** The main gradient: buttons, the logo and headings. */
val BrandColors = listOf(VysioColors.Violet, VysioColors.Lilac, VysioColors.Pink)
val BrandBrush: Brush get() = Brush.linearGradient(BrandColors)
val BrandTextBrush: Brush get() = Brush.horizontalGradient(listOf(VysioColors.Violet, VysioColors.Pink, VysioColors.Orange))
