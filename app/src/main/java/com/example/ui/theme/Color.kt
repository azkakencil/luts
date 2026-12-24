package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Core Futuristic Light Lab Palette
val LabBackground = Color(0xFFF4F7FC)
val LabSurface = Color(0xFFFFFFFF)
val LabSurfaceElevated = Color(0xFFFAFBFD)
val LabSurfaceSubtle = Color(0xFFEBF0F8)

val LabInkPrimary = Color(0xFF0E1530)
val LabInkSecondary = Color(0xFF53607A)
val LabInkTertiary = Color(0xFF7B87A1)
val LabBlack = Color(0xFF0B0B0F)
val LabBlackDisabled = Color(0xFFB8C1D6)

// Accents
val LabBlue = Color(0xFF3D6BFF)
val LabBlueSoft = Color(0xFF8FA9FF)
val LabViolet = Color(0xFF8B5CF6)
val LabCyan = Color(0xFF12C6E8)
val LabCoral = Color(0xFFFF6B8A)
val LabEmerald = Color(0xFF10B981)
val LabAmber = Color(0xFFF59E0B)

// Borders & Shadows
val LabOutline = Color(0x1F0E1530)
val LabOutlineStrong = Color(0x330E1530)
val LabGlassBorderTop = Color(0xD9FFFFFF)
val LabGlassBorderBottom = Color(0x4D8FA9FF)
val LabBlueShadow = Color(0x243D6BFF)

// Soft Fluid Blob Colors
val BlobCyan = Color(0x268FA9FF)
val BlobBlue = Color(0x263D6BFF)
val BlobViolet = Color(0x228B5CF6)
val BlobCoral = Color(0x18FF6B8A)

// Gradients (used sparingly on primary CTA & active indicators)
val LabBlueAccentGradient = Brush.linearGradient(
    colors = listOf(LabBlue, LabBlueSoft)
)

val PrimaryLabGradient = Brush.linearGradient(
    colors = listOf(LabBlue, LabBlueSoft, LabViolet)
)

val PrimaryLabGradientSoft = Brush.linearGradient(
    colors = listOf(LabBlue.copy(alpha = 0.16f), LabBlueSoft.copy(alpha = 0.16f))
)

val GlassRimGradient = Brush.linearGradient(
    colors = listOf(LabGlassBorderTop, Color(0x88FFFFFF), LabGlassBorderBottom)
)
