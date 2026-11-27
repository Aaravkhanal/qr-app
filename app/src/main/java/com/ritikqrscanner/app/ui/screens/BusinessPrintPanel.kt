package com.ritikqrscanner.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ritikqrscanner.app.data.LocalCsv
import com.ritikqrscanner.app.domain.qr.QrGenerationPolicy
import com.ritikqrscanner.app.studio.Label
import com.ritikqrscanner.app.studio.LabelSheet
import kotlinx.coroutines.*

@Composable
internal fun BusinessPrintPanel(content: String, valid: Boolean, render: (Label) -> Bitmap) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var labels by remember { mutableStateOf(emptyList<Label>()) }
    var caption by rememberSaveable { mutableStateOf("") }
    var mm by rememberSaveable { mutableStateOf("40") }
    var count by rememberSaveable { mutableStateOf("6") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var export by remember { mutableStateOf<((java.io.OutputStream) -> Unit)?>(null) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                labels = withContext(Dispatchers.IO) {
                    val input = requireNotNull(context.contentResolver.openInputStream(uri))
                    val rows = input.bufferedReader().use { LocalCsv.read(it) }
                    require(rows.firstOrNull()?.firstOrNull()?.trim()?.equals("content", true) == true) {
                        "Use a CSV header of content,caption. The caption column is optional."
                    }
                    require(rows.size >= 2) { "Add at least one label row." }
                    rows.drop(1).mapIndexed { index, row ->
                        val value = row.first()
                        val error = QrGenerationPolicy.payloadError(value)
                        require(error == null) { "Row ${index + 2}: $error" }
                        Label(value, row.getOrElse(1) { "" }.take(120))
                    }
                }
                message = "${labels.size} labels ready."
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { message = e.message ?: "Could not read CSV."
            } finally { busy = false }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        val write = export
        export = null
        if (uri != null && write != null) scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) {
                    val file = java.io.File.createTempFile("labels-", ".tmp", context.cacheDir)
                    try {
                        file.outputStream().use(write)
                        requireNotNull(context.contentResolver.openOutputStream(uri)).use { output ->
                            file.inputStream().use { it.copyTo(output) }
                        }
                    } finally { file.delete() }
                }
                message = "Labels exported."
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { message = e.message ?: "Could not export labels."
            } finally { busy = false }
        }
    }
    fun destination(mime: String, filename: String, write: (java.io.OutputStream) -> Unit) {
        export = write
        save.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).apply {
            type = mime
            putExtra(Intent.EXTRA_TITLE, filename)
        })
    }
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide bulk and print tools" else "Bulk and print tools") }
    if (!expanded) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Import UTF-8 CSV with a content,caption header, or print copies of the current QR.")
        OutlinedButton(enabled = !busy, onClick = { import.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel")) }) {
            Text("Import CSV")
        }
        if (labels.isNotEmpty()) TextButton(enabled = !busy, onClick = { labels = emptyList(); message = "" }) {
            Text("Clear imported labels")
        }
        OutlinedTextField(mm, { mm = it.take(6) }, label = { Text("QR size (mm)") }, singleLine = true)
        OutlinedTextField(count, { count = it.take(3) }, label = { Text("Labels per page") }, singleLine = true)
        if (labels.isEmpty()) {
            OutlinedTextField(caption, { caption = it.take(120) }, label = { Text("Caption") }, singleLine = true)
        }
        OutlinedButton(enabled = !busy && labels.isNotEmpty(), onClick = {
            val batch = labels
            destination("application/zip", "QR-labels.zip") { LabelSheet.zip(batch, it, render) }
        }) { Text("Export PNG ZIP") }
        val width = mm.toFloatOrNull()?.takeIf { it in 15f..150f }
        val quantity = count.toIntOrNull()?.takeIf { it in 1..500 }
        OutlinedButton(enabled = !busy && (labels.isNotEmpty() || valid) && width != null && quantity != null, onClick = {
            val amount = quantity ?: return@OutlinedButton
            val size = width ?: return@OutlinedButton
            val batch = labels.ifEmpty { List(amount) { Label(content, caption) } }
            destination("application/pdf", "QR-labels.pdf") { LabelSheet.pdf(batch, size, amount, it, render) }
        }) { Text("Export print sheet") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotEmpty()) Text(message)
    }
}
