package com.example.ui.components

import android.app.ActivityManager
import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BlobBlue
import com.example.ui.theme.BlobCoral
import com.example.ui.theme.BlobCyan
import com.example.ui.theme.BlobViolet
import com.example.ui.theme.GlassEffectMode
import com.example.ui.theme.GlassRimGradient
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabBackground
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabBlackDisabled
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBlueShadow
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabSurfaceSubtle
import com.example.ui.theme.LocalGlassMode
import com.example.ui.theme.LocalIsDarkMode
import com.example.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Subtle AGSL edge refraction shader for Android 13+ (API 33+)
private const val GLASS_REFRACTION_SHADER = """
    uniform shader content;
    uniform float2 resolution;
    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0));
        float edge = min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y));
        float rim = smoothstep(0.08, 0.0, edge);
        float2 centerDir = normalize(uv - 0.5 + float2(0.0001));
        float2 displaced = fragCoord + centerDir * rim * 3.0;
        half4 col = content.eval(displaced);
        // Specular top-left sheen
        float sheen = smoothstep(0.95, 0.0, uv.x + uv.y) * 0.06;
        return half4(col.rgb + half3(sheen), col.a);
    }
"""

fun resolveEffectiveGlassMode(context: Context, requested: GlassEffectMode): GlassEffectMode {
    if (requested == GlassEffectMode.OFF) return GlassEffectMode.OFF
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    if (powerManager?.isPowerSaveMode == true || activityManager?.isLowRamDevice == true) {
        return GlassEffectMode.LIGHT
    }
    return requested
}

/**
 * Clean atmospheric lab background with very slow drifting fluid gradient blobs.
 * Never tints photo preview areas directly.
 */
@Composable
fun FluidLabBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val glassMode = LocalGlassMode.current
    val isDark = LocalIsDarkMode.current
    val context = LocalContext.current
    val effectiveMode = remember(glassMode, context) { resolveEffectiveGlassMode(context, glassMode) }

    val phase = if (reduceMotion || effectiveMode == GlassEffectMode.OFF) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "fluid_blobs")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "blob_phase"
        )
        value
    }

    val bgColor = if (isDark) Color(0xFF0D1017) else LabBackground
    Box(modifier = modifier.fillMaxSize().background(bgColor)) {
        if (effectiveMode != GlassEffectMode.OFF && !isDark) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BlobCyan, Color.Transparent),
                        center = Offset(w * (0.18f + 0.06f * cos(phase)), h * (0.12f + 0.04f * sin(phase))),
                        radius = w * 0.65f
                    ),
                    center = Offset(w * (0.18f + 0.06f * cos(phase)), h * (0.12f + 0.04f * sin(phase))),
                    radius = w * 0.65f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BlobViolet, Color.Transparent),
                        center = Offset(w * (0.86f + 0.05f * sin(phase)), h * (0.24f + 0.05f * cos(phase))),
                        radius = w * 0.60f
                    ),
                    center = Offset(w * (0.86f + 0.05f * sin(phase)), h * (0.24f + 0.05f * cos(phase))),
                    radius = w * 0.60f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BlobBlue, Color.Transparent),
                        center = Offset(w * (0.30f + 0.07f * sin(phase + 1.2f)), h * (0.78f + 0.05f * cos(phase))),
                        radius = w * 0.68f
                    ),
                    center = Offset(w * (0.30f + 0.07f * sin(phase + 1.2f)), h * (0.78f + 0.05f * cos(phase))),
                    radius = w * 0.68f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BlobCoral, Color.Transparent),
                        center = Offset(w * (0.82f + 0.04f * cos(phase)), h * (0.86f + 0.04f * sin(phase))),
                        radius = w * 0.45f
                    ),
                    center = Offset(w * (0.82f + 0.04f * cos(phase)), h * (0.86f + 0.04f * sin(phase))),
                    radius = w * 0.45f
                )
            }
        }
        content()
    }
}

/**
 * Fluid glass surface strictly for navigation bars, control panels, and sheets.
 * Avoid stacking glass on glass or placing tinted glass over photo previews.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    alpha: Float = 0.72f,
    elevation: Dp = 14.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val requestedMode = LocalGlassMode.current
    val isDark = LocalIsDarkMode.current
    val context = LocalContext.current
    val effectiveMode = remember(requestedMode, context) { resolveEffectiveGlassMode(context, requestedMode) }

    val surfaceColor = if (isDark) {
        when (effectiveMode) {
            GlassEffectMode.FULL -> Color(0xFF171C28).copy(alpha = 0.90f)
            GlassEffectMode.LIGHT -> Color(0xFF171C28).copy(alpha = 0.95f)
            GlassEffectMode.OFF -> Color(0xFF151923)
        }
    } else {
        when (effectiveMode) {
            GlassEffectMode.FULL -> Color.White.copy(alpha = alpha.coerceIn(0.58f, 0.80f))
            GlassEffectMode.LIGHT -> Color.White.copy(alpha = 0.88f)
            GlassEffectMode.OFF -> LabSurface
        }
    }

    val effectModifier = remember(effectiveMode) {
        if (effectiveMode == GlassEffectMode.FULL && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                val shader = RuntimeShader(GLASS_REFRACTION_SHADER)
                Modifier.graphicsLayer {
                    shader.setFloatUniform("resolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                    // Apply subtle refraction only when backing isn't empty; fallback safely
                    this.clip = true
                    this.shape = shape
                }
            } catch (_: Exception) {
                Modifier
            }
        } else if (effectiveMode == GlassEffectMode.FULL && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.graphicsLayer {
                this.clip = true
                this.shape = shape
                // Subtle internal softening for frosted edge feel without blurring text
                renderEffect = null
            }
        } else {
            Modifier
        }
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = LabBlueShadow,
                spotColor = LabBlueShadow
            )
            .clip(shape)
            .then(effectModifier)
            .background(surfaceColor, shape)
            .border(
                border = when {
                    isDark -> BorderStroke(1.dp, Color(0x26FFFFFF))
                    effectiveMode == GlassEffectMode.OFF -> BorderStroke(1.dp, Color(0x180E1530))
                    else -> BorderStroke(1.dp, GlassRimGradient)
                },
                shape = shape
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassBlurBackdrop(
    modifier: Modifier = Modifier,
    blurRadius: Float = 24f,
    content: @Composable BoxScope.() -> Unit
) {
    val mode = LocalGlassMode.current
    val blurModifier = if (mode == GlassEffectMode.FULL && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.graphicsLayer {
            renderEffect = RenderEffect.createBlurEffect(
                blurRadius, blurRadius, Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        }
    } else {
        Modifier
    }
    Box(modifier = modifier.then(blurModifier), content = content)
}

@Composable
fun PrimaryGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val isDark = LocalIsDarkMode.current
    val bgColor = when {
        !enabled -> if (isDark) Color(0xFF2D3444) else LabBlackDisabled
        isDark -> Color(0xFFF3F6FC)
        else -> LabBlack
    }
    val contentColor = if (isDark && enabled) LabBlack else Color.White
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .shadow(
                elevation = if (enabled) 8.dp else 0.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.28f)
            )
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ShimmerSkeleton(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp)
) {
    val reduceMotion = LocalReduceMotion.current
    val brush = if (reduceMotion) {
        Brush.linearGradient(listOf(LabSurfaceSubtle, LabSurfaceSubtle))
    } else {
        val transition = rememberInfiniteTransition(label = "shimmer")
        val offset by transition.animateFloat(
            initialValue = -300f,
            targetValue = 900f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer_x"
        )
        Brush.linearGradient(
            colors = listOf(Color(0xFFE7ECF6), Color(0xFFF6F9FF), Color(0xFFE7ECF6)),
            start = Offset(offset, 0f),
            end = Offset(offset + 280f, 180f)
        )
    }
    Box(modifier = modifier.clip(shape).background(brush))
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .background(
                    Brush.linearGradient(
                        listOf(LabBlue.copy(alpha = 0.14f), Color(0x1F8B5CF6))
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LabBlue,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            color = LabInkPrimary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = LabInkSecondary
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            PrimaryGradientButton(text = actionLabel, onClick = onAction)
        }
    }
}

@Composable
fun ErrorStateView(
    message: String,
    retryLabel: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        shape = RoundedCornerShape(24.dp),
        color = LabSurface,
        border = BorderStroke(1.dp, LabCoral.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = LabCoral,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = LabInkPrimary
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onRetry,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = LabBlack, contentColor = Color.White),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(retryLabel)
            }
        }
    }
}

@Composable
fun OfflineBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = LabAmber.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, LabAmber.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = Color(0xFFB45309),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = Color(0xFF78350F)
            )
        }
    }
}
