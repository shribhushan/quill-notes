package com.quillnotes.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import com.quillnotes.ui.screens.editor.MarkdownTransformation
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownTransformationTest {
    private val source = "## Plan\nShip **now**, see [notes](https://example.com)\n- [x] Done"

    private fun shown(editedLines: IntRange?): String {
        val out = MarkdownTransformation(Color.Black, Color.Blue, editedLines).filter(AnnotatedString(source)).text.text
        assertEquals("one character must stay one character, or the caret drifts", source.length, out.length)
        return out.replace("\u200B", "")
    }

    @Test
    fun markersAreHiddenWhenNotEditing() =
        assertEquals("Plan\nShip now, see notes\n\u2610 Done", shown(null))

    @Test
    fun onlyTheEditedLineShowsItsMarkers() {
        assertEquals("## Plan\nShip now, see notes\n\u2610 Done", shown(0..0))
        assertEquals("Plan\nShip **now**, see [notes](https://example.com)\n\u2610 Done", shown(1..1))
    }
}
