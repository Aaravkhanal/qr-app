package com.ritikqrscanner.app.ui.screens

import android.content.Context
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ritikqrscanner.app.data.HistoryLock
import com.ritikqrscanner.app.widget.QrWidget
import kotlinx.coroutines.*

@Composable
internal fun HistoryLockSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(HistoryLock.enabled(context)) }
    var dialog by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var biometric by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    TextButton(onClick = { pin = ""; confirm = ""; message = ""; dialog = true }) {
        Text(if (enabled) "Turn off history lock" else "Set a history PIN")
    }
    if (dialog) AlertDialog(
        onDismissRequest = { if (!busy) dialog = false },
        title = { Text(if (enabled) "Turn off history lock" else "Set a history PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (enabled) "Enter your current PIN." else "Use 6–12 digits. Existing QR widgets are hidden while history is locked.")
                PinField(pin, { pin = it }, "PIN")
                if (!enabled) {
                    PinField(confirm, { confirm = it }, "Confirm PIN")
                    if (Build.VERSION.SDK_INT >= 28) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Checkbox(checked = biometric, onCheckedChange = { biometric = it })
                            Text("Allow enrolled biometrics")
                        }
                    }
                }
                if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(enabled = !busy && pin.length >= 6 && (enabled || pin == confirm), onClick = {
                busy = true
                val entered = pin
                val remove = enabled
                val allowBiometrics = biometric
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            if (remove) {
                                require(HistoryLock.verify(context, entered)) { "Incorrect PIN." }
                                HistoryLock.disable(context)
                            } else HistoryLock.configure(context, entered, allowBiometrics)
                        }
                    }.onSuccess {
                        enabled = !remove
                        QrWidget.refresh(context)
                        pin = ""
                        confirm = ""
                        dialog = false
                    }.onFailure { message = it.message ?: "Could not change history lock." }
                    busy = false
                }
            }) { Text(if (enabled) "Turn off" else "Enable lock") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { dialog = false }) { Text("Cancel") } }
    )
}

@Composable
internal fun UnlockHistory(onUnlock: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var signal by remember { mutableStateOf<CancellationSignal?>(null) }
    DisposableEffect(Unit) { onDispose { signal?.cancel() } }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("History is locked", style = MaterialTheme.typography.headlineSmall)
        PinField(pin, { pin = it }, "History PIN")
        Button(enabled = !busy && pin.length >= 6, onClick = {
            val entered = pin
            pin = ""
            busy = true
            scope.launch {
                val success = withContext(Dispatchers.Default) { runCatching { HistoryLock.verify(context, entered) }.getOrDefault(false) }
                if (success) onUnlock()
                else {
                    message = "Incorrect PIN."
                    delay(1_000)
                }
                busy = false
            }
        }) { Text("Unlock history") }
        if (Build.VERSION.SDK_INT >= 28 && HistoryLock.biometricEnabled(context)) {
            OutlinedButton(enabled = signal == null, onClick = {
                signal = CancellationSignal().also { cancellation ->
                    authenticateHistory(context, cancellation, { signal = null; onUnlock() }, { error ->
                        signal = null
                        message = error
                    })
                }
            }) { Text("Use biometrics") }
        }
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun PinField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(value, { onChange(it.filter { digit -> digit in '0'..'9' }.take(12)) },
        label = { Text(label) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
}

@RequiresApi(28)
private fun authenticateHistory(context: Context, signal: CancellationSignal, success: () -> Unit, failure: (String) -> Unit) {
    val executor = ContextCompat.getMainExecutor(context)
    val prompt = android.hardware.biometrics.BiometricPrompt.Builder(context)
        .setTitle("Unlock QR history")
        .setNegativeButton("Use PIN", executor) { _, _ -> failure("") }
        .build()
    prompt.authenticate(signal, executor, object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult) = success()
        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = failure(errString.toString())
    })
}
