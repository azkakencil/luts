package com.example.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ui.adaptive.LocalLutWindowInfo
import com.example.ui.adaptive.computeLutWindowInfo
import com.example.ui.components.AdaptiveGlassNavRail
import com.example.ui.components.FloatingGlassBottomBar
import com.example.ui.components.FluidLabBackground
import com.example.ui.components.NavTabItem
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LutStudioTheme

@Composable
private fun AdaptiveShellPreviewContent(editorMode: Boolean = false) {
    val tabs = listOf(
        NavTabItem("home", "Beranda", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        NavTabItem("studio", "Editor", Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_editor"),
        NavTabItem("explore", "LUTs", Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_luts"),
        NavTabItem("collection", "Koleksi", Icons.Rounded.CollectionsBookmark, Icons.Outlined.CollectionsBookmark, "nav_my_luts"),
        NavTabItem("settings", "Profil", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
    )
    LutStudioTheme(darkTheme = false) {
        FluidLabBackground {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val info = computeLutWindowInfo(maxWidth, maxHeight)
                CompositionLocalProvider(LocalLutWindowInfo provides info) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (info.useNavRail) {
                            AdaptiveGlassNavRail(
                                items = tabs,
                                selectedRoute = if (editorMode) "studio" else "explore",
                                onSelect = {}
                            )
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            if (editorMode && info.useSplitEditor) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1.15f)
                                            .fillMaxHeight()
                                            .padding(16.dp)
                                            .background(Color(0xFF1A202E), RoundedCornerShape(16.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "Preview (${info.widthDp.value.toInt()}×${info.heightDp.value.toInt()}dp)",
                                            color = Color.White,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                    VerticalDivider(thickness = 1.dp, color = Color(0x220E1530))
                                    Column(
                                        modifier = Modifier
                                            .weight(0.95f)
                                            .fillMaxHeight()
                                            .background(Color.White)
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text("Editor Split Panel", style = MaterialTheme.typography.titleMedium, color = LabInkPrimary)
                                        Text("Panel kanan: Header, Aksi Cepat, Slider & Film Strip.", style = MaterialTheme.typography.bodySmall, color = LabInkSecondary)
                                    }
                                }
                            } else if (info.useListDetail) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    AdaptiveGridPreviewBody(
                                        columns = info.gridColumns,
                                        hPad = info.horizontalPadding,
                                        header = "LUTs · ${info.gridColumns} kolom (${info.widthTier.name})",
                                        modifier = Modifier.weight(1.05f).fillMaxHeight()
                                    )
                                    VerticalDivider(thickness = 1.dp, color = Color(0x220E1530))
                                    Column(
                                        modifier = Modifier
                                            .weight(0.95f)
                                            .fillMaxHeight()
                                            .padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text("Detail Side Pane", style = MaterialTheme.typography.headlineSmall, color = LabInkPrimary)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(4f / 3f)
                                                .background(Color(0xFF1A202E), RoundedCornerShape(20.dp))
                                        )
                                        Text("Cinematic Teal 33³", style = MaterialTheme.typography.titleMedium, color = LabInkPrimary)
                                    }
                                }
                            } else {
                                AdaptiveGridPreviewBody(
                                    columns = info.gridColumns,
                                    hPad = info.horizontalPadding,
                                    header = "LUTs · ${info.gridColumns} kolom (${info.widthDp.value.toInt()}×${info.heightDp.value.toInt()}dp)",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            if (!info.useNavRail) {
                                FloatingGlassBottomBar(
                                    items = tabs,
                                    selectedRoute = if (editorMode) "studio" else "explore",
                                    onSelect = {},
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdaptiveGridPreviewBody(
    columns: Int,
    hPad: androidx.compose.ui.unit.Dp,
    header: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(horizontal = hPad, vertical = 14.dp)) {
        Text(
            text = header,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = LabInkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(8) { idx ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0x180E1530)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .background(LabBlue.copy(alpha = 0.14f + idx * 0.04f), RoundedCornerShape(12.dp))
                        )
                        Text(
                            "Preset LUT ${idx + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = LabInkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// --- 320 dp (Small Phone) ---
@Preview(name = "320dp Portrait", widthDp = 320, heightDp = 640, showBackground = true)
@Composable
fun Preview320Portrait() = AdaptiveShellPreviewContent()

@Preview(name = "320dp Landscape", widthDp = 640, heightDp = 320, showBackground = true)
@Composable
fun Preview320Landscape() = AdaptiveShellPreviewContent(editorMode = true)

// --- 360 dp (Compact Phone) ---
@Preview(name = "360dp Portrait", widthDp = 360, heightDp = 780, showBackground = true)
@Composable
fun Preview360Portrait() = AdaptiveShellPreviewContent()

@Preview(name = "360dp Landscape", widthDp = 780, heightDp = 360, showBackground = true)
@Composable
fun Preview360Landscape() = AdaptiveShellPreviewContent(editorMode = true)

// --- 412 dp (Standard Phone) ---
@Preview(name = "412dp Portrait", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun Preview412Portrait() = AdaptiveShellPreviewContent()

@Preview(name = "412dp Landscape", widthDp = 915, heightDp = 412, showBackground = true)
@Composable
fun Preview412Landscape() = AdaptiveShellPreviewContent(editorMode = true)

// --- 600 dp (Foldable / Small Tablet) ---
@Preview(name = "600dp Portrait", widthDp = 600, heightDp = 960, showBackground = true)
@Composable
fun Preview600Portrait() = AdaptiveShellPreviewContent()

@Preview(name = "600dp Landscape", widthDp = 960, heightDp = 600, showBackground = true)
@Composable
fun Preview600Landscape() = AdaptiveShellPreviewContent(editorMode = true)

// --- 840 dp (Tablet / Desktop) ---
@Preview(name = "840dp Portrait", widthDp = 840, heightDp = 1120, showBackground = true)
@Composable
fun Preview840Portrait() = AdaptiveShellPreviewContent()

@Preview(name = "840dp Landscape", widthDp = 1120, heightDp = 840, showBackground = true)
@Composable
fun Preview840Landscape() = AdaptiveShellPreviewContent(editorMode = true)

// --- Accessibility: 200% Font Scale ---
@Preview(name = "360dp Font 200%", widthDp = 360, heightDp = 780, fontScale = 2.0f, showBackground = true)
@Composable
fun PreviewFontScale200() = AdaptiveShellPreviewContent()
