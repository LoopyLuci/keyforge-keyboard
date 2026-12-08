package io.loopyluci.keyforge.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TriePredictionEngineTest {

    private val dictionary = listOf("the", "quick", "brown", "fox", "jumped", "over", "lazy", "dog")

    private fun engine(vararg store: PersonalWordStore) = TriePredictionEngine(dictionary, store.firstOrNull() ?: InMemoryPersonalWordStore())

    @Test fun `candidates returns completions for a prefix`() {
        val e = engine()
        val cands = e.candidates("qui", limit = 3)
        assertTrue(cands.contains("quick"))
    }

    @Test fun `candidates returns empty for unknown prefix`() {
        val e = engine()
        assertEquals(emptyList<String>(), e.candidates("zzz", limit = 3))
    }

    @Test fun `candidates returns empty for empty prefix`() {
        val e = engine()
        assertEquals(emptyList<String>(), e.candidates("", limit = 3))
    }

    @Test fun `learns a new word and it becomes a candidate`() {
        val e = engine()
        e.learn("zebras")
        assertTrue(e.candidates("zeb", limit = 3).contains("zebras"))
    }

    @Test fun `learned word is persisted through the store and restored on rebuild`() {
        val store = InMemoryPersonalWordStore()
        val e1 = TriePredictionEngine(dictionary, store)
        e1.learn("zebras")
        // A fresh engine seeded from the same store knows the learned word.
        val e2 = TriePredictionEngine(dictionary, store)
        assertTrue(e2.candidates("zeb", limit = 3).contains("zebras"))
    }

    @Test fun `learned word outranks dictionary order`() {
        val store = InMemoryPersonalWordStore()
        val e = TriePredictionEngine(listOf("cat", "car"), store)
        e.learn("car") // boost car
        val cands = e.candidates("ca", limit = 2)
        assertEquals("car", cands.first())
    }

    @Test fun `clearLearned reverts to the base dictionary`() {
        val store = InMemoryPersonalWordStore()
        val e = TriePredictionEngine(dictionary, store)
        e.learn("zebras")
        e.clearLearned()
        // zebras was learned then cleared; it must not be suggested anymore.
        assertTrue(e.candidates("zeb", limit = 3).isEmpty())
        // Base words still work.
        assertTrue(e.candidates("qui", limit = 3).contains("quick"))
    }

    @Test fun `learns shorter than two chars is ignored`() {
        val e = engine()
        e.learn("a")
        assertEquals(emptyList<String>(), e.candidates("a", limit = 3).filter { it == "a" })
    }
}