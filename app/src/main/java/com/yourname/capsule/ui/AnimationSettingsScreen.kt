package com.yourname.capsule.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourname.capsule.data.CapsuleSettings
import com.yourname.capsule.overlay.CapsuleEffectCanvas
import kotlinx.coroutines.delay

@Composable
fun AnimationSettingsScreen(
    settings: CapsuleSettings,
    onSave: (CapsuleSettings) -> Unit,
    onBack: () -> Unit
) {
    var s by remember(settings) { mutableStateOf(settings) }
    val apply: (CapsuleSettings) -> Unit = { next ->
        s = next
        onSave(next)
    }
    var nightPreview by remember { mutableStateOf(true) }
    var previewMode by remember { mutableStateOf("COLLAPSED") } // COLLAPSED, MINI, NOTIF
    var animateTrigger by remember { mutableIntStateOf(0) }

    val durationPct = (s.animSpeed * 100f).toInt().coerceIn(50, 200)
    val damping = when {
        s.reduceAnimations -> Spring.DampingRatioNoBouncy
        s.bounce == "NONE" -> Spring.DampingRatioNoBouncy
        s.bounce == "HIGH" -> 0.50f
        s.bounce == "HIGHEST" -> 0.34f
        else -> Spring.DampingRatioMediumBouncy
    }
    val stiffness = if (s.reduceAnimations) Spring.StiffnessHigh
    else Spring.StiffnessMediumLow / s.animSpeed.coerceIn(0.5f, 2f)

    val previewMini = previewMode != "COLLAPSED"
    val targetW = when (previewMode) {
        "NOTIF" -> 276f
        "MINI" -> 216f
        else -> 26f
    }
    val targetH = when (previewMode) {
        "NOTIF" -> 54f
        "MINI" -> 40f
        else -> 26f
    }
    val animW by animateFloatAsState(
        targetValue = targetW,
        animationSpec = spring(dampingRatio = damping, stiffness = stiffness),
        label = "w"
    )
    val animH by animateFloatAsState(
        targetValue = targetH,
        animationSpec = spring(dampingRatio = damping, stiffness = stiffness),
        label = "h"
    )

    // When "Animate" button is pressed, play Collapse -> Mini/Notif -> Collapse smoothly
    LaunchedEffect(animateTrigger) {
        if (animateTrigger > 0) {
            val target = if (previewMode == "NOTIF") "NOTIF" else "MINI"
            previewMode = target
            delay((950 * s.animSpeed.coerceIn(0.5f, 2f)).toLong())
            previewMode = "COLLAPSED"
        }
    }

    val entryColor = when (s.entryAnimColorSource) {
        "WHITE" -> Color.White
        "DYNAMIC" -> Color(0xFF80CBC4)
        else -> Color(0xFFD0BCFF)
    }

    val surfaceBg = Color(0xFF141418)
    val cardBg = Color(0xFF202026)
    val segBg = Color(0xFF2B2B33)
    val segSelected = Color(0xFF3E3E48)

    Box(modifier = Modifier.fillMaxSize().background(surfaceBg).systemBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar matching original: (<-) Animations  [Day | Night]
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(cardBg).clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Text("Animations", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                }

                // Day / Night Preview Toggle Pill
                Row(
                    modifier = Modifier.clip(CircleShape).background(cardBg).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape)
                            .background(if (!nightPreview) Color.White else Color.Transparent)
                            .clickable { nightPreview = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.WbSunny, null, tint = if (!nightPreview) Color.Black else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape)
                            .background(if (nightPreview) Color.White else Color.Transparent)
                            .clickable { nightPreview = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DarkMode, null, tint = if (nightPreview) Color.Black else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Scrollable Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Night / Day Preview Box with Camera Punch-Hole Dot
                Text(if (nightPreview) "Night preview" else "Day preview", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (nightPreview) Color(0xFF343437) else Color(0xFFE5E5EA))
                        .clickable { previewMode = if (previewMode == "COLLAPSED") "MINI" else "COLLAPSED" }
                        .padding(top = 12.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val capsuleBg = if (nightPreview) Color(0xFF0B0B0E) else Color(0xFF141418)
                    val offsetY = if (s.entryAnimStyle == "ROBOT" && previewMini) 6.dp else 0.dp
                    Box(
                        modifier = Modifier
                            .padding(top = offsetY)
                            .width(animW.dp)
                            .height(animH.dp)
                            .clip(RoundedCornerShape(50))
                            .background(capsuleBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (s.lottieEffect != "NONE" && previewMini) {
                            CapsuleEffectCanvas(
                                lottieEffect = s.lottieEffect,
                                rippleStyle = "NONE",
                                rippleProgress = 0f,
                                accentColor = entryColor,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        // Camera Punch-Hole Dot always at center-top inside capsule
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Black)
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = previewMini && animW > 110f,
                            enter = fadeIn(tween(150)),
                            exit = fadeOut(tween(100))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (previewMode == "NOTIF") {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF43A047)), contentAlignment = Alignment.Center) {
                                            Text("M", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Column {
                                            Text("Michael", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Text("Hey, feed the cat!", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
                                        }
                                    }
                                } else {
                                    Icon(Icons.Rounded.MusicNote, null, tint = Color(0xFFD0BCFF), modifier = Modifier.size(16.dp))
                                    Icon(Icons.Rounded.GraphicEq, null, tint = Color(0xFFD0BCFF), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // Preview state: Collapsed | Mini | Notif
                Text("Preview state", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cardBg).padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SegmentOption(
                        selected = previewMode == "COLLAPSED",
                        icon = Icons.Rounded.RadioButtonUnchecked,
                        label = "Collapsed",
                        selectedBg = segSelected,
                        modifier = Modifier.weight(1f)
                    ) { previewMode = "COLLAPSED" }
                    SegmentOption(
                        selected = previewMode == "MINI",
                        icon = Icons.Rounded.Crop75,
                        label = "Mini",
                        selectedBg = segSelected,
                        modifier = Modifier.weight(1f)
                    ) { previewMode = "MINI" }
                    SegmentOption(
                        selected = previewMode == "NOTIF",
                        icon = Icons.Rounded.Notifications,
                        label = "Notif",
                        selectedBg = segSelected,
                        modifier = Modifier.weight(1f)
                    ) { previewMode = "NOTIF" }
                }

                // Expand animation style + Reset
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Expand animation style", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "Reset",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                            apply(s.copy(entryAnimStyle = "FRUIT", bounce = "NORMAL", animSpeed = 1f, reduceAnimations = false))
                        }.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cardBg).padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SegmentOption(
                        selected = s.entryAnimStyle == "FRUIT",
                        icon = Icons.Rounded.Spa,
                        label = "Like a Fruit",
                        selectedBg = segSelected,
                        modifier = Modifier.weight(1f)
                    ) { apply(s.copy(entryAnimStyle = "FRUIT")); animateTrigger++ }
                    SegmentOption(
                        selected = s.entryAnimStyle == "ROBOT",
                        icon = Icons.Rounded.SmartToy,
                        label = "Like a Robot",
                        selectedBg = segSelected,
                        modifier = Modifier.weight(1f)
                    ) { apply(s.copy(entryAnimStyle = "ROBOT")); animateTrigger++ }
                }

                // Bounce intensity: None | Normal | High | Max
                Text("Bounce intensity", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cardBg).padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        Triple("NONE", "None", Icons.Rounded.Remove),
                        Triple("NORMAL", "Normal", Icons.Rounded.ArrowUpward),
                        Triple("HIGH", "High", Icons.Rounded.NorthEast),
                        Triple("HIGHEST", "Max", Icons.Rounded.AutoAwesome)
                    ).forEach { (k, lbl, ic) ->
                        val sel = s.bounce == k
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (sel) segSelected else Color.Transparent)
                                .clickable { apply(s.copy(bounce = k)); animateTrigger++ }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(ic, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(lbl, color = Color.White, fontSize = 11.sp)
                        }
                    }
                }

                // Animation duration: 100%  [ - ]  [••••|•••••••]  [ + ]
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Animation duration", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("$durationPct%", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(segBg).clickable {
                            apply(s.copy(animSpeed = (s.animSpeed - 0.1f).coerceIn(0.5f, 2.0f)))
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("−", color = Color.White, fontSize = 20.sp)
                    }

                    DottedExpressiveSlider(
                        value = s.animSpeed,
                        range = 0.5f..2.0f,
                        onValueChange = { apply(s.copy(animSpeed = it)) },
                        modifier = Modifier.weight(1f).height(38.dp)
                    )

                    Box(
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(segBg).clickable {
                            apply(s.copy(animSpeed = (s.animSpeed + 0.1f).coerceIn(0.5f, 2.0f)))
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+", color = Color.White, fontSize = 20.sp)
                    }
                }

                // Other -> Reduce animations
                Text("Other", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cardBg).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Reduce animations", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text("Might be helpful for less powerful devices", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    }
                    Switch(
                        checked = s.reduceAnimations,
                        onCheckedChange = { apply(s.copy(reduceAnimations = it)) }
                    )
                }

                // Content Animation
                Text("Content animation", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("NONE" to "No animation", "FADE" to "Fade", "SLIDE" to "Slide", "SCALE" to "Scale").forEach { (k, lbl) ->
                        FilterChip(
                            selected = s.contentAnim == k,
                            onClick = { apply(s.copy(contentAnim = k)); animateTrigger++ },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }

                // Entry Effects (Lottie)
                Text("Entry animation", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("NONE" to "None", "GLYPH" to "Glyph", "HALFTONE" to "Halftone", "HALO" to "Halo", "PIXELS" to "Pixels", "RADAR" to "Radar", "SPRINKLES" to "Sprinkles", "VICE" to "Vice", "WAVY" to "Wavy").forEach { (k, lbl) ->
                        FilterChip(
                            selected = s.lottieEffect == k,
                            onClick = { apply(s.copy(lottieEffect = k)); animateTrigger++ },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }

                // Entry animation color source
                Text("Entry animation color source", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ACCENT" to "Accent", "WHITE" to "White", "DYNAMIC" to "App / Cover Color").forEach { (k, lbl) ->
                        FilterChip(
                            selected = s.entryAnimColorSource == k,
                            onClick = { apply(s.copy(entryAnimColorSource = k)); animateTrigger++ },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(92.dp))
            }
        }

        // Floating Bottom Toolbar matching original: [↺]  [👁 Animate]  [✓]
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .shadow(10.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFF2F2F7))
                    .clickable {
                        s = s.copy(entryAnimStyle = "FRUIT", bounce = "NORMAL", animSpeed = 1f, reduceAnimations = false, lottieEffect = "NONE")
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Refresh, "Reset", tint = Color.Black)
            }

            Row(
                modifier = Modifier
                    .height(54.dp)
                    .shadow(10.dp, RoundedCornerShape(27.dp))
                    .clip(RoundedCornerShape(27.dp))
                    .background(Color(0xFFE6E6EC))
                    .clickable { animateTrigger++ }
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Visibility, null, tint = Color.Black, modifier = Modifier.size(20.dp))
                Text("Animate", color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }

            Box(
                modifier = Modifier
                    .size(54.dp)
                    .shadow(10.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFF2F2F7))
                    .clickable {
                        onSave(s)
                        onBack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Check, "Save", tint = Color.Black)
            }
        }
    }
}

@Composable
private fun SegmentOption(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selectedBg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) selectedBg else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 11.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun DottedExpressiveSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val frac = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .pointerInput(range) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onValueChange(range.start + f * (range.endInclusive - range.start))
                }
            }
            .pointerInput(range) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val f = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onValueChange(range.start + f * (range.endInclusive - range.start))
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val trackH = 18.dp.toPx()
            val topY = (h - trackH) / 2f
            val thumbX = w * frac

            // Inactive track
            drawRoundRect(
                color = Color(0xFF3E3E46),
                topLeft = Offset(0f, topY),
                size = Size(w, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
            )
            // Active white track
            if (thumbX > 4f) {
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(0f, topY),
                    size = Size(thumbX.coerceIn(0f, w), trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
            }
            // Dots along track
            val dotCount = 15
            for (i in 1 until dotCount) {
                val dx = (i / dotCount.toFloat()) * w
                val dotCol = if (dx < thumbX) Color(0xFF202026) else Color.White.copy(alpha = 0.55f)
                drawCircle(dotCol, radius = 2.dp.toPx(), center = Offset(dx, h / 2f))
            }
            // Vertical pill thumb
            drawRoundRect(
                color = Color.White,
                topLeft = Offset((thumbX - 2.5.dp.toPx()).coerceIn(0f, w - 5.dp.toPx()), 2.dp.toPx()),
                size = Size(5.dp.toPx(), h - 4.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
        }
    }
}
