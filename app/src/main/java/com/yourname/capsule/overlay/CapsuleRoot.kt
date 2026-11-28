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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourname.capsule.data.CapsuleSettings
import com.yourname.capsule.data.CardType
import com.yourname.capsule.data.SettingsStore
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    val isFruit = settings.entryAnimStyle == "FRUIT"
    val contentReveal = when (settings.contentAnim) {
        "NONE" -> EnterTransition.None
        "SLIDE" -> slideInVertically { -it / 2 } + fadeIn()
        "SCALE" -> scaleIn(initialScale = 0.78f) + fadeIn()
        else -> fadeIn(tween((300 / settings.animSpeed.coerceIn(0.5f, 2f)).toInt()))
    }
    val panelEnter = if (isFruit) contentReveal + scaleIn(initialScale = 0.82f) + expandVertically()
    else contentReveal + slideInVertically { -it / 3 }
    val panelExit = if (isFruit) fadeOut() + scaleOut(targetScale = 0.85f) + shrinkVertically()
    else fadeOut() + slideOutVertically { -it / 3 }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.wrapContentSize()
    ) {
        MiniCapsule(
            settings = settings,
            compactState = compactState,
            notifPopup = if (expanded == null) notifPopup else null,
            isCalibrating = isCalibrating,
            isLandscape = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE,
            screenWidthDp = cfg.screenWidthDp.toFloat(),
            screenHeightDp = cfg.screenHeightDp.toFloat(),
            timeProvider = { timeSecState.floatValue }
        )

        val curMini = CapsuleOverlay.miniEvent.value
        var lastMiniMsg by remember { mutableStateOf("") }
        if (curMini != null) lastMiniMsg = curMini

        val miniDamping = when (settings.bounce) {
            "NONE" -> Spring.DampingRatioNoBouncy
            "HIGH" -> 0.55f
            "HIGHEST" -> 0.42f
            else -> Spring.DampingRatioMediumBouncy
        }
        val miniStiffness = Spring.StiffnessMediumLow * settings.animSpeed.coerceIn(0.5f, 2f)
        val miniShape = RoundedCornerShape(50)

        AnimatedVisibility(
            visible = curMini != null,
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = if (isFruit) 0.58f else 0.86f,
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f),
                animationSpec = spring(dampingRatio = miniDamping, stiffness = miniStiffness)
            ),
            exit = fadeOut(tween(160)) + scaleOut(
                targetScale = 0.68f,
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f),
                animationSpec = tween(180)
            )
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .let { if (settings.shadowEnabled) it.shadow(10.dp, miniShape) else it }
                    .clip(miniShape)
                    .let { CapsuleShaders.apply(it, settings.glassEffect) { timeSecState.floatValue } }
                    .background(Color(settings.nightBgColor))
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
                Text(
                    lastMiniMsg,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                )
            }
        }
        LaunchedEffect(curMini) {
            if (curMini != null) {
                delay(2800)
                CapsuleOverlay.miniEvent.value = null
            }
        }

        val expandedCardState = expanded
        AnimatedVisibility(
            visible = expandedCardState != null,
            enter = panelEnter,
            exit = panelExit
        ) {
            if (expandedCardState != null) {
                ExpandedCardPanel(
                    cardType = expandedCardState,
                    settings = settings,
                    timeProvider = { timeSecState.floatValue },
                    onCollapse = { CapsuleOverlay.expandedCard.value = null }
                )
            }
        }
    }
}

@Composable
fun MiniCapsule(
    settings: CapsuleSettings,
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

    val damping = when {
        settings.reduceAnimations -> Spring.DampingRatioNoBouncy
        settings.bounce == "NONE" -> Spring.DampingRatioNoBouncy
        settings.bounce == "HIGH" -> 0.50f
        settings.bounce == "HIGHEST" -> 0.34f
        else -> Spring.DampingRatioMediumBouncy
    }
    val durMult = settings.animSpeed.coerceIn(0.5f, 2f)
    val stiffness = if (settings.reduceAnimations) Spring.StiffnessHigh
    else Spring.StiffnessMediumLow / durMult

    val callInfo = CapsuleOverlay.callEvent.value
    val isCallPopup = (CapsuleOverlay.showCallPopup.value || CapsuleOverlay.phoneRinging.value) &&
        !settings.disabledCards.contains(CardType.CALL.name) &&
        !isCalibrating
    val animKey = if (isCallPopup) "call_active"
    else notifPopup?.key ?: activeType?.name ?: "idle"
    val isFruitEntry = settings.entryAnimStyle == "FRUIT"
    val scaleXAnim = remember(animKey) {
        Animatable(if (animKey == "idle" || settings.reduceAnimations) 1f else 0.86f)
    }
    val scaleYAnim = remember(animKey) {
        Animatable(if (animKey == "idle" || settings.reduceAnimations) 1f else 0.86f)
    }
    val fade = remember(animKey) { Animatable(if (animKey == "idle" || settings.reduceAnimations) 1f else 0f) }
    LaunchedEffect(animKey) {
        if (animKey != "idle" && !settings.reduceAnimations) {
            fade.animateTo(1f, tween((200 * durMult).toInt().coerceIn(90, 380), easing = FastOutSlowInEasing))
        }
    }
    LaunchedEffect(animKey) {
        if (animKey != "idle" && !settings.reduceAnimations) {
            scaleXAnim.animateTo(1f, spring(dampingRatio = damping.coerceAtLeast(0.62f), stiffness = stiffness))
        }
    }
    LaunchedEffect(animKey) {
        if (animKey != "idle" && !settings.reduceAnimations) {
            scaleYAnim.animateTo(1f, spring(dampingRatio = damping.coerceAtLeast(0.62f), stiffness = stiffness))
        }
    }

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
    val isPopup = notifPopup != null
    val pillShape = RoundedCornerShape(
        if (isCallPopup || isPopup) 50
        else if (settings.cardDesign == "CLASSIC") effectiveRadius.coerceAtMost(18f).toInt()
        else effectiveRadius.toInt()
    )
    val isNight = isSystemInDarkTheme()
    val rawBg = Color(
        if (isPopup && settings.notifUseCustomColors) settings.notifBgColor
        else if (isNight) settings.nightBgColor else settings.dayBgColor
    )
    // Keep popup & capsule opaque so status-bar icons never bleed through
    val bgCol = if (isPopup || isCallPopup) rawBg.copy(alpha = 1f) else rawBg
    val popupAccent = if (isPopup && settings.notifUseCustomColors) Color(settings.notifAccentColor)
    else if (isPopup) Color(notifPopup!!.accentColor)
    else Color(0xFFD0BCFF)
    val effectColor = when (settings.entryAnimColorSource) {
        "WHITE" -> Color.White
        "DYNAMIC" -> Color(MediaBridge.nowPlaying.value?.dominantColor ?: popupAccent.hashCode()).takeIf { !isPopup } ?: popupAccent
        else -> Color(0xFFD0BCFF)
    }
    val borderCol = when {
        isPopup && settings.notifGlowEffect -> popupAccent.copy(alpha = 0.28f)
        isPopup -> Color.White.copy(alpha = 0.12f)
        else -> Color(settings.outlineColor).copy(alpha = settings.outlineAlpha.coerceIn(0f, 1f))
    }

    Box(Modifier.wrapContentSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = yOffsetDp).offset(x = if (isPopup || isCallPopup) 0.dp else xOffsetDp)
        ) {
            if (isCallPopup) {
                // Premium iPhone-style Frosted Transparent Glass Incoming Call Pill
                val callerName = callInfo?.caller?.ifBlank { null }
                    ?: CapsuleOverlay.incomingNumber.ifBlank { "Incoming Call" }
                val subText = callInfo?.subtitle ?: "Incoming call"
                val pulseInf = rememberInfiniteTransition(label = "callPulse")
                val pulseAlpha by pulseInf.animateFloat(
                    initialValue = 0.35f,
                    targetValue = 0.9f,
                    animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                    label = "pulseA"
                )
                val glassBg = Brush.verticalGradient(
                    listOf(Color(0xD61E1E26), Color(0xCC0C0C10))
                )
                val glassRim = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.06f))
                )
                Box(
                    modifier = Modifier
                        .widthIn(min = 310.dp, max = 352.dp)
                        .graphicsLayer {
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                            scaleX = scaleXAnim.value
                            scaleY = scaleYAnim.value
                            alpha = fade.value
                        }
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
                    // Subtle top glass specular sheen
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
                            if (callInfo?.avatar != null) {
                                Image(
                                    bitmap = callInfo.avatar.asImageBitmap(),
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
                        // Decline / Reject iOS pill button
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
                        // Answer / Accept iOS pill button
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
            } else if (isCalibrating) {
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
            } else if (notifPopup != null) {
                // Adaptive Camera-Cutout Notification Popup
                val bodyText = if (settings.notifShowBigText && notifPopup.bigText.isNotBlank()) notifPopup.bigText else notifPopup.text
                val rightText = when (settings.notifMiniRight) {
                    "SENDER" -> notifPopup.title
                    "COUNT" -> "${CapsuleOverlay.notifications.size} notifications"
                    "TIME" -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(notifPopup.time))
                    "NONE" -> ""
                    else -> bodyText
                }
                val thumbBmp = if (settings.notifShowAvatar) (notifPopup.avatarBitmap ?: notifPopup.appIcon) else notifPopup.appIcon

                Box(
                    modifier = Modifier
                        .widthIn(min = 190.dp, max = 286.dp)
                        .graphicsLayer {
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                            scaleX = scaleXAnim.value
                            scaleY = scaleYAnim.value
                            alpha = fade.value
                        }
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
                                        Text("🔔", fontSize = 14.sp)
                                    }
                                }
                                if (settings.notifShowAvatar && notifPopup.avatarBitmap != null && notifPopup.appIcon != null) {
                                    Image(
                                        bitmap = notifPopup.appIcon.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp).clip(CircleShape).align(Alignment.BottomEnd)
                                    )
                                }
                            }
                        } else if (settings.notifMiniLeft == "SENDER") {
                            Text(notifPopup.title, color = popupAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        }
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                notifPopup.title,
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
                        if (settings.notifShowImage && notifPopup.bigPicture != null) {
                            Image(
                                bitmap = notifPopup.bigPicture.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(28.dp).clip(RoundedCornerShape(7.dp))
                            )
                        }
                    }
                }
            } else if (activeType != null || settings.capsuleMode == "ALWAYS_ON") {
                val isActive = activeType != null
                Box(
                    modifier = Modifier
                        .let {
                            if (compactState) it.widthIn(min = 56.dp, max = 80.dp)
                            else it.widthIn(min = 120.dp, max = scaledW.dp.coerceAtLeast(140.dp))
                        }
                        .heightIn(min = scaledH.dp)
                        .graphicsLayer {
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                            scaleX = scaleXAnim.value
                            scaleY = scaleYAnim.value
                        }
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
                    Row(
                        modifier = Modifier.padding(horizontal = if (compactState) 12.dp else 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val iconVec = cardVectorIcon(activeType)
                        if (compactState) {
                            Icon(iconVec, null, tint = popupAccent, modifier = Modifier.size(16.dp))
                        } else {
                            val label = when (activeType) {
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
                                else -> activeType.name
                            }
                            IconText(iconVec, label, popupAccent)
                        }
                    }
                }
            } else {
                // Idle: NO iPhone pill — invisible touch target directly over camera cutout for gestures
                Box(
                    modifier = Modifier
                        .size(camDp.dp)
                        .clip(CircleShape)
                        .capsuleGestures(isActiveCard = false)
                )
            }

            if (settings.multiCardEnabled && activeList.size > 1 && !isPopup && !isCalibrating) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
