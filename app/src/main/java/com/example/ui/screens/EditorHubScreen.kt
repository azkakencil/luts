package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.io.PhotoExportOptions
import com.example.data.preview.LutPreviewEngine
import com.example.data.repository.ReferencePhoto
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.lut.CubeLut
import com.example.domain.model.LutCategory
import com.example.domain.model.LutItem
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabViolet
import com.example.ui.theme.LocalIsDarkMode
import com.example.ui.theme.LocalReduceMotion

enum class EditorHubMode { HUB, PHOTO, VIDEO }

@Composable
fun EditorHubScreen(
    allLuts: List<LutItem>,
    selectedLutIds: List<String>,
    intensity: Float,
    pickedPhotoUri: Uri?,
    pickedVideoUri: Uri?,
    references: List<ReferencePhoto>,
    isIndonesian: Boolean,
    isExporting: Boolean,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend (LutItem) -> CubeLut,
    loadUserBitmap: suspend (Uri, Int) -> Bitmap?,
    loadReferenceBitmap: suspend (ReferencePhoto) -> Bitmap?,
    onPhotoPicked: (Uri) -> Unit,
    onVideoPicked: (Uri) -> Unit,
    onImportLutUri: (Uri) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onApplyLutItem: (LutItem) -> Unit,
    onToggleFavorite: (LutItem) -> Unit,
    onOpenLutDetail: (String) -> Unit,
    onSyncAdjustmentsToVm: (PhotoAdjustments) -> Unit,
    onSaveGeneratedLut: (String, LutCategory, CubeLut) -> Unit,
    onImportReference: (Uri, String, String, List<String>) -> Unit,
    onDeleteReference: (ReferencePhoto) -> Unit,
    onSaveCollage: (Bitmap, List<String>) -> Unit,
    onExportPhoto: (PhotoExportOptions, Boolean, LutItem?) -> Unit,
    onCancelExport: () -> Unit,
    onSaveCustomLut: (String, LutCategory, Int, LutItem?) -> Unit,
    initialMode: EditorHubMode = EditorHubMode.HUB,
    onModeChanged: (EditorHubMode) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    LaunchedEffect(initialMode) {
        if (initialMode != EditorHubMode.HUB) mode = initialMode
    }
    val reduceMotion = LocalReduceMotion.current

    LaunchedEffect(mode) {
        onModeChanged(mode)
    }

    BackHandler(enabled = mode != EditorHubMode.HUB) {
        mode = EditorHubMode.HUB
    }

    AnimatedContent(
        targetState = mode,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(120)) togetherWith fadeOut(tween(100))
            } else {
                (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240))) togetherWith
                    (fadeOut(tween(160)) + scaleOut(targetScale = 0.98f, animationSpec = tween(160)))
            }
        },
        label = "editor_hub_mode",
        modifier = Modifier.fillMaxSize()
    ) { currentMode ->
        when (currentMode) {
            EditorHubMode.HUB -> {
                EditorChoiceHub(
                    isIndonesian = isIndonesian,
                    onSelectPhoto = { mode = EditorHubMode.PHOTO },
                    onSelectVideo = { mode = EditorHubMode.VIDEO },
                    contentPadding = contentPadding
                )
            }

            EditorHubMode.PHOTO -> {
                FullPhotoEditorScreen(
                    allLuts = allLuts,
                    selectedLutIds = selectedLutIds,
                    intensity = intensity,
                    pickedPhotoUri = pickedPhotoUri,
                    references = references,
                    isIndonesian = isIndonesian,
                    isExporting = isExporting,
                    previewEngine = previewEngine,
                    lutProvider = lutProvider,
                    loadUserBitmap = loadUserBitmap,
                    loadReferenceBitmap = loadReferenceBitmap,
                    onPhotoPicked = onPhotoPicked,
                    onImportLutUri = onImportLutUri,
                    onIntensityChange = onIntensityChange,
                    onApplyLutItem = onApplyLutItem,
                    onToggleFavorite = onToggleFavorite,
                    onOpenLutDetail = onOpenLutDetail,
                    onSyncAdjustmentsToVm = onSyncAdjustmentsToVm,
                    onSaveGeneratedLut = onSaveGeneratedLut,
                    onImportReference = onImportReference,
                    onDeleteReference = onDeleteReference,
                    onSaveCollage = onSaveCollage,
                    onExportPhoto = onExportPhoto,
                    onCancelExport = onCancelExport,
                    onSaveCustomLut = onSaveCustomLut,
                    onBack = { mode = EditorHubMode.HUB }
                )
            }

            EditorHubMode.VIDEO -> {
                VideoEditorScreen(
                    allLuts = allLuts,
                    pickedVideoUri = pickedVideoUri,
                    isIndonesian = isIndonesian,
                    lutProvider = lutProvider,
                    onVideoPicked = onVideoPicked,
                    onBack = { mode = EditorHubMode.HUB }
                )
            }
        }
    }
}

@Composable
private fun EditorChoiceHub(
    isIndonesian: Boolean,
    onSelectPhoto: () -> Unit,
    onSelectVideo: () -> Unit,
    contentPadding: PaddingValues
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
    ) {
        val isCompactWidth = maxWidth < 340.dp
        val isWideOrLandscape = maxWidth >= 560.dp
        val hPadding = if (isCompactWidth) 14.dp else 20.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPadding, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (isWideOrLandscape) Arrangement.Center else Arrangement.Top
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 880.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Editor",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (isIndonesian) {
                        "Pilih ruang kerja color grading"
                    } else {
                        "Choose your color grading workspace"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(if (isCompactWidth) 18.dp else 26.dp))

            if (isWideOrLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 880.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    EditorOptionCard(
                        title = if (isIndonesian) "Edit Foto" else "Edit Photo",
                        subtitle = if (isIndonesian) {
                            "11 tab pro: Potong, Cahaya, Warna, Grading, Retouch, Masking, Elemen & LUT"
                        } else {
                            "11 pro tabs: Crop, Light, Color, Grading, Retouch, Masking, Elements & LUT"
                        },
                        imageRes = R.drawable.img_sample_portrait,
                        icon = Icons.Rounded.Image,
                        accent = LabBlue,
                        cardHeight = 260.dp,
                        onClick = onSelectPhoto,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_card_photo")
                    )
                    EditorOptionCard(
                        title = "Edit Video",
                        subtitle = if (isIndonesian) {
                            "Timeline multi-track, audio, teks, efek, keyframe, LUT & ekspor 4K"
                        } else {
                            "Multi-track timeline, audio, text, effects, keyframes, LUT & 4K export"
                        },
                        imageRes = R.drawable.img_sample_night,
                        icon = Icons.Rounded.Videocam,
                        accent = LabViolet,
                        cardHeight = 260.dp,
                        onClick = onSelectVideo,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_card_video")
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val cardH = if (isCompactWidth) 204.dp else 232.dp
                    EditorOptionCard(
                        title = if (isIndonesian) "Edit Foto" else "Edit Photo",
                        subtitle = if (isIndonesian) {
                            "11 tab pro: Potong, Cahaya, Warna, Grading, Retouch, Masking, Elemen & LUT"
                        } else {
                            "11 pro tabs: Crop, Light, Color, Grading, Retouch, Masking, Elements & LUT"
                        },
                        imageRes = R.drawable.img_sample_portrait,
                        icon = Icons.Rounded.Image,
                        accent = LabBlue,
                        cardHeight = cardH,
                        onClick = onSelectPhoto,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_card_photo")
                    )
                    EditorOptionCard(
                        title = "Edit Video",
                        subtitle = if (isIndonesian) {
                            "Timeline multi-track, audio, teks, efek, keyframe, LUT & ekspor 4K"
                        } else {
                            "Multi-track timeline, audio, text, effects, keyframes, LUT & 4K export"
                        },
                        imageRes = R.drawable.img_sample_night,
                        icon = Icons.Rounded.Videocam,
                        accent = LabViolet,
                        cardHeight = cardH,
                        onClick = onSelectVideo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_card_video")
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorOptionCard(
    title: String,
    subtitle: String,
    imageRes: Int,
    icon: ImageVector,
    accent: Color,
    cardHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkMode.current
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .height(cardHeight)
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = accent.copy(alpha = 0.22f),
                spotColor = accent.copy(alpha = 0.20f)
            )
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.08f),
                            Color.Black.copy(alpha = 0.34f),
                            Color.Black.copy(alpha = 0.80f)
                        )
                    )
                )
        )

        Surface(
            shape = CircleShape,
            color = if (isDark) Color(0xCC151B27) else Color(0xECFFFFFF),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.75f)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = CircleShape,
                color = accent,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
