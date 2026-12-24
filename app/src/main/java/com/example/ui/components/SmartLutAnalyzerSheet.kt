package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.editor.LutAnalysisReport
import com.example.domain.model.LutItem
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LocalIsDarkMode

/**
 * Section 3.1 — Smart LUT Analyzer bottom sheet.
 * Displays match score, mood label, per-metric reasons, warnings, suggested intensity action,
 * and 3 alternative LUT recommendations.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartLutAnalyzerSheet(
    report: LutAnalysisReport,
    isIndonesian: Boolean,
    onApplySuggestedIntensity: (Int) -> Unit,
    onPickAlternative: (LutItem) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkMode.current
    val sheetBg = if (isDark) Color(0xFF171B24) else Color.White
    val cardBg = if (isDark) Color(0xFF212736) else Color(0xFFF4F6FA)
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    val accentBg = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val accentFg = if (isDark) LabBlack else Color.White
    val scoreColor = when {
        report.score >= 82 -> LabEmerald
        report.score >= 65 -> Color(0xFFF59E0B)
        else -> LabCoral
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = sheetBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = inkPrimary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isIndonesian) "Analisis LUT" else "Smart LUT Analyzer",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = inkPrimary
                        )
                        Text(
                            text = report.lutName,
                            style = MaterialTheme.typography.labelSmall,
                            color = inkSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = inkSecondary)
                }
            }

            // Score + Mood summary hero card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(scoreColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${report.score}",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = scoreColor
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = accentBg
                        ) {
                            Text(
                                text = report.moodLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accentFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = if (isIndonesian) report.summaryId else report.summaryEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = inkPrimary
                        )
                    }
                }
            }

            // Suggested intensity CTA
            Button(
                onClick = {
                    onApplySuggestedIntensity(report.suggestedIntensity)
                    onDismiss()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = accentBg, contentColor = accentFg),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("analyzer_apply_intensity")
            ) {
                Text(
                    text = if (isIndonesian) "Terapkan Saran Intensitas (${report.suggestedIntensity}%)"
                    else "Apply Suggested Intensity (${report.suggestedIntensity}%)",
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Warnings if any
            val warnings = if (isIndonesian) report.warningsId else report.warningsEn
            if (warnings.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LabCoral.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, LabCoral.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        warnings.forEach { w ->
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = LabCoral, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(w, style = MaterialTheme.typography.labelMedium, color = inkPrimary)
                            }
                        }
                    }
                }
            }

            // Per-metric explanation cards
            Text(
                text = if (isIndonesian) "Rincian Skor" else "Score Breakdown",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = inkPrimary
            )
            report.metrics.forEach { m ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (m.isWarning) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (m.isWarning) LabCoral else LabEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isIndonesian) m.titleId else m.titleEn,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = inkPrimary
                                )
                                Text(
                                    text = if (isIndonesian) m.reasonId else m.reasonEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = inkSecondary
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = m.valueText,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (m.isWarning) LabCoral else inkPrimary
                        )
                    }
                }
            }

            // 3 Alternative LUT suggestions
            if (report.recommendedAlternatives.isNotEmpty()) {
                Text(
                    text = if (isIndonesian) "3 LUT Alternatif" else "3 Alternative LUTs",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = inkPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    report.recommendedAlternatives.forEach { alt ->
                        Surface(
                            onClick = {
                                onPickAlternative(alt)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, if (isDark) Color(0x22FFFFFF) else Color(0x160E1530)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .testTag("analyzer_alt_${alt.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = alt.name,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = alt.category.label(isIndonesian),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = inkSecondary,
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
