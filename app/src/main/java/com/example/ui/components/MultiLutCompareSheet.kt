package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.editor.ColorAdjustmentEngine
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.lut.CubeLut
import com.example.domain.model.LutItem
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LocalIsDarkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Section 3.2 — Multi LUT Preview Dialog:
 * Compare 2, 4, or 6 LUTs side-by-side on the same photo with synchronized
 * pinch-to-zoom & pan, tap to apply, long-press to toggle Favorite, and Save Collage.
 */
@Composable
fun MultiLutCompareDialog(
    sourceBitmap: Bitmap?,
    allLuts: List<LutItem>,
    initialSelectedIds: List<String>,
    intensity: Float,
    isIndonesian: Boolean,
    lutProvider: suspend (LutItem) -> CubeLut,
    onApplyLut: (LutItem) -> Unit,
    onToggleFavorite: (LutItem) -> Unit,
    onSaveCollage: (Bitmap, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkMode.current
    val bgColor = if (isDark) Color(0xFF0E1117) else Color(0xFFF4F7FC)
    val barBg = if (isDark) Color(0xFF171B24) else Color.White
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    val accentBg = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val accentFg = if (isDark) LabBlack else Color.White
    val hairline = if (isDark) Color(0x22FFFFFF) else Color(0x180E1530)

    var gridCount by remember {
        mutableIntStateOf(
            when {
                initialSelectedIds.size >= 5 -> 6
                initialSelectedIds.size >= 3 -> 4
                else -> 2
            }
        )
    }

    var selectedIds by remember(allLuts) {
        val seed = initialSelectedIds.filter { id -> allLuts.any { it.id == id } }.toMutableList()
        for (l in allLuts) {
            if (seed.size >= 6) break
            if (l.id !in seed) seed.add(l.id)
        }
        mutableStateOf(seed)
    }

    val displayLuts = remember(selectedIds, allLuts, gridCount) {
        val chosen = selectedIds.mapNotNull { id -> allLuts.find { it.id == id } }
        chosen.take(gridCount)
    }

    // Shared synchronized zoom & pan across all panels.
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    var panelBitmaps by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    var lastRenderSig by remember { mutableStateOf("") }
    var isRendering by remember { mutableStateOf(false) }

    val renderSource = remember(sourceBitmap) {
        val src = sourceBitmap ?: return@remember null
        if (src.isRecycled) return@remember null
        val cap = 540
        val longEdge = maxOf(src.width, src.height)
        if (longEdge <= cap) src
        else {
            val scale = cap.toFloat() / longEdge.toFloat()
            runCatching {
                Bitmap.createScaledBitmap(
                    src,
                    (src.width * scale).toInt().coerceAtLeast(1),
                    (src.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            }.getOrNull() ?: src
        }
    }

    LaunchedEffect(displayLuts, renderSource, intensity.toInt()) {
        val src = renderSource ?: return@LaunchedEffect
        if (src.isRecycled) return@LaunchedEffect
        val sig = "${System.identityHashCode(src)}_${intensity.toInt()}"
        val reusable = if (sig == lastRenderSig) panelBitmaps else emptyMap()
        isRendering = true
        val out = withContext(Dispatchers.Default) {
            val map = LinkedHashMap<String, Bitmap>()
            for (l in displayLuts) {
                val cached = reusable[l.id]
                if (cached != null && !cached.isRecycled) {
                    map[l.id] = cached
                } else if (!src.isRecycled) {
                    val rendered = runCatching {
                        val cube = lutProvider(l)
                        ColorAdjustmentEngine.renderPhoto(
                            source = src,
                            lut = cube,
                            lutIntensity = intensity / 100f,
                            adjustments = PhotoAdjustments()
                        )
                    }.getOrNull()
                    if (rendered != null) map[l.id] = rendered
                }
            }
            map
        }
        lastRenderSig = sig
        panelBitmaps = out
        isRendering = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Top bar
            Surface(color = barBg, shadowElevation = if (isDark) 0.dp else 1.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("multi_compare_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = inkPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isIndonesian) "Bandingkan LUT ($gridCount)" else "Compare LUTs ($gridCount)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = inkPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = if (isIndonesian) "Ketuk = pakai · Tahan = favorit · Cubit = zoom" else "Tap = apply · Hold = favorite · Pinch = zoom",
                            style = MaterialTheme.typography.labelSmall,
                            color = inkSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (zoomScale > 1.01f) {
                        IconButton(
                            onClick = {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            }
                        ) {
                            Icon(
                                Icons.Rounded.ZoomOutMap,
                                contentDescription = if (isIndonesian) "Reset zoom" else "Reset zoom",
                                tint = inkPrimary
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            val pairs = displayLuts.mapNotNull { l -> panelBitmaps[l.id]?.let { l.name to it } }
                            if (pairs.isNotEmpty()) {
                                val collage = buildMultiLutCollage(pairs, gridCount)
                                onSaveCollage(collage, displayLuts.map { it.name })
                            }
                        },
                        shape = CircleShape,
                        color = if (displayLuts.isNotEmpty() && !isRendering) accentBg else inkSecondary.copy(alpha = 0.35f),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("multi_compare_save_collage")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.GridView, contentDescription = null, tint = accentFg, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (isIndonesian) "Kolase" else "Collage",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = accentFg
                            )
                        }
                    }
                }
            }

            // Grid size segmented control (2 / 4 / 6)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(2, 4, 6).forEach { count ->
                    val sel = gridCount == count
                    Surface(
                        onClick = { gridCount = count },
                        shape = CircleShape,
                        color = if (sel) accentBg else barBg,
                        border = BorderStroke(1.dp, if (sel) accentBg else hairline),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("multi_compare_grid_$count")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$count Panel",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (sel) accentFg else inkPrimary
                            )
                        }
                    }
                }
            }

            // Synchronized zoom/pan grid area
            val rows = when (gridCount) {
                2 -> listOf(displayLuts.take(1), displayLuts.drop(1).take(1))
                4 -> displayLuts.chunked(2)
                else -> displayLuts.chunked(2)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0B0E14))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (zoomScale * zoom).coerceIn(1f, 4f)
                            zoomScale = nextScale
                            panOffset = if (nextScale <= 1.01f) Offset.Zero
                            else Offset(
                                x = (panOffset.x + pan.x).coerceIn(-600f * (nextScale - 1f), 600f * (nextScale - 1f)),
                                y = (panOffset.y + pan.y).coerceIn(-600f * (nextScale - 1f), 600f * (nextScale - 1f))
                            )
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                zoomScale = if (zoomScale > 1.2f) 1f else 2.2f
                                if (zoomScale == 1f) panOffset = Offset.Zero
                            }
                        )
                    }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    rows.forEach { rowItems ->
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            rowItems.forEach { lut ->
                                MultiComparePanel(
                                    lut = lut,
                                    bitmap = panelBitmaps[lut.id],
                                    zoomScale = zoomScale,
                                    panOffset = panOffset,
                                    onTap = {
                                        onApplyLut(lut)
                                        onDismiss()
                                    },
                                    onLongPress = { onToggleFavorite(lut) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    }
                }
                if (isRendering && panelBitmaps.isEmpty()) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bottom LUT selector strip to swap which LUTs are shown in the grid
            Surface(color = barBg, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(vertical = 10.dp)) {
                    Text(
                        text = if (isIndonesian) "Pilih LUT untuk dibandingkan (maks. $gridCount):" else "Pick LUTs to compare (max $gridCount):",
                        style = MaterialTheme.typography.labelSmall,
                        color = inkSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(allLuts, key = { it.id }) { lut ->
                            val isChosen = lut.id in selectedIds.take(gridCount)
                            Surface(
                                onClick = {
                                    selectedIds = if (isChosen) {
                                        if (selectedIds.size > 2) (selectedIds - lut.id).toMutableList() else selectedIds
                                    } else {
                                        val active = selectedIds.take(gridCount).toMutableList()
                                        if (active.size >= gridCount) active.removeAt(0)
                                        active.add(lut.id)
                                        (active + selectedIds.drop(gridCount).filter { it !in active }).toMutableList()
                                    }
                                },
                                shape = CircleShape,
                                color = if (isChosen) accentBg else Color.Transparent,
                                border = BorderStroke(1.dp, if (isChosen) accentBg else hairline),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (isChosen) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = accentFg, modifier = Modifier.size(14.dp))
                                    }
                                    Text(
                                        text = lut.name,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isChosen) accentFg else inkPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MultiComparePanel(
    lut: LutItem,
    bitmap: Bitmap?,
    zoomScale: Float,
    panOffset: Offset,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .border(0.75.dp, Color.White.copy(alpha = 0.45f))
            .clip(RoundedCornerShape(2.dp))
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            )
            .testTag("multi_panel_${lut.id}")
    ) {
        if (bitmap != null && !bitmap.isRecycled) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = lut.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panOffset.x
                        translationY = panOffset.y
                    }
            )
        }
        Surface(
            shape = CircleShape,
            color = Color(0xCC0B0B0F),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
        ) {
            Text(
                text = lut.name,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Icon(
            imageVector = if (lut.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (lut.isFavorite) "Favorite" else "Not favorite",
            tint = if (lut.isFavorite) LabCoral else Color.White.copy(alpha = 0.8f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(7.dp)
                .size(16.dp)
        )
    }
}

/**
 * Generates a crisp labeled 2, 4, or 6 panel collage bitmap ready to save to Pictures/LutStudio/.
 */
private fun buildMultiLutCollage(
    items: List<Pair<String, Bitmap>>,
    gridCount: Int
): Bitmap {
    val cols = if (gridCount == 2) 1 else 2
    val rows = ((items.size + cols - 1) / cols).coerceAtLeast(1)
    val cellW = 720
    val cellH = if (gridCount == 2) 540 else 480
    val gap = 8
    val totalW = cols * cellW + (cols + 1) * gap
    val totalH = rows * cellH + (rows + 1) * gap

    val out = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(android.graphics.Color.rgb(14, 17, 23))

    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(200, 11, 11, 15)
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 26f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    items.forEachIndexed { idx, (label, bmp) ->
        val c = idx % cols
        val r = idx / cols
        val left = (gap + c * (cellW + gap)).toFloat()
        val top = (gap + r * (cellH + gap)).toFloat()
        val dst = RectF(left, top, left + cellW, top + cellH)
        canvas.drawBitmap(bmp, null, dst, paint)

        val textW = textPaint.measureText(label)
        val badgeRect = RectF(left + 16f, top + 16f, left + 16f + textW + 32f, top + 64f)
        canvas.drawRoundRect(badgeRect, 24f, 24f, badgePaint)
        canvas.drawText(label, left + 32f, top + 49f, textPaint)
    }
    return out
}
