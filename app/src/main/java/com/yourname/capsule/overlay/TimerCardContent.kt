package com.yourname.capsule.overlay

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun TimerCardContent() {
    var totalSec by remember { mutableStateOf(0) }
    var remaining by remember { mutableStateOf(0) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && remaining > 0) {
            delay(1000)
            remaining--
        }
        if (remaining == 0 && running) {
            running = false
            CapsuleOverlay.showMiniEvent("⏰ Timer finished!")
        }
    }

    Column {
        val m = remaining / 60
        val sec = remaining % 60
        Text("%02d:%02d".format(m, sec), color = Color.White, fontSize = 40.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 5, 10, 25).forEach { mins ->
                AssistChip(
                    onClick = { totalSec = mins * 60; remaining = totalSec; running = true },
                    label = { Text("${mins}m") }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { running = !running }) { Text(if (running) "Pause" else "Resume") }
            OutlinedButton(onClick = { running = false; remaining = 0 }) { Text("Reset") }
        }
    }
}
