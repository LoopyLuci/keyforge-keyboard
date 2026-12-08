package io.loopyluci.keyforge.domain

interface PredictionEngine {
    fun candidates(prefix: String, limit: Int = 3): List<String>
    fun learn(word: String)
}

class TriePredictionEngine(
    dictionary: List<String>,
    private val personal: PersonalWordStore = InMemoryPersonalWordStore(),
) : PredictionEngine {

    private class Node {
        val children = mutableMapOf<Char, Node>()
        var word: String? = null
    }

    private val baseDictionary: List<String> = dictionary.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    private val root = Node()
    private val dictionaryIndex = LinkedHashMap<String, Int>()
    private val personalCounts = HashMap<String, Int>()
    private val learnedWords = mutableSetOf<String>()
    private var nextIndex = 0

    init {
        val learned = personal.counts()
        learnedWords.addAll(learned.keys.filter { it.length >= 2 })
        buildTrie(learned)
        // React to external changes (e.g. Settings "Clear learned words") so the
        // live keyboard reflects them without an IME restart.
        personal.watch { onStoreChanged() }
    }

    /** Rebuilds the trie from the base dictionary plus the given learned counts. */
    private fun buildTrie(counts: Map<String, Int>) {
        root.children.clear()
        dictionaryIndex.clear()
        personalCounts.clear()
        learnedWords.clear()
        nextIndex = 0
        counts.forEach { (word, c) ->
            if (word.length >= 2) {
                learnedWords += word
                personalCounts[word] = c
                insert(word)
            }
        }
        for (raw in baseDictionary) insert(raw)
    }

    /** Called when the backing store changes from outside this engine. */
    private fun onStoreChanged() {
        val counts = personal.counts()
        if (learnedWords.any { it !in counts }) {
            // A learned word was removed (e.g. "Clear learned words") -> full rebuild.
            buildTrie(counts)
        } else {
            // Only frequencies changed (learn) -> refresh ordering keys in place.
            counts.forEach { (w, c) -> personalCounts[w] = c }
        }
    }

    private fun insert(word: String) {
        if (word.isEmpty() || dictionaryIndex.containsKey(word)) return
        dictionaryIndex[word] = nextIndex++
        var node = root
        for (c in word) {
            node = node.children.getOrPut(c) { Node() }
        }
        node.word = word
    }

    override fun candidates(prefix: String, limit: Int): List<String> {
        val p = prefix.trim().lowercase()
        if (p.isEmpty() || limit <= 0) return emptyList()
        var node = root
        for (c in p) {
            node = node.children[c] ?: return emptyList()
        }
        val found = mutableListOf<String>()
        collect(node, found)
        return found.sortedWith(
            compareByDescending<String> { personalCounts[it] ?: 0 }
                .thenBy { dictionaryIndex[it] ?: Int.MAX_VALUE }
        ).take(limit)
    }

    private fun collect(node: Node, out: MutableList<String>) {
        node.word?.let { out.add(it) }
        for (child in node.children.values) collect(child, out)
    }

    override fun learn(word: String) {
        val w = word.trim().lowercase()
        if (w.length < 2) return
        insert(w)
        personalCounts[w] = (personalCounts[w] ?: 0) + 1
        learnedWords += w
        personal.bump(w)
    }

    /** Removes all learned words and reverts to the base dictionary. */
    fun clearLearned() {
        personal.clear()
        buildTrie(emptyMap())
    }
}