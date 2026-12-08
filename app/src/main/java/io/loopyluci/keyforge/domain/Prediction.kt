package io.loopyluci.keyforge.domain

interface PredictionEngine {
    fun candidates(prefix: String, limit: Int = 3): List<String>
    fun learn(word: String)
}

class TriePredictionEngine(dictionary: List<String>) : PredictionEngine {

    private class Node {
        val children = mutableMapOf<Char, Node>()
        var word: String? = null
    }

    private val root = Node()
    private val dictionaryIndex = LinkedHashMap<String, Int>()
    private val personalCounts = HashMap<String, Int>()
    private var nextIndex = 0

    init {
        for (raw in dictionary) {
            insert(raw.trim().lowercase())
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
    }
}
