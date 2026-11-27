package com.ritikqrscanner.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ritikqrscanner.app.data.BusinessTemplate
import com.ritikqrscanner.app.data.BusinessTemplates

@Composable
internal fun BusinessTemplatePanel(type: String, values: List<String>, valid: Boolean, load: (BusinessTemplate) -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { BusinessTemplates(context) }
    var templates by remember(store) { mutableStateOf(store.read()) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var delete by remember { mutableStateOf<BusinessTemplate?>(null) }
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide saved templates" else "Saved templates") }
    if (expanded) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Templates store the form fields on this device, including any credentials you enter.")
        templates.forEach { template ->
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = { load(template) }, modifier = Modifier.weight(1f)) { Text(template.name) }
                TextButton(onClick = { delete = template }) { Text("Delete") }
            }
        }
        OutlinedTextField(name, { name = it.take(60) }, label = { Text("Template name") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        val clean = name.trim()
        OutlinedButton(enabled = valid && templates.size < 20 && clean.isNotEmpty() &&
            templates.none { it.name.equals(clean, true) }, onClick = {
            templates = (templates + BusinessTemplate(clean, type, values)).also(store::write)
            name = ""
        }) { Text("Save current form") }
        if (templates.size >= 20) Text("Delete a template to make room for a new one.")
    }
    delete?.let { template ->
        AlertDialog(onDismissRequest = { delete = null }, title = { Text("Delete template?") },
            text = { Text(template.name) },
            confirmButton = { TextButton(onClick = {
                templates = templates.filterNot { it == template }.also(store::write)
                delete = null
            }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { delete = null }) { Text("Cancel") } })
    }
}
