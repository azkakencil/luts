package com.example.ui.components

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.editor.ColorAdjustmentEngine
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.lut.CubeLut
import com.example.domain.model.LutCategory
import com.example.domain.model.LutItem
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LocalIsDarkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * In-memory LRU thumbnail cache for Film Strip Preview so scrolling back and forth
 * stays silky-smooth without re-grading the same photo/LUT frame.
 */
object FilmStripCache {
    private const val MAX_ENTRIES = 64
    private val cache = object : LruCache<String, Bitmap>(MAX_ENTRIES) {}

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bmp: Bitmap) {
        if (!bmp.isRecycled) cache.put(key, bmp)
    }
    fun clear() = cache.evictAll()
}

/**
 * Section 3.5 — Film Strip Preview:
 * Horizontal film-roll strip of the user's actual active photo graded with each LUT.
 * Supports category filter chips, cached progressive rendering, tap to apply,
 * and long-press to inspect LUT Detail.
 */
@Composable
fun FilmStripPreview(
    sourceBitmap: Bitmap?,
    sourceKey: String,
    allLuts: List<LutItem>,
    selectedLutIds: List<String>,
    selectedCategory: LutCategory?,
    isIndonesian: Boolean,
    intensity: Float,
    lutProvider: suspend (LutItem) -> CubeLut,
    onCategorySelect: (LutCategory?) -> Unit,
    onApplyLut: (LutItem) -> Unit,
    onInspectLut: (LutItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkMode.current
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    val accentBg = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val accentFg = if (isDark) LabBlack else Color.White
    val stripBg = if (isDark) Color(0xFF0B0E14) else Color(0xFF171A21)
    val sprocketColor = if (isDark) Color(0xFF1E2430) else Color(0xFF2D3340)
    val chipIdleBg = if (isDark) Color(0xFF232938) else Color(0xFFEDF0F5)

    // Downscale once for snappy film-strip thumbnail rendering (max edge 180px).
    val miniSource = remember(sourceBitmap, sourceKey) {
        val src = sourceBitmap ?: return@remember null
        if (src.isRecycled) return@remember null
        val maxEdge = 168
        val longEdge = maxOf(src.width, src.height)
        if (longEdge <= maxEdge) src
        else {
            val scale = maxEdge.toFloat() / longEdge.toFloat()
            val nw = (src.width * scale).toInt().coerceAtLeast(1)
            val nh = (src.height * scale).toInt().coerceAtLeast(1)
            runCatching { Bitmap.createScaledBitmap(src, nw, nh, true) }.getOrNull() ?: src
        }
    }

    val filteredLuts = remember(allLuts, selectedCategory) {
        if (selectedCategory == null) allLuts
        else allLuts.filter { it.category == selectedCategory }
    }
    val availableCategories = remember(allLuts) {
        allLuts.map { it.category }.distinct().sortedBy { it.name }
    }
    val intensityBucket = ((intensity / 10f).toInt() * 10).coerceIn(0, 100)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Compact Category filter row above the film strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                val sel = selectedCategory == null
                Surface(
                    onClick = { onCategorySelect(null) },
                    shape = CircleShape,
                    color = if (sel) accentBg else chipIdleBg,
                    modifier = Modifier.minimumInteractiveComponentSize().heightIn(min = 34.dp).testTag("filmstrip_cat_all")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isIndonesian) "Semua (${allLuts.size})" else "All (${allLuts.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (sel) accentFg else inkPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
            items(availableCategories, key = { it.name }) { cat ->
                val sel = selectedCategory == cat
                Surface(
                    onClick = { onCategorySelect(if (sel) null else cat) },
                    shape = CircleShape,
                    color = if (sel) accentBg else chipIdleBg,
                    modifier = Modifier.minimumInteractiveComponentSize().heightIn(min = 34.dp).testTag("filmstrip_cat_${cat.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.label(isIndonesian),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (sel) accentFg else inkPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Cinema Film-Roll Container with sprocket perforations top & bottom
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(stripBg)
                .padding(vertical = 5.dp)
        ) {
            SprocketRow(color = sprocketColor)
            Spacer(Modifier.height(4.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredLuts, key = { it.id }) { lut ->
                    val isSelected = lut.id in selectedLutIds
                    FilmStripFrame(
                        lut = lut,
                        miniSource = miniSource,
                        cacheKey = "${sourceKey}_${lut.id}_v${lut.version}_i$intensityBucket",
                        intensity = intensityBucket / 100f,
                        isSelected = isSelected,
                        lutProvider = lutProvider,
                        onClick = { onApplyLut(lut) },
                        onLongClick = { onInspectLut(lut) }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            SprocketRow(color = sprocketColor)
        }
    }
}

@Composable
private fun SprocketRow(color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        repeat(14) {
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(color)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilmStripFrame(
    lut: LutItem,
    miniSource: Bitmap?,
    cacheKey: String,
    intensity: Float,
    isSelected: Boolean,
    lutProvider: suspend (LutItem) -> CubeLut,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    var thumb by remember(cacheKey) { mutableStateOf(FilmStripCache.get(cacheKey)) }

    LaunchedEffect(cacheKey, miniSource) {
        if (thumb != null) return@LaunchedEffect
        val src = miniSource ?: return@LaunchedEffect
        if (src.isRecycled) return@LaunchedEffect
        val rendered = withContext(Dispatchers.Default) {
            if (src.isRecycled) return@withContext null
            runCatching {
                val cube = lutProvider(lut)
                ColorAdjustmentEngine.renderPhoto(
                    source = src,
                    lut = cube,
                    lutIntensity = intensity,
                    adjustments = PhotoAdjustments()
                )
            }.getOrNull()
        }
        if (rendered != null) {
            FilmStripCache.put(cacheKey, rendered)
            thumb = rendered
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("filmstrip_item_${lut.id}")
    ) {
        Box(
            modifier = Modifier
                .width(70.dp)
                .height(54.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF252A36))
                .border(
                    width = if (isSelected) 2.dp else 0.75.dp,
                    color = if (isSelected) Color.White else Color(0x33FFFFFF),
                    shape = RoundedCornerShape(6.dp)
                )
        ) {
            val bmp = thumb
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = lut.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(16.dp)
                        .background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = LabBlack,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
            if (lut.isFavorite && !isSelected) {
                Icon(
                    Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = LabCoral,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(12.dp)
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = lut.name,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isSelected) Color.White else Color(0xFFC4CCD9),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
