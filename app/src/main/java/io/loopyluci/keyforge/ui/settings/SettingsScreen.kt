package io.loopyluci.keyforge.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.loopyluci.keyforge.data.KeyboardPrefs
import io.loopyluci.keyforge.update.UpdateCard
import io.loopyluci.keyforge.voice.VoiceLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(prefs: KeyboardPrefs) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var haptics by remember { mutableStateOf(prefs.haptics) }
    var sound by remember { mutableStateOf(prefs.sound) }
    var suggestions by remember { mutableStateOf(prefs.suggestions) }
    var learn by remember { mutableStateOf(prefs.learnPersonal) }
    var voiceInstalling by remember { mutableStateOf(false) }
    var voiceProgress by remember { mutableFloatStateOf(0f) }
    var voiceMsg by remember { mutableStateOf<String?>(null) }
    val voice = remember { VoiceLink.status(context) }

    Column(
        Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("KeyForge Keyboard", style = MaterialTheme.typography.headlineLarge)
        Text("A fast, private keyboard. Dictation hands off to KeyForge Voice, which runs the speech model on-device.")

        Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Enable KeyForge", style = MaterialTheme.typography.titleMedium)
            Text("1. Open keyboard settings and turn on KeyForge Keyboard.\n2. Choose KeyForge Keyboard as your default keyboard.")
            Button(onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }) { Text("Open keyboard settings") }
            OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }) { Text("Choose keyboard") }
        } }

        // KeyForge Voice integration
        Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("KeyForge Voice", style = MaterialTheme.typography.titleMedium)
            Text(if (voice.installed)
                "Voice ${voice.versionName ?: ""} is installed and ready for dictation."
            else
                "Voice is the dictation app. Install it to enable 🎙 voice input from the keyboard.")

            if (voice.installed) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { VoiceLink.open(context) }) { Text("Open Voice") }
                    OutlinedButton(onClick = {
                        scope.launch {
                            voiceInstalling = true; voiceMsg = "Checking Voice updates…"
                            val latest = withContext(kotlinx.coroutines.Dispatchers.IO) { VoiceLink.latest(context) }
                            voiceInstalling = false
                            voiceMsg = if (latest == null) "Voice is up to date (${voice.versionName ?: ""})" else "Voice update available: ${latest.versionName}"
                        }
                    }) { Text("Check for update") }
                }
            } else {
                Button(
                    onClick = {
                        scope.launch {
                            voiceInstalling = true; voiceMsg = "Downloading Voice…"
                            val ok = VoiceLink.install(context) { p -> voiceProgress = p }
                            voiceInstalling = false
                            voiceMsg = if (ok) "Installer opened — confirm to finish Voice setup." else "Could not start the installer (allow unknown sources)."
                        }
                    },
                    enabled = !voiceInstalling
                ) {
                    Text(if (voiceInstalling) "Installing… ${(voiceProgress * 100).toInt()}%" else "Install KeyForge Voice")
                }
                voiceMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (voiceInstalling) LinearProgressIndicator(progress = { voiceProgress }, modifier = Modifier.fillMaxWidth())
            }
            voiceMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        } }

        Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Typing", style = MaterialTheme.typography.titleMedium)
            SwitchRow("Haptics", haptics) { haptics = it; prefs.haptics = it }
            SwitchRow("Key sounds", sound) { sound = it; prefs.sound = it }
            SwitchRow("Suggestions", suggestions) { suggestions = it; prefs.suggestions = it }
            SwitchRow("Learn my words", learn) { learn = it; prefs.learnPersonal = it }
        } }

        Card { Column(Modifier.padding(16.dp)) {
            Text("Updates", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            UpdateCard(repo = "keyforge-keyboard", appLabel = "KeyForge Keyboard")
        } }

        Button(onClick = { prefs.clearPersonalData() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
            Text("Clear learned words")
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}