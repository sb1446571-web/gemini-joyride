package com.gemini.joyride.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingWizard(state: UiState, action: (UiAction) -> Unit) {
    val uri = LocalUriHandler.current
    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Gemini Joyride", style = MaterialTheme.typography.headlineMedium)
        Text("This is for you, my love.", style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(
            progress = { (state.step + 1) / 6f },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Step ${state.step + 1} of 6")

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (state.step) {
                    0 -> {
                        Text("Welcome", style = MaterialTheme.typography.titleLarge)
                        Text("An independent Gemini-powered screen agent. Android 13+ (API 33+), ARM64 device.")
                        Text("Privacy: your API key is encrypted with Android Keystore (AES-GCM). Screen frames are sent only to the Gemini model you choose. No key is shipped in the app.")
                        Text("Accessibility is never enabled silently. Every capture needs your approval.")
                    }
                    1 -> {
                        Text("Gemini connection", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = { keyInput = it },
                            label = { Text("Gemini API key") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { action(UiAction.SaveKey(keyInput.trim())) }, enabled = keyInput.isNotBlank()) {
                                Text("Save key")
                            }
                            OutlinedButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Hide" else "Show") }
                            OutlinedButton(onClick = { action(UiAction.TestConnection) }) { Text("Test connection") }
                        }
                        Text("Saved: ${state.apiKeyMasked} • Status: ${state.connection}")
                        OutlinedButton(onClick = { uri.openUri("https://aistudio.google.com/apikey") }) {
                            Text("Get your own key at AI Studio")
                        }
                        Text("Use your own key. The free tier has quota limits; no paid model is used automatically.")
                        ModelPicker(state.model) { action(UiAction.SelectModel(it)) }
                    }
                    2 -> {
                        Text("Microphone (optional)", style = MaterialTheme.typography.titleLarge)
                        Text("RECORD_AUDIO is requested only if you enable voice mode. You can skip and use text instructions.")
                        Text("Permission: ${if (state.microphone) "granted" else "not granted"}")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { action(UiAction.RequestMic) }) { Text("Allow microphone") }
                            OutlinedButton(onClick = { action(UiAction.ToggleVoice(false)) }) { Text("Skip (text only)") }
                        }
                    }
                    3 -> {
                        Text("Accessibility", style = MaterialTheme.typography.titleLarge)
                        Text("Gemini Joyride Controls reads visible UI text and performs approved taps/swipes. It is never enabled automatically.")
                        Text("Status: ${if (state.accessibility) "connected" else "not enabled"}")
                        Button(onClick = { action(UiAction.OpenAccessibility) }) {
                            Text("Open Accessibility settings")
                        }
                        Text("Find “Gemini Joyride Controls” and turn it on, then return here and refresh.")
                        OutlinedButton(onClick = { action(UiAction.RefreshStatus) }) { Text("Refresh status") }
                    }
                    4 -> {
                        Text("Screen capture", style = MaterialTheme.typography.titleLarge)
                        Text("Android will ask you to choose an app or the entire display. Consent is required for every new session.")
                        Text("Status: ${if (state.capture) "authorized" else "not authorized"}")
                        Button(onClick = { action(UiAction.StartCapture) }) { Text("Start screen sharing") }
                    }
                    5 -> {
                        Text("Final check", style = MaterialTheme.typography.titleLarge)
                        Check("Gemini API connected", state.connection.startsWith("Connected"))
                        Check("API key saved", state.hasKey)
                        Check("Accessibility enabled", state.accessibility)
                        Check("Microphone (if voice enabled)", !state.voiceEnabled || state.microphone)
                        Check("Screen capture authorized", state.capture)
                        Check("Internet available", true)
                        Text("You can continue with optional permissions disabled.")
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.step > 0) OutlinedButton(onClick = { action(UiAction.Back) }) { Text("Back") }
            Button(
                onClick = { action(if (state.step == 5) UiAction.StartSession else UiAction.Next) },
                enabled = !state.busy,
                modifier = Modifier.weight(1f),
            ) { Text(if (state.step == 5) "Finish & start" else "Continue") }
        }
    }
}

@Composable
private fun Check(label: String, ok: Boolean) {
    Text("${if (ok) "✓" else "○"} $label")
}

@Composable
fun ModelPicker(selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Gemini model", style = MaterialTheme.typography.titleSmall)
        listOf("gemini-3.6-flash", "gemini-3.8-flash", "gemini-helium", "gemini-3.5-flash-lite").forEach { model ->
            Button(
                onClick = { onSelect(model) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (model == selected) "✓ $model" else model) }
        }
    }
}
