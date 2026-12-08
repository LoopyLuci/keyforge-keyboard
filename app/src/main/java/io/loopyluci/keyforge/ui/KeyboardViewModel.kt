package io.loopyluci.keyforge.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ResultReceiver
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.lifecycle.AndroidViewModel
import io.loopyluci.keyforge.data.KeyboardPrefs
import io.loopyluci.keyforge.domain.*
import io.loopyluci.keyforge.voice.VoiceLink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class KeyboardUiState(
    val rows: List<List<KeyDef>>,
    val suggestions: List<String> = emptyList(),
    val shiftActive: Boolean = false,
    val symbolsMode: Boolean = false,
    val composing: String = "",
    val voiceWaiting: Boolean = false,
    val voiceError: String? = null,
)

class KeyboardViewModel(
    application: Application,
    connection: TextConnection,
    private val actions: KeyboardActions,
    private val engine: PredictionEngine,
    private val prefs: KeyboardPrefs,
) : AndroidViewModel(application) {

    private val composing = ComposingController(connection)
    private val _uiState = MutableStateFlow(KeyboardUiState(rows = Layouts.englishQwerty(false)))
    val uiState: StateFlow<KeyboardUiState> = _uiState.asStateFlow()

    private var isPassword = false

    private val soundPool: SoundPool? by lazy {
        runCatching {
            SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .build()
                .apply {
                    val id = load(application, io.loopyluci.keyforge.R.raw.keypress, 1)
                    setOnLoadCompleteListener { _, sampleId, status ->
                        if (status == 0) loadedId = sampleId
                    }
                }
        }.getOrNull()
    }
    private var loadedId = 0

    fun playClick() {
        if (!prefs.sound) return
        val pool = soundPool ?: return
        val id = loadedId
        if (id != 0) pool.play(id, 1f, 1f, 1, 0, 1f)
    }

    /** Live-read so a Settings toggle applies to the running keyboard immediately. */
    val hapticsEnabled: Boolean get() = prefs.haptics

    fun onStartInput(attribute: EditorInfo?) {
        composing.reset()
        isPassword = (attribute?.inputType ?: 0).let {
            (it and InputType.TYPE_MASK_VARIATION) == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    (it and InputType.TYPE_MASK_VARIATION) == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        }
        refreshState()
    }

    fun onFinishInput() {
        composing.reset()
        refreshState()
    }

    fun onKey(key: KeyDef) {
        when (key.kind) {
            KeyKind.SHIFT -> {
                val newShift = !uiState.value.shiftActive
                refreshState(rows = Layouts.englishQwerty(newShift))
            }
            KeyKind.SYMBOLS -> {
                val newSymbols = !uiState.value.symbolsMode
                refreshState(rows = if (newSymbols) Layouts.symbols() else Layouts.englishQwerty(uiState.value.shiftActive))
            }
            KeyKind.SPACE -> {
                val word = composing.composingWord
                if (word.isNotEmpty() && prefs.learnPersonal) engine.learn(word)
                composing.typeChar(' ')
                refreshState()
            }
            KeyKind.ENTER -> {
                val wordToCommit = composing.composingWord
                if (wordToCommit.isNotEmpty()) {
                    composing.commitWord(wordToCommit)
                    if (prefs.learnPersonal) engine.learn(wordToCommit)
                }
                actions.performEnter()
            }
            KeyKind.PASTE -> paste()
            KeyKind.DELETE -> {
                composing.deleteBackward()
                refreshState()
            }
            KeyKind.CHAR -> {
                val letter = if (uiState.value.shiftActive && key.code in 'a'.code..'z'.code) {
                    Char(key.code).uppercaseChar()
                } else {
                    Char(key.code)
                }

                if (isPassword) {
                    actions.commitText(letter.toString())
                } else {
                    composing.typeChar(letter)
                    if (uiState.value.shiftActive && letter.isUpperCase()) {
                        refreshState(rows = Layouts.englishQwerty(false))
                    } else {
                        refreshState()
                    }
                }
            }
        }
    }

    private fun paste() {
        val clip = readClipboard()
        if (clip.isNullOrBlank()) return
        if (composing.composingWord.isNotEmpty()) composing.commitWord(composing.composingWord)
        actions.commitText(clip)
        refreshState()
    }

    private fun readClipboard(): String? {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return null
        val item = cm.primaryClip?.getItemAt(0) ?: return null
        return item.coerceToText(getApplication<Application>())?.toString()?.takeIf { it.isNotEmpty() }
    }

    fun onSuggestion(word: String) {
        composing.commitWord(word)
        if (prefs.learnPersonal) engine.learn(word)
        refreshState(suggestions = emptyList(), composingText = "")
    }

    /**
     * Hands dictation off to the KeyForge Voice app. The keyboard stays
     * lightweight; Voice owns the speech engine and model packs. We pass a
     * ResultReceiver through the launch intent (the correct cross-app result
     * channel) so the finished dictation is delivered back and inserted.
     */
    fun toggleDictation() {
        val st = uiState.value
        if (st.voiceWaiting) return
        val ctx = getApplication<Application>()
        val voiceInstalled = runCatching {
            ctx.packageManager.getLaunchIntentForPackage("io.loopyluci.keyforge.voice")
        }.getOrNull() != null

        if (!voiceInstalled) {
            _uiState.value = st.copy(voiceError = "KeyForge Voice is not installed. Open KeyForge Keyboard settings to install it.")
            return
        }

        _uiState.value = st.copy(voiceWaiting = true, voiceError = null)
        val resultReceiver = object : ResultReceiver(Handler(Looper.getMainLooper())) {
            override fun onReceiveResult(resultCode: Int, data: Bundle?) {
                val text = data?.getString(VoiceLink.KeyForgeVoice.RESULT_TEXT)
                if (!text.isNullOrBlank()) {
                    composing.commitWord(text)
                    _uiState.value = _uiState.value.copy(voiceWaiting = false, voiceError = null)
                } else {
                    _uiState.value = _uiState.value.copy(voiceWaiting = false)
                }
            }
        }
        val intent = Intent("io.loopyluci.keyforge.voice.DICTATE").apply {
            setClassName("io.loopyluci.keyforge.voice", "io.loopyluci.keyforge.voice.VoiceMainActivity")
            putExtra("from_keyboard", true)
            putExtra(VoiceLink.KeyForgeVoice.EXTRA_RESULT_RECEIVER, resultReceiver)
        }
        runCatching { ctx.startActivity(intent) }
            .onFailure {
                _uiState.value = _uiState.value.copy(voiceWaiting = false, voiceError = "Could not open KeyForge Voice.")
            }
    }

    override fun onCleared() {
        soundPool?.release()
        super.onCleared()
    }

    private fun refreshState(
        rows: List<List<KeyDef>> = _uiState.value.rows,
        suggestions: List<String> = if (isPassword || !prefs.suggestions) emptyList() else engine.candidates(composing.composingWord),
        shiftActive: Boolean = uiState.value.shiftActive,
        symbolsMode: Boolean = uiState.value.symbolsMode,
        composingText: String = composing.composingWord
    ) {
        _uiState.value = KeyboardUiState(
            rows = rows,
            suggestions = suggestions,
            shiftActive = shiftActive,
            symbolsMode = symbolsMode,
            composing = composingText
        )
    }
}