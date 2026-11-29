package com.yourname.capsule.overlay

import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.yourname.capsule.data.CapsuleDatabase
import com.yourname.capsule.data.CapsuleSettings
import com.yourname.capsule.data.CardType
import com.yourname.capsule.data.Shortcut
import com.yourname.capsule.service.CapsuleNotificationListener
import com.yourname.capsule.widget.WidgetHost
import com.yourname.capsule.widget.WidgetPickerActivity
import kotlinx.coroutines.delay

@Composable
fun ExpandedCardPanel(
    cardType: CardType,
    settings: CapsuleSettings = CapsuleSettings(),
    timeProvider: () -> Float = { 0f },
    onCollapse: () -> Unit
) {
    val ctx = LocalContext.current
    val wallpaperAccent = remember(ctx) { dynamicDarkColorScheme(ctx).primary }
    val mediaTrack = MediaBridge.nowPlaying.value
    val cardAccent = if (mediaTrack != null && settings.playerUseCoverColors) Color(mediaTrack.dominantColor) else wallpaperAccent
    val animChargePct by androidx.compose.animation.core.animateIntAsState(
        targetValue = CapsuleOverlay.chargePercent.intValue,
        animationSpec = tween(320),
        label = "cardChargePct"
    )
    val isNight = isSystemInDarkTheme()
    val bgCol = Color(
        if (cardType == CardType.NOTIFICATIONS && settings.notifUseCustomColors) settings.notifBgColor
        else if (isNight) settings.nightBgColor else settings.dayBgColor
    )
    val panelShape = RoundedCornerShape(if (settings.cardDesign == "CLASSIC") 18.dp else 28.dp)
    val borderCol = Color(settings.outlineColor).copy(alpha = settings.outlineAlpha.coerceIn(0f, 1f))

    LaunchedEffect(cardType) {
        if (cardType == CardType.SEARCH || cardType == CardType.BARCODE) {
            CapsuleOverlay.setFocusable(true)
        }
    }
    DisposableEffect(Unit) {
        onDispose { CapsuleOverlay.setFocusable(false) }
    }

    Column(
        Modifier
            .width(356.dp)
            .padding(10.dp)
            .let { if (settings.shadowEnabled) it.shadow(14.dp, panelShape) else it }
            .clip(panelShape)
            .let { CapsuleShaders.apply(it, settings.glassEffect, timeProvider) }
            .background(bgCol)
            .let {
                if (settings.outlineWidthDp > 0f) it.border(settings.outlineWidthDp.dp, borderCol, panelShape)
                else it
            }
            .pointerInput(Unit) {
                var dragY = 0f
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragY < -50f) onCollapse()
                        dragY = 0f
                    },
                    onVerticalDrag = { _, amt -> dragY += amt }
                )
            }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (cardType) {
                    CardType.NOTIFICATIONS -> "Notifications"
                    CardType.MEDIA -> "Media Player"
                    CardType.PROGRESS -> "Live Updates"
                    CardType.CHARGING -> "Charging"
                    CardType.CALL -> "Call"
                    CardType.FLASHLIGHT -> "Flashlight"
                    CardType.TIMER -> "Timer & Stopwatch"
                    CardType.SHORTCUTS -> "Shortcuts"
                    CardType.SLIDER -> "Brightness & Volume"
                    CardType.BARCODE -> "Barcode / QR"
                    CardType.WIDGET -> "Widgets"
                    CardType.SEARCH -> "App Search"
                },
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold
            )
            IconButton(
                onClick = onCollapse,
                modifier = Modifier.size(32.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f))
            ) {
                Icon(Icons.Rounded.Close, "Close", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(10.dp))

        when (cardType) {
            CardType.NOTIFICATIONS -> NotificationsCardPanel(settings, onCollapse)
            CardType.MEDIA -> MediaCardContent(settings, onCollapse)
            CardType.PROGRESS -> {
                val p = CapsuleOverlay.progressInfo.value
                if (p != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(p.title.ifBlank { "Downloading" }, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${p.pct}%", color = cardAccent, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { p.pct / 100f },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = cardAccent, trackColor = Color(0x33FFFFFF)
                    )
                } else Text("No active progress", color = Color.Gray)
            }
            CardType.CHARGING -> {
                val tempStr = if (settings.chargeShowFahrenheit) {
                    "%.1f°F".format(CapsuleOverlay.chargeTempC.floatValue * 9f / 5f + 32f)
                } else {
                    "%.1f°C".format(CapsuleOverlay.chargeTempC.floatValue)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("⚡ ${CapsuleOverlay.chargeType.value} ($tempStr)", color = Color.White, fontSize = 14.sp)
                        Text("${animChargePct}%", color = cardAccent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { (animChargePct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = cardAccent,
                        trackColor = Color(0x33FFFFFF)
                    )
                }
            }
            CardType.FLASHLIGHT -> FlashCardContent()
            CardType.SHORTCUTS -> ShortcutsCardContent(ctx, settings, onCollapse)
            CardType.SLIDER -> SliderCardContent(ctx, settings, onCollapse)
            CardType.BARCODE -> BarcodeCardContent()
            CardType.SEARCH -> SearchCardContent()
            CardType.TIMER -> {
                val clock = CapsuleOverlay.clockTimerEvent.value
                if (clock != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(clock.label, color = Color.LightGray, fontSize = 13.sp)
                        Text(clock.timeText, color = Color.White, fontSize = 28.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            clock.addMinuteIntent?.let { pi ->
                                AssistChip(onClick = { runCatching { pi.send() } }, label = { Text("+1 min") })
                            }
                            clock.toggleIntent?.let { pi ->
                                Button(onClick = { runCatching { pi.send() } }) { Text("Pause / Resume") }
                            }
                        }
                    }
                } else {
                    TimerCardContent()
                }
            }
            CardType.CALL -> CallCardPanel(ctx)
            CardType.WIDGET -> WidgetCardPanel(ctx, onCollapse)
        }
    }
}

@Composable
private fun NotificationsCardPanel(settings: CapsuleSettings, onCollapse: () -> Unit) {
    val ctx = LocalContext.current
    val notifs = CapsuleOverlay.notifications.toList()
    if (notifs.isEmpty()) {
        Text("No notifications", color = Color.Gray)
        return
    }
    var replyingKey by remember { mutableStateOf<String?>(null) }
    var replyText by remember { mutableStateOf("") }
    LaunchedEffect(replyingKey) {
        CapsuleOverlay.setFocusable(replyingKey != null)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        notifs.take(4).forEach { n ->
            val thumb = if (settings.notifShowAvatar) (n.avatarBitmap ?: n.appIcon) else n.appIcon
            val body = if (settings.notifShowBigText && n.bigText.isNotBlank()) n.bigText else n.text
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .pointerInput(n.key) {
                        var dy = 0f
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dy < -40f) {
                                    CapsuleNotificationListenerProxy.dismiss(n.key)
                                    CapsuleOverlay.notifications.remove(n)
                                }
                                dy = 0f
                            },
                            onVerticalDrag = { _, amt -> dy += amt }
                        )
                    }
                    .padding(10.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (thumb != null) {
                        Box(Modifier.size(36.dp)) {
                            Image(
                                bitmap = thumb.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                            if (settings.notifShowAvatar && n.avatarBitmap != null && n.appIcon != null) {
                                Image(
                                    bitmap = n.appIcon.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp).clip(CircleShape).align(Alignment.BottomEnd)
                                )
                            }
                        }
                    }
                    Column(Modifier.weight(1f).clickable {
                        runCatching { n.contentIntent?.send() }
                        if (settings.notifAutoRemove) {
                            CapsuleNotificationListenerProxy.dismiss(n.key)
                            CapsuleOverlay.notifications.remove(n)
                        }
                        onCollapse()
                    }) {
                        Text(n.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(body, color = Color.LightGray, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    if (settings.notifShowImage && n.bigPicture != null) {
                        Image(
                            bitmap = n.bigPicture.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (n.replyIntent != null && n.remoteInput != null) {
                        TextButton(onClick = { replyingKey = if (replyingKey == n.key) null else n.key }) {
                            Text("Reply", color = Color(0xFFD0BCFF), fontSize = 12.sp)
                        }
                    }
                    TextButton(onClick = {
                        runCatching { n.seenIntent?.send() }
                        CapsuleOverlay.notifications.remove(n)
                    }) {
                        Text("Seen", color = Color(0xFF80CBC4), fontSize = 12.sp)
                    }
                    TextButton(onClick = {
                        CapsuleNotificationListenerProxy.dismiss(n.key)
                        CapsuleOverlay.notifications.remove(n)
                    }) { Text("✓", color = Color.White, fontSize = 13.sp) }
                }
                if (replyingKey == n.key && n.replyIntent != null && n.remoteInput != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            placeholder = { Text("Reply...", color = Color.Gray) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val intent = Intent()
                            val bundle = Bundle().apply { putCharSequence(n.remoteInput.resultKey, replyText) }
                            RemoteInput.addResultsToIntent(arrayOf(n.remoteInput), intent, bundle)
                            runCatching { n.replyIntent.send(ctx, 0, intent) }
                            replyText = ""
                            replyingKey = null
                            CapsuleOverlay.setFocusable(false)
                        }) { Text("Send") }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallCardPanel(ctx: Context) {
    val call = CapsuleOverlay.callEvent.value
    val label = call?.caller ?: CapsuleOverlay.incomingNumber.ifBlank { "No active call" }
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var speakerOn by remember { mutableStateOf(am.isSpeakerphoneOn) }
    var muted by remember { mutableStateOf(am.isMicrophoneMute) }
    var elapsedSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(call?.key) {
        elapsedSec = 0
        if (call != null) {
            while (true) {
                delay(1000)
                elapsedSec++
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("📞 $label", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (call != null) {
                Text("%02d:%02d".format(elapsedSec / 60, elapsedSec % 60), color = Color(0xFF80CBC4), fontSize = 13.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (call?.answerIntent != null) {
                Button(onClick = { runCatching { call.answerIntent.send() } }) { Text("Answer") }
            } else {
                Button(onClick = { MediaBridge.launchApp("com.android.dialer") }) { Text("Dialer") }
            }
            val endPi = call?.declineIntent ?: call?.hangupIntent
            OutlinedButton(onClick = {
                if (endPi != null) {
                    runCatching { endPi.send() }
                } else {
                    val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                    @Suppress("DEPRECATION")
                    runCatching { tm?.endCall() }
                }
            }) { Text("End") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = speakerOn,
                onClick = { speakerOn = !speakerOn; runCatching { am.isSpeakerphoneOn = speakerOn } },
                label = { Text("Speaker", fontSize = 11.sp) }
            )
            FilterChip(
                selected = muted,
                onClick = { muted = !muted; runCatching { am.isMicrophoneMute = muted } },
                label = { Text("Mute", fontSize = 11.sp) }
            )
        }
    }
}

@Composable
private fun WidgetCardPanel(ctx: Context, onCollapse: () -> Unit) {
    val widgetId by CapsuleOverlay.boundWidgetId
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (widgetId != -1) {
            AndroidView(
                factory = { c ->
                    WidgetHost.createView(c, widgetId) ?: android.widget.TextView(c).apply {
                        text = "Widget unavailable"
                        setTextColor(android.graphics.Color.WHITE)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(16.dp))
            )
        } else {
            Text("No widget selected yet.", color = Color.Gray)
        }
        Button(onClick = {
            onCollapse()
            ctx.startActivity(Intent(ctx, WidgetPickerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }) { Text("Pick Widget") }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(totalSec / 60L, totalSec % 60L)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaCardContent(settings: CapsuleSettings = CapsuleSettings(), onCollapse: () -> Unit = {}) {
    val t = MediaBridge.nowPlaying.value
    if (t == null) { Text("No media playing", color = Color.Gray); return }

    var livePosMs by remember(t.title, t.positionMs) { mutableLongStateOf(t.livePositionMs()) }
    var dragging by remember { mutableStateOf(false) }
    var showSeekbar by remember(settings.playerShowSlider, settings.playerMiniMode) {
        mutableStateOf(settings.playerShowSlider && !settings.playerMiniMode)
    }

    LaunchedEffect(t.playing, t.title) {
        while (t.playing) {
            if (!dragging) livePosMs = t.livePositionMs()
            delay(1000)
        }
    }

    LaunchedEffect(settings.playerAutoCollapseSec, t.title) {
        if (settings.playerAutoCollapseSec > 0) {
            delay(settings.playerAutoCollapseSec * 1000L)
            onCollapse()
        }
    }

    val rot = rememberInfiniteTransition(label = "vinyl")
    val angle by rot.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing)),
        label = "deg"
    )
    val accent = if (settings.playerUseCoverColors) Color(t.dominantColor) else Color(0xFFD0BCFF)
    val coverShape = when (settings.playerCoverShape) {
        "SQUIRCLE" -> RoundedCornerShape(18.dp)
        "ROUNDED" -> RoundedCornerShape(12.dp)
        else -> if (settings.playerRotatingCover) CircleShape else RoundedCornerShape(12.dp)
    }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { showSeekbar = !showSeekbar }
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(coverShape)
                        .let { if (settings.playerCoverBorder) it.border(1.5.dp, accent.copy(alpha = 0.7f), coverShape) else it }
                        .rotate(if (settings.playerRotatingCover && t.playing) angle else 0f)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    if (t.albumArt != null) {
                        Image(
                            t.albumArt.asImageBitmap(),
                            null,
                            modifier = Modifier.fillMaxSize().let {
                                if (settings.playerFlipCover) it.rotate(180f) else it
                            },
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text("🎵", fontSize = 18.sp)
                    }
                    when (settings.playerCoverEffect) {
                        "FADE" -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)))))
                        "RADIAL" -> Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.Transparent, accent.copy(alpha = 0.35f)))))
                    }
                }
                if (settings.playerShowAppIcon && t.appIcon != null) {
                    Image(
                        bitmap = t.appIcon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp).clip(CircleShape).align(Alignment.BottomEnd)
                    )
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .combinedClickable(onClick = { MediaBridge.launchApp(t.pkg) }, onLongClick = { showSeekbar = !showSeekbar })
            ) {
                Text(t.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.artist, color = Color.LightGray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (settings.playerShowAppIcon) {
                    Text(t.appName, color = accent, fontSize = 10.sp, maxLines = 1)
                }
            }
            if (settings.playerShowEqualizer && t.playing) {
                Text("ılı", color = accent, fontSize = 18.sp)
            }
        }

        val seekBarBlock: @Composable () -> Unit = {
            if (showSeekbar && t.durationMs > 0) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (settings.playerTimePosition == "SIDES") {
                        Text(formatMs(livePosMs), color = Color.LightGray, fontSize = 10.sp)
                    }
                    Slider(
                        value = livePosMs.toFloat().coerceIn(0f, t.durationMs.toFloat()),
                        onValueChange = { dragging = true; livePosMs = it.toLong() },
                        onValueChangeFinished = { dragging = false; MediaBridge.seekTo(livePosMs) },
                        valueRange = 0f..t.durationMs.toFloat(),
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier.weight(1f).height(26.dp)
                    )
                    if (settings.playerTimePosition == "SIDES") {
                        Text(formatMs(t.durationMs), color = Color.LightGray, fontSize = 10.sp)
                    }
                }
                if (settings.playerTimePosition == "BELOW") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatMs(livePosMs), color = Color.LightGray, fontSize = 10.sp)
                        Text(formatMs(t.durationMs), color = Color.LightGray, fontSize = 10.sp)
                    }
                }
            }
        }

        if (settings.playerSeekbarLayout == "INLINE") {
            seekBarBlock()
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = { MediaBridge.sendCommand("previous") }) {
                Icon(Icons.Rounded.SkipPrevious, "Previous")
            }
            FilledIconButton(
                onClick = { MediaBridge.sendCommand("play_pause") },
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = accent, contentColor = Color.Black),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(if (t.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause")
            }
            FilledTonalIconButton(onClick = { MediaBridge.sendCommand("next") }) {
                Icon(Icons.Rounded.SkipNext, "Next")
            }
        }
        if (settings.playerSeekbarLayout != "INLINE") {
            seekBarBlock()
        }
    }
}

@Composable
fun FlashCardContent() {
    var on by CapsuleOverlay.torchOn
    val maxLvl by CapsuleOverlay.torchMaxStrength
    val curLvl by CapsuleOverlay.torchStrength
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { MediaBridge.toggleTorch() }) { Text(if (on) "Torch OFF" else "Torch ON") }
        if (maxLvl > 1) {
            Text("Torch Brightness ($curLvl / $maxLvl)", color = Color.White, fontSize = 12.sp)
            Slider(
                value = curLvl.toFloat(),
                onValueChange = { MediaBridge.setTorchStrength(it.toInt().coerceAtLeast(1)) },
                valueRange = 1f..maxLvl.toFloat()
            )
        }
    }
}

private fun loadAppIconBitmap(ctx: Context, pkg: String): Bitmap? = runCatching {
    val d = ctx.packageManager.getApplicationIcon(pkg)
    if (d is BitmapDrawable && d.bitmap != null) d.bitmap
    else {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); d.setBounds(0, 0, 96, 96); d.draw(c); b
    }
}.getOrNull()

@Composable
fun ShortcutsCardContent(ctx: Context, settings: CapsuleSettings = CapsuleSettings(), onCollapse: () -> Unit = {}) {
    val view = LocalView.current
    var customShortcuts by remember { mutableStateOf<List<Shortcut>>(emptyList()) }
    LaunchedEffect(Unit) {
        customShortcuts = runCatching { CapsuleDatabase.get(ctx).cardDao().shortcuts(1L) }.getOrDefault(emptyList())
    }
    val iconShape = when (settings.shortcutsIconShape) {
        "ROUNDED" -> RoundedCornerShape(10.dp)
        "SQUIRCLE" -> RoundedCornerShape(14.dp)
        else -> CircleShape
    }
    val iconDp = (38f * settings.shortcutsIconScale.coerceIn(0.7f, 1.4f)).dp

    val onShortcutClick: (Shortcut) -> Unit = { s ->
        if (settings.hapticsEnabled) view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
        when (s.kind) {
            "APP" -> ctx.packageManager.getLaunchIntentForPackage(s.target)?.let {
                ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "CONTACT" -> runCatching {
                ctx.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:${s.target}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "BROADCAST" -> {
                val intent = Intent(s.target).apply {
                    val kv = s.extrasJson?.split("=", limit = 2)
                    if (kv != null && kv.size == 2 && kv[0].isNotBlank()) putExtra(kv[0], kv[1])
                }
                ctx.sendBroadcast(intent)
            }
        }
        if (settings.shortcutsCollapseOnClick) onCollapse()
    }

    @Composable
    fun ShortcutBadge(s: Shortcut) {
        val bmp = remember(s.kind, s.target) {
            if (s.kind == "APP") loadAppIconBitmap(ctx, s.target) else null
        }
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = s.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(iconDp).clip(iconShape)
            )
        } else {
            Box(
                modifier = Modifier.size(iconDp).clip(iconShape).background(Color(0xFF4F378B)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    when (s.kind) {
                        "CONTACT" -> s.label.take(1).uppercase().ifBlank { "☎" }
                        "BROADCAST" -> "⚡"
                        else -> s.label.take(1).uppercase()
                    },
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }

    if (customShortcuts.isNotEmpty()) {
        when (settings.shortcutsLayout) {
            "LIST" -> {
                LazyColumn(modifier = Modifier.heightIn(max = 200.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(customShortcuts) { s ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.08f)).clickable { onShortcutClick(s) }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ShortcutBadge(s)
                            Text(s.label.ifBlank { s.target }, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            "CAROUSEL" -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(customShortcuts) { s ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(64.dp).clickable { onShortcutClick(s) }
                        ) {
                            ShortcutBadge(s)
                            Spacer(Modifier.height(4.dp))
                            Text(s.label.ifBlank { s.target }, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            else -> {
                LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.height(180.dp)) {
                    items(customShortcuts) { s ->
                        Column(Modifier.padding(6.dp).clickable { onShortcutClick(s) }, horizontalAlignment = Alignment.CenterHorizontally) {
                            ShortcutBadge(s)
                            Spacer(Modifier.height(4.dp))
                            Text(s.label.ifBlank { s.target }, color = Color.White, fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        return
    }

    val pm = ctx.packageManager
    val launchables = remember { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0) }
    LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.height(240.dp)) {
        items(launchables.take(16)) { ri ->
            val pkg = ri.activityInfo.packageName
            val bmp = remember(pkg) { loadAppIconBitmap(ctx, pkg) }
            Column(
                Modifier.padding(6.dp).clickable {
                    if (settings.hapticsEnabled) view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    ctx.startActivity(pm.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    if (settings.shortcutsCollapseOnClick) onCollapse()
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (bmp != null) {
                    Image(bitmap = bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.size(iconDp).clip(iconShape))
                }
                Spacer(Modifier.height(4.dp))
                Text(ri.loadLabel(pm).toString(), color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun SliderCardContent(ctx: Context, settings: CapsuleSettings = CapsuleSettings(), onCollapse: () -> Unit = {}) {
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    var vol by remember { mutableIntStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var bright by remember { mutableFloatStateOf(Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 100).toFloat()) }

    LaunchedEffect(settings.sliderAutoHideSec) {
        if (settings.sliderAutoHideSec > 0) {
            delay(settings.sliderAutoHideSec * 1000L)
            onCollapse()
        }
    }

    val thumbCol = when (settings.sliderStyle) {
        "SAMSUNG" -> Color(0xFF8AB4F8)
        "ANDROID_15" -> Color(0xFFD0BCFF)
        else -> Color(0xFFA8C7FA)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("☀️ Brightness (${(bright * 100 / 255).toInt()}%)", color = Color.White, fontSize = 13.sp)
        Slider(
            value = bright, onValueChange = { bright = it },
            valueRange = 0f..255f, onValueChangeFinished = {
                runCatching {
                    Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, bright.toInt())
                }
            },
            colors = SliderDefaults.colors(thumbColor = thumbCol, activeTrackColor = thumbCol, inactiveTrackColor = Color(0x33FFFFFF))
        )
        Text("🔊 Volume ($vol / ${am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)})", color = Color.White, fontSize = 13.sp)
        Slider(
            value = vol.toFloat(),
            onValueChange = { vol = it.toInt(); am.setStreamVolume(AudioManager.STREAM_MUSIC, vol, 0) },
            valueRange = 0f..am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat(),
            colors = SliderDefaults.colors(thumbColor = thumbCol, activeTrackColor = thumbCol, inactiveTrackColor = Color(0x33FFFFFF))
        )
        if (settings.sliderQuickToggle != "NONE") {
            FilledTonalButton(onClick = {
                when (settings.sliderQuickToggle) {
                    "WIFI" -> CapsuleOverlay.systemAction(SystemAction.SETTINGS_WIFI)
                    "INTERNET" -> CapsuleOverlay.systemAction(SystemAction.SETTINGS_NETWORK)
                    "LOCK" -> CapsuleOverlay.systemAction(SystemAction.LOCK)
                    "SCREENSHOT" -> CapsuleOverlay.systemAction(SystemAction.SCREENSHOT)
                }
            }) {
                Text("Quick: ${settings.sliderQuickToggle}")
            }
        }
    }
}
