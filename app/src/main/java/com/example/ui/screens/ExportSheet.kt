package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.io.PhotoExportFormat
import com.example.data.io.PhotoExportOptions
import com.example.data.io.PhotoExportResolution
import com.example.ui.components.GlassDropletSlider
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LabOutline
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabSurfaceElevated
import com.example.ui.theme.LabViolet
import com.example.ui.theme.LocalIsDarkMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportPhotoSheet(
    isIndonesian: Boolean,
    isExporting: Boolean,
    lutName: String?,
    onDismiss: () -> Unit,
    onExport: (PhotoExportOptions, Boolean) -> Unit,
    onCancelExport: () -> Unit = {}
) {
    val isDark = LocalIsDarkMode.current
    val sheetBg = if (isDark) Color(0xFF171B24) else LabSurfaceElevated
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    val outlineInk = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var format by remember { mutableStateOf(PhotoExportFormat.JPEG) }
    var resolution by remember { mutableStateOf(PhotoExportResolution.ORIGINAL) }
    var quality by remember { mutableFloatStateOf(92f) }
    var includeWatermark by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isIndonesian) "Ekspor Foto" else "Export Photo",
                        style = MaterialTheme.typography.headlineMedium,
                        color = inkPrimary
                    )
                    Text(
                        text = if (!lutName.isNullOrBlank()) {
                            if (isIndonesian) "Menggunakan LUT: $lutName" else "Using LUT: $lutName"
                        } else {
                            if (isIndonesian) "Tanpa LUT (penyesuaian warna saja)" else "No LUT (color adjustments only)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = inkSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = inkSecondary)
                }
            }

            // Format selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (isIndonesian) "Format File" else "File Format",
                    style = MaterialTheme.typography.titleSmall,
                    color = LabInkPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhotoExportFormat.entries.forEach { fmt ->
                        val selected = format == fmt
                        FilterChip(
                            selected = selected,
                            onClick = { format = fmt },
                            label = { Text(fmt.label) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LabBlack,
                                selectedLabelColor = Color.White,
                                containerColor = LabSurface,
                                labelColor = LabInkPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("export_format_${fmt.name.lowercase()}")
                        )
                    }
                }
            }

            // Resolution selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (isIndonesian) "Resolusi" else "Resolution",
                    style = MaterialTheme.typography.titleSmall,
                    color = LabInkPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhotoExportResolution.entries.forEach { res ->
                        val selected = resolution == res
                        FilterChip(
                            selected = selected,
                            onClick = { resolution = res },
                            label = { Text(res.label(isIndonesian)) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LabBlack,
                                selectedLabelColor = Color.White,
                                containerColor = LabSurface,
                                labelColor = LabInkPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("export_res_${res.name.lowercase()}")
                        )
                    }
                }
            }

            // Quality slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isIndonesian) "Kualitas" else "Quality",
                        style = MaterialTheme.typography.titleSmall,
                        color = LabInkPrimary
                    )
                    Text(
                        text = if (format == PhotoExportFormat.PNG) "Lossless" else "${quality.roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (format == PhotoExportFormat.PNG) LabInkSecondary else LabBlue
                    )
                }
                if (format != PhotoExportFormat.PNG) {
                    GlassDropletSlider(
                        value = quality,
                        onValueChange = { quality = it },
                        valueRange = 50f..100f,
                        testTag = "export_quality_slider"
                    )
                }
            }

            // Watermark toggle
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = LabSurface,
                border = BorderStroke(1.dp, LabOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = LabBlue, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (isIndonesian) "Tambahkan Watermark" else "Add Watermark",
                            style = MaterialTheme.typography.titleSmall,
                            color = LabInkPrimary
                        )
                        Text(
                            "LutStudio · SmartGadget",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabInkSecondary
                        )
                    }
                    Switch(
                        checked = includeWatermark,
                        onCheckedChange = { includeWatermark = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = LabBlue),
                        modifier = Modifier.testTag("export_watermark_switch")
                    )
                }
            }

            if (isExporting) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = outlineInk)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (isIndonesian) "Merender & mengekspor..." else "Rendering & exporting...",
                            style = MaterialTheme.typography.bodySmall,
                            color = inkSecondary
                        )
                    }
                    TextButton(
                        onClick = onCancelExport,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("export_cancel_button")
                    ) {
                        Text(if (isIndonesian) "Batalkan" else "Cancel", color = Color(0xFFEF4444))
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            val opts = PhotoExportOptions(
                format = format,
                quality = quality.roundToInt(),
                resolution = resolution,
                includeWatermark = includeWatermark
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrimaryGradientButton(
                    text = if (isIndonesian) "Simpan Galeri" else "Save Gallery",
                    icon = Icons.Rounded.SaveAlt,
                    enabled = !isExporting,
                    onClick = { onExport(opts, false) },
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("export_save_gallery_button")
                )
                OutlinedButton(
                    onClick = { onExport(opts, true) },
                    enabled = !isExporting,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, outlineInk.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("export_share_button")
                ) {
                    Icon(Icons.Rounded.IosShare, contentDescription = null, tint = outlineInk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isIndonesian) "Bagikan" else "Share", color = outlineInk, maxLines = 1)
                }
            }
        }
    }
}
