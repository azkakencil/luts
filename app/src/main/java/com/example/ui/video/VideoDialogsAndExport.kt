package com.example.ui.video

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.video.DeviceVideoCapabilities
import com.example.data.video.VideoExportStatus
import com.example.domain.video.VideoCodecOption
import com.example.domain.video.VideoExportConfig
import com.example.domain.video.VideoExportResolution
import com.example.ui.components.GlassDropletSlider
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabEmerald
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoExportBottomSheet(
    config: VideoExportConfig,
    capabilities: DeviceVideoCapabilities,
    durationMs: Long,
    status: VideoExportStatus,
    isIndonesian: Boolean,
    onConfigChange: (VideoExportConfig) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onShareFile: (File) -> Unit,
    onDismiss: () -> Unit
) {
    val estimatedMb = config.estimateSizeMb(durationMs)
    val resSupported = capabilities.isResolutionSupported(config.resolution, config.codec)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF10172A),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isIndonesian) "Ekspor Video" else "Export Video",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Surface(shape = RoundedCornerShape(50), color = LabEmerald.copy(alpha = 0.2f)) {
                    Text(
                        text = if (isIndonesian) "Tanpa Watermark" else "No Watermark",
                        color = LabEmerald,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Resolution picker with real MediaCodec capability detection
            Text(if (isIndonesian) "Resolusi" else "Resolution", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9FB0CF))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoExportResolution.entries.forEach { res ->
                    val ok = capabilities.isResolutionSupported(res, config.codec)
                    FilterChip(
                        selected = config.resolution == res,
                        enabled = ok,
                        onClick = { onConfigChange(config.copy(resolution = res, bitrateMbps = res.defaultBitrateMbps)) },
                        label = { Text(if (ok) res.label else "${res.label} (N/A)") }
                    )
                }
            }

            // Frame rate & Codec
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("FPS", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9FB0CF))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(24, 30, 60).forEach { fps ->
                            val enabled = fps != 60 || capabilities.supports60fps1080p
                            FilterChip(
                                selected = config.fps == fps,
                                enabled = enabled,
                                onClick = { onConfigChange(config.copy(fps = fps)) },
                                label = { Text("$fps") }
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Codec", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9FB0CF))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VideoCodecOption.entries.forEach { codec ->
                            val enabled = codec == VideoCodecOption.H264 || capabilities.supportsHevc
                            FilterChip(
                                selected = config.codec == codec,
                                enabled = enabled,
                                onClick = { onConfigChange(config.copy(codec = codec)) },
                                label = { Text(codec.label) }
                            )
                        }
                    }
                }
            }

            // Bitrate + live estimated file size
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Bitrate: ${String.format("%.1f", config.bitrateMbps)} Mbps", style = MaterialTheme.typography.labelMedium, color = Color.White)
                Text(
                    text = if (isIndonesian) "Est. ~${String.format("%.1f", estimatedMb)} MB" else "Est. ~${String.format("%.1f", estimatedMb)} MB",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF8FA9FF)
                )
            }
            GlassDropletSlider(
                value = config.bitrateMbps,
                onValueChange = { onConfigChange(config.copy(bitrateMbps = it)) },
                valueRange = 2f..45f
            )

            if (!resSupported) {
                Text(
                    text = if (isIndonesian) "Encoder perangkat tidak mendukung 4K dengan codec ini." else "Device encoder does not support 4K with this codec.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFCA5A5)
                )
            }

            when (status) {
                is VideoExportStatus.Running -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isIndonesian) "Mengekspor di latar... ${status.progressPercent}%" else "Exporting in background... ${status.progressPercent}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF8FA9FF)
                        )
                        LinearProgressIndicator(
                            progress = { status.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = LabBlue
                        )
                        OutlinedButton(onClick = onCancelExport, modifier = Modifier.fillMaxWidth()) {
                            Text(if (isIndonesian) "Batalkan Ekspor" else "Cancel Export", color = Color.White)
                        }
                    }
                }

                is VideoExportStatus.Completed -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = LabEmerald.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, LabEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = LabEmerald)
                                Text(
                                    text = if (isIndonesian) {
                                        "Tersimpan ke Galeri (${String.format("%.1f", status.sizeBytes / (1024f * 1024f))} MB)"
                                    } else {
                                        "Saved to Gallery (${String.format("%.1f", status.sizeBytes / (1024f * 1024f))} MB)"
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Button(
                                onClick = { onShareFile(status.outputFile) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = LabBlue)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null)
                                Spacer(Modifier.padding(start = 6.dp))
                                Text(if (isIndonesian) "Bagikan Video" else "Share Video")
                            }
                        }
                    }
                }

                is VideoExportStatus.Failed -> {
                    Text(status.message, color = Color(0xFFFCA5A5), style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = onStartExport,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = LabBlue)
                    ) {
                        Text(if (isIndonesian) "Coba Lagi" else "Retry Export")
                    }
                }

                else -> {
                    Button(
                        onClick = onStartExport,
                        enabled = resSupported,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LabBlue)
                    ) {
                        Text(if (isIndonesian) "Ekspor MP4 Sekarang" else "Export MP4 Now", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Explicit user consent prompt before triggering speech recognition that may use an online service.
 */
@Composable
fun AutoSubtitleConsentDialog(
    isIndonesian: Boolean,
    onDismiss: () -> Unit,
    onAgreeAndStart: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isIndonesian) "Izin Subtitle Otomatis" else "Auto Subtitle Consent")
        },
        text = {
            Text(
                if (isIndonesian) {
                    "Fitur pengenalan suara bawaan perangkat (SpeechRecognizer) pada beberapa ponsel mungkin mengirim audio sementara ke layanan online sistem untuk membuat teks. Lanjutkan?"
                } else {
                    "On some devices, Android's built-in SpeechRecognizer may temporarily send audio to the system online service to transcribe captions. Continue?"
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onAgreeAndStart) {
                Text(if (isIndonesian) "Setuju & Mulai" else "Agree & Start")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isIndonesian) "Batal" else "Cancel")
            }
        }
    )
}

@Composable
fun TtsComposerDialog(
    isIndonesian: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Text to Speech (Lokal)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (isIndonesian) {
                        "Suara dihasilkan langsung di perangkat menggunakan engine Android TextToSpeech tanpa unggah cloud."
                    } else {
                        "Audio is generated directly on-device via Android TextToSpeech with zero cloud upload."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(if (isIndonesian) "Ketik narasi..." else "Type narration...") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(enabled = input.isNotBlank(), onClick = { onGenerate(input.trim()) }) {
                Text(if (isIndonesian) "Tambahkan Audio" else "Add Audio")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isIndonesian) "Batal" else "Cancel") }
        }
    )
}

@Composable
fun TextInputDialog(
    initial: String,
    isIndonesian: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isIndonesian) "Masukkan Teks" else "Enter Text") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(enabled = input.isNotBlank(), onClick = { onConfirm(input.trim()) }) {
                Text(if (isIndonesian) "Tambahkan" else "Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isIndonesian) "Batal" else "Cancel") }
        }
    )
}
