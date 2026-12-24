package com.example.ui.video

import android.content.Context
import android.net.Uri
import com.example.data.video.SfxPreset
import com.example.data.video.VideoAudioToolbox
import com.example.data.video.VideoMetadataHelper
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.video.AudioTrackItem
import com.example.domain.video.AudioTrackKind
import com.example.domain.video.CanvasBackgroundMode
import com.example.domain.video.KeyframeTrackProperty
import com.example.domain.video.OriginalStickerPreset
import com.example.domain.video.OverlayBlendMode
import com.example.domain.video.OverlayMaskShape
import com.example.domain.video.TextAnimationStyle
import com.example.domain.video.TextOverlayItem
import com.example.domain.video.TextTemplatePreset
import com.example.domain.video.VideoAspectRatio
import com.example.domain.video.VideoBeatMarker
import com.example.domain.video.VideoClip
import com.example.domain.video.VideoEffectType
import com.example.domain.video.VideoFontOption
import com.example.domain.video.VideoFrameStyle
import com.example.domain.video.VideoProjectState
import com.example.domain.video.VideoProjectTemplate
import com.example.domain.video.VideoSpeedCurve
import com.example.domain.video.VideoTransitionType
import com.example.domain.video.VisualOverlayItem
import com.example.domain.video.VisualOverlayKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Self-contained Video Editor state controller with Undo/Redo stack (40 snapshots),
 * debounced JSON auto-save draft persistence, and complete multi-track editing actions.
 */
class VideoEditorController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val draftFile = File(context.filesDir, "lutstudio_video_draft.json")
    private val _state = MutableStateFlow(VideoProjectState())
    val state: StateFlow<VideoProjectState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<VideoProjectState>()
    private val redoStack = ArrayDeque<VideoProjectState>()
    private var saveJob: Job? = null

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _draftSavedLabel = MutableStateFlow<String?>(null)
    val draftSavedLabel: StateFlow<String?> = _draftSavedLabel.asStateFlow()

    init {
        loadDraftIfAvailable()
    }

    private fun loadDraftIfAvailable() {
        scope.launch(Dispatchers.IO) {
            if (!draftFile.exists()) return@launch
            val parsed = runCatching { VideoProjectState.fromJson(draftFile.readText()) }.getOrNull()
            if (parsed != null && parsed.clips.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    _state.value = parsed
                }
            }
        }
    }

    private fun scheduleAutoSave() {
        saveJob?.cancel()
        saveJob = scope.launch(Dispatchers.IO) {
            delay(550L)
            runCatching {
                draftFile.writeText(_state.value.toJson())
                _draftSavedLabel.value = "Draft"
            }
        }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun notify(msg: String) {
        _statusMessage.value = msg
    }

    private fun commit(recordUndo: Boolean = true, transform: (VideoProjectState) -> VideoProjectState) {
        val prev = _state.value
        val next = transform(prev)
        if (next == prev) return
        if (recordUndo) {
            undoStack.addLast(prev)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
            syncHistoryFlags()
        }
        _state.value = next
        scheduleAutoSave()
    }

    private fun syncHistoryFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_state.value)
        _state.value = prev
        syncHistoryFlags()
        scheduleAutoSave()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_state.value)
        _state.value = next
        syncHistoryFlags()
        scheduleAutoSave()
    }

    fun selectClip(clipId: String) = commit(recordUndo = false) {
        it.copy(selectedClipId = clipId, selectedTextId = null, selectedOverlayId = null, selectedAudioId = null)
    }

    fun selectText(textId: String) = commit(recordUndo = false) {
        it.copy(selectedTextId = textId, selectedOverlayId = null, selectedAudioId = null)
    }

    fun selectOverlay(overlayId: String) = commit(recordUndo = false) {
        it.copy(selectedOverlayId = overlayId, selectedTextId = null, selectedAudioId = null)
    }

    fun selectAudio(audioId: String) = commit(recordUndo = false) {
        it.copy(selectedAudioId = audioId, selectedTextId = null, selectedOverlayId = null)
    }

    fun toggleSnap() = commit(recordUndo = false) { it.copy(snapEnabled = !it.snapEnabled) }

    fun toggleProxyMode() = commit(recordUndo = false) { it.copy(proxyModeEnabled = !it.proxyModeEnabled) }

    fun addVideoClipFromUri(uri: Uri) {
        scope.launch {
            val meta = VideoMetadataHelper.readMeta(context, uri)
            val clip = VideoClip(
                uriString = uri.toString(),
                label = meta.displayName,
                sourceDurationMs = meta.durationMs,
                trimStartMs = 0L,
                trimEndMs = meta.durationMs
            )
            commit {
                it.copy(
                    clips = it.clips + clip,
                    selectedClipId = clip.id
                )
            }
        }
    }

    fun ensureInitialVideo(uri: Uri?) {
        if (uri == null) return
        if (_state.value.clips.isEmpty()) {
            addVideoClipFromUri(uri)
        }
    }

    fun clearProject() = commit {
        VideoProjectState()
    }

    fun splitClipAtPlayhead(playheadMs: Long) {
        val st = _state.value
        val hit = st.clipAtTime(playheadMs) ?: return
        val (idx, clip, clipStart) = hit
        val localOffset = (playheadMs - clipStart).coerceAtLeast(0L)
        if (localOffset < 250L || localOffset > clip.timelineDurationMs - 250L) {
            notify("Geser playhead ke tengah klip untuk memotong.")
            return
        }
        val effectiveSpeed = (clip.speed * clip.speedCurve.averageMultiplier).coerceIn(0.25f, 4f)
        val splitSourceMs = (clip.trimStartMs + (localOffset * effectiveSpeed).toLong())
            .coerceIn(clip.trimStartMs + 200L, clip.trimEndMs - 200L)
        val first = clip.copy(trimEndMs = splitSourceMs)
        val second = clip.copy(
            id = UUID.randomUUID().toString(),
            label = "${clip.label} (2)",
            trimStartMs = splitSourceMs
        )
        val mutable = st.clips.toMutableList()
        mutable.removeAt(idx)
        mutable.add(idx, first)
        mutable.add(idx + 1, second)
        commit { it.copy(clips = mutable, selectedClipId = second.id) }
    }

    fun duplicateSelectedClip() {
        val st = _state.value
        val idx = st.clips.indexOfFirst { it.id == st.selectedClipId }.takeIf { it >= 0 } ?: return
        val copy = st.clips[idx].copy(id = UUID.randomUUID().toString(), label = "${st.clips[idx].label} copy")
        val mutable = st.clips.toMutableList().apply { add(idx + 1, copy) }
        commit { it.copy(clips = mutable, selectedClipId = copy.id) }
    }

    fun mergeSelectedWithNext() {
        val st = _state.value
        val idx = st.clips.indexOfFirst { it.id == st.selectedClipId }.takeIf { it >= 0 } ?: return
        if (idx >= st.clips.lastIndex) {
            notify("Pilih klip yang punya klip berikutnya untuk digabung.")
            return
        }
        val cur = st.clips[idx]
        val next = st.clips[idx + 1]
        val merged = if (cur.uriString == next.uriString) {
            cur.copy(trimStartMs = minOf(cur.trimStartMs, next.trimStartMs), trimEndMs = maxOf(cur.trimEndMs, next.trimEndMs))
        } else {
            cur.copy(transitionOut = VideoTransitionType.FADE)
        }
        val mutable = st.clips.toMutableList()
        mutable.removeAt(idx + 1)
        mutable[idx] = merged
        commit { it.copy(clips = mutable, selectedClipId = merged.id) }
    }

    fun deleteSelectedClip() {
        val st = _state.value
        val id = st.selectedClipId ?: return
        val remaining = st.clips.filterNot { it.id == id }
        commit { it.copy(clips = remaining, selectedClipId = remaining.firstOrNull()?.id) }
    }

    fun moveSelectedClip(delta: Int) {
        val st = _state.value
        val idx = st.clips.indexOfFirst { it.id == st.selectedClipId }.takeIf { it >= 0 } ?: return
        val target = (idx + delta).coerceIn(0, st.clips.lastIndex)
        if (target == idx) return
        val mutable = st.clips.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        commit { it.copy(clips = mutable) }
    }

    fun updateSelectedClip(recordUndo: Boolean = true, transform: (VideoClip) -> VideoClip) {
        val id = _state.value.selectedClipId ?: _state.value.clips.firstOrNull()?.id ?: return
        commit(recordUndo = recordUndo) { st ->
            st.copy(clips = st.clips.map { if (it.id == id) transform(it) else it })
        }
    }

    fun trimClipByDelta(clipId: String, startDeltaMs: Long, endDeltaMs: Long) {
        commit(recordUndo = false) { st ->
            st.copy(
                clips = st.clips.map { c ->
                    if (c.id != clipId) c else {
                        val ns = (c.trimStartMs + startDeltaMs).coerceIn(0L, c.trimEndMs - 300L)
                        val ne = (c.trimEndMs + endDeltaMs).coerceIn(ns + 300L, c.sourceDurationMs)
                        c.copy(trimStartMs = ns, trimEndMs = ne)
                    }
                }
            )
        }
    }

    fun addFreezeFrameAtPlayhead(playheadMs: Long) {
        val st = _state.value
        val hit = st.clipAtTime(playheadMs) ?: return
        val (idx, clip, clipStart) = hit
        val localSourceMs = clip.trimStartMs + ((playheadMs - clipStart) * clip.speed).toLong()
        scope.launch {
            val file = VideoMetadataHelper.captureFreezeFrame(context, Uri.parse(clip.uriString), localSourceMs)
            val freezeClip = VideoClip(
                uriString = clip.uriString,
                label = "Freeze Frame",
                sourceDurationMs = 2000L,
                trimStartMs = 0L,
                trimEndMs = 2000L,
                isFreezeFrame = true,
                freezeImagePath = file?.absolutePath
            )
            val mutable = _state.value.clips.toMutableList().apply { add((idx + 1).coerceAtMost(size), freezeClip) }
            commit { it.copy(clips = mutable, selectedClipId = freezeClip.id) }
            notify("Freeze frame ditambahkan (2.0 detik).")
        }
    }

    fun runAutoCutOnSelected() {
        val clip = _state.value.selectedClip() ?: return
        scope.launch {
            val cuts = VideoMetadataHelper.detectAutoCutPoints(context, Uri.parse(clip.uriString), clip.trimmedSourceDurationMs)
            if (cuts.isEmpty()) {
                notify("Tidak ada potongan otomatis yang terdeteksi.")
                return@launch
            }
            val absoluteCuts = cuts.map { (clip.trimStartMs + it).coerceIn(clip.trimStartMs + 300L, clip.trimEndMs - 300L) }
                .distinct().sorted()
            val segments = mutableListOf<VideoClip>()
            var start = clip.trimStartMs
            var n = 1
            for (cut in absoluteCuts) {
                segments.add(clip.copy(id = UUID.randomUUID().toString(), label = "${clip.label} #$n", trimStartMs = start, trimEndMs = cut))
                start = cut
                n++
            }
            segments.add(clip.copy(id = UUID.randomUUID().toString(), label = "${clip.label} #$n", trimStartMs = start, trimEndMs = clip.trimEndMs))
            val st = _state.value
            val idx = st.clips.indexOfFirst { it.id == clip.id }.takeIf { it >= 0 } ?: return@launch
            val mutable = st.clips.toMutableList()
            mutable.removeAt(idx)
            mutable.addAll(idx, segments)
            commit { it.copy(clips = mutable, selectedClipId = segments.first().id) }
            notify("Auto Cut membagi klip menjadi ${segments.size} bagian.")
        }
    }

    fun toggleKeyframeOnSelectedClip(prop: KeyframeTrackProperty, playheadMs: Long) {
        val st = _state.value
        val clip = st.selectedClip() ?: return
        val localMs = (playheadMs - st.clipStartMs(clip.id)).coerceIn(0L, clip.timelineDurationMs)
        val value = when (prop) {
            KeyframeTrackProperty.POS_X -> clip.posX
            KeyframeTrackProperty.POS_Y -> clip.posY
            KeyframeTrackProperty.SCALE -> clip.scale
            KeyframeTrackProperty.ROTATION -> clip.rotationDeg.toFloat()
            KeyframeTrackProperty.OPACITY -> clip.opacity
            KeyframeTrackProperty.VOLUME -> clip.volume
        }
        updateSelectedClip { it.copy(keyframes = it.keyframes.togglePoint(prop, localMs, value)) }
    }

    // --- Audio ---
    fun addLocalAudio(uri: Uri, startMs: Long) {
        scope.launch {
            val dur = VideoAudioToolbox.readAudioDurationMs(context, uri)
            val label = uri.lastPathSegment?.substringAfterLast('/')?.take(20) ?: "Musik"
            val item = AudioTrackItem(
                uriString = uri.toString(),
                label = label,
                kind = AudioTrackKind.MUSIC,
                startMs = startMs,
                durationMs = dur,
                waveformBars = VideoAudioToolbox.buildWaveformBars(label)
            )
            commit { it.copy(audioItems = it.audioItems + item, selectedAudioId = item.id) }
        }
    }

    fun addSfx(preset: SfxPreset, startMs: Long) {
        scope.launch {
            val file = VideoAudioToolbox.synthesizeSfxWav(context, preset)
            val item = AudioTrackItem(
                uriString = Uri.fromFile(file).toString(),
                label = preset.labelEn,
                kind = AudioTrackKind.SFX,
                startMs = startMs,
                durationMs = preset.durationMs,
                waveformBars = VideoAudioToolbox.buildWaveformBars(preset.name, 16)
            )
            commit { it.copy(audioItems = it.audioItems + item, selectedAudioId = item.id) }
        }
    }

    fun addRecordedAudioFile(file: File, startMs: Long, label: String, kind: AudioTrackKind) {
        scope.launch {
            val dur = VideoAudioToolbox.readAudioDurationMs(context, Uri.fromFile(file))
            val item = AudioTrackItem(
                uriString = Uri.fromFile(file).toString(),
                label = label,
                kind = kind,
                startMs = startMs,
                durationMs = dur,
                waveformBars = VideoAudioToolbox.buildWaveformBars(file.name, 24)
            )
            commit { it.copy(audioItems = it.audioItems + item, selectedAudioId = item.id) }
        }
    }

    fun extractAudioFromSelectedClip() {
        val clip = _state.value.selectedClip() ?: return
        scope.launch {
            val file = VideoAudioToolbox.extractAudioToM4a(context, Uri.parse(clip.uriString))
            if (file == null) {
                notify("Klip ini tidak memiliki trek audio yang dapat diekstrak.")
                return@launch
            }
            val start = _state.value.clipStartMs(clip.id)
            addRecordedAudioFile(file, start, "Audio ${clip.label.take(10)}", AudioTrackKind.EXTRACTED)
            updateSelectedClip { it.copy(muted = true) }
            notify("Audio berhasil diekstrak ke trek terpisah.")
        }
    }

    fun updateSelectedAudio(transform: (AudioTrackItem) -> AudioTrackItem) {
        val id = _state.value.selectedAudioId ?: _state.value.audioItems.firstOrNull()?.id ?: return
        commit { st -> st.copy(audioItems = st.audioItems.map { if (it.id == id) transform(it) else it }) }
    }

    fun deleteSelectedAudio() {
        val id = _state.value.selectedAudioId ?: return
        commit { st -> st.copy(audioItems = st.audioItems.filterNot { it.id == id }, selectedAudioId = null) }
    }

    fun addBeatMarker(timeMs: Long) {
        commit {
            val existing = it.beatMarkers
            if (existing.any { b -> kotlin.math.abs(b.timeMs - timeMs) < 120L }) {
                it.copy(beatMarkers = existing.filterNot { b -> kotlin.math.abs(b.timeMs - timeMs) < 120L })
            } else {
                it.copy(beatMarkers = (existing + VideoBeatMarker(timeMs, "B${existing.size + 1}")).sortedBy { b -> b.timeMs })
            }
        }
    }

    fun autoDetectBeats() {
        val audio = _state.value.audioItems.find { it.id == _state.value.selectedAudioId } ?: _state.value.audioItems.firstOrNull()
        if (audio == null) {
            val dur = _state.value.videoDurationMs.coerceAtLeast(3000L)
            val generated = VideoAudioToolbox.detectBeatMarkersFromWaveform(0L, dur, VideoAudioToolbox.buildWaveformBars("video", 28))
            commit { it.copy(beatMarkers = generated) }
            return
        }
        val detected = VideoAudioToolbox.detectBeatMarkersFromWaveform(audio.startMs, audio.durationMs, audio.waveformBars)
        commit { it.copy(beatMarkers = detected) }
    }

    fun synthesizeTts(text: String, startMs: Long, isIndonesian: Boolean) {
        scope.launch {
            val wav = VideoAudioToolbox.synthesizeTtsToWav(context, text, isIndonesian)
            if (wav == null) {
                notify("Engine TTS perangkat tidak tersedia.")
                return@launch
            }
            addRecordedAudioFile(wav, startMs, "TTS: ${text.take(12)}", AudioTrackKind.TTS)
            notify("Audio Text-to-Speech ditambahkan ke timeline.")
        }
    }

    // --- Text & Subtitle ---
    fun addTextOverlay(
        text: String,
        template: TextTemplatePreset,
        startMs: Long,
        isSubtitle: Boolean = false
    ) {
        val item = TextOverlayItem(
            text = text,
            startMs = startMs,
            endMs = startMs + 3200L,
            template = template,
            colorArgb = template.defaultTextColor,
            bgColorArgb = template.defaultBgColor,
            scale = template.defaultScale,
            posY = template.defaultY,
            isSubtitle = isSubtitle
        )
        commit { it.copy(textItems = it.textItems + item, selectedTextId = item.id) }
    }

    fun updateSelectedText(transform: (TextOverlayItem) -> TextOverlayItem) {
        val id = _state.value.selectedTextId ?: _state.value.textItems.firstOrNull()?.id ?: return
        commit { st -> st.copy(textItems = st.textItems.map { if (it.id == id) transform(it) else it }) }
    }

    fun deleteSelectedText() {
        val id = _state.value.selectedTextId ?: return
        commit { st -> st.copy(textItems = st.textItems.filterNot { it.id == id }, selectedTextId = null) }
    }

    // --- Visual Overlays / PiP / Stickers / PNG ---
    fun addSticker(preset: OriginalStickerPreset, isIndonesian: Boolean, startMs: Long) {
        val item = VisualOverlayItem(
            label = if (isIndonesian) preset.labelId else preset.labelEn,
            kind = VisualOverlayKind.STICKER,
            stickerCode = preset.code,
            colorArgb = preset.colorArgb,
            startMs = startMs,
            endMs = startMs + 3200L,
            scale = 0.72f
        )
        commit { it.copy(overlayItems = it.overlayItems + item, selectedOverlayId = item.id) }
    }

    fun addImageOrPipOverlay(uri: Uri, kind: VisualOverlayKind, startMs: Long) {
        val item = VisualOverlayItem(
            uriString = uri.toString(),
            label = if (kind == VisualOverlayKind.PIP) "PiP Overlay" else "PNG Element",
            kind = kind,
            startMs = startMs,
            endMs = startMs + 4200L,
            scale = if (kind == VisualOverlayKind.PIP) 0.45f else 0.50f
        )
        commit { it.copy(overlayItems = it.overlayItems + item, selectedOverlayId = item.id) }
    }

    fun updateSelectedOverlay(transform: (VisualOverlayItem) -> VisualOverlayItem) {
        val id = _state.value.selectedOverlayId ?: _state.value.overlayItems.firstOrNull()?.id ?: return
        commit { st -> st.copy(overlayItems = st.overlayItems.map { if (it.id == id) transform(it) else it }) }
    }

    fun deleteSelectedOverlay() {
        val id = _state.value.selectedOverlayId ?: return
        commit { st -> st.copy(overlayItems = st.overlayItems.filterNot { it.id == id }, selectedOverlayId = null) }
    }

    // --- LUT / Adjust / Format / Template ---
    fun setLut(lutId: String?, intensity: Float = _state.value.lutIntensity) = commit {
        it.copy(selectedLutId = lutId, lutIntensity = intensity.coerceIn(0f, 100f))
    }

    fun setSkinToneProtection(value: Float) = commit(recordUndo = false) {
        it.copy(skinToneProtection = value.coerceIn(0f, 100f))
    }

    fun updateAdjustments(transform: (PhotoAdjustments) -> PhotoAdjustments) = commit(recordUndo = false) {
        it.copy(adjustments = transform(it.adjustments))
    }

    fun setFormat(ratio: VideoAspectRatio) = commit { it.copy(aspectRatio = ratio) }

    fun setBackground(mode: CanvasBackgroundMode, colorArgb: Int = _state.value.bgColorArgb) = commit {
        it.copy(bgMode = mode, bgColorArgb = colorArgb)
    }

    fun setFrameStyle(style: VideoFrameStyle) = commit { it.copy(frameStyle = style) }

    fun applyTemplate(template: VideoProjectTemplate, isIndonesian: Boolean) {
        commit { st ->
            val updatedClips = st.clips.map {
                it.copy(
                    transitionOut = template.transition,
                    effectType = template.effect,
                    speedCurve = template.speedCurve
                )
            }
            val titleItem = TextOverlayItem(
                text = if (isIndonesian) template.titleTextId else template.titleTextEn,
                startMs = 0L,
                endMs = minOf(3200L, st.videoDurationMs.coerceAtLeast(3200L)),
                template = TextTemplatePreset.CINEMA_TITLE,
                animation = TextAnimationStyle.POP,
                colorArgb = android.graphics.Color.WHITE,
                bgColorArgb = android.graphics.Color.argb(120, 0, 0, 0),
                posY = 0.50f
            )
            st.copy(
                aspectRatio = template.aspectRatio,
                frameStyle = template.frameStyle,
                clips = updatedClips,
                textItems = listOf(titleItem) + st.textItems,
                selectedTextId = titleItem.id
            )
        }
        notify("Template '${template.labelEn}' diterapkan.")
    }
}
