package com.ritikqrscanner.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import android.text.TextUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.ritikqrscanner.app.studio.QrStudio
import com.ritikqrscanner.app.studio.StudioExport
import kotlinx.coroutines.*

private val inventoryFormats = listOf("EAN-13" to BarcodeFormat.EAN_13,
    "EAN-8" to BarcodeFormat.EAN_8, "UPC-A" to BarcodeFormat.UPC_A, "Code 128" to BarcodeFormat.CODE_128)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InventoryPanel(onExport: (String, String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choice by rememberSaveable { mutableIntStateOf(0) }
    var sku by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var batch by rememberSaveable { mutableStateOf("") }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var pending by remember { mutableStateOf<Triple<Bitmap, String, String>?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val format = inventoryFormats[choice].second
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val item = pending
        pending = null
        if (uri != null && item != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) {
                requireNotNull(context.contentResolver.openOutputStream(uri)).use { StudioExport.PNG.write(item.first, it) }
            } }.onSuccess { onExport(item.second, item.third); message = "Label saved." }
                .onFailure { message = "Could not save label." }
        }
    }
    LaunchedEffect(choice, sku, price, batch) {
        preview = null
        message = ""
        if (sku.isBlank()) return@LaunchedEffect
        busy = true
        try {
            delay(250)
            preview = withContext(Dispatchers.Default) { inventoryBitmap(format, sku.trim(), price.trim(), batch.trim()) }
        } catch (e: CancellationException) { throw e
        } catch (e: Exception) { message = e.message ?: "Check the barcode value and its check digit."
        } finally { busy = false }
    }
    Text("Inventory label", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        inventoryFormats.forEachIndexed { index, (name, _) ->
            FilterChip(selected = index == choice, onClick = { choice = index }, label = { Text(name) })
        }
    }
    Text("The barcode contains the SKU. Price and batch appear underneath.")
    listOf(Triple("SKU or full barcode number", sku, { s: String -> sku = s.take(80) }),
        Triple("Price (optional)", price, { s: String -> price = s.take(14) }),
        Triple("Batch number (optional)", batch, { s: String -> batch = s.take(40) })
    ).forEach { (label, value, change) ->
        OutlinedTextField(value, change, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (message.isNotEmpty()) Text(message)
    preview?.let { image ->
        Image(image.asImageBitmap(), "Inventory label preview", Modifier.fillMaxWidth())
        Button(enabled = !busy, onClick = {
            pending = Triple(image, sku.trim(), format.name)
            save.launch("inventory-label.png")
        }) { Text("Save product label") }
    }
}

private fun inventoryBitmap(format: BarcodeFormat, sku: String, price: String, batch: String): Bitmap {
    val length = when (format) {
        BarcodeFormat.EAN_13 -> 13
        BarcodeFormat.EAN_8 -> 8
        BarcodeFormat.UPC_A -> 12
        else -> null
    }
    if (length != null) require(sku.length == length && sku.all { it in '0'..'9' }) {
        "Enter all $length digits, including the check digit."
    }
    require(price.isEmpty() || price.matches(Regex("[0-9]+(\\.[0-9]{1,2})?"))) { "Enter a valid price." }
    val matrix = MultiFormatWriter().encode(sku, format, 900, 240, mapOf(EncodeHintType.MARGIN to 24))
    val output = Bitmap.createBitmap(matrix.width, 322, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    canvas.drawColor(Color.WHITE)
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 24f }
    for (x in 0 until matrix.width) if (matrix[x, 0]) {
        canvas.drawRect(RectF(x.toFloat(), 8f, x + 1f, 248f), paint)
    }
    val caption = listOfNotNull(sku, price.takeIf(String::isNotEmpty)?.let { "Price $it" },
        batch.takeIf(String::isNotEmpty)?.let { "Batch $it" }).joinToString("  •  ")
    val label = TextUtils.ellipsize(caption, paint, output.width - 32f, TextUtils.TruncateAt.END).toString()
    canvas.drawText(label, 16f, 284f, paint)
    try { QrStudio.verify(output, sku) } catch (e: Exception) {
        output.recycle()
        throw IllegalArgumentException("Could not verify this barcode. Check the SKU and format.", e)
    }
    return output
}
