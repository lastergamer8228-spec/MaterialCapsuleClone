package com.yourname.capsule.overlay

import android.content.res.Configuration
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourname.capsule.data.CapsuleSettings
import com.yourname.capsule.data.CardType
import com.yourname.capsule.data.SettingsStore
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class CapsuleMotion(
    val isFruit: Boolean,
    val reduce: Boolean,
    val durMult: Float,
    val robotDamping: Float
) {
    val damping: Float
        get() = when {
            reduce -> Spring.DampingRatioNoBouncy
            isFruit -> 0.96f // iOS-style smooth squash-stretch (no bounce overshoot)
            else -> robotDamping // Bouncy, alive spring physics for Robot style
        }

    val stiffness: Float
        get() = if (reduce) Spring.StiffnessHigh else (if (isFruit) 360f else 430f) / durMult

    fun <T> enterSpring(): SpringSpec<T> = spring(dampingRatio = damping, stiffness = stiffness)

    fun <T> morphSpring(): SpringSpec<T> = spring(
        dampingRatio = if (reduce) 1f else if (isFruit) 0.96f else robotDamping.coerceAtLeast(0.55f),
        stiffness = if (reduce) Spring.StiffnessHigh else 420f / durMult
    )

    val fadeInMs: Int get() = if (reduce) 75 else (160 * durMult).toInt().coerceIn(75, 320)
    val fadeOutMs: Int get() = if (reduce) 75 else (190 * durMult).toInt().coerceIn(80, 340)
}

private fun rememberMotion(settings: CapsuleSettings): CapsuleMotion {
    val isFruit = settings.entryAnimStyle == "FRUIT"
    val durMult = settings.animSpeed.coerceIn(0.5f, 2f)
    val robotDamping = when (settings.bounce) {
        "NONE" -> Spring.DampingRatioNoBouncy
        "HIGH" -> 0.48f
        "HIGHEST" -> 0.36f
        else -> 0.62f
    }
    return CapsuleMotion(
        isFruit = isFruit,
        reduce = settings.reduceAnimations,
        durMult = durMult,
        robotDamping = robotDamping
    )
}

private enum class MiniSurfaceKind { CALIBRATING, CALL, NOTIF, PILL }

@Composable
fun CapsuleRoot() {
    val ctx = LocalContext.current
    val store = remember { SettingsStore(ctx) }
    val settings by store.settings.collectAsState(initial = CapsuleSettings())
    val expanded by CapsuleOverlay.expandedCard
    val notifPopup by CapsuleOverlay.activeNotifPopup
    val isCalibrating by CapsuleOverlay.isCalibrating
    val cfg = LocalConfiguration.current

    var compactState by remember(settings.capsuleCompact) { mutableStateOf(settings.capsuleCompact) }

    LaunchedEffect(settings.excludedMediaApps) {
        MediaBridge.excludedApps = settings.excludedMediaApps
        MediaBridge.init(ctx)
    }

    LaunchedEffect(expanded, settings.blurWholeScreen) {
        CapsuleOverlay.setBlurBehind(expanded != null && settings.blurWholeScreen)
    }

    LaunchedEffect(
        settings.gestureTap, settings.gestureDoubleTap, settings.gestureLongPress,
        settings.gestureSwipeLeft, settings.gestureSwipeRight,
        settings.gestureActiveTap, settings.gestureActiveDoubleTap, settings.gestureActiveLongPress,
        settings.gestureActiveSwipeLeft, settings.gestureActiveSwipeRight,
        settings.gestureThresholdPx
    ) {
        GestureConfig.onTap = runCatching { GestureKind.valueOf(settings.gestureTap) }.getOrDefault(GestureKind.OPEN_SEARCH)
        GestureConfig.onDoubleTap = runCatching { GestureKind.valueOf(settings.gestureDoubleTap) }.getOrDefault(GestureKind.MEDIA_PLAY_PAUSE)
        GestureConfig.onLongPress = runCatching { GestureKind.valueOf(settings.gestureLongPress) }.getOrDefault(GestureKind.LOCK_SCREEN)
        GestureConfig.onSwipeLeft = runCatching { GestureKind.valueOf(settings.gestureSwipeLeft) }.getOrDefault(GestureKind.MEDIA_NEXT)
        GestureConfig.onSwipeRight = runCatching { GestureKind.valueOf(settings.gestureSwipeRight) }.getOrDefault(GestureKind.MEDIA_PREV)

        GestureConfig.onActiveTap = runCatching { GestureKind.valueOf(settings.gestureActiveTap) }.getOrDefault(GestureKind.OPEN_NOTIFICATIONS)
        GestureConfig.onActiveDoubleTap = runCatching { GestureKind.valueOf(settings.gestureActiveDoubleTap) }.getOrDefault(GestureKind.SWITCH_MAIN_CARD)
        GestureConfig.onActiveLongPress = runCatching { GestureKind.valueOf(settings.gestureActiveLongPress) }.getOrDefault(GestureKind.TOGGLE_COMPACT)
        GestureConfig.onActiveSwipeLeft = runCatching { GestureKind.valueOf(settings.gestureActiveSwipeLeft) }.getOrDefault(GestureKind.MEDIA_NEXT)
        GestureConfig.onActiveSwipeRight = runCatching { GestureKind.valueOf(settings.gestureActiveSwipeRight) }.getOrDefault(GestureKind.MEDIA_PREV)
        GestureConfig.swipeThresholdPx = settings.gestureThresholdPx
        GestureConfig.onToggleCompact = { compactState = !compactState }
    }

    LaunchedEffect(notifPopup, settings.notifAutoHideSec) {
        if (notifPopup != null && settings.notifAutoHideSec > 0) {
            delay(settings.notifAutoHideSec * 1000L)
            CapsuleOverlay.activeNotifPopup.value = null
        }
    }

    val timeSecState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(settings.glassEffect) {
        if (CapsuleShaders.needsTicker(settings.glassEffect)) {
            while (true) {
                withFrameNanos { timeSecState.floatValue = it / 1_000_000_000f }
            }
        }
    }

    val motion = rememberMotion(settings)

    // Breathing expand/collapse anchored directly under the capsule (TransformOrigin(0.5f, 0f))
    val panelEnter = if (motion.reduce) {
        fadeIn(tween(80))
    } else {
        val contentReveal = when (settings.contentAnim) {
            "NONE" -> EnterTransition.None
            "SLIDE" -> slideInVertically(animationSpec = motion.enterSpring()) { -it / 4 } + fadeIn(tween(motion.fadeInMs))
            "SCALE" -> scaleIn(initialScale = 0.72f, transformOrigin = TransformOrigin(0.5f, 0f), animationSpec = motion.enterSpring()) + fadeIn(tween(motion.fadeInMs))
            else -> fadeIn(tween(motion.fadeInMs, easing = FastOutSlowInEasing))
        }
        val sizeSpec: FiniteAnimationSpec<IntSize> = motion.enterSpring()
        val scaleSpec: FiniteAnimationSpec<Float> = motion.enterSpring()
        contentReveal +
            expandVertically(expandFrom = Alignment.Top, animationSpec = sizeSpec) +
            scaleIn(
                initialScale = if (motion.isFruit) 0.56f else 0.64f,
                transformOrigin = TransformOrigin(0.5f, 0f),
                animationSpec = scaleSpec
            )
    }

    val panelExit = if (motion.reduce) {
        fadeOut(tween(75))
    } else {
        val collapseEasing = CubicBezierEasing(0.32f, 0f, 0.2f, 1f)
        val outMs = motion.fadeOutMs
        fadeOut(tween((outMs * 0.85f).toInt().coerceAtLeast(60), easing = collapseEasing)) +
            shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = tween(outMs, easing = collapseEasing)) +
            scaleOut(
                targetScale = 0.62f,
                transformOrigin = TransformOrigin(0.5f, 0f),
                animationSpec = tween(outMs, easing = collapseEasing)
            )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.wrapContentSize()
    ) {
        MiniCapsule(
            settings = settings,
            motion = motion,
            compactState = compactState,
            notifPopup = if (expanded == null) notifPopup else null,
            isCalibrating = isCalibrating,
            isLandscape = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE,
            screenWidthDp = cfg.screenWidthDp.toFloat(),
            screenHeightDp = cfg.screenHeightDp.toFloat(),
            timeProvider = { timeSecState.floatValue }
        )

        // Mini Events (Wi-Fi, Bluetooth, Charging, etc.) — latest only, graceful fade + shrink after 2.6s
        val curMini = CapsuleOverlay.miniEvent.value
        val curMiniSeq by CapsuleOverlay.miniEventSeq
        var lastMiniMsg by remember { mutableStateOf("") }
        if (curMini != null) lastMiniMsg = curMini
        val miniShape = RoundedCornerShape(50)

        LaunchedEffect(curMiniSeq, curMini) {
            if (curMini != null) {
                delay(2600L)
                CapsuleOverlay.miniEvent.value = null
            }
        }

        val miniEnter = if (motion.reduce) {
            fadeIn(tween(80))
        } else {
            val sizeSpec: FiniteAnimationSpec<IntSize> = motion.enterSpring()
            val scaleSpec: FiniteAnimationSpec<Float> = motion.enterSpring()
            fadeIn(tween(motion.fadeInMs, easing = FastOutSlowInEasing)) +
                expandVertically(expandFrom = Alignment.Top, animationSpec = sizeSpec) +
                scaleIn(
                    initialScale = if (motion.isFruit) 0.56f else 0.70f,
                    transformOrigin = TransformOrigin(0.5f, 0f),
                    animationSpec = scaleSpec
                )
        }
        val miniExit = if (motion.reduce) {
            fadeOut(tween(75))
        } else {
            val outMs = (240 * motion.durMult).toInt().coerceIn(120, 420)
            val exitEase = CubicBezierEasing(0.32f, 0f, 0.2f, 1f)
            fadeOut(tween(outMs, easing = exitEase)) +
                shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = tween(outMs, easing = exitEase)) +
                scaleOut(
                    targetScale = 0.68f,
                    transformOrigin = TransformOrigin(0.5f, 0f),
                    animationSpec = tween(outMs, easing = exitEase)
                )
        }

        AnimatedVisibility(
            visible = curMini != null && expanded == null,
            enter = miniEnter,
            exit = miniExit
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .animateContentSize(animationSpec = motion.morphSpring())
                    .clip(miniShape)
                    .let { CapsuleShaders.apply(it, settings.glassEffect) { timeSecState.floatValue } }
                    .background(Color(settings.nightBgColor).copy(alpha = 1f))
                    .let {
                        if (settings.outlineWidthDp > 0f) {
                            it.border(settings.outlineWidthDp.dp, Color(settings.outlineColor).copy(alpha = settings.outlineAlpha.coerceIn(0f, 1f)), miniShape)
                        } else it
                    }
            ) {
                if (settings.lottieEffect != "NONE") {
                    CapsuleEffectCanvas(
                        lottieEffect = settings.lottieEffect,
                        rippleStyle = "NONE",
                        rippleProgress = 0f,
                        accentColor = Color(0xFFD0BCFF),
                        modifier = Modifier.matchParentSize()
                    )
                }
                AnimatedContent(
                    targetState = lastMiniMsg,
                    transitionSpec = {
                        (fadeIn(tween(140)) + scaleIn(initialScale = 0.92f)) togetherWith fadeOut(tween(90))
                    },
                    label = "miniEventMsg"
                ) { msg ->
                    Text(
                        msg,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                    )
                }
            }
        }

        // Expanded Card Panel with retained state so exit never blanks/flickers
        val expandedCardState = expanded
        var lastExpandedCard by remember { mutableStateOf<CardType?>(null) }
        if (expandedCardState != null) lastExpandedCard = expandedCardState
        var panelOpened by remember { mutableStateOf(false) }
        LaunchedEffect(expandedCardState) {
            panelOpened = expandedCardState != null
        }

        AnimatedVisibility(
            visible = expandedCardState != null,
            enter = panelEnter,
            exit = panelExit
        ) {
            val cardToRender = expandedCardState ?: lastExpandedCard
            if (cardToRender != null) {
                val stretchX by animateFloatAsState(
                    targetValue = if (panelOpened) 1f else 0.80f,
                    animationSpec = motion.enterSpring(),
                    label = "panelStretchX"
                )
                val stretchY by animateFloatAsState(
                    targetValue = if (panelOpened) 1f else if (motion.isFruit) 0.54f else 0.72f,
                    animationSpec = motion.enterSpring(),
                    label = "panelStretchY"
                )
                Box(
                    modifier = Modifier.graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        scaleX = if (motion.isFruit && !motion.reduce) stretchX else 1f
                        scaleY = if (motion.isFruit && !motion.reduce) stretchY else 1f
                    }
                ) {
                    ExpandedCardPanel(
                        cardType = cardToRender,
                        settings = settings,
                        timeProvider = { timeSecState.floatValue },
                        onCollapse = { CapsuleOverlay.expandedCard.value = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniCapsule(
    settings: CapsuleSettings,
    motion: CapsuleMotion,
    compactState: Boolean,
    notifPopup: NotificationEvent?,
    isCalibrating: Boolean,
    isLandscape: Boolean,
    screenWidthDp: Float,
    screenHeightDp: Float,
    timeProvider: () -> Float
) {
    val activeList by remember(settings.disabledCards, settings.playerHideWhenPaused, settings.notifAutoHideSec) {
        derivedStateOf {
            buildList {
                if ((CapsuleOverlay.phoneRinging.value || CapsuleOverlay.callEvent.value != null) && !settings.disabledCards.contains(CardType.CALL.name)) add(CardType.CALL)
                if (CapsuleOverlay.clockTimerEvent.value != null && !settings.disabledCards.contains(CardType.TIMER.name)) add(CardType.TIMER)
                if (CapsuleOverlay.torchOn.value && !settings.disabledCards.contains(CardType.FLASHLIGHT.name)) add(CardType.FLASHLIGHT)
                if (CapsuleOverlay.progressInfo.value != null && !settings.disabledCards.contains(CardType.PROGRESS.name)) add(CardType.PROGRESS)
                if (CapsuleOverlay.notifications.isNotEmpty() && settings.notifAutoHideSec == 0 && !settings.disabledCards.contains(CardType.NOTIFICATIONS.name)) add(CardType.NOTIFICATIONS)
                val m = MediaBridge.nowPlaying.value
                if (m != null && !settings.disabledCards.contains(CardType.MEDIA.name) && (!settings.playerHideWhenPaused || m.playing)) add(CardType.MEDIA)
            }
        }
    }
    LaunchedEffect(activeList) {
        GestureConfig.activeCardsSnapshot = activeList
        val ov = CapsuleOverlay.activeCardOverride.value
        if (ov != null && !activeList.contains(ov)) CapsuleOverlay.activeCardOverride.value = null
    }
    val activeType = CapsuleOverlay.activeCardOverride.value?.takeIf { activeList.contains(it) } ?: activeList.firstOrNull()

    val localView = LocalView.current
    LaunchedEffect(activeType, CapsuleOverlay.expandedCard.value) {
        if (settings.hapticsEnabled && activeType != null) {
            localView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    val callInfo = CapsuleOverlay.callEvent.value
    val isCallPopup = (CapsuleOverlay.showCallPopup.value || CapsuleOverlay.phoneRinging.value) &&
        !settings.disabledCards.contains(CardType.CALL.name) &&
        !isCalibrating

    val currentSurfaceKind: MiniSurfaceKind? = when {
        isCalibrating -> MiniSurfaceKind.CALIBRATING
        isCallPopup -> MiniSurfaceKind.CALL
        notifPopup != null -> MiniSurfaceKind.NOTIF
        activeType != null || settings.capsuleMode == "ALWAYS_ON" -> MiniSurfaceKind.PILL
        else -> null
    }
    val surfaceVisible = currentSurfaceKind != null

    // Retain last visible payloads so exit animation shrinks gracefully without blanking/flickering
    var retainedSurface by remember { mutableStateOf(MiniSurfaceKind.PILL) }
    var retainedCall by remember { mutableStateOf<CallActions?>(null) }
    var retainedNotif by remember { mutableStateOf<NotificationEvent?>(null) }
    var retainedActiveType by remember { mutableStateOf<CardType?>(null) }

    if (currentSurfaceKind != null) retainedSurface = currentSurfaceKind
    if (callInfo != null) retainedCall = callInfo
    if (notifPopup != null) retainedNotif = notifPopup
    if (activeType != null) retainedActiveType = activeType

    val rippleAnim = remember { Animatable(0f) }
    var rippleTrigger by remember { mutableIntStateOf(0) }
    GestureConfig.onTriggerRipple = { rippleTrigger++ }
    LaunchedEffect(rippleTrigger) {
        if (rippleTrigger > 0 && settings.rippleStyle != "NONE") {
            rippleAnim.snapTo(0.01f)
            rippleAnim.animateTo(1f, tween(450))
            rippleAnim.snapTo(0f)
        }
    }

    // Per-orientation Geometry
    val cx = if (isLandscape) settings.landCapsuleX else settings.capsuleX
    val cy = if (isLandscape) settings.landCapsuleY else settings.capsuleY
    val wDp = if (isLandscape) settings.landWidthDp else settings.widthDp
    val hDp = if (isLandscape) settings.landHeightDp else settings.heightDp
    val rDp = if (isLandscape) settings.landCornerRadius else settings.cornerRadius
    val camDp = if (isLandscape) settings.landCameraSizeDp else settings.cameraSizeDp
    val sc = if (isLandscape) settings.landScale else settings.scale

    val xOffsetDp = ((cx - 0.5f) * (screenWidthDp - camDp)).dp
    val baseY = if (settings.capsuleMode == "INDEPENDENT") (cy * screenHeightDp + 24f) else (cy * screenHeightDp)
    val yOffsetDp = baseY.coerceAtLeast(2f).dp
    val scaledW = (if (settings.smallerMode) wDp * 0.78f else wDp) * sc
    val scaledH = (if (settings.smallerMode) hDp * 0.85f else hDp) * sc
    val effectiveRadius = if (settings.useCustomRadius) rDp else (scaledH / 2f)
    val ctx = LocalContext.current

    val activeKind = currentSurfaceKind ?: retainedSurface
    val isPopupOrCall = activeKind == MiniSurfaceKind.NOTIF || activeKind == MiniSurfaceKind.CALL
    val activeNotif = notifPopup ?: retainedNotif
    val activeCall = callInfo ?: retainedCall

    val pillShape = RoundedCornerShape(
        if (isPopupOrCall) 50
        else if (settings.cardDesign == "CLASSIC") effectiveRadius.coerceAtMost(18f).toInt()
        else effectiveRadius.toInt()
    )
    val isNight = isSystemInDarkTheme()
    val rawBg = Color(
        if (activeKind == MiniSurfaceKind.NOTIF && settings.notifUseCustomColors) settings.notifBgColor
        else if (isNight) settings.nightBgColor else settings.dayBgColor
    )
    val bgCol = if (isPopupOrCall) rawBg.copy(alpha = 1f) else rawBg
    val popupAccent = if (activeKind == MiniSurfaceKind.NOTIF && settings.notifUseCustomColors) Color(settings.notifAccentColor)
    else if (activeKind == MiniSurfaceKind.NOTIF && activeNotif != null) Color(activeNotif.accentColor)
    else Color(0xFFD0BCFF)
    val effectColor = when (settings.entryAnimColorSource) {
        "WHITE" -> Color.White
        "DYNAMIC" -> Color(MediaBridge.nowPlaying.value?.dominantColor ?: popupAccent.hashCode()).takeIf { activeKind != MiniSurfaceKind.NOTIF } ?: popupAccent
        else -> Color(0xFFD0BCFF)
    }
    val borderCol = when {
        activeKind == MiniSurfaceKind.NOTIF && settings.notifGlowEffect -> popupAccent.copy(alpha = 0.28f)
        activeKind == MiniSurfaceKind.NOTIF -> Color.White.copy(alpha = 0.12f)
        else -> Color(settings.outlineColor).copy(alpha = settings.outlineAlpha.coerceIn(0f, 1f))
    }

    // Continuous Fruit (no-bounce squash-stretch) vs Robot (bouncy spring) surface transitions
    val pillEnter = if (motion.reduce) {
        fadeIn(tween(80))
    } else {
        val scaleSpec: FiniteAnimationSpec<Float> = motion.enterSpring()
        fadeIn(tween(motion.fadeInMs, easing = FastOutSlowInEasing)) +
            scaleIn(
                initialScale = if (motion.isFruit) 0.48f else 0.68f,
                transformOrigin = TransformOrigin(0.5f, 0.5f),
                animationSpec = scaleSpec
            )
    }
    val pillExit = if (motion.reduce) {
        fadeOut(tween(75))
    } else {
        val exitEase = CubicBezierEasing(0.32f, 0f, 0.2f, 1f)
        fadeOut(tween(motion.fadeOutMs, easing = exitEase)) +
            scaleOut(
                targetScale = if (motion.isFruit) 0.45f else 0.62f,
                transformOrigin = TransformOrigin(0.5f, 0.5f),
                animationSpec = tween(motion.fadeOutMs, easing = exitEase)
            )
    }

    // Asymmetric Fruit squash-stretch (width expands smoothly before/slightly faster than height settle)
    val surfaceKey = when (activeKind) {
        MiniSurfaceKind.CALL -> "call"
        MiniSurfaceKind.NOTIF -> activeNotif?.key ?: "notif"
        MiniSurfaceKind.CALIBRATING -> "calib"
        MiniSurfaceKind.PILL -> "pill_${activeType?.name ?: "always"}"
    }
    val squashX = remember(surfaceKey) { Animatable(if (motion.reduce || !motion.isFruit || !surfaceVisible) 1f else 0.72f) }
    val squashY = remember(surfaceKey) { Animatable(if (motion.reduce || !motion.isFruit || !surfaceVisible) 1f else 0.88f) }
    LaunchedEffect(surfaceKey, surfaceVisible) {
        if (surfaceVisible && motion.isFruit && !motion.reduce) {
            squashX.animateTo(1f, spring(dampingRatio = 0.96f, stiffness = 380f / motion.durMult))
        } else {
            squashX.snapTo(1f)
        }
    }
    LaunchedEffect(surfaceKey, surfaceVisible) {
        if (surfaceVisible && motion.isFruit && !motion.reduce) {
            squashY.animateTo(1f, spring(dampingRatio = 0.96f, stiffness = 320f / motion.durMult))
        } else {
            squashY.snapTo(1f)
        }
    }

    // Compact toggle smooth width animation
    val animatedPillMinW by animateDpAsState(
        targetValue = if (compactState) 54.dp else 120.dp,
        animationSpec = motion.morphSpring(),
        label = "pillMinW"
    )
    val animatedPillMaxW by animateDpAsState(
        targetValue = if (compactState) 68.dp else scaledW.dp.coerceAtLeast(140.dp),
        animationSpec = motion.morphSpring(),
        label = "pillMaxW"
    )

    val pillOffsetX by animateDpAsState(
        targetValue = if (isPopupOrCall) 0.dp else xOffsetDp,
        animationSpec = motion.morphSpring(),
        label = "pillOffsetX"
    )

    Box(Modifier.wrapContentSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = yOffsetDp).offset(x = pillOffsetX)
        ) {
            Box(contentAlignment = Alignment.TopCenter) {
                // Idle invisible touch target always anchored over the camera cutout
                if (!surfaceVisible) {
                    Box(
                        modifier = Modifier
                            .size(camDp.dp)
                            .clip(CircleShape)
                            .capsuleGestures(isActiveCard = false)
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = surfaceVisible,
                    enter = pillEnter,
                    exit = pillExit
                ) {
                    Box(
                        modifier = Modifier
                            .animateContentSize(animationSpec = motion.morphSpring())
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0.5f, 0.5f)
                                if (motion.isFruit && !motion.reduce) {
                                    scaleX = squashX.value
                                    scaleY = squashY.value
                                }
                            }
                    ) {
                        when (activeKind) {
                            MiniSurfaceKind.CALL -> {
                                val callerName = activeCall?.caller?.ifBlank { null }
                                    ?: CapsuleOverlay.incomingNumber.ifBlank { "Incoming Call" }
                                val subText = activeCall?.subtitle ?: "Incoming call"
                                val pulseInf = rememberInfiniteTransition(label = "callPulse")
                                val pulseAlpha by pulseInf.animateFloat(
                                    initialValue = 0.35f,
                                    targetValue = 0.9f,
                                    animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                                    label = "pulseA"
                                )
                                val glassBg = Brush.verticalGradient(listOf(Color(0xD61E1E26), Color(0xCC0C0C10)))
                                val glassRim = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.06f)))

                                Box(
                                    modifier = Modifier
                                        .widthIn(min = 310.dp, max = 352.dp)
                                        .clip(pillShape)
                                        .let { CapsuleShaders.apply(it, settings.glassEffect, timeProvider) }
                                        .background(glassBg)
                                        .border(1.dp, glassRim, pillShape)
                                        .pointerInput(Unit) {
                                            var dy = 0f
                                            detectVerticalDragGestures(
                                                onDragEnd = {
                                                    if (dy < -35f) CapsuleOverlay.showCallPopup.value = false
                                                    dy = 0f
                                                },
                                                onVerticalDrag = { _, amt -> dy += amt }
                                            )
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(24.dp)
                                            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.11f), Color.Transparent)))
                                    )
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x2834C759))
                                                .border(1.5.dp, Color(0xFF34C759).copy(alpha = pulseAlpha), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (activeCall?.avatar != null) {
                                                Image(
                                                    bitmap = activeCall.avatar.asImageBitmap(),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(40.dp).clip(CircleShape)
                                                )
                                            } else {
                                                Icon(Icons.Rounded.Call, null, tint = Color(0xFF34C759), modifier = Modifier.size(21.dp))
                                            }
                                        }
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    CapsuleOverlay.showCallPopup.value = false
                                                    CapsuleOverlay.expandedCard.value = CardType.CALL
                                                }
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF34C759).copy(alpha = pulseAlpha)))
                                                Text(
                                                    subText.uppercase(),
                                                    color = Color(0xFF81C784),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    letterSpacing = 0.6.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                callerName,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFFF3B30))
                                                .border(0.8.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                                .clickable { CapsuleOverlay.rejectCall(ctx) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.CallEnd, "Reject", tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF34C759))
                                                .border(0.8.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                                .clickable { CapsuleOverlay.answerCall(ctx) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Call, "Answer", tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }

                            MiniSurfaceKind.CALIBRATING -> {
                                val dotAlign = when (settings.scaleAlignment) {
                                    "TOP" -> Alignment.TopCenter
                                    "BOTTOM" -> Alignment.BottomCenter
                                    else -> Alignment.Center
                                }
                                Box(
                                    modifier = Modifier
                                        .width(scaledW.dp)
                                        .height(scaledH.dp.coerceAtLeast(camDp.dp + 8.dp))
                                        .clip(pillShape)
                                        .background(Color(0x55000000))
                                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), pillShape),
                                    contentAlignment = dotAlign
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(vertical = 2.dp)
                                            .size(camDp.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xCCE53935))
                                            .border(2.dp, Color.White, CircleShape)
                                    )
                                }
                            }

                            MiniSurfaceKind.NOTIF -> if (activeNotif != null) {
                                val bodyText = if (settings.notifShowBigText && activeNotif.bigText.isNotBlank()) activeNotif.bigText else activeNotif.text
                                val rightText = when (settings.notifMiniRight) {
                                    "SENDER" -> activeNotif.title
                                    "COUNT" -> "${CapsuleOverlay.notifications.size} notifications"
                                    "TIME" -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(activeNotif.time))
                                    "NONE" -> ""
                                    else -> bodyText
                                }
                                val thumbBmp = if (settings.notifShowAvatar) (activeNotif.avatarBitmap ?: activeNotif.appIcon) else activeNotif.appIcon

                                Box(
                                    modifier = Modifier
                                        .widthIn(min = 190.dp, max = 286.dp)
                                        .clip(pillShape)
                                        .let { CapsuleShaders.apply(it, settings.glassEffect, timeProvider) }
                                        .background(bgCol)
                                        .border(0.8.dp, borderCol, pillShape)
                                        .clickable {
                                            CapsuleOverlay.activeNotifPopup.value = null
                                            CapsuleOverlay.expandedCard.value = CardType.NOTIFICATIONS
                                        }
                                        .pointerInput(Unit) {
                                            var dy = 0f
                                            detectVerticalDragGestures(
                                                onDragEnd = {
                                                    if (dy < -35f) CapsuleOverlay.activeNotifPopup.value = null
                                                    dy = 0f
                                                },
                                                onVerticalDrag = { _, amt -> dy += amt }
                                            )
                                        }
                                ) {
                                    if (settings.lottieEffect != "NONE" || rippleAnim.value > 0f) {
                                        CapsuleEffectCanvas(
                                            lottieEffect = settings.lottieEffect,
                                            rippleStyle = settings.rippleStyle,
                                            rippleProgress = rippleAnim.value,
                                            accentColor = effectColor,
                                            modifier = Modifier.matchParentSize()
                                        )
                                    }
                                    AnimatedContent(
                                        targetState = activeNotif.key,
                                        transitionSpec = {
                                            (fadeIn(tween(150)) + scaleIn(initialScale = 0.94f)) togetherWith fadeOut(tween(100))
                                        },
                                        label = "notifContent"
                                    ) { _ ->
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                                        ) {
                                            if (settings.notifMiniLeft == "ICON") {
                                                Box(modifier = Modifier.size(32.dp)) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .clip(CircleShape)
                                                            .background(popupAccent.copy(alpha = 0.25f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (thumbBmp != null) {
                                                            Image(
                                                                bitmap = thumbBmp.asImageBitmap(),
                                                                contentDescription = null,
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier.size(30.dp).clip(CircleShape)
                                                            )
                                                        } else {
                                                            Icon(Icons.Rounded.Notifications, null, tint = popupAccent, modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                    if (settings.notifShowAvatar && activeNotif.avatarBitmap != null && activeNotif.appIcon != null) {
                                                        Image(
                                                            bitmap = activeNotif.appIcon.asImageBitmap(),
                                                            contentDescription = null,
                                                            modifier = Modifier.size(13.dp).clip(CircleShape).align(Alignment.BottomEnd)
                                                        )
                                                    }
                                                }
                                            } else if (settings.notifMiniLeft == "SENDER") {
                                                Text(activeNotif.title, color = popupAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                            }
                                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                                Text(
                                                    activeNotif.title,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (rightText.isNotBlank()) {
                                                    Text(
                                                        rightText,
                                                        color = Color.White.copy(alpha = 0.76f),
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            if (settings.notifShowImage && activeNotif.bigPicture != null) {
                                                Image(
                                                    bitmap = activeNotif.bigPicture.asImageBitmap(),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(7.dp))
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            MiniSurfaceKind.PILL -> {
                                val shownType = activeType ?: retainedActiveType
                                val isActive = activeType != null
                                Box(
                                    modifier = Modifier
                                        .widthIn(min = animatedPillMinW, max = animatedPillMaxW)
                                        .heightIn(min = scaledH.dp)
                                        .alpha(settings.alwaysOnOpacity / 100f)
                                        .clip(pillShape)
                                        .let { CapsuleShaders.apply(it, settings.glassEffect, timeProvider) }
                                        .background(bgCol)
                                        .let {
                                            if (settings.outlineWidthDp > 0f) it.border(settings.outlineWidthDp.dp, borderCol, pillShape)
                                            else it
                                        }
                                        .capsuleGestures(isActiveCard = isActive),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (settings.lottieEffect != "NONE" || rippleAnim.value > 0f) {
                                        CapsuleEffectCanvas(
                                            lottieEffect = settings.lottieEffect,
                                            rippleStyle = settings.rippleStyle,
                                            rippleProgress = rippleAnim.value,
                                            accentColor = effectColor,
                                            modifier = Modifier.matchParentSize()
                                        )
                                    }
                                    AnimatedContent(
                                        targetState = Pair(shownType, compactState),
                                        transitionSpec = {
                                            (fadeIn(tween(150)) + scaleIn(initialScale = 0.88f)) togetherWith
                                                (fadeOut(tween(110)) + scaleOut(targetScale = 0.92f))
                                        },
                                        label = "pillContent"
                                    ) { (cardKind, isCompact) ->
                                        val iconVec = cardVectorIcon(cardKind)
                                        Row(
                                            modifier = Modifier.padding(horizontal = if (isCompact) 12.dp else 18.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            if (isCompact) {
                                                Icon(iconVec, null, tint = popupAccent, modifier = Modifier.size(16.dp))
                                            } else {
                                                val label = when (cardKind) {
                                                    CardType.CALL -> CapsuleOverlay.callEvent.value?.caller ?: "Incoming call"
                                                    CardType.TIMER -> CapsuleOverlay.clockTimerEvent.value?.timeText ?: "Timer"
                                                    CardType.CHARGING -> "${CapsuleOverlay.chargePercent.intValue}%"
                                                    CardType.FLASHLIGHT -> "Flashlight"
                                                    CardType.PROGRESS -> {
                                                        val p = CapsuleOverlay.progressInfo.value
                                                        p?.title?.ifBlank { "Downloading ${p.pct}%" } ?: "Downloading"
                                                    }
                                                    CardType.NOTIFICATIONS -> "${CapsuleOverlay.notifications.size} new"
                                                    CardType.MEDIA -> MediaBridge.nowPlaying.value?.title ?: "Media"
                                                    null -> "Capsule"
                                                    else -> cardKind.name
                                                }
                                                IconText(iconVec, label, popupAccent)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = settings.multiCardEnabled && activeList.size > 1 && currentSurfaceKind != MiniSurfaceKind.NOTIF && !isCalibrating,
                enter = fadeIn(tween(160)) + expandVertically(expandFrom = Alignment.Top, animationSpec = motion.enterSpring()),
                exit = fadeOut(tween(120)) + shrinkVertically(shrinkTowards = Alignment.Top)
            ) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeList.forEach { t ->
                        val iconVec = cardVectorIcon(t)
                        val isMain = t == activeType
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(bgCol)
                                .border(
                                    if (isMain) 1.5.dp else 1.dp,
                                    if (isMain) popupAccent else Color.White.copy(alpha = 0.25f),
                                    CircleShape
                                )
                                .clickable {
                                    if (settings.multiCardTapAction == "MAKE_MAIN") {
                                        CapsuleOverlay.activeCardOverride.value = t
                                    } else {
                                        CapsuleOverlay.expandedCard.value = t
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(iconVec, null, tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun cardVectorIcon(t: CardType?): androidx.compose.ui.graphics.vector.ImageVector = when (t) {
    CardType.CALL -> Icons.Rounded.Call
    CardType.TIMER -> Icons.Rounded.Timer
    CardType.CHARGING -> Icons.Rounded.Bolt
    CardType.FLASHLIGHT -> Icons.Rounded.FlashlightOn
    CardType.PROGRESS -> Icons.Rounded.Download
    CardType.NOTIFICATIONS -> Icons.Rounded.Notifications
    CardType.MEDIA -> Icons.Rounded.MusicNote
    else -> Icons.Rounded.Lens
}

@Composable
fun IconText(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tint: Color = Color(0xFFD0BCFF)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(7.dp))
        Text(text, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
