package io.loopyluci.keyforge.ime

import android.inputmethodservice.InputMethodService
import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.WindowRecomposerFactory
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.runtime.Recomposer
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import io.loopyluci.keyforge.data.KeyboardPrefs
import io.loopyluci.keyforge.data.SharedPreferencesPersonalWordStore
import io.loopyluci.keyforge.domain.KeyCodes
import io.loopyluci.keyforge.domain.KeyDef
import io.loopyluci.keyforge.domain.KeyKind
import io.loopyluci.keyforge.domain.Layouts
import io.loopyluci.keyforge.domain.PredictionEngine
import io.loopyluci.keyforge.domain.KeyboardActions
import io.loopyluci.keyforge.domain.TextConnection
import io.loopyluci.keyforge.domain.TriePredictionEngine
import io.loopyluci.keyforge.ui.KeyboardRoot
import io.loopyluci.keyforge.ui.KeyboardViewModel
import io.loopyluci.keyforge.ui.KeyForgeTheme
import java.util.Locale

class KeyboardService : InputMethodService(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val textConnection = object : TextConnection {
        override fun commitText(text: CharSequence) {
            currentInputConnection?.commitText(text.toString(), 1)
        }

        override fun setComposingText(text: CharSequence, cursorOffset: Int) {
            currentInputConnection?.setComposingText(text.toString(), cursorOffset)
        }

        override fun finishComposingText() {
            currentInputConnection?.finishComposingText()
        }

        override fun deleteSurroundingText(before: Int, after: Int) {
            currentInputConnection?.deleteSurroundingText(before, after)
        }
    }

    private val actions = object : KeyboardActions {
        override fun commitText(text: String) {
            currentInputConnection?.commitText(text, 1)
        }

        override fun deleteSurrounding(before: Int, after: Int) {
            currentInputConnection?.deleteSurroundingText(before, after)
        }

        override fun performEnter() {
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
            if (currentInputConnection == null) {
                commitText("\n")
            }
        }
    }

    private val predictionEngine by lazy {
        val words = try {
            assets.open("words.txt").bufferedReader().readLines()
        } catch (e: Exception) {
            sampleWords
        }
        val personal = SharedPreferencesPersonalWordStore(
            getSharedPreferences("keyforge_personal", Context.MODE_PRIVATE)
        )
        TriePredictionEngine(words, personal)
    }

    private val prefs by lazy { KeyboardPrefs(application) }

    private val viewModel by lazy {
        val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return KeyboardViewModel(
                    application = application,
                    connection = textConnection,
                    actions = actions,
                    engine = predictionEngine,
                    prefs = prefs
                ) as T
            }
        }
        ViewModelProvider(this, factory)[KeyboardViewModel::class.java]
    }

    override val lifecycle: LifecycleRegistry = LifecycleRegistry(this)

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private val savedStateRegistryController: SavedStateRegistryController by lazy {
        SavedStateRegistryController.create(this)
    }
    override val viewModelStore: ViewModelStore = ViewModelStore()

    companion object {
        private val sampleWords = listOf(
            "the", "be", "to", "of", "and", "a", "in", "that", "it", "was",
            "for", "on", "are", "as", "with", "his", "they", "I", "at", "be",
            "this", "have", "from", "or", "one", "had", "by", "word", "but",
            "not", "what", "all", "were", "we", "when", "your", "can", "said",
            "there", "use", "an", "each", "which", "she", "do", "how", "their",
            "if", "will", "up", "other", "about", "out", "many", "then", "them",
            "these", "so", "some", "her", "would", "make", "like", "him", "into",
            "time", "has", "look", "two", "more", "write", "go", "see", "number",
            "no", "way", "could", "people", "my", "than", "first", "water", "been",
            "call", "who", "oil", "its", "now", "find", "long", "down", "day",
            "did", "get", "come", "made", "may", "part", "hello", "world", "keyboard", "testing", "keyforge"
        )
    }

    @OptIn(InternalComposeUiApi::class)
    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        WindowRecomposerPolicy.setFactory(WindowRecomposerFactory { _ ->
            Recomposer(lifecycle.coroutineScope.coroutineContext)
        })
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onDestroy() {
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
        super.onDestroy()
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
        super.onStartInputView(info, restarting)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onFinishInputView(finishingInput)
    }

    override fun onCreateInputView(): View {
        val composeView = ComposeView(this)
        composeView.setContent {
            KeyForgeTheme {
                KeyboardRoot(viewModel)
            }
        }
        return android.widget.FrameLayout(this).apply {
            setViewTreeLifecycleOwner(this@KeyboardService)
            setViewTreeViewModelStoreOwner(this@KeyboardService)
            setViewTreeSavedStateRegistryOwner(this@KeyboardService)
            addView(composeView)
        }
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        viewModel.onStartInput(attribute)
    }

    override fun onFinishInput() {
        viewModel.onFinishInput()
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onFinishInput()
    }
}
