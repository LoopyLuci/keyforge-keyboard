package io.loopyluci.keyforge.data

import android.content.SharedPreferences
import io.loopyluci.keyforge.domain.PersonalWordStore

/**
 * Persists learned word frequencies in SharedPreferences so they survive
 * IME restarts. Stored as a single "word=count,word=count" string to avoid
 * pulling in a serialization dependency.
 */
class SharedPreferencesPersonalWordStore(
    private val prefs: SharedPreferences,
    private val key: String = "learned_words",
) : PersonalWordStore {

    override fun counts(): Map<String, Int> = parse(prefs.getString(key, null))

    override fun bump(word: String) {
        val map = counts().toMutableMap()
        map[word] = (map[word] ?: 0) + 1
        save(map)
    }

    override fun clear() {
        prefs.edit().remove(key).apply()
    }

    override fun watch(onChanged: (cleared: Boolean) -> Unit): AutoCloseable {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, changedKey ->
            if (changedKey == key) {
                onChanged(p.getString(key, null) == null)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return AutoCloseable { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private fun save(map: Map<String, Int>) {
        val body = map.entries.joinToString(",") { (w, c) -> "$w=$c" }
        prefs.edit().putString(key, body).apply()
    }

    private fun parse(raw: String?): Map<String, Int> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val out = HashMap<String, Int>()
        for (entry in raw.split(",")) {
            val i = entry.lastIndexOf('=')
            if (i <= 0) continue
            val w = entry.substring(0, i)
            val c = entry.substring(i + 1).toIntOrNull() ?: continue
            if (w.isNotEmpty()) out[w] = c
        }
        return out
    }
}