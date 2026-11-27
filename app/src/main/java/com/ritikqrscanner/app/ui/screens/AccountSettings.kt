package com.ritikqrscanner.app.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.ritikqrscanner.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
internal fun AccountSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clientId = context.getString(R.string.qrious_google_web_client_id)
    val auth = remember(context, clientId) { accountAuth(context, clientId) }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var user by remember(auth) { mutableStateOf(auth?.currentUser) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { user = it.currentUser }
        auth?.addAuthStateListener(listener)
        onDispose { auth?.removeAuthStateListener(listener) }
    }

    suspend fun googleCredential() = credentialManager.getCredential(
        context = context,
        request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()
    ).credential.let { credential ->
        require(credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
        GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(credential.data).idToken, null)
    }

    fun runAccountAction(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            try {
                action()
            } catch (_: GetCredentialCancellationException) {
                message = "Google account selection was cancelled."
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                message = "Could not complete the account action. Check your connection and try again."
            } finally {
                busy = false
            }
        }
    }

    suspend fun clearPicker() {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (error: CancellationException) {
            throw error
        } catch (_: androidx.credentials.exceptions.ClearCredentialException) {
            // Firebase has already ended the QRious session.
        }
    }

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("QRious account", style = MaterialTheme.typography.titleMedium)
        Text("Signing in is optional. QR content and history stay on this device unless you export or share them.")
        val account: FirebaseUser? = user
        when {
            auth == null -> Text("Google sign-in is unavailable in this build.")
            account == null -> Button(enabled = !busy, onClick = {
                runAccountAction { auth.signInWithCredential(googleCredential()).await() }
            }) { Text("Sign in with Google") }
            else -> {
                Text(account.email ?: "Signed in with Google")
                TextButton(enabled = !busy, onClick = {
                    runAccountAction { auth.signOut(); clearPicker() }
                }) { Text("Sign out") }
                TextButton(enabled = !busy, onClick = { confirmDelete = true }) { Text("Delete QRious account") }
            }
        }
        if (message.isNotEmpty()) Text(message)
        if (confirmDelete && account != null) AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete QRious account?") },
            text = { Text("This removes your QRious account. Your Google account and locally stored QR history stay on this device.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    runAccountAction {
                        try {
                            account.delete().await()
                        } catch (_: FirebaseAuthRecentLoginRequiredException) {
                            account.reauthenticate(googleCredential()).await()
                            account.delete().await()
                        }
                        auth?.signOut()
                        clearPicker()
                        message = "QRious account deleted."
                    }
                }) { Text("Delete account") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

private fun accountAuth(context: Context, clientId: String): FirebaseAuth? {
    val appId = context.getString(R.string.qrious_firebase_app_id)
    val project = context.getString(R.string.qrious_firebase_project_id)
    val key = context.getString(R.string.qrious_firebase_api_key)
    if (listOf(clientId, appId, project, key).any(String::isBlank)) return null
    val appContext = context.applicationContext
    val app = FirebaseApp.getApps(appContext).firstOrNull { it.name == "QRiousAuth" }
        ?: FirebaseApp.initializeApp(appContext, FirebaseOptions.Builder().setApplicationId(appId)
            .setProjectId(project).setApiKey(key).build(), "QRiousAuth")
    return FirebaseAuth.getInstance(app)
}
