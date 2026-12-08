package io.loopyluci.keyforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.*
import io.loopyluci.keyforge.domain.*

@Composable
fun KeyboardRoot(viewModel: KeyboardViewModel, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(6.dp)
    ) {
        if (uiState.voiceWaiting || uiState.voiceError != null) {
            VoiceStatus(
                waiting = uiState.voiceWaiting,
                error = uiState.voiceError
            )
        }

        SuggestionStrip(viewModel)
        KeyGrid(keys = uiState.rows, onKey = viewModel::onKey, viewModel = viewModel)
    }
}

@Composable
private fun VoiceStatus(waiting: Boolean, error: String?) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .clip(RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (waiting) "🎙 Listening in KeyForge Voice…" else (error ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SuggestionStrip(viewModel: KeyboardViewModel) {
    val suggestions = viewModel.uiState.value.suggestions

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        if (suggestions.isEmpty()) {
            Text(
                text = "KeyForge",
                style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { viewModel.toggleDictation() }) {
                Text("🎙", fontSize = 18.sp, modifier = Modifier.semantics { contentDescription = "Voice input" })
            }
        } else {
            suggestions.forEach { word ->
                TextButton(onClick = { viewModel.onSuggestion(word) }, modifier = Modifier.weight(1f)) {
                    Text(text = word)
                }
            }
        }
    }
}

@Composable
private fun KeyGrid(keys: List<List<KeyDef>>, onKey: (KeyDef) -> Unit, viewModel: KeyboardViewModel) {
    Column {
        keys.forEach { rowKeys ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rowKeys.forEach { key ->
                    KeyButton(
                        key = key,
                        modifier = Modifier.weight(if (key.kind == KeyKind.SPACE) 4.2f else 1f),
                        hapticsEnabled = viewModel.hapticsEnabled,
                        onKey = onKey
                    ) { viewModel.playClick() }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(
    key: KeyDef,
    modifier: Modifier,
    hapticsEnabled: Boolean,
    onKey: (KeyDef) -> Unit,
    playClick: () -> Unit
) {
    val isSpecial = key.kind != KeyKind.CHAR
    val containerColor = if (isSpecial) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val view = LocalView.current

    Button(
        onClick = {
            if (hapticsEnabled) {
                view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            }
            playClick()
            onKey(key)
        },
        modifier = modifier.height(56.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        val readableLabel = when (key.kind) {
            KeyKind.SPACE -> "space"
            KeyKind.DELETE -> "delete"
            KeyKind.ENTER -> "enter"
            KeyKind.SHIFT -> "shift"
            KeyKind.PASTE -> "paste"
            else -> key.label
        }
        val fontSize = if (key.label.length > 1) 13.sp else 19.sp
        Text(text = key.label.ifEmpty { readableLabel }, fontSize = fontSize, fontWeight = FontWeight.Medium)
    }
}