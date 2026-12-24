package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.preview.LutPreviewEngine
import com.example.domain.lut.CubeLut
import com.example.domain.model.DownloadStatus
import com.example.domain.model.InputProfile
import com.example.domain.model.LutItem
import com.example.ui.strings.LutStrings
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBlueShadow
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabSurfaceSubtle
import com.example.ui.theme.LabViolet
import com.example.ui.theme.LocalIsDarkMode

@Composable
fun LutPreviewThumbnail(
    item: LutItem,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend () -> CubeLut,
    modifier: Modifier = Modifier,
    intensity: Int = item.recommendedIntensity
) {
    var bitmap by remember(item.id, item.version, item.previewSample, intensity) {
        mutableStateOf<Bitmap?>(null)
    }

    LaunchedEffect(item.id, item.version, item.previewSample, intensity) {
        if (item.customPreviewUri.isNullOrBlank()) {
            bitmap = previewEngine.getOrRenderPreview(
                lutId = item.id,
                version = item.version,
                scene = item.previewSample,
                intensity = intensity,
                lutProvider = lutProvider,
                maxWidth = 480
            )
        }
    }

    val isDark = LocalIsDarkMode.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color(0xFF232938) else LabSurfaceSubtle)
    ) {
        if (!item.customPreviewUri.isNullOrBlank()) {
            AsyncImage(
                model = item.customPreviewUri,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            ShimmerSkeleton(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(16.dp))
        }
    }
}

@Composable
fun LutGridCard(
    item: LutItem,
    strings: LutStrings,
    isIndonesian: Boolean,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend () -> CubeLut,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkMode.current
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    SpringPressable(
        onClick = onClick,
        modifier = modifier.testTag("lut_card_${item.id}")
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (isDark) 4.dp else 8.dp,
                    shape = RoundedCornerShape(20.dp),
                    ambientColor = if (isDark) Color(0x40000000) else LabBlueShadow,
                    spotColor = if (isDark) Color(0x40000000) else LabBlueShadow
                ),
            shape = RoundedCornerShape(20.dp),
            color = if (isDark) Color(0xFF171C28) else LabSurface,
            border = BorderStroke(1.dp, if (isDark) Color(0x22FFFFFF) else Color(0x140E1530))
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
                    LutPreviewThumbnail(
                        item = item,
                        previewEngine = previewEngine,
                        lutProvider = lutProvider,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Log badge
                    if (item.inputProfile == InputProfile.LOG) {
                        Surface(
                            shape = CircleShape,
                            color = LabViolet,
                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        ) {
                            Text(
                                text = "LOG",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    LiquidFavoriteButton(
                        isFavorite = item.isFavorite,
                        contentDescription = if (item.isFavorite) strings.favoriteRemove else strings.favoriteAdd,
                        onToggle = onToggleFavorite,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Text(
                    text = "${item.category.label(isIndonesian)} · ${item.gridSize}³",
                    style = MaterialTheme.typography.labelMedium,
                    color = inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(Modifier.height(8.dp))

                // Clear Download button on every card
                CardDownloadButton(
                    status = item.downloadStatus,
                    strings = strings,
                    onDownload = onDownload,
                    onCancel = onCancelDownload,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun CardDownloadButton(
    status: DownloadStatus,
    strings: LutStrings,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkMode.current
    val bgColor = when (status) {
        DownloadStatus.COMPLETED -> LabEmerald.copy(alpha = if (isDark) 0.22f else 0.14f)
        DownloadStatus.FAILED -> LabCoral.copy(alpha = if (isDark) 0.22f else 0.14f)
        else -> if (isDark) Color(0xFFF3F6FC) else LabBlack
    }
    val fgColor = when (status) {
        DownloadStatus.COMPLETED -> if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
        DownloadStatus.FAILED -> if (isDark) Color(0xFFFDA4AF) else Color(0xFFBE123C)
        else -> if (isDark) LabBlack else Color.White
    }
    Surface(
        onClick = {
            when (status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> onCancel()
                else -> onDownload()
            }
        },
        shape = CircleShape,
        color = bgColor,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            when (status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = fgColor,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(strings.cancel, style = MaterialTheme.typography.labelMedium, color = fgColor, maxLines = 1)
                }
                DownloadStatus.COMPLETED -> {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = fgColor, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.downloaded, style = MaterialTheme.typography.labelMedium, color = fgColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                DownloadStatus.FAILED -> {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = fgColor, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.retry, style = MaterialTheme.typography.labelMedium, color = fgColor, maxLines = 1)
                }
                else -> {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = fgColor, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.download, style = MaterialTheme.typography.labelMedium, color = fgColor, maxLines = 1)
                }
            }
        }
    }
}
