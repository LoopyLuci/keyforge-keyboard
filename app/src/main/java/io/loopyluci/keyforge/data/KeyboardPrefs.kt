package io.loopyluci.keyforge.data

import android.content.Context
import android.content.SharedPreferences

class KeyboardPrefs(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("keyforge_prefs", Context.MODE_PRIVATE)

    var haptics: Boolean = prefs.getBoolean("haptics", true)
        set(value) {
            val editor = prefs.edit()
            editor.putBoolean("haptics", value)
            editor.apply()
            field = value
        }

    var sound: Boolean = prefs.getBoolean("sound", false)
        set(value) {
            val editor = prefs.edit()
            editor.putBoolean("sound", value)
            editor.apply()
            field = value
        }

    var suggestions: Boolean = prefs.getBoolean("suggestions", true)
        set(value) {
            val editor = prefs.edit()
            editor.putBoolean("suggestions", value)
            editor.apply()
            field = value
        }

    var learnPersonal: Boolean = prefs.getBoolean("learnPersonal", true)
        set(value) {
            val editor = prefs.edit()
            editor.putBoolean("learnPersonal", value)
            editor.apply()
            field = value
        }

    fun clearPersonalData() {
        val editor = prefs.edit()
        editor.remove("personal_counts")
        editor.remove("personal_words")
        editor.apply()
    }
}
