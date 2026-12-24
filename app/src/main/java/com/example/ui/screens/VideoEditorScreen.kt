package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.video.VideoCapabilityProbe
import com.example.data.video.VideoExportEngine
import com.example.data.video.VideoExportStatus
import com.example.data.video.VideoMetadataHelper
import com.example.data.video.VoiceRecorderHelper
import com.example.domain.lut.CubeLut
import com.example.domain.model.LutItem
import com.example.domain.video.AudioTrackKind
import com.example.domain.video.TextTemplatePreset
import com.example.domain.video.VideoEditTab
import com.example.domain.video.VideoExportConfig
import com.example.domain.video.VisualOverlayKind
import com.example.domain.video.formatMsToTime
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBlueSoft
import com.example.ui.theme.LabEmerald
import com.example.ui.video.AutoSubtitleConsentDialog
import com.example.ui.video.TextInputDialog
import com.example.ui.video.TtsComposerDialog
import com.example.ui.video.VideoActiveToolDrawer
import com.example.ui.video.VideoEditorController
import com.example.ui.video.VideoExportBottomSheet
import com.example.ui.video.VideoPreviewStage
import com.example.ui.video.VideoTimelinePanel
import kotlinx.coroutines.launch

/**
 * Full CapCut-class LutStudio Video Editor.
 * Top-to-bottom layout:
 * 1. Top Bar (Back, Resolution/FPS pill, Export)
 * 2. Live Media3 ExoPlayer Preview Stage
 * 3. Playback, Time, Undo/Redo, Before/After & Snap Control Bar
 * 4. Multi-Track Timeline (Video, Overlay/PiP, Text/Subtitle, Audio Waveform, Beat Markers)
 * 5. Contextual Tool Drawer (collapsible)
 * 6. 10-tab Bottom Navigation Bar
 */
@Composable
fun VideoEditorScreen(
    allLuts: List<LutItem>,
    pickedVideoUri: Uri?,
    isIndonesian: Boolean,
    lutProvider: suspend (LutItem) -> CubeLut,
    onVideoPicked: (Uri) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember { VideoEditorController(context.applicationContext, scope) }
    val exportEngine = remember { VideoExportEngine(context.applicationContext) }
    val capabilities = remember { VideoCapabilityProbe.probe() }
    val recorder = remember { VoiceRecorderHelper() }

    val project by controller.state.collectAsState()
    val canUndo by controller.canUndo.collectAsState()
    val canRedo by controller.canRedo.collectAsState()
    val statusMsg by controller.statusMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var playheadMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var showOriginal by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(VideoEditTab.EDIT) }
    var drawerOpen by remember { mutableStateOf(false) }
    var activeCube by remember { mutableStateOf<CubeLut?>(null) }

    var exportConfig by remember { mutableStateOf(VideoExportConfig()) }
    var showExportSheet by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf<VideoExportStatus>(VideoExportStatus.Idle) }

    var isRecordingVoice by remember { mutableStateOf(false) }
    var showSubtitleConsent by remember { mutableStateOf(false) }
    var showTtsDialog by remember { mutableStateOf(false) }
    var pendingTextTemplate by remember { mutableStateOf<TextTemplatePreset?>(null) }

    val clipThumbnails = remember { mutableStateMapOf<String, List<Bitmap>>() }

    LaunchedEffect(pickedVideoUri) {
        controller.ensureInitialVideo(pickedVideoUri)
    }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            controller.clearMessage()
        }
    }

    // Load active LUT cube off main thread
    LaunchedEffect(project.selectedLutId, allLuts.size) {
        val lutId = project.selectedLutId
        val item = allLuts.find { it.id == lutId }
        activeCube = if (item != null) runCatching { lutProvider(item) }.getOrNull() else null
    }

    // Extract filmstrip thumbnails for newly added video clips
    LaunchedEffect(project.clips.map { it.uriString }.distinct()) {
        project.clips.distinctBy { it.uriString }.forEach { clip ->
            if (!clipThumbnails.containsKey(clip.uriString) && clip.uriString.isNotBlank()) {
                val thumbs = VideoMetadataHelper.extractThumbnails(
                    context = context,
                    uri = Uri.parse(clip.uriString),
                    durationMs = clip.sourceDurationMs,
                    count = if (project.proxyModeEnabled) 6 else 10,
                    targetHeightPx = 96
                )
                clipThumbnails[clip.uriString] = thumbs
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stop()
            exportEngine.cancel()
        }
    }

    // Pickers (zero broad storage permissions — Android Photo Picker & SAF)
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            onVideoPicked(uri)
            controller.addVideoClipFromUri(uri)
        }
    }
    val pipPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) controller.addImageOrPipOverlay(uri, VisualOverlayKind.PIP, playheadMs)
    }
    val pngPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) controller.addImageOrPipOverlay(uri, VisualOverlayKind.PNG, playheadMs)
    }
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) controller.addLocalAudio(uri, playheadMs)
    }

    val startVoiceRecord = {
        val f = recorder.start(context)
        if (f != null) {
            isRecordingVoice = true
            controller.notify(if (isIndonesian) "Merekam suara..." else "Recording voiceover...")
        } else {
            controller.notify(if (isIndonesian) "Gagal memulai mikrofon." else "Could not start microphone.")
        }
    }

    val startAutoSubtitle = {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    controller.notify(if (isIndonesian) "Bicara sekarang untuk subtitle..." else "Speak now for auto caption...")
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    runCatching { sr.destroy() }
                    controller.notify(if (isIndonesian) "Tidak ada suara terdeteksi." else "No speech detected.")
                }
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val caption = matches?.firstOrNull()
                    if (!caption.isNullOrBlank()) {
                        controller.addTextOverlay(caption, TextTemplatePreset.SUBTITLE_BOX, playheadMs, isSubtitle = true)
                    }
                    runCatching { sr.destroy() }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isIndonesian) "id-ID" else "en-US")
            }
            sr.startListening(intent)
        } else {
            controller.notify(if (isIndonesian) "Layanan SpeechRecognizer tidak tersedia di perangkat ini." else "SpeechRecognizer unavailable on this device.")
        }
    }

    val micPermForVoice = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startVoiceRecord()
        else controller.notify(if (isIndonesian) "Izin mikrofon diperlukan untuk merekam suara." else "Microphone permission required.")
    }

    val micPermForSubtitle = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startAutoSubtitle()
        else controller.notify(if (isIndonesian) "Izin mikrofon diperlukan untuk subtitle otomatis." else "Microphone permission required.")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B16))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. TOP BAR: Back, Resolution pill, Export
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("video_editor_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }

                Surface(
                    onClick = { showExportSheet = true },
                    shape = CircleShape,
                    color = Color(0xFF151E34),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("video_resolution_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${exportConfig.resolution.label} · ${exportConfig.fps}fps",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = project.aspectRatio.label,
                            color = LabBlueSoft,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Surface(
                    onClick = { showExportSheet = true },
                    shape = CircleShape,
                    color = LabBlue,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("video_export_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Publish, contentDescription = "Export", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isIndonesian) "Ekspor" else "Export",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 2. PREVIEW STAGE
            VideoPreviewStage(
                project = project,
                activeLut = activeCube,
                playheadMs = playheadMs,
                isPlaying = isPlaying,
                showOriginal = showOriginal,
                isIndonesian = isIndonesian,
                onPlayheadTick = { playheadMs = it },
                onTogglePlay = { isPlaying = !isPlaying },
                onPickVideo = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                onMoveTrackingTarget = { x, y ->
                    controller.updateSelectedClip { it.copy(trackingTargetX = x, trackingTargetY = y) }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (drawerOpen) 0.38f else 0.56f)
            )

            // 3. PLAYBACK & TIME CONTROL BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0D1426))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { controller.undo() }, enabled = canUndo) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.28f))
                    }
                    IconButton(onClick = { controller.redo() }, enabled = canRedo) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.28f))
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { isPlaying = !isPlaying },
                        shape = CircleShape,
                        color = LabBlue,
                        modifier = Modifier.size(48.dp).testTag("video_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White
                            )
                        }
                    }
                    Text(
                        text = "${formatMsToTime(playheadMs)} / ${formatMsToTime(project.totalDurationMs)}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showOriginal = !showOriginal }) {
                        Icon(
                            Icons.Rounded.Compare,
                            contentDescription = "Before/After",
                            tint = if (showOriginal) LabBlueSoft else Color.White.copy(alpha = 0.78f)
                        )
                    }
                    IconButton(onClick = { controller.toggleSnap() }) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Snap",
                            tint = if (project.snapEnabled) LabEmerald else Color.White.copy(alpha = 0.45f)
                        )
                    }
                }
            }

            // 4. MULTI-TRACK TIMELINE
            VideoTimelinePanel(
                project = project,
                playheadMs = playheadMs,
                clipThumbnails = clipThumbnails,
                isPlaying = isPlaying,
                isIndonesian = isIndonesian,
                onSeek = { playheadMs = it },
                onSelectClip = { controller.selectClip(it) },
                onTrimClip = { id, ds, de -> controller.trimClipByDelta(id, ds, de) },
                onSelectOverlay = {
                    controller.selectOverlay(it)
                    activeTab = VideoEditTab.OVERLAY
                    drawerOpen = true
                },
                onSelectText = {
                    controller.selectText(it)
                    activeTab = VideoEditTab.TEXT
                    drawerOpen = true
                },
                onSelectAudio = {
                    controller.selectAudio(it)
                    activeTab = VideoEditTab.AUDIO
                    drawerOpen = true
                },
                onAddClipClick = {
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                },
                onOpenTransitionTab = { clipId ->
                    controller.selectClip(clipId)
                    activeTab = VideoEditTab.TRANSITION
                    drawerOpen = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (drawerOpen) 136.dp else 174.dp)
            )

            // 5. CONTEXTUAL TOOL DRAWER (collapsible)
            AnimatedVisibility(visible = drawerOpen) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF141D33))
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isIndonesian) activeTab.labelId else activeTab.labelEn,
                            color = LabBlueSoft,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { drawerOpen = false }) {
                            Icon(Icons.Rounded.ExpandMore, contentDescription = "Close Panel", tint = Color.White)
                        }
                    }
                    VideoActiveToolDrawer(
                        tab = activeTab,
                        project = project,
                        playheadMs = playheadMs,
                        allLuts = allLuts,
                        isRecordingVoice = isRecordingVoice,
                        isIndonesian = isIndonesian,
                        onSplit = { controller.splitClipAtPlayhead(playheadMs) },
                        onDuplicate = { controller.duplicateSelectedClip() },
                        onMerge = { controller.mergeSelectedWithNext() },
                        onDeleteClip = { controller.deleteSelectedClip() },
                        onMoveClip = { controller.moveSelectedClip(it) },
                        onFreezeFrame = { controller.addFreezeFrameAtPlayhead(playheadMs) },
                        onAutoCut = { controller.runAutoCutOnSelected() },
                        onUpdateClip = { rec, fn -> controller.updateSelectedClip(rec, fn) },
                        onToggleKeyframe = { prop -> controller.toggleKeyframeOnSelectedClip(prop, playheadMs) },
                        onPickMusic = { musicPicker.launch(arrayOf("audio/*")) },
                        onAddSfx = { preset -> controller.addSfx(preset, playheadMs) },
                        onToggleVoiceRecord = {
                            if (isRecordingVoice) {
                                val file = recorder.stop()
                                isRecordingVoice = false
                                if (file != null) {
                                    controller.addRecordedAudioFile(file, playheadMs, if (isIndonesian) "Rekaman Suara" else "Voiceover", AudioTrackKind.VOICE)
                                }
                            } else {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (granted) startVoiceRecord() else micPermForVoice.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onExtractAudio = { controller.extractAudioFromSelectedClip() },
                        onAddBeat = { controller.addBeatMarker(playheadMs) },
                        onAutoBeat = { controller.autoDetectBeats() },
                        onUpdateAudio = { controller.updateSelectedAudio(it) },
                        onDeleteAudio = { controller.deleteSelectedAudio() },
                        onAddText = { tpl -> pendingTextTemplate = tpl },
                        onOpenAutoSubtitle = { showSubtitleConsent = true },
                        onOpenTtsDialog = { showTtsDialog = true },
                        onUpdateText = { controller.updateSelectedText(it) },
                        onDeleteText = { controller.deleteSelectedText() },
                        onPickPip = { pipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                        onPickPngElement = { pngPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onAddSticker = { st -> controller.addSticker(st, isIndonesian, playheadMs) },
                        onUpdateOverlay = { controller.updateSelectedOverlay(it) },
                        onDeleteOverlay = { controller.deleteSelectedOverlay() },
                        onSelectLut = { id -> controller.setLut(id) },
                        onLutIntensity = { v -> controller.setLut(project.selectedLutId, v) },
                        onSkinGuard = { v -> controller.setSkinToneProtection(v) },
                        onOpenColorMatch = {
                            controller.notify(if (isIndonesian) "Pilih LUT atau gunakan Color Match di tab Edit Foto untuk referensi warna." else "Select a LUT or use Color Match in Photo Editor for reference tones.")
                        },
                        onUpdateAdjustments = { controller.updateAdjustments(it) },
                        onSetFormat = { controller.setFormat(it) },
                        onSetBackground = { m, c -> controller.setBackground(m, c) },
                        onSetFrame = { controller.setFrameStyle(it) },
                        onApplyTemplate = { controller.applyTemplate(it, isIndonesian) },
                        onToggleProxy = { controller.toggleProxyMode() },
                        modifier = Modifier.height(176.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 0.8.dp, color = Color(0x1EFFFFFF))

            // 6. 10-TAB BOTTOM NAVIGATION BAR
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0F1F))
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(vertical = 6.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(VideoEditTab.entries, key = { it.name }) { tab ->
                    val selected = tab == activeTab && drawerOpen
                    Column(
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) LabBlue.copy(alpha = 0.24f) else Color.Transparent)
                            .clickable(role = Role.Tab) {
                                if (activeTab == tab && drawerOpen) {
                                    drawerOpen = false
                                } else {
                                    activeTab = tab
                                    drawerOpen = true
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("video_tab_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = if (isIndonesian) tab.labelId else tab.labelEn,
                            tint = if (selected) LabBlueSoft else Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isIndonesian) tab.labelId else tab.labelEn,
                            color = if (selected) LabBlueSoft else Color.White.copy(alpha = 0.82f),
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 60.dp)
        )
    }

    // Dialogs & Sheets
    if (showExportSheet) {
        VideoExportBottomSheet(
            config = exportConfig,
            capabilities = capabilities,
            durationMs = project.totalDurationMs,
            status = exportStatus,
            isIndonesian = isIndonesian,
            onConfigChange = { exportConfig = it },
            onStartExport = {
                isPlaying = false
                exportEngine.exportProject(project, exportConfig, activeCube) { st ->
                    exportStatus = st
                }
            },
            onCancelExport = {
                exportEngine.cancel()
                exportStatus = VideoExportStatus.Cancelled
            },
            onShareFile = { file ->
                scope.launch {
                    exportEngine.shareExportedVideo(file, if (isIndonesian) "Bagikan Video" else "Share Video")
                }
            },
            onDismiss = {
                if (exportStatus !is VideoExportStatus.Running) {
                    showExportSheet = false
                    if (exportStatus is VideoExportStatus.Completed || exportStatus is VideoExportStatus.Failed) {
                        exportStatus = VideoExportStatus.Idle
                    }
                }
            }
        )
    }

    if (showSubtitleConsent) {
        AutoSubtitleConsentDialog(
            isIndonesian = isIndonesian,
            onDismiss = { showSubtitleConsent = false },
            onAgreeAndStart = {
                showSubtitleConsent = false
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (granted) startAutoSubtitle() else micPermForSubtitle.launch(Manifest.permission.RECORD_AUDIO)
            }
        )
    }

    if (showTtsDialog) {
        TtsComposerDialog(
            isIndonesian = isIndonesian,
            onDismiss = { showTtsDialog = false },
            onGenerate = { text ->
                showTtsDialog = false
                controller.synthesizeTts(text, playheadMs, isIndonesian)
            }
        )
    }

    pendingTextTemplate?.let { tpl ->
        TextInputDialog(
            initial = if (isIndonesian) "Judul Video" else "Video Title",
            isIndonesian = isIndonesian,
            onDismiss = { pendingTextTemplate = null },
            onConfirm = { txt ->
                controller.addTextOverlay(txt, tpl, playheadMs)
                pendingTextTemplate = null
            }
        )
    }
}
