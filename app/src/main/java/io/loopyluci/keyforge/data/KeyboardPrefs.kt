package io.loopyluci.keyforge.data

import android.content.Context
import android.content.SharedPreferences
import io.loopyluci.keyforge.domain.PersonalWordStore

class KeyboardPrefs(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("keyforge_prefs", Context.MODE_PRIVATE)

    // Read-through getters so toggles take effect live even when the IME
    // service outlives the Settings screen that changed them.
    var haptics: Boolean
        get() = prefs.getBoolean("haptics", true)
        set(value) { prefs.edit().putBoolean("haptics", value).apply() }

    var sound: Boolean
        get() = prefs.getBoolean("sound", false)
        set(value) { prefs.edit().putBoolean("sound", value).apply() }

    var suggestions: Boolean
        get() = prefs.getBoolean("suggestions", true)
        set(value) { prefs.edit().putBoolean("suggestions", value).apply() }

    var learnPersonal: Boolean
        get() = prefs.getBoolean("learnPersonal", true)
        set(value) { prefs.edit().putBoolean("learnPersonal", value).apply() }

    /** Shared with the live prediction engine so learned words persist and clear. */
    val personal: PersonalWordStore by lazy {
        SharedPreferencesPersonalWordStore(
            context.getSharedPreferences("keyforge_personal", Context.MODE_PRIVATE)
        )
    }

    fun clearPersonalData() {
        personal.clear()
        // Remove legacy keys from the old in-memory-only implementation.
        prefs.edit()
            .remove("personal_counts")
            .remove("personal_words")
            .apply()
    }
}