package io.loopyluci.keyforge.domain


interface TextConnection {
    fun commitText(text: CharSequence)
    fun setComposingText(text: CharSequence, cursorOffset: Int)
    fun finishComposingText()
    fun deleteSurroundingText(before: Int, after: Int)
    fun getTextBeforeCursor(length: Int): String?
}

interface KeyboardActions {
    fun commitText(text: String)
    fun deleteSurrounding(before: Int, after: Int)
    fun performEnter()
}

class ComposingController(private val connection: TextConnection) {
    private val wordBuilder = StringBuilder()

    val composingWord: String
        get() = wordBuilder.toString()

    fun typeChar(c: Char) {
        if (c.isLetter()) {
            wordBuilder.append(c)
            connection.setComposingText(composingWord, 1)
        } else {
            if (wordBuilder.isNotEmpty()) {
                commitWord(wordBuilder.toString())
            }
            connection.commitText(c.toString())
        }
    }

    fun commitWord(word: String) {
        if (wordBuilder.isNotEmpty()) {
            connection.commitText(word.trim())
            wordBuilder.setLength(0)
        } else {
            connection.commitText(word)
        }
    }

    fun deleteBackward() {
        if (wordBuilder.isNotEmpty()) {
            wordBuilder.delete(wordBuilder.length - 1, wordBuilder.length)
            if (wordBuilder.isNotEmpty()) {
                connection.setComposingText(composingWord, 1)
            } else {
                connection.finishComposingText()
                wordBuilder.setLength(0)
            }
        } else {
            connection.deleteSurroundingText(1, 0)
        }
    }

    fun reset() {
        if (wordBuilder.isNotEmpty()) {
            connection.finishComposingText()
            wordBuilder.setLength(0)
        }
    }
}
