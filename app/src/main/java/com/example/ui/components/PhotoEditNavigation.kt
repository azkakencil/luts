package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Details
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBlueSoft
import com.example.ui.theme.LocalIsDarkMode
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LutStudioTheme

/**
 * 11-tab Photo Edit category specification matching LutStudio Master Prompt section 5.
 * Stage 1 establishes the navigation architecture & tool catalog ready for Stages 2–6.
 */
@Immutable
data class PhotoEditTool(
    val id: String,
    val labelId: String,
    val labelEn: String
)

enum class PhotoEditTab(
    val labelId: String,
    val labelEn: String,
    val icon: ImageVector,
    val tools: List<PhotoEditTool>
) {
    POTONG(
        labelId = "Potong",
        labelEn = "Crop",
        icon = Icons.Rounded.Crop,
        tools = listOf(
            PhotoEditTool("crop", "Crop", "Crop"),
            PhotoEditTool("ratio", "Rasio", "Ratio"),
            PhotoEditTool("rotate", "Rotasi", "Rotate"),
            PhotoEditTool("flip", "Flip", "Flip"),
            PhotoEditTool("straighten", "Luruskan", "Straighten"),
            PhotoEditTool("perspective", "Perspektif", "Perspective")
        )
    ),
    CAHAYA(
        labelId = "Cahaya",
        labelEn = "Light",
        icon = Icons.Rounded.LightMode,
        tools = listOf(
            PhotoEditTool("auto", "Auto", "Auto"),
            PhotoEditTool("exposure", "Exposure", "Exposure"),
            PhotoEditTool("brightness", "Brightness", "Brightness"),
            PhotoEditTool("contrast", "Contrast", "Contrast"),
            PhotoEditTool("highlights", "Highlights", "Highlights"),
            PhotoEditTool("shadows", "Shadows", "Shadows"),
            PhotoEditTool("whites", "Whites", "Whites"),
            PhotoEditTool("blacks", "Blacks", "Blacks")
        )
    ),
    WARNA(
        labelId = "Warna",
        labelEn = "Color",
        icon = Icons.Rounded.Palette,
        tools = listOf(
            PhotoEditTool("saturation", "Saturation", "Saturation"),
            PhotoEditTool("vibrance", "Vibrance", "Vibrance"),
            PhotoEditTool("temperature", "Temperature", "Temperature"),
            PhotoEditTool("tint", "Tint", "Tint"),
            PhotoEditTool("wb", "White Balance", "White Balance"),
            PhotoEditTool("hsl", "HSL", "HSL"),
            PhotoEditTool("mixer", "Color Mixer", "Color Mixer")
        )
    ),
    GRADING(
        labelId = "Grading",
        labelEn = "Grading",
        icon = Icons.Rounded.Gradient,
        tools = listOf(
            PhotoEditTool("rgb_curves", "RGB Curves", "RGB Curves"),
            PhotoEditTool("tone_curve", "Tone Curve", "Tone Curve"),
            PhotoEditTool("color_wheels", "Color Wheels", "Color Wheels"),
            PhotoEditTool("split_toning", "Split Toning", "Split Toning")
        )
    ),
    DETAIL(
        labelId = "Detail",
        labelEn = "Detail",
        icon = Icons.Rounded.Details,
        tools = listOf(
            PhotoEditTool("sharpness", "Sharpness", "Sharpness"),
            PhotoEditTool("clarity", "Clarity", "Clarity"),
            PhotoEditTool("texture", "Texture", "Texture"),
            PhotoEditTool("dehaze", "Dehaze", "Dehaze"),
            PhotoEditTool("noise_reduction", "Noise Red.", "Noise Red.")
        )
    ),
    EFEK(
        labelId = "Efek",
        labelEn = "Effects",
        icon = Icons.Rounded.BlurOn,
        tools = listOf(
            PhotoEditTool("vignette", "Vignette", "Vignette"),
            PhotoEditTool("grain", "Grain", "Grain"),
            PhotoEditTool("fade", "Fade", "Fade"),
            PhotoEditTool("blur", "Blur", "Blur"),
            PhotoEditTool("glow", "Glow", "Glow")
        )
    ),
    LUT(
        labelId = "LUT",
        labelEn = "LUT",
        icon = Icons.Rounded.AutoAwesome,
        tools = listOf(
            PhotoEditTool("film_strip", "Film Strip", "Film Strip"),
            PhotoEditTool("intensity", "Intensitas", "Intensity"),
            PhotoEditTool("favorites", "Favorit", "Favorites"),
            PhotoEditTool("import_lut", "Impor", "Import"),
            PhotoEditTool("skin_guard", "Skin Guard", "Skin Guard")
        )
    ),
    RETOUCH(
        labelId = "Retouch",
        labelEn = "Retouch",
        icon = Icons.Rounded.AutoFixHigh,
        tools = listOf(
            PhotoEditTool("healing", "Healing", "Healing"),
            PhotoEditTool("blemish", "Hapus Noda", "Blemish"),
            PhotoEditTool("skin_smooth", "Halus Kulit", "Skin Smooth")
        )
    ),
    MASKING(
        labelId = "Masking",
        labelEn = "Masking",
        icon = Icons.Rounded.Brush,
        tools = listOf(
            PhotoEditTool("mask_brush", "Brush", "Brush"),
            PhotoEditTool("mask_linear", "Linear", "Linear"),
            PhotoEditTool("mask_radial", "Radial", "Radial"),
            PhotoEditTool("mask_subject", "Subjek", "Subject"),
            PhotoEditTool("mask_sky", "Langit", "Sky")
        )
    ),
    ELEMEN(
        labelId = "Elemen",
        labelEn = "Elements",
        icon = Icons.Rounded.Layers,
        tools = listOf(
            PhotoEditTool("search_el", "Cari Elemen", "Find Element"),
            PhotoEditTool("my_el", "Elemen Saya", "My Elements"),
            PhotoEditTool("bg_remove", "Hapus BG", "Remove BG")
        )
    ),
    LAINNYA(
        labelId = "Lainnya",
        labelEn = "More",
        icon = Icons.Rounded.MoreHoriz,
        tools = listOf(
            PhotoEditTool("text", "Teks", "Text"),
            PhotoEditTool("frame", "Bingkai", "Frame"),
            PhotoEditTool("watermark", "Watermark", "Watermark"),
            PhotoEditTool("histogram", "Histogram", "Histogram"),
            PhotoEditTool("color_match", "Color Match", "Color Match"),
            PhotoEditTool("analyzer", "Analyzer", "Analyzer")
        )
    )
}

/**
 * Two-row fluid-glass Photo Edit Navigation bar.
 * - Row 1 (top): active category's tool chips (scrollable).
 * - Row 2 (bottom): 11 primary edit tabs (Potong -> Lainnya).
 * Respects WindowInsets.navigationBars, 48dp minimum touch targets, Light/Dark modes, and Reduce Motion.
 */
@Composable
fun PhotoEditNavigationBar(
    selectedTab: PhotoEditTab,
    selectedToolId: String?,
    isIndonesian: Boolean,
    onSelectTab: (PhotoEditTab) -> Unit,
    onSelectTool: (PhotoEditTool) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkMode.current
    val reduceMotion = LocalReduceMotion.current
    val activeAccent = if (isDark) LabBlueSoft else LabBlue

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            alpha = 0.84f,
            elevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Row 1: contextual tools for selected category
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                        } else {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                        }
                    },
                    label = "edit_tools_row"
                ) { tab ->
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(tab.tools, key = { "${tab.name}_${it.id}" }) { tool ->
                            val isSelected = selectedToolId == tool.id
                            PhotoEditToolChip(
                                label = if (isIndonesian) tool.labelId else tool.labelEn,
                                selected = isSelected,
                                accent = activeAccent,
                                onClick = { onSelectTool(tool) },
                                modifier = Modifier.testTag("edit_tool_${tool.id}")
                            )
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                // Row 2: 11 primary edit tabs
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(PhotoEditTab.entries, key = { it.name }) { tab ->
                        val active = tab == selectedTab
                        val tint by animateColorAsState(
                            targetValue = if (active) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(if (reduceMotion) 0 else 160),
                            label = "edit_tab_tint"
                        )
                        val bg by animateColorAsState(
                            targetValue = if (active) activeAccent.copy(alpha = 0.14f) else Color.Transparent,
                            animationSpec = tween(if (reduceMotion) 0 else 160),
                            label = "edit_tab_bg"
                        )

                        Column(
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(bg)
                                .clickable(role = Role.Tab) { onSelectTab(tab) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("edit_tab_${tab.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = if (isIndonesian) tab.labelId else tab.labelEn,
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isIndonesian) tab.labelId else tab.labelEn,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoEditToolChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        animationSpec = tween(150),
        label = "tool_chip_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(150),
        label = "tool_chip_fg"
    )

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(bg)
            .border(
                width = 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(name = "Photo Edit Nav - Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun PreviewPhotoEditNavLight() {
    var tab by remember { mutableStateOf(PhotoEditTab.CAHAYA) }
    var toolId by remember { mutableStateOf<String?>("exposure") }
    LutStudioTheme {
        FluidLabBackground {
            Box(modifier = Modifier.fillMaxWidth()) {
                PhotoEditNavigationBar(
                    selectedTab = tab,
                    selectedToolId = toolId,
                    isIndonesian = true,
                    onSelectTab = { tab = it; toolId = it.tools.firstOrNull()?.id },
                    onSelectTool = { toolId = it.id }
                )
            }
        }
    }
}

@Preview(name = "Photo Edit Nav - Dark 360dp", widthDp = 360, showBackground = true)
@Composable
private fun PreviewPhotoEditNavDark() {
    var tab by remember { mutableStateOf(PhotoEditTab.LUT) }
    var toolId by remember { mutableStateOf<String?>("film_strip") }
    LutStudioTheme(darkTheme = true) {
        FluidLabBackground {
            Box(modifier = Modifier.fillMaxWidth()) {
                PhotoEditNavigationBar(
                    selectedTab = tab,
                    selectedToolId = toolId,
                    isIndonesian = true,
                    onSelectTab = { tab = it; toolId = it.tools.firstOrNull()?.id },
                    onSelectTool = { toolId = it.id }
                )
            }
        }
    }
}
