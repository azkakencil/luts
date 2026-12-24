package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.ui.components.FluidLabBackground
import com.example.ui.components.GlassSurface
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.strings.AppLanguage
import com.example.ui.strings.LutStrings
import com.example.ui.strings.stringsFor
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabViolet
import com.example.ui.theme.LocalIsDarkMode
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LutStudioTheme
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class OnboardingStep(
    val badgeId: String,
    val badgeEn: String,
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun OnboardingScreen(
    strings: LutStrings,
    onFinish: (originFraction: Offset?) -> Unit
) {
    val isIndonesian = remember(strings) { strings.skip == "Lewati" }
    val reduceMotion = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var skipCenterInRoot by remember { mutableStateOf<Offset?>(null) }
    var ctaCenterInRoot by remember { mutableStateOf<Offset?>(null) }

    val toOriginFraction: (Offset?) -> Offset? = { center ->
        if (center != null && rootSize.width > 0 && rootSize.height > 0) {
            Offset(
                x = (center.x / rootSize.width.toFloat()).coerceIn(0f, 1f),
                y = (center.y / rootSize.height.toFloat()).coerceIn(0f, 1f)
            )
        } else {
            null
        }
    }

    val steps = remember(strings) {
        listOf(
            OnboardingStep(
                badgeId = "BEFORE / AFTER LIVE",
                badgeEn = "LIVE BEFORE / AFTER",
                title = strings.onboarding1Title,
                desc = strings.onboarding1Desc,
                icon = Icons.Rounded.AutoAwesome,
                accent = LabCyan
            ),
            OnboardingStep(
                badgeId = "GRADING PRO",
                badgeEn = "PRO GRADING",
                title = strings.onboarding2Title,
                desc = strings.onboarding2Desc,
                icon = Icons.Rounded.Tune,
                accent = LabBlue
            ),
            OnboardingStep(
                badgeId = "EKSPOR .CUBE",
                badgeEn = ".CUBE EXPORT",
                title = strings.onboarding3Title,
                desc = strings.onboarding3Desc,
                icon = Icons.Rounded.Share,
                accent = LabViolet
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { steps.size })
    var isStageDragging by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootSize = it.size }
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val outerMaxHeight = maxHeight
        val isCompactWidth = maxWidth < 340.dp
        val isShortHeight = outerMaxHeight < 640.dp
        val isLandscape = maxWidth > outerMaxHeight
        val isTwoPane = (isLandscape && maxWidth >= 560.dp) || maxWidth >= 820.dp
        val hPadding = if (isCompactWidth) 14.dp else if (isTwoPane) 28.dp else 20.dp
        val fontScale = LocalDensity.current.fontScale

        val goNext: () -> Unit = {
            if (pagerState.currentPage == steps.lastIndex) {
                onFinish(toOriginFraction(ctaCenterInRoot))
            } else {
                scope.launch {
                    pagerState.animateScrollToPage(
                        page = pagerState.currentPage + 1,
                        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = Spring.StiffnessMediumLow)
                    )
                }
            }
        }
        val goPrev: () -> Unit = {
            if (pagerState.currentPage > 0) {
                scope.launch {
                    pagerState.animateScrollToPage(
                        page = pagerState.currentPage - 1,
                        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = Spring.StiffnessMediumLow)
                    )
                }
            }
        }
        val goToPage: (Int) -> Unit = { index ->
            scope.launch {
                pagerState.animateScrollToPage(
                    page = index,
                    animationSpec = if (reduceMotion) tween(0) else spring(stiffness = Spring.StiffnessMediumLow)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = hPadding, vertical = if (isShortHeight) 8.dp else 12.dp)
        ) {
            OnboardingHeader(
                appName = strings.appName,
                skipLabel = strings.skip,
                currentStep = pagerState.currentPage + 1,
                totalSteps = steps.size,
                isLastStep = pagerState.currentPage == steps.lastIndex,
                onSkipPositioned = { skipCenterInRoot = it },
                onSkip = { onFinish(toOriginFraction(skipCenterInRoot)) }
            )

            Spacer(Modifier.height(if (isShortHeight) 8.dp else 14.dp))

            if (isTwoPane) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OnboardingStagePager(
                        pagerState = pagerState,
                        isIndonesian = isIndonesian,
                        userScrollEnabled = !isStageDragging,
                        reduceMotion = reduceMotion,
                        onDragActiveChange = { isStageDragging = it },
                        modifier = Modifier
                            .weight(1.12f)
                            .fillMaxHeight()
                            .padding(vertical = 8.dp)
                    )

                    Column(
                        modifier = Modifier
                            .weight(0.88f)
                            .widthIn(max = 460.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        OnboardingAnimatedCopy(
                            step = steps[pagerState.currentPage],
                            stepIndex = pagerState.currentPage,
                            isIndonesian = isIndonesian,
                            textAlign = TextAlign.Start,
                            isCompact = isCompactWidth,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OnboardingBottomDock(
                            pagerState = pagerState,
                            stepsCount = steps.size,
                            nextLabel = strings.next,
                            startLabel = strings.startNow,
                            isIndonesian = isIndonesian,
                            isCompact = isCompactWidth,
                            onPrev = goPrev,
                            onNext = goNext,
                            onSelectPage = goToPage,
                            onCtaPositioned = { ctaCenterInRoot = it }
                        )
                    }
                }
            } else {
                // Portrait / narrow split-screen adaptive layout
                val needsScroll = isShortHeight || fontScale > 1.25f
                if (needsScroll) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val stageHeight = (outerMaxHeight * 0.48f).coerceIn(250.dp, 380.dp)
                        OnboardingStagePager(
                            pagerState = pagerState,
                            isIndonesian = isIndonesian,
                            userScrollEnabled = !isStageDragging,
                            reduceMotion = reduceMotion,
                            onDragActiveChange = { isStageDragging = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(stageHeight)
                        )

                        OnboardingAnimatedCopy(
                            step = steps[pagerState.currentPage],
                            stepIndex = pagerState.currentPage,
                            isIndonesian = isIndonesian,
                            textAlign = TextAlign.Center,
                            isCompact = isCompactWidth,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    OnboardingStagePager(
                        pagerState = pagerState,
                        isIndonesian = isIndonesian,
                        userScrollEnabled = !isStageDragging,
                        reduceMotion = reduceMotion,
                        onDragActiveChange = { isStageDragging = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .heightIn(min = 260.dp, max = 500.dp)
                    )

                    Spacer(Modifier.height(18.dp))

                    OnboardingAnimatedCopy(
                        step = steps[pagerState.currentPage],
                        stepIndex = pagerState.currentPage,
                        isIndonesian = isIndonesian,
                        textAlign = TextAlign.Center,
                        isCompact = isCompactWidth,
                        reduceMotion = reduceMotion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .align(Alignment.CenterHorizontally)
                    )
                }

                Spacer(Modifier.height(if (isShortHeight) 12.dp else 18.dp))

                OnboardingBottomDock(
                    pagerState = pagerState,
                    stepsCount = steps.size,
                    nextLabel = strings.next,
                    startLabel = strings.startNow,
                    isIndonesian = isIndonesian,
                    isCompact = isCompactWidth,
                    onPrev = goPrev,
                    onNext = goNext,
                    onSelectPage = goToPage,
                    onCtaPositioned = { ctaCenterInRoot = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun OnboardingHeader(
    appName: String,
    skipLabel: String,
    currentStep: Int,
    totalSteps: Int,
    isLastStep: Boolean,
    onSkipPositioned: (Offset) -> Unit,
    onSkip: () -> Unit
) {
    val isDark = LocalIsDarkMode.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDark) Color(0xFF1A2234) else Color.White,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = if (isDark) 0.16f else 0.9f)),
                modifier = Modifier.size(38.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_lutstudio_fg),
                    contentDescription = appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                )
            }
            Column {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
                Text(
                    text = "$currentStep / $totalSteps",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        AnimatedVisibility(
            visible = !isLastStep,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180))
        ) {
            TextButton(
                onClick = onSkip,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        onSkipPositioned(
                            Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                        )
                    }
                    .testTag("onboarding_skip_button")
            ) {
                Text(
                    text = skipLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OnboardingStagePager(
    pagerState: PagerState,
    isIndonesian: Boolean,
    userScrollEnabled: Boolean,
    reduceMotion: Boolean,
    onDragActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    HorizontalPager(
        state = pagerState,
        userScrollEnabled = userScrollEnabled,
        pageSpacing = 14.dp,
        modifier = modifier
    ) { page ->
        val rawOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
        val absOffset = rawOffset.absoluteValue.coerceIn(0f, 1f)
        val scale = if (reduceMotion) 1f else lerp(0.92f, 1f, 1f - absOffset)
        val alpha = lerp(0.55f, 1f, 1f - absOffset)
        val rotY = if (reduceMotion) 0f else rawOffset * -8f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                    rotationY = rotY
                    cameraDistance = 14f * density
                }
        ) {
            when (page) {
                0 -> BeforeAfterShowcaseStage(
                    isIndonesian = isIndonesian,
                    pageOffset = rawOffset,
                    onDragActiveChange = onDragActiveChange,
                    modifier = Modifier.fillMaxSize()
                )
                1 -> LiveGradeShowcaseStage(
                    isIndonesian = isIndonesian,
                    pageOffset = rawOffset,
                    onDragActiveChange = onDragActiveChange,
                    modifier = Modifier.fillMaxSize()
                )
                else -> SmoothCamExportStage(
                    isIndonesian = isIndonesian,
                    pageOffset = rawOffset,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun OnboardingAnimatedCopy(
    step: OnboardingStep,
    stepIndex: Int,
    isIndonesian: Boolean,
    textAlign: TextAlign,
    isCompact: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val alignment = if (textAlign == TextAlign.Start) Alignment.Start else Alignment.CenterHorizontally
    AnimatedContent(
        targetState = stepIndex to step,
        transitionSpec = {
            val forward = targetState.first >= initialState.first
            if (reduceMotion) {
                fadeIn(tween(150)) togetherWith fadeOut(tween(120))
            } else {
                (fadeIn(tween(280)) + slideInVertically(tween(280)) { if (forward) it / 4 else -it / 4 }) togetherWith
                    (fadeOut(tween(180)) + slideOutVertically(tween(180)) { if (forward) -it / 5 else it / 5 })
            }
        },
        label = "onboarding_copy",
        modifier = modifier
    ) { (_, current) ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = alignment,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = current.accent.copy(alpha = 0.13f),
                border = BorderStroke(1.dp, current.accent.copy(alpha = 0.32f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = current.icon,
                        contentDescription = null,
                        tint = current.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isIndonesian) current.badgeId else current.badgeEn,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = current.accent,
                        maxLines = 1
                    )
                }
            }

            Text(
                text = current.title,
                style = if (isCompact) {
                    MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
                } else {
                    MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
                },
                textAlign = textAlign,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = current.desc,
                style = if (isCompact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                textAlign = textAlign,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = if (textAlign == TextAlign.Center) Modifier.padding(horizontal = 8.dp) else Modifier
            )
        }
    }
}

@Composable
private fun OnboardingBottomDock(
    pagerState: PagerState,
    stepsCount: Int,
    nextLabel: String,
    startLabel: String,
    isIndonesian: Boolean,
    isCompact: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onCtaPositioned: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLast = pagerState.currentPage == stepsCount - 1
    val canGoBack = pagerState.currentPage > 0
    val ctaScale by animateFloatAsState(
        targetValue = if (isLast) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "cta_scale"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Centered clickable progress pills (full 48dp touch targets without crowding the CTA)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(stepsCount) { i ->
                val active = pagerState.currentPage == i
                val width by animateDpAsState(
                    targetValue = if (active) 32.dp else 10.dp,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                    label = "dot_width_$i"
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { onSelectPage(i) }
                        .semantics {
                            contentDescription = if (isIndonesian) "Halaman ${i + 1}" else "Page ${i + 1}"
                        }
                        .padding(horizontal = 6.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(
                                if (active) {
                                    Brush.horizontalGradient(listOf(LabCyan, LabBlue, LabViolet))
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f),
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f)
                                        )
                                    )
                                }
                            )
                    )
                }
            }
        }

        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            alpha = 0.80f,
            elevation = 16.dp,
            contentPadding = PaddingValues(horizontal = if (isCompact) 10.dp else 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = canGoBack,
                    enter = fadeIn(tween(180)) + slideInHorizontally { -it / 2 },
                    exit = fadeOut(tween(140)) + slideOutHorizontally { -it / 2 }
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = onPrev,
                            modifier = Modifier.testTag("onboarding_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = if (isIndonesian) "Sebelumnya" else "Previous",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                PrimaryGradientButton(
                    text = if (isLast) startLabel else nextLabel,
                    icon = if (isLast) Icons.Rounded.RocketLaunch else Icons.AutoMirrored.Rounded.ArrowForward,
                    onClick = onNext,
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            onCtaPositioned(
                                Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                            )
                        }
                        .graphicsLayer {
                            scaleX = ctaScale
                            scaleY = ctaScale
                        }
                        .testTag("onboarding_next_button")
                )
            }
        }
    }
}

@Preview(name = "Onboarding 360dp Portrait", widthDp = 360, heightDp = 780, showBackground = true)
@Composable
private fun PreviewOnboardingCompact() {
    LutStudioTheme {
        FluidLabBackground {
            OnboardingScreen(strings = stringsFor(AppLanguage.ID), onFinish = { _ -> })
        }
    }
}

@Preview(name = "Onboarding 320dp Small", widthDp = 320, heightDp = 640, showBackground = true)
@Composable
private fun PreviewOnboardingSmall() {
    LutStudioTheme {
        FluidLabBackground {
            OnboardingScreen(strings = stringsFor(AppLanguage.ID), onFinish = { _ -> })
        }
    }
}

@Preview(name = "Onboarding 840dp Landscape", widthDp = 840, heightDp = 412, showBackground = true)
@Composable
private fun PreviewOnboardingLandscape() {
    LutStudioTheme {
        FluidLabBackground {
            OnboardingScreen(strings = stringsFor(AppLanguage.ID), onFinish = { _ -> })
        }
    }
}

@Preview(name = "Onboarding 840dp Tablet", widthDp = 840, heightDp = 900, showBackground = true)
@Composable
private fun PreviewOnboardingTablet() {
    LutStudioTheme {
        FluidLabBackground {
            OnboardingScreen(strings = stringsFor(AppLanguage.ID), onFinish = { _ -> })
        }
    }
}
