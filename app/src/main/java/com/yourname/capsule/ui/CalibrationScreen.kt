package com.yourname.capsule.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourname.capsule.data.CapsuleSettings
import com.yourname.capsule.overlay.CapsuleOverlay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    settings: CapsuleSettings,
    onUpdateLive: (CapsuleSettings) -> Unit,
    onFinish: (CapsuleSettings) -> Unit
) {
    val ctx = LocalContext.current
    val cfg = LocalConfiguration.current
    val dm = ctx.resources.displayMetrics
    val isLandscape = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE
    var s by remember(settings) { mutableStateOf(settings) }

    LaunchedEffect(Unit) {
        CapsuleOverlay.isCalibrating.value = true
    }

    val apply: (CapsuleSettings) -> Unit = { next ->
        s = next
        onUpdateLive(next)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Size & Position", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        CapsuleOverlay.isCalibrating.value = false
                        onFinish(s.copy(hasCompletedCalibration = true))
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Instruction Banner
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFE53935)).border(2.dp, Color.White, CircleShape)
                    )
                    Column(Modifier.weight(1f)) {
                        Text("Place the red circle directly under the camera cutout.", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            "${dm.widthPixels} x ${dm.heightPixels} pixels • ${if (isLandscape) "Landscape" else "Portrait"} (Current)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Mode Selection (Exact Original Modes)
            ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mode", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    ModeOptionRow(
                        selected = s.capsuleMode == "PART_OF_CAMERA",
                        title = "Capsule as part of the camera",
                        desc = "Creates a dead zone at the top of the card. Android reserves this area for opening the notification shade.",
                        onClick = { apply(s.copy(capsuleMode = "PART_OF_CAMERA")) }
                    )
                    ModeOptionRow(
                        selected = s.capsuleMode == "INDEPENDENT",
                        title = "Independent capsule",
                        desc = "The capsule appears below the status bar. Gestures work normally.",
                        onClick = { apply(s.copy(capsuleMode = "INDEPENDENT")) }
                    )
                    ModeOptionRow(
                        selected = s.capsuleMode == "ALWAYS_ON",
                        title = "Always-On Capsule",
                        desc = "Keep the capsule visible at all times with custom opacity.",
                        onClick = { apply(s.copy(capsuleMode = "ALWAYS_ON")) }
                    )
                    if (s.capsuleMode == "PART_OF_CAMERA") {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            Text("Smaller capsule mode", Modifier.weight(1f), fontSize = 13.sp)
                            Switch(s.smallerMode, { apply(s.copy(smallerMode = it)) })
                        }
                    }
                }
            }

            // Share / Import Device Profile
            var showImportDlg by remember { mutableStateOf(false) }
            var importText by remember { mutableStateOf("") }
            val clip = androidx.compose.ui.platform.LocalClipboardManager.current
            ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            clip.setText(androidx.compose.ui.text.AnnotatedString(s.exportProfileJson()))
                            android.widget.Toast.makeText(ctx, "Profile copied to clipboard", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Share Profile", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { showImportDlg = true },
                        modifier = Modifier.weight(1f)
                    ) { Text("Import Profile", fontSize = 12.sp) }
                }
            }
            if (showImportDlg) {
                AlertDialog(
                    onDismissRequest = { showImportDlg = false },
                    title = { Text("Import Device Profile") },
                    text = {
                        OutlinedTextField(
                            value = importText,
                            onValueChange = { importText = it },
                            placeholder = { Text("Paste profile JSON") },
                            maxLines = 4
                        )
                    },
                    confirmButton = {
                        Button(onClick = {
                            apply(s.importProfileJson(importText))
                            showImportDlg = false
                        }) { Text("Apply") }
                    },
                    dismissButton = { TextButton(onClick = { showImportDlg = false }) { Text("Cancel") } }
                )
            }

            // Fine-Tune D-Pad Nudgers + Sliders
            ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Camera Cutout Alignment", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        FilledTonalButton(onClick = { apply(s.copy(capsuleX = 0.5f)) }) {
                            Text("Center", fontSize = 12.sp)
                        }
                    }

                    // Precision D-Pad
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(onClick = { apply(s.copy(capsuleX = (s.capsuleX - 0.01f).coerceIn(0f, 1f))) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Left")
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledTonalIconButton(onClick = { apply(s.copy(capsuleY = (s.capsuleY - 0.003f).coerceIn(0f, 0.3f))) }) {
                                Icon(Icons.Rounded.KeyboardArrowUp, "Up")
                            }
                            Spacer(Modifier.height(4.dp))
                            FilledTonalIconButton(onClick = { apply(s.copy(capsuleY = (s.capsuleY + 0.003f).coerceIn(0f, 0.3f))) }) {
                                Icon(Icons.Rounded.KeyboardArrowDown, "Down")
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalIconButton(onClick = { apply(s.copy(capsuleX = (s.capsuleX + 0.01f).coerceIn(0f, 1f))) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Right")
                        }
                    }

                    val curCam = if (isLandscape) s.landCameraSizeDp else s.cameraSizeDp
                    val curX = if (isLandscape) s.landCapsuleX else s.capsuleX
                    val curY = if (isLandscape) s.landCapsuleY else s.capsuleY
                    CalibSlider("Camera size (Dot)", "${curCam.toInt()} dp", curCam, 16f..60f) { v ->
                        apply(if (isLandscape) s.copy(landCameraSizeDp = v) else s.copy(cameraSizeDp = v))
                    }
                    CalibSlider("X Position", "${(curX * 100).toInt()}%", curX, 0f..1f) { v ->
                        apply(if (isLandscape) s.copy(landCapsuleX = v) else s.copy(capsuleX = v))
                    }
                    CalibSlider("Y Position", "${(curY * 100).toInt()}%", curY, 0f..0.3f) { v ->
                        apply(if (isLandscape) s.copy(landCapsuleY = v) else s.copy(capsuleY = v))
                    }
                }
            }

            // Dimensions, Radius & Scale
            ElevatedCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dimensions, Radius & Scale", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    val curW = if (isLandscape) s.landWidthDp else s.widthDp
                    val curH = if (isLandscape) s.landHeightDp else s.heightDp
                    val curR = if (isLandscape) s.landCornerRadius else s.cornerRadius
                    val curSc = if (isLandscape) s.landScale else s.scale
                    CalibSlider("Width", "${curW.toInt()} dp", curW, 80f..360f) { v ->
                        apply(if (isLandscape) s.copy(landWidthDp = v) else s.copy(widthDp = v))
                    }
                    CalibSlider("Height", "${curH.toInt()} dp", curH, 28f..80f) { v ->
                        apply(if (isLandscape) s.copy(landHeightDp = v) else s.copy(heightDp = v))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Use custom radius", Modifier.weight(1f), fontSize = 14.sp)
                        Switch(s.useCustomRadius, { apply(s.copy(useCustomRadius = it)) })
                    }
                    if (s.useCustomRadius) {
                        CalibSlider("Corner radius", "${curR.toInt()} dp", curR, 6f..40f) { v ->
                            apply(if (isLandscape) s.copy(landCornerRadius = v) else s.copy(cornerRadius = v))
                        }
                    }

                    Text("Scale", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1.0f to "100%", 1.1f to "110%", 1.2f to "120%", 1.35f to "135%", 1.5f to "150%", 1.75f to "175%", 2.0f to "200%").forEach { (sc, lbl) ->
                            FilterChip(
                                selected = kotlin.math.abs(curSc - sc) < 0.02f,
                                onClick = { apply(if (isLandscape) s.copy(landScale = sc) else s.copy(scale = sc)) },
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("Scale alignment", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("TOP" to "Top", "CENTER" to "Center", "BOTTOM" to "Bottom").forEach { (al, lbl) ->
                            FilterChip(selected = s.scaleAlignment == al, onClick = { apply(s.copy(scaleAlignment = al)) }, label = { Text(lbl, fontSize = 11.sp) })
                        }
                    }
                }
            }

            Button(
                onClick = {
                    CapsuleOverlay.isCalibrating.value = false
                    onFinish(s.copy(hasCompletedCalibration = true))
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Rounded.Check, null)
                Spacer(Modifier.width(8.dp))
                Text("Save & Finish Calibration", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ModeOptionRow(selected: Boolean, title: String, desc: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f) else Color.Transparent)
            .padding(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CalibSlider(label: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(valueLabel, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
