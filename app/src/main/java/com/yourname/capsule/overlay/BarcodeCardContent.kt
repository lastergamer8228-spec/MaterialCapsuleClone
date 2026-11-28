package com.yourname.capsule.overlay

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.yourname.capsule.ui.BarcodeScannerActivity

object QrGen {
    val formats = listOf(
        "QR" to BarcodeFormat.QR_CODE,
        "Code128" to BarcodeFormat.CODE_128,
        "Code39" to BarcodeFormat.CODE_39,
        "Code93" to BarcodeFormat.CODE_93,
        "Codabar" to BarcodeFormat.CODABAR,
        "EAN13" to BarcodeFormat.EAN_13,
        "EAN8" to BarcodeFormat.EAN_8,
        "ITF" to BarcodeFormat.ITF,
        "UPCA" to BarcodeFormat.UPC_A,
        "UPCE" to BarcodeFormat.UPC_E
    )

    fun generate(text: String, format: BarcodeFormat = BarcodeFormat.QR_CODE, width: Int = 460): Bitmap? {
        if (text.isBlank()) return null
        val height = if (format == BarcodeFormat.QR_CODE) width else 200
        return runCatching {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val matrix = MultiFormatWriter().encode(text, format, width, height, hints)
            val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.RGB_565)
            for (x in 0 until matrix.width) {
                for (y in 0 until matrix.height) {
                    bmp.setPixel(x, y, if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
                }
            }
            bmp
        }.getOrNull()
    }
}

@Composable
fun BarcodeCardContent() {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf(CapsuleOverlay.scannedBarcode.value) }
    var selectedFmt by remember { mutableStateOf(QrGen.formats.first()) }
    var flip by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var bmp by remember(text, selectedFmt) {
        mutableStateOf(
            if (text.isNotBlank()) QrGen.generate(text, selectedFmt.second) else null
        )
    }

    LaunchedEffect(CapsuleOverlay.scannedBarcode.value) {
        if (CapsuleOverlay.scannedBarcode.value.isNotBlank()) {
            text = CapsuleOverlay.scannedBarcode.value
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QrGen.formats.forEach { fmt ->
                FilterChip(
                    selected = selectedFmt == fmt,
                    onClick = { selectedFmt = fmt },
                    label = { Text(fmt.first, fontSize = 10.sp) }
                )
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; errorMsg = null },
            placeholder = { Text("Text / URL / Code", color = Color.Gray) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val generated = QrGen.generate(text, selectedFmt.second)
                    bmp = generated
                    errorMsg = if (generated == null) "Invalid input for ${selectedFmt.first}" else null
                },
                enabled = text.isNotBlank()
            ) { Text("Generate") }
            OutlinedButton(onClick = { flip = !flip }) { Text("Flip") }
            OutlinedButton(onClick = {
                CapsuleOverlay.expandedCard.value = null
                ctx.startActivity(Intent(ctx, BarcodeScannerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text("Scan") }
        }
        errorMsg?.let { Text(it, color = Color(0xFFEF9A9A), fontSize = 12.sp) }
        bmp?.let {
            Image(
                it.asImageBitmap(),
                null,
                modifier = Modifier.sizeIn(maxWidth = 220.dp, maxHeight = 200.dp).rotate(if (flip) 180f else 0f)
            )
        }
    }
}
