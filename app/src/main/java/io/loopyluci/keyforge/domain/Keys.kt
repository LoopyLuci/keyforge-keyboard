package io.loopyluci.keyforge.domain

enum class KeyKind { CHAR, SPACE, ENTER, DELETE, SHIFT, SYMBOLS, PASTE }

data class KeyDef(val label: String, val code: Int, val secondary: String? = null, val kind: KeyKind = KeyKind.CHAR)

object KeyCodes {
    const val SPACE = -1
    const val ENTER = -2
    const val DELETE = -3
    const val SHIFT = -4
    const val SYMBOLS = -5
    const val PASTE = -7
}

object Layouts {

    private fun letterKey(c: Char, shift: Boolean, secondary: String? = null): KeyDef {
        val shown = if (shift) c.uppercaseChar() else c
        return KeyDef(shown.toString(), shown.code, secondary, KeyKind.CHAR)
    }

    private fun charKey(c: Char): KeyDef = KeyDef(c.toString(), c.code, null, KeyKind.CHAR)

    fun englishQwerty(shift: Boolean): List<List<KeyDef>> {
        val numbers = "1234567890".map { charKey(it) }
        val row2Letters = "qwertyuiop".toList()
        val row2Secondary = "1234567890".toList()
        val row2 = row2Letters.mapIndexed { i, c -> letterKey(c, shift, row2Secondary[i].toString()) }
        val row3 = listOf(
            KeyDef("⇧", KeyCodes.SHIFT, null, KeyKind.SHIFT)
        ) + "asdfghjkl".map { letterKey(it, shift) } + listOf(
            KeyDef("⌫", KeyCodes.DELETE, null, KeyKind.DELETE)
        )
        val row4 = listOf(
            KeyDef("?123", KeyCodes.SYMBOLS, null, KeyKind.SYMBOLS)
        ) + "zxcvbnm".map { letterKey(it, shift) } + listOf(
            KeyDef("space", KeyCodes.SPACE, null, KeyKind.SPACE),
            KeyDef("⏎", KeyCodes.ENTER, null, KeyKind.ENTER)
        )
        return listOf(numbers, row2, row3, row4)
    }

    fun symbols(): List<List<KeyDef>> {
        val row1 = "1234567890".map { charKey(it) }
        val row2 = "@#$%&-+()/".map { charKey(it) }
        val row3 = listOf('=', ':', ';', ',', '.', '?', '!', '\'', '"', '*').map { charKey(it) }
        val row4 = listOf(
            KeyDef("📋", KeyCodes.PASTE, null, KeyKind.PASTE),
            KeyDef("ABC", KeyCodes.SYMBOLS, null, KeyKind.SYMBOLS),
            KeyDef("space", KeyCodes.SPACE, null, KeyKind.SPACE),
            KeyDef("⏎", KeyCodes.ENTER, null, KeyKind.ENTER)
        )
        return listOf(row1, row2, row3, row4)
    }
}