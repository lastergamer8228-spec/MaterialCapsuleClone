package com.yourname.capsule.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourname.capsule.data.CapsuleSettings
import com.yourname.capsule.data.SettingsStore
import com.yourname.capsule.overlay.CapsuleEffectCanvas
import com.yourname.capsule.overlay.CapsuleOverlay
import com.yourname.capsule.overlay.CapsuleShaders
import com.yourname.capsule.overlay.GestureKind
import com.yourname.capsule.service.ShizukuHelper

private enum class SettingsSegment(val label: String) {
    POSITION("Position"),
    STYLE("Style & FX"),
    GESTURES("Gestures"),
    CARDS("Cards"),
    NOTIFS("Notifs"),
    SYSTEM("System")
}

@Composable
fun SettingsScreen(
    store: SettingsStore,
    settings: CapsuleSettings,
    onOpenCalibration: () -> Unit = {},
    onOpenAnimations: () -> Unit = {},
    onSave: (CapsuleSettings) -> Unit
) {
    val ctx = LocalContext.current
    var s by remember(settings) { mutableStateOf(settings) }
    var activeSegment by remember { mutableStateOf(SettingsSegment.POSITION) }
    var calibrating by remember { CapsuleOverlay.isCalibrating }
    var hideClock by remember { mutableStateOf(false) }
    var hideNotif by remember { mutableStateOf(false) }
    var hideSystem by remember { mutableStateOf(false) }

    // Live ticker for shader & ripple preview (reads in graphicsLayer = zero recomposition)
    val timeSecState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(s.glassEffect) {
        if (CapsuleShaders.needsTicker(s.glassEffect)) {
            while (true) {
                withFrameNanos { timeSecState.floatValue = it / 1_000_000_000f }
            }
        }
    }
    var rippleTrigger by remember { mutableIntStateOf(0) }
    val rippleAnim = remember { Animatable(0f) }
    LaunchedEffect(rippleTrigger) {
        if (rippleTrigger > 0 && s.rippleStyle != "NONE") {
            rippleAnim.snapTo(0.01f)
            rippleAnim.animateTo(1f, tween(450))
            rippleAnim.snapTo(0f)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Interactive Live Capsule Preview (always visible at top)
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Live Capsule Preview", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                val previewShape = RoundedCornerShape(if (s.cardDesign == "CLASSIC") s.cornerRadius.coerceAtMost(18f).dp else s.cornerRadius.dp)
                val previewW = if (s.capsuleCompact) 68.dp else s.widthDp.dp.coerceIn(130.dp, 280.dp)
                val previewH = s.heightDp.dp.coerceIn(32.dp, 64.dp)
                Box(
                    modifier = Modifier
                        .width(previewW)
                        .height(previewH)
                        .let { if (s.shadowEnabled) it.shadow(8.dp, previewShape) else it }
                        .clip(previewShape)
                        .let { CapsuleShaders.apply(it, s.glassEffect) { timeSecState.floatValue } }
                        .background(Color(s.nightBgColor).copy(alpha = s.alwaysOnOpacity / 100f))
                        .let {
                            if (s.outlineWidthDp > 0f) it.border(s.outlineWidthDp.dp, Color(s.outlineColor).copy(alpha = s.outlineAlpha), previewShape)
                            else it
                        }
                        .clickable { rippleTrigger++ },
                    contentAlignment = Alignment.Center
                ) {
                    if (s.lottieEffect != "NONE" || rippleAnim.value > 0f) {
                        CapsuleEffectCanvas(
                            lottieEffect = s.lottieEffect,
                            rippleStyle = s.rippleStyle,
                            rippleProgress = rippleAnim.value,
                            accentColor = Color(0xFFD0BCFF),
                            modifier = Modifier.matchParentSize()
                        )
                    }
                    if (s.capsuleCompact) {
                        Icon(Icons.Rounded.MusicNote, null, tint = Color(0xFFD0BCFF), modifier = Modifier.size(18.dp))
                    } else {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.MusicNote, null, tint = Color(0xFFD0BCFF), modifier = Modifier.size(16.dp))
                            Text("Material Capsule", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            Icon(Icons.Rounded.GraphicEq, null, tint = Color(0xFFD0BCFF), modifier = Modifier.size(16.dp))
                        }
                    }
                }
                if (s.multiCardEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(Icons.Rounded.Notifications, Icons.Rounded.Timer).forEach { ic ->
                            Box(
                                modifier = Modifier.size(22.dp).clip(CircleShape).background(Color(s.nightBgColor)).border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Icon(ic, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
                        }
                    }
                }
                Text("Tap capsule above to test ripple & animation", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Segment Selector Pills (Material 3 Expressive Track)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .horizontalScroll(rememberScrollState())
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SettingsSegment.entries.forEach { seg ->
                val sel = activeSegment == seg
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { activeSegment = seg }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        seg.label,
                        fontSize = 12.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Active Segment Content
        Crossfade(targetState = activeSegment, animationSpec = tween(110), label = "seg") { seg ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (seg) {
                    SettingsSegment.POSITION -> {
                        ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionTitle(Icons.Rounded.AspectRatio, "Camera & Position")
                                Text("Choose how the capsule sits around your camera cutout.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                ExpressivePillSelector(
                                    options = listOf("PART_OF_CAMERA" to "Part of Camera", "INDEPENDENT" to "Independent", "ALWAYS_ON" to "Always-On"),
                                    selected = s.capsuleMode,
                                    onSelect = { s = s.copy(capsuleMode = it) }
                                )
                                FilledTonalButton(onClick = onOpenCalibration, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.CameraAlt, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open Camera Cutout Calibration")
                                }
                                if (calibrating) {
                                    Text("Place the red circle directly under the camera cutout.", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                }
                                SettingSlider("Camera Size (Dot)", "${s.cameraSizeDp.toInt()} dp", s.cameraSizeDp, 16f..60f) { s = s.copy(cameraSizeDp = it); onSave(s) }
                                SettingSlider("X Position", "${(s.capsuleX * 100).toInt()}%", s.capsuleX, 0f..1f) { s = s.copy(capsuleX = it); if (calibrating) onSave(s) }
                                SettingSlider("Y Position", "${(s.capsuleY * 100).toInt()}%", s.capsuleY, 0f..0.3f) { s = s.copy(capsuleY = it); if (calibrating) onSave(s) }
                                SettingSlider("Width", "${s.widthDp.toInt()} dp", s.widthDp, 120f..360f) { s = s.copy(widthDp = it) }
                                SettingSlider("Height", "${s.heightDp.toInt()} dp", s.heightDp, 30f..80f) { s = s.copy(heightDp = it) }
                                SettingSlider("Corner Radius", "${s.cornerRadius.toInt()} dp", s.cornerRadius, 8f..40f) { s = s.copy(cornerRadius = it) }
                                SettingSlider("Always-On Opacity", "${s.alwaysOnOpacity}%", s.alwaysOnOpacity.toFloat(), 20f..100f) { s = s.copy(alwaysOnOpacity = it.toInt()) }
                            }
                        }
                    }

                    SettingsSegment.STYLE -> {
                        // Dedicated Capsule Animations Shortcut
                        ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().clickable { onOpenAnimations() }) {
                            Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Rounded.Animation, null, tint = MaterialTheme.colorScheme.primary)
                                Column(Modifier.weight(1f)) {
                                    Text("Capsule Animations", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    Text("Open interactive preview for Fruit/Robot expand, Bounce, Speed & Lottie effects", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Rounded.ChevronRight, null)
                            }
                        }

                        ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionTitle(Icons.Rounded.AutoAwesome, "Visual Effects & Shaders")
                                Text("Card Design", style = MaterialTheme.typography.labelLarge)
                                ExpressivePillSelector(
                                    options = listOf("EXPRESSIVE" to "Expressive", "CLASSIC" to "Classic"),
                                    selected = s.cardDesign,
                                    onSelect = { s = s.copy(cardDesign = it) }
                                )

                                Text("Surface Shader (AGSL)", style = MaterialTheme.typography.labelLarge)
                                ExpressivePillSelector(
                                    options = listOf("GLASS", "SOFT_GLASS", "GLOW", "HOLOGRAM", "DITHER", "COLOR_SHIFT", "PIXELATE", "PARTICLES", "MATTE", "CUTOUT_GRADIENT", "SOFT_LIGHT", "WAVES", "RAIN").map { it to it },
                                    selected = s.glassEffect,
                                    scrollable = true,
                                    onSelect = { s = s.copy(glassEffect = it) }
                                )
                                Text(shaderDescription(s.glassEffect), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)

                                Text("Touch Ripple Style (Tap preview above to test)", style = MaterialTheme.typography.labelLarge)
                                ExpressivePillSelector(
                                    options = listOf("NONE", "RING", "PRISM", "SPARKLES", "GRADIENT", "DISTORTION").map { it to it },
                                    selected = s.rippleStyle,
                                    scrollable = true,
                                    onSelect = { s = s.copy(rippleStyle = it); rippleTrigger++ }
                                )
                                Text(rippleDescription(s.rippleStyle), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                                SettingToggle("Blur Whole Screen When Opened", "Blurs & dims your wallpaper behind expanded cards", s.blurWholeScreen) { s = s.copy(blurWholeScreen = it) }
                                SettingToggle("Capsule Shadow", "Adds soft elevation shadow under the pill", s.shadowEnabled) { s = s.copy(shadowEnabled = it) }
                                SettingSlider("Outline Width", "${"%.1f".format(s.outlineWidthDp)} dp", s.outlineWidthDp, 0f..3f) { s = s.copy(outlineWidthDp = it) }

                                Text("Capsule Background Palette", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf(0xE6101014, 0xE61E1B2E, 0xE60D211E, 0xE6261419, 0xE6141D2B).forEach { col ->
                                        Box(
                                            modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(col))
                                                .border(if (s.nightBgColor == col) 2.5.dp else 1.dp, Color.White, CircleShape)
                                                .clickable { s = s.copy(dayBgColor = col, nightBgColor = col) }
                                        )
                                    }
                                }

                                Text("App Theme & Font", style = MaterialTheme.typography.labelLarge)
                                ExpressivePillSelector(
                                    options = listOf("SYSTEM", "LIGHT", "DARK", "OLED").map { it to it },
                                    selected = s.appTheme,
                                    onSelect = { s = s.copy(appTheme = it) }
                                )
                                ExpressivePillSelector(
                                    options = listOf("DEFAULT", "PRODUCT", "GOOGLE_SANS", "INTER", "NUNITO", "RUBIK", "OPEN_SANS", "DM_SANS", "GEIST", "GOLOS").map { it to it },
                                    selected = s.appFont,
                                    scrollable = true,
                                    onSelect = { s = s.copy(appFont = it) }
                                )
                            }
                        }

                        ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionTitle(Icons.Rounded.Workspaces, "Multi-Card & Compact")
                                SettingToggle("Multiple Active Cards (Circles)", "Shows extra active cards (music, timer, notifs) as small circles", s.multiCardEnabled) { s = s.copy(multiCardEnabled = it) }
                                if (s.multiCardEnabled) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("OPEN" to "Tap Circle: Open", "MAKE_MAIN" to "Tap Circle: Make Main").forEach { (k, lbl) ->
                                            FilterChip(selected = s.multiCardTapAction == k, onClick = { s = s.copy(multiCardTapAction = k) }, label = { Text(lbl, fontSize = 11.sp) })
                                        }
                                    }
                                }
                                SettingToggle("Compact Capsule (Icon Only)", "Hides text on the mini pill and shows only the icon", s.capsuleCompact) { s = s.copy(capsuleCompact = it) }
                            }
                        }
                    }

                    SettingsSegment.GESTURES -> {
                        ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionTitle(Icons.Rounded.TouchApp, "Normal Gestures")
                                Text("Actions when you tap or swipe the camera cutout while idle.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                GestureSelector("Single Tap", s.gestureTap) { s = s.copy(gestureTap = it) }
                                GestureSelector("Double Tap", s.gestureDoubleTap) { s = s.copy(gestureDoubleTap = it) }
                                GestureSelector("Long Press", s.gestureLongPress) { s = s.copy(gestureLongPress = it) }
                                GestureSelector("Swipe Left", s.gestureSwipeLeft) { s = s.copy(gestureSwipeLeft = it) }
                                GestureSelector("Swipe Right", s.gestureSwipeRight) { s = s.copy(gestureSwipeRight = it) }
                            }
                        }
                        ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionTitle(Icons.Rounded.Bolt, "If Dynamic Card is Active")
                                Text("Overrides gestures when Music, Call, Timer, or Notifs are showing.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                GestureSelector("Tap (If Active)", s.gestureActiveTap) { s = s.copy(gestureActiveTap = it) }
                                GestureSelector("Double Tap (If Active)", s.gestureActiveDoubleTap) { s = s.copy(gestureActiveDoubleTap = it) }
                                GestureSelector("Long Press (If Active)", s.gestureActiveLongPress) { s = s.copy(gestureActiveLongPress = it) }
                                GestureSelector("Swipe Left (If Active)", s.gestureActiveSwipeLeft) { s = s.copy(gestureActiveSwipeLeft = it) }
                                GestureSelector("Swipe Right (If Active)", s.gestureActiveSwipeRight) { s = s.copy(gestureActiveSwipeRight = it) }
                                SettingSlider("Swipe Sensitivity", "${s.gestureThresholdPx.toInt()} px", s.gestureThresholdPx, 40f..160f) { s = s.copy(gestureThresholdPx = it) }
                            }
                        }
                    }

                    SettingsSegment.CARDS -> {
                        ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionTitle(Icons.Rounded.MusicNote, "Media Player Card")
                                SettingToggle("Rotating Vinyl Cover", "Spins album art smoothly while music plays", s.playerRotatingCover) { s = s.copy(playerRotatingCover = it) }
                                SettingToggle("Adaptive Cover Colors", "Colors seekbar & accents from the album art", s.playerUseCoverColors) { s = s.copy(playerUseCoverColors = it) }
                                SettingToggle("Show Equalizer", "Displays animated bars next to the song", s.playerShowEqualizer) { s = s.copy(playerShowEqualizer = it) }
                                SettingToggle("Hide When Paused", "Hides music pill automatically when paused", s.playerHideWhenPaused) { s = s.copy(playerHideWhenPaused = it) }
                                SettingToggle("Mini Mode (Compact)", "Hides seekbar for a smaller player card", s.playerMiniMode) { s = s.copy(playerMiniMode = it) }
                                SettingToggle("Flip Cover", "Rotates album art 180°", s.playerFlipCover) { s = s.copy(playerFlipCover = it) }
                                SettingToggle("Show App Icon & Name", "Shows Spotify/YT Music badge on album art", s.playerShowAppIcon) { s = s.copy(playerShowAppIcon = it) }
                                SettingToggle("Cover Border", "Thin accent border around album art", s.playerCoverBorder) { s = s.copy(playerCoverBorder = it) }
                                SettingToggle("Show Seekbar Slider", "Draggable progress bar (long-press art to toggle)", s.playerShowSlider) { s = s.copy(playerShowSlider = it) }
                                Text("Seekbar Layout & Time Position", style = MaterialTheme.typography.labelLarge)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("BELOW" to "Below", "INLINE" to "Inline").forEach { (k, lbl) ->
                                        FilterChip(selected = s.playerSeekbarLayout == k, onClick = { s = s.copy(playerSeekbarLayout = k) }, label = { Text(lbl, fontSize = 11.sp) })
                                    }
                                    listOf("SIDES" to "Time: Sides", "BELOW" to "Time: Below", "NONE" to "Time: Off").forEach { (k, lbl) ->
                                        FilterChip(selected = s.playerTimePosition == k, onClick = { s = s.copy(playerTimePosition = k) }, label = { Text(lbl, fontSize = 11.sp) })
                                    }
                                }
                                Text("Cover Shape & Effect", style = MaterialTheme.typography.labelLarge)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("CIRCLE", "SQUIRCLE", "ROUNDED").forEach { sh ->
                                        FilterChip(selected = s.playerCoverShape == sh, onClick = { s = s.copy(playerCoverShape = sh) }, label = { Text(sh, fontSize = 11.sp) })
                                    }
                                    listOf("NONE", "FADE", "RADIAL").forEach { fx ->
                                        FilterChip(selected = s.playerCoverEffect == fx, onClick = { s = s.copy(playerCoverEffect = fx) }, label = { Text("FX: $fx", fontSize = 11.sp) })
                                    }
                                }
                                Text("Auto-Collapse Player", style = MaterialTheme.typography.labelLarge)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0 to "Never", 15 to "15s", 30 to "30s", 60 to "60s", 120 to "2m").forEach { (sec, lbl) ->
                                        FilterChip(selected = s.playerAutoCollapseSec == sec, onClick = { s = s.copy(playerAutoCollapseSec = sec) }, label = { Text(lbl, fontSize = 11.sp) })
                                    }
                                }
                                FilledTonalButton(onClick = {
                                    s = s.copy(
                                        playerRotatingCover = listOf(true, false).random(),
                                        playerCoverShape = listOf("CIRCLE", "SQUIRCLE", "ROUNDED").random(),
                                        playerCoverEffect = listOf("NONE", "FADE", "RADIAL").random(),
                                        playerSeekbarLayout = listOf("BELOW", "INLINE").random(),
                                        playerTimePosition = listOf("SIDES", "BELOW").random()
                                    )
                                }) { Text("Shuffle Player Design") }
                            }
                        }

                        ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionTitle(Icons.Rounded.Tune, "Shortcuts, Sliders & Charging")
                                Text("Shortcuts Layout & Icons", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("GRID" to "Grid", "LIST" to "List", "CAROUSEL" to "Carousel").forEach { (k, lbl) ->
                                        FilterChip(selected = s.shortcutsLayout == k, onClick = { s = s.copy(shortcutsLayout = k) }, label = { Text(lbl, fontSize = 11.sp) })
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("CIRCLE", "SQUIRCLE", "ROUNDED").forEach { sh ->
                                        FilterChip(selected = s.shortcutsIconShape == sh, onClick = { s = s.copy(shortcutsIconShape = sh) }, label = { Text(sh, fontSize = 11.sp) })
                                    }
                                }
                                SettingSlider("Shortcuts Icon Scale", "${"%.1f".format(s.shortcutsIconScale)}x", s.shortcutsIconScale, 0.7f..1.4f) { s = s.copy(shortcutsIconScale = it) }
                                SettingToggle("Collapse on Shortcut Click", "Closes the card after launching an app/contact", s.shortcutsCollapseOnClick) { s = s.copy(shortcutsCollapseOnClick = it) }

                                Text("Slider Style & Quick Action", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("ANDROID_15" to "Android 15", "ANDROID_16" to "Android 16", "SAMSUNG" to "Samsung").forEach { (k, lbl) ->
                                        FilterChip(selected = s.sliderStyle == k, onClick = { s = s.copy(sliderStyle = k) }, label = { Text(lbl, fontSize = 11.sp) })
                                    }
                                }
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("NONE", "WIFI", "INTERNET", "LOCK", "SCREENSHOT").forEach { qt ->
                                        FilterChip(selected = s.sliderQuickToggle == qt, onClick = { s = s.copy(sliderQuickToggle = qt) }, label = { Text(qt, fontSize = 11.sp) })
                                    }
                                }
                                SettingToggle("Use °F instead of °C", "Shows battery temperature in Fahrenheit", s.chargeShowFahrenheit) { s = s.copy(chargeShowFahrenheit = it) }
                            }
                        }
                    }

                    SettingsSegment.NOTIFS -> {
                        ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionTitle(Icons.Rounded.NotificationsActive, "Notifications Inside Capsule")
                                SettingToggle("Open Instantly", "Expand full card automatically instead of mini popup", s.notifOpenInstantly) { s = s.copy(notifOpenInstantly = it) }
                                SettingToggle("Hide System Pop-Up Notifications", "Suppress default Android heads-up banners", s.notifHideSystemPopups) { s = s.copy(notifHideSystemPopups = it) }
                                SettingToggle("Glow Effect", "Colored border glow matching the app/sender", s.notifGlowEffect) { s = s.copy(notifGlowEffect = it) }
                                SettingToggle("Auto-Remove After Viewing", "Clears notification from shade when tapped", s.notifAutoRemove) { s = s.copy(notifAutoRemove = it) }
                                SettingToggle("Show on Lock Screen", "Allow capsule notification popups while locked", s.notifShowOnLockScreen) { s = s.copy(notifShowOnLockScreen = it) }
                                SettingToggle("Show Sender Avatar", "Shows contact photo with small app badge", s.notifShowAvatar) { s = s.copy(notifShowAvatar = it) }
                                SettingToggle("Show Big Text", "Shows expanded multi-line message text", s.notifShowBigText) { s = s.copy(notifShowBigText = it) }
                                SettingToggle("Show Image Preview", "Shows photo attachments inside popup & card", s.notifShowImage) { s = s.copy(notifShowImage = it) }

                                Text("Auto-Hide Delay", style = MaterialTheme.typography.labelLarge)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(1 to "1s", 3 to "3s", 5 to "5s", 10 to "10s", 20 to "20s", 0 to "Until opened").forEach { (sec, lbl) ->
                                        FilterChip(selected = s.notifAutoHideSec == sec, onClick = { s = s.copy(notifAutoHideSec = sec) }, label = { Text(lbl, fontSize = 11.sp) })
                                    }
                                }
                                Text("Mini Capsule Left & Right Content", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("ICON" to "App Icon", "SENDER" to "Sender", "NONE" to "None").forEach { (k, lbl) ->
                                        FilterChip(selected = s.notifMiniLeft == k, onClick = { s = s.copy(notifMiniLeft = k) }, label = { Text(lbl, fontSize = 11.sp) })
                                    }
                                }
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("MESSAGE" to "Message", "SENDER" to "Sender", "COUNT" to "Count", "TIME" to "Time", "NONE" to "None").forEach { (k, lbl) ->
                                        FilterChip(selected = s.notifMiniRight == k, onClick = { s = s.copy(notifMiniRight = k) }, label = { Text(lbl, fontSize = 11.sp) })
                                    }
                                }
                                SettingToggle("Use Custom Notification Colors", "Override dynamic colors with your own palette", s.notifUseCustomColors) { s = s.copy(notifUseCustomColors = it) }
                                if (s.notifUseCustomColors) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        listOf(0xE6101014, 0xE61E142B, 0xE60B2220, 0xE6291216, 0xE6101C2E).forEach { col ->
                                            Box(modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(col)).border(if (s.notifBgColor == col) 2.5.dp else 1.dp, Color.White, CircleShape).clickable { s = s.copy(notifBgColor = col) })
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        listOf(0xFFD0BCFF, 0xFF80CBC4, 0xFFFFAB91, 0xFF90CAF9, 0xFFFFF59D).forEach { acc ->
                                            Box(modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(acc)).border(if (s.notifAccentColor == acc) 2.5.dp else 1.dp, Color.Black, CircleShape).clickable { s = s.copy(notifAccentColor = acc) })
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsSegment.SYSTEM -> {
                        ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionTitle(Icons.Rounded.Settings, "General & Launcher")
                                SettingToggle("Capsule Haptics", "Subtle vibration when a card activates or is tapped", s.hapticsEnabled) { s = s.copy(hapticsEnabled = it) }
                                Text("Launcher Icon", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("DEFAULT" to "Default", "CLASSIC" to "Classic", "NEW_YEAR" to "New Year").forEach { (k, lbl) ->
                                        FilterChip(
                                            selected = s.launcherIcon == k,
                                            onClick = {
                                                s = s.copy(launcherIcon = k)
                                                val pm = ctx.packageManager
                                                val aliases = mapOf(
                                                    "DEFAULT" to "${ctx.packageName}.MainAppActivity",
                                                    "CLASSIC" to "${ctx.packageName}.IconClassic",
                                                    "NEW_YEAR" to "${ctx.packageName}.IconNewYear"
                                                )
                                                aliases.forEach { (key, cls) ->
                                                    val state = if (key == k) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                                    else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                                                    runCatching { pm.setComponentEnabledSetting(android.content.ComponentName(ctx, cls), state, android.content.pm.PackageManager.DONT_KILL_APP) }
                                                }
                                            },
                                            label = { Text(lbl, fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }
                        ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionTitle(Icons.Rounded.VisibilityOff, "Status Bar Icon Hiding (Shizuku)")
                                Text("Requires Shizuku permission to hide system status bar icons.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                SettingToggle("Hide Clock", "Hides status bar clock", hideClock) { hideClock = it; ShizukuHelper.applyStatusBarBlacklist(ctx, hideClock, hideNotif, hideSystem) }
                                SettingToggle("Hide Notification Icons", "Hides small app icons in status bar", hideNotif) { hideNotif = it; ShizukuHelper.applyStatusBarBlacklist(ctx, hideClock, hideNotif, hideSystem) }
                                SettingToggle("Hide System Icons", "Hides Wi-Fi, Signal & Battery icons", hideSystem) { hideSystem = it; ShizukuHelper.applyStatusBarBlacklist(ctx, hideClock, hideNotif, hideSystem) }
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { onSave(s) },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Icon(Icons.Rounded.Check, null)
            Spacer(Modifier.width(8.dp))
            Text("Apply & Save Settings", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(12.dp))
    }
}

private fun shaderDescription(fx: String): String = when (fx) {
    "GLOW" -> "Glow: Soft pulsing edge highlight"
    "HOLOGRAM" -> "Hologram: Subtle RGB chromatic wave shift"
    "COLOR_SHIFT" -> "Color Shift: Shifting iridescent tint"
    "PIXELATE" -> "Pixelate: Retro mosaic pixel texture"
    "DITHER" -> "Dither: Fine analog film-grain texture"
    "PARTICLES" -> "Particles: Twinkling micro-sparkles across the pill"
    "MATTE" -> "Matte: Soft diffused surface finish"
    "CUTOUT_GRADIENT" -> "Cutout Gradient: Moving diagonal light sheen"
    "SOFT_LIGHT" -> "Soft Light: Gentle ambient top-to-bottom glow"
    "WAVES" -> "Waves: Subtle horizontal liquid ripple"
    "RAIN" -> "Rain: Flowing shimmer distortion"
    "SOFT_GLASS" -> "Soft Glass: Clean frosted surface"
    else -> "Glass: Crisp dark translucent pill"
}

private fun rippleDescription(r: String): String = when (r) {
    "RING" -> "Ring: Expanding circular wave on touch"
    "PRISM" -> "Prism: Dual cyan & magenta refracting rings"
    "SPARKLES" -> "Sparkles: Bursting golden star particles"
    "GRADIENT" -> "Gradient: Smooth radial color bloom"
    "DISTORTION" -> "Distortion: Double shockwave pulse"
    else -> "None: No touch ripple effect"
}

@Composable
private fun SectionTitle(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
private fun SettingToggle(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GestureSelector(label: String, current: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val curKind = runCatching { GestureKind.valueOf(current) }.getOrDefault(GestureKind.NONE)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 14.sp)
        Box {
            FilledTonalButton(onClick = { expanded = true }) { Text(curKind.label, fontSize = 12.sp) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                GestureKind.entries.forEach { gk ->
                    DropdownMenuItem(
                        text = { Text(gk.label) },
                        onClick = { onSelect(gk.name); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressivePillSelector(
    options: List<Pair<String, String>>,
    selected: String,
    scrollable: Boolean = false,
    onSelect: (String) -> Unit
) {
    val rowMod = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        .let { if (scrollable) it.horizontalScroll(rememberScrollState()) else it }
        .padding(4.dp)
    Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (key, label) ->
            val sel = selected == key
            Box(
                modifier = Modifier
                    .let { if (scrollable) it else it.weight(1f) }
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable { onSelect(key) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 11.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SettingSlider(label: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(valueLabel, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
