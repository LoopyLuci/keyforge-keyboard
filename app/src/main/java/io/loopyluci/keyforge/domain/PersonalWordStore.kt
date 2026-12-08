package io.loopyluci.keyforge.domain

/**
 * Persists per-word learned frequencies so "learn my words" survives
 * IME restarts and can be cleared. The engine treats this as the source of
 * truth for personal counts; learned words are also re-inserted into the
 * dictionary on init so they stay suggestable across restarts.
 */
interface PersonalWordStore {
    /** word -> learned frequency (only words the user actually typed). */
    fun counts(): Map<String, Int>
    /** Increments [word]'s learned frequency by one and persists. */
    fun bump(word: String)
    /** Removes all learned words. */
    fun clear()

    /**
     * Registers a callback fired when the underlying data changes. [cleared]
     * is true when the store was emptied. Implementations return a handle so
     * callers can unregister. Default is a no-op for in-memory stores.
     */
    fun watch(onChanged: (cleared: Boolean) -> Unit): AutoCloseable = AutoCloseable { }
}

/** Simple in-memory store, used by unit tests and as a safe default. */
class InMemoryPersonalWordStore : PersonalWordStore {
    private val map = HashMap<String, Int>()
    override fun counts(): Map<String, Int> = map
    override fun bump(word: String) { map[word] = (map[word] ?: 0) + 1 }
    override fun clear() { map.clear() }
}