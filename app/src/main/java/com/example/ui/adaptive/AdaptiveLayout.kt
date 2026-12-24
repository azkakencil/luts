package com.example.ui.adaptive

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Adaptive Window Size Class tiers aligned with Material 3 + ultra-compact 320dp phones.
 */
enum class WindowWidthTier {
    ULTRA_COMPACT, // < 340.dp (e.g. 320dp small phones or narrow split-screen)
    COMPACT,       // 340..599.dp (regular phones portrait)
    MEDIUM,        // 600..839.dp (foldables unfolded, small tablets, phone landscape)
    EXPANDED       // >= 840.dp (large tablets, foldables landscape, desktop/ChromeOS)
}

@Immutable
data class LutWindowInfo(
    val widthDp: Dp = 412.dp,
    val heightDp: Dp = 915.dp,
    val widthTier: WindowWidthTier = WindowWidthTier.COMPACT,
    val isLandscape: Boolean = false,
    val isShortHeight: Boolean = false,
    val useNavRail: Boolean = false,
    val useListDetail: Boolean = false,
    val useSplitEditor: Boolean = false,
    val gridColumns: Int = 2,
    val horizontalPadding: Dp = 20.dp
)

fun computeLutWindowInfo(maxWidth: Dp, maxHeight: Dp): LutWindowInfo {
    val tier = when {
        maxWidth < 340.dp -> WindowWidthTier.ULTRA_COMPACT
        maxWidth < 600.dp -> WindowWidthTier.COMPACT
        maxWidth < 840.dp -> WindowWidthTier.MEDIUM
        else -> WindowWidthTier.EXPANDED
    }
    val isLandscape = maxWidth > maxHeight
    val isShortHeight = maxHeight < 520.dp
    val gridCols = when {
        maxWidth < 340.dp -> 1
        maxWidth < 600.dp -> 2
        maxWidth < 840.dp -> 3
        maxWidth < 1100.dp -> 4
        else -> 5
    }
    val hPad = when (tier) {
        WindowWidthTier.ULTRA_COMPACT -> 12.dp
        WindowWidthTier.COMPACT -> 20.dp
        WindowWidthTier.MEDIUM, WindowWidthTier.EXPANDED -> 24.dp
    }
    return LutWindowInfo(
        widthDp = maxWidth,
        heightDp = maxHeight,
        widthTier = tier,
        isLandscape = isLandscape,
        isShortHeight = isShortHeight,
        useNavRail = maxWidth >= 600.dp,
        useListDetail = maxWidth >= 840.dp,
        useSplitEditor = maxWidth >= 560.dp && isLandscape,
        gridColumns = gridCols,
        horizontalPadding = hPad
    )
}

val LocalLutWindowInfo = compositionLocalOf { computeLutWindowInfo(412.dp, 915.dp) }
