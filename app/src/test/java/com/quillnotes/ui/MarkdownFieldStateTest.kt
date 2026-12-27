package com.quillnotes.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.quillnotes.ui.screens.editor.MarkdownFieldState
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownFieldStateTest {

    private fun MarkdownFieldState.type(text: String) = text.forEach { c ->
        val at = value.selection.start
        val new = value.text.substring(0, at) + c + value.text.substring(at)
        onUserChange(TextFieldValue(new, TextRange(at + 1))) {}
    }

    /** Regression: "Buy milk" became "Bu milk ... y" when an older copy of the text came back mid-word. */
    @Test
    fun staleEchoOfOwnTypingIsIgnored() {
        val field = MarkdownFieldState()
        field.syncFrom("", revision = 1)
        field.type("Buy")
        field.syncFrom("Bu", revision = 1)
        field.type(" milk")
        assertEquals("Buy milk", field.text)
        assertEquals(TextRange(8), field.value.selection)
    }

    @Test
    fun externalChangeIsAdopted() {
        val field = MarkdownFieldState()
        field.syncFrom("", revision = 1)
        field.type("Buy")
        field.syncFrom("Bu", revision = 2) // undo
        assertEquals("Bu", field.text)
        assertEquals(TextRange(2), field.value.selection)
    }
}
