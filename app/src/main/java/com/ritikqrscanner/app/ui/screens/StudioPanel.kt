package com.ritikqrscanner.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Intent
import android.content.ClipData
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ritikqrscanner.app.studio.QrStudio
import com.ritikqrscanner.app.studio.AiQrTheme
import com.ritikqrscanner.app.studio.AiQrThemePlanner
import com.ritikqrscanner.app.studio.StudioExport
import com.ritikqrscanner.app.studio.BrandKit
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.*
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StudioPanel(content: String, foreground: Int, background: Int, valid: Boolean, businessMode: Boolean = false,
    brandKit: BrandKit? = null, onBrandChanged: (BrandKit?) -> Unit = {}, onExport: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rounded by rememberSaveable { mutableStateOf(brandKit?.rounded ?: false) }
    var roundedCorners by rememberSaveable { mutableStateOf(brandKit?.corners ?: false) }
    var correction by rememberSaveable { mutableStateOf(brandKit?.correction ?: "H") }
    var exportFormat by rememberSaveable { mutableStateOf(StudioExport.PNG) }
    var template by rememberSaveable(businessMode) { mutableStateOf(if (businessMode) "Business card" else "QR only") }
    var title by rememberSaveable { mutableStateOf("") }
    var subtitle by rememberSaveable { mutableStateOf("") }
    var themePrompt by rememberSaveable { mutableStateOf("") }
    var aiTheme by remember { mutableStateOf<AiQrTheme?>(null) }
    var logo by remember { mutableStateOf(brandKit?.logo) }
    var hasSavedBrand by remember { mutableStateOf(brandKit != null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var message by remember { mutableStateOf("Enter valid content to preview your design") }
    var pendingContent by remember { mutableStateOf("") }
    var pendingSave by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                require(bounds.outWidth > 0 && bounds.outHeight > 0)
                val options = BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 256) }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            } }.onSuccess { logo = it }.onFailure { message = "Could not open this logo" }
        }
    }
    var pendingFormat by remember { mutableStateOf(StudioExport.PNG) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        val image = pendingSave
        val format = pendingFormat
        val exportedContent = pendingContent
        pendingSave = null
        if (uri != null && image == null) message = "Preview was lost. Generate the design again before saving."
        if (uri != null && image != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { format.write(image, it) } ?: error("Cannot open destination")
            } }.onSuccess { message = "Design saved"; onExport(exportedContent) }.onFailure { message = "Could not save design" }
        }
    }
    LaunchedEffect(content, foreground, background, rounded, logo, template, title, subtitle, aiTheme, correction, roundedCorners, valid) {
        preview = null
        if (!valid || content.isBlank()) { message = "Complete the form to preview your design"; return@LaunchedEffect }
        busy = true
        try {
            delay(350)
            preview = withContext(Dispatchers.Default) {
                QrStudio.render(content, foreground, background, rounded, logo, template, title, subtitle, aiTheme,
                    ErrorCorrectionLevel.valueOf(correction), roundedCorners)
            }
            message = "Scan verified • ready to export"
        } catch (e: CancellationException) { throw e
        } catch (e: Exception) { message = e.message ?: "Design could not be verified"
        } finally { busy = false }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (businessMode) "Business design studio" else "Personal design studio", style = MaterialTheme.typography.titleLarge)
            Text(if (businessMode) "Brand, campaign and logo tools • verified before export" else "Live preview • verified before export")
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .45f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(if (businessMode) "Create a brand theme with AI" else "Design with AI", style = MaterialTheme.typography.titleMedium)
                            Text(if (businessMode) "Describe your brand or campaign and AI will build a scan-safe visual direction." else "Describe a look and AI will build a colorful, scan-safe theme.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedTextField(
                        value = themePrompt,
                        onValueChange = { themePrompt = it.take(120) },
                        label = { Text("What should it look like?") },
                        placeholder = { Text(if (businessMode) "e.g. premium automotive launch" else "e.g. a bold red sports car") },
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text("Your prompt stays on this device") },
                        minLines = 2
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val suggestions = if (businessMode) listOf("Professional", "Product launch", "Restaurant", "Retail", "Automotive", "Conference") else AiQrThemePlanner.suggestions
                        items(suggestions.size) { index ->
                            val suggestion = suggestions[index]
                            SuggestionChip(onClick = { themePrompt = suggestion }, label = { Text(suggestion) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = themePrompt.isNotBlank(),
                            onClick = {
                                runCatching { AiQrThemePlanner.create(themePrompt) }
                                    .onSuccess { aiTheme = it; message = "${it.name} theme created • checking scan quality" }
                                    .onFailure { message = it.message ?: "Could not create this theme" }
                            }
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (aiTheme == null) "Create AI theme" else "Regenerate theme")
                        }
                        if (aiTheme != null) TextButton(onClick = { aiTheme = null; message = "AI theme removed" }) { Text("Remove") }
                    }
                    aiTheme?.let { Text("Using ${it.name} • ${it.motif.name.lowercase()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val templates = if (businessMode) listOf("Business card", "Printable sign", "Wi-Fi card", "Event invitation", "QR only") else listOf("QR only", "Wi-Fi card", "Business card", "Event invitation", "Printable sign")
                templates.forEach { option ->
                    FilterChip(selected = template == option, onClick = { template = option }, label = { Text(option) })
                }
            }
            if (template != "QR only") OutlinedTextField(title, { title = it }, label = { Text(if (businessMode) "Company or campaign name" else "Card heading") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (template != "QR only") OutlinedTextField(subtitle, { subtitle = it }, label = { Text(if (businessMode) "Call to action or campaign detail" else "Subtitle, date, or location") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !rounded, onClick = { rounded = false }, label = { Text("Squares") })
                FilterChip(selected = rounded, onClick = { rounded = true }, label = { Text("Rounded dots") })
            }
            FilterChip(selected = roundedCorners, onClick = { roundedCorners = !roundedCorners }, label = { Text("Rounded corners") })
            Text("Error correction")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ErrorCorrectionLevel.entries.forEach { level ->
                    FilterChip(selected = correction == level.name, onClick = { correction = level.name }, label = { Text(level.name) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { logoPicker.launch("image/*") }) { Text(if (businessMode) "Add brand logo" else "Choose logo") }
                if (logo != null) TextButton(onClick = { logo = null }) { Text("Remove logo") }
            }
            if (businessMode) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val kit = BrandKit(foreground, background, rounded, roundedCorners, correction, logo)
                    scope.launch {
                        runCatching { withContext(Dispatchers.IO) { kit.save(context) } }
                            .onSuccess { hasSavedBrand = true; onBrandChanged(kit); message = "Brand kit saved." }
                            .onFailure { message = "Could not save brand kit." }
                    }
                }) { Text("Save brand kit") }
                if (hasSavedBrand) TextButton(onClick = {
                    BrandKit.clear(context)
                    hasSavedBrand = false
                    onBrandChanged(null)
                    message = "Brand kit cleared."
                }) { Text("Clear kit") }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            preview?.let { Image(it.asImageBitmap(), "Live QR design preview", Modifier.fillMaxWidth().heightIn(max = 360.dp)) }
            Text(message, style = MaterialTheme.typography.bodySmall)
            if (businessMode) {
                val currentLogo = logo
                val currentRounded = rounded
                val currentCorners = roundedCorners
                val currentCorrection = ErrorCorrectionLevel.valueOf(correction)
                BusinessPrintPanel(content, valid) { label ->
                    QrStudio.render(label.content, foreground, background, currentRounded, currentLogo,
                        "QR only", "", correction = currentCorrection, roundedCorners = currentCorners)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioExport.entries.forEach { format ->
                    FilterChip(selected = exportFormat == format, onClick = { exportFormat = format }, label = { Text(format.name) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = preview != null && !busy, onClick = {
                    pendingSave = preview
                    pendingContent = content
                    pendingFormat = exportFormat
                    save.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).apply {
                        type = exportFormat.mime
                        putExtra(Intent.EXTRA_TITLE, "QR-design.${exportFormat.extension}")
                    })
                }) { Text("Save design") }
                OutlinedButton(enabled = preview != null && !busy, onClick = {
                    val image = preview ?: return@OutlinedButton
                    val exportedContent = content
                    val format = exportFormat
                    scope.launch {
                        runCatching {
                            val file = withContext(Dispatchers.IO) {
                                val directory = File(context.cacheDir, "qr_share").apply { mkdirs() }
                                File.createTempFile("design-", ".${format.extension}", directory).also { file ->
                                    file.outputStream().use { format.write(image, it) }
                                }
                            }
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = format.mime; putExtra(Intent.EXTRA_STREAM, uri); clipData = ClipData.newRawUri("QR design", uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Share design"))
                        }.onSuccess { onExport(exportedContent) }.onFailure { message = "Could not share design" }
                    }
                }) { Text("Share design") }
            }
        }
    }
}
