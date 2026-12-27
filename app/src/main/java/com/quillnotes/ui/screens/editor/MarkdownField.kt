package com.quillnotes.ui.screens.editor

import com.quillnotes.ui.theme.QuillTheme
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material3.Surface
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.automirrored.rounded.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.rounded.FormatIndentIncrease
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quillnotes.R
import com.quillnotes.text.Checklist
import com.quillnotes.text.LineKind
import com.quillnotes.text.Markdown
import com.quillnotes.text.MarkdownEditing
import com.quillnotes.text.MdSpan
import com.quillnotes.text.SpanType
import com.quillnotes.text.TextState
import androidx.compose.ui.text.input.KeyboardCapitalization

/**
 * Holds the note body's editing state: the text with its selection, which the formatting toolbar
 * and the voice/scan inserts act on. This owns the text while it is being edited and reports every
 * change through the `emit` callbacks; it takes text from the view-model only on a new revision.
 */
@Stable
class MarkdownFieldState(initialText: String = "") {
    var value by mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
        private set
    var hasFocus by mutableStateOf(false)
    internal var layout by mutableStateOf<TextLayoutResult?>(null)

    /** The lines the caret or selection touches, or null when not editing. Their Markdown is shown as typed. */
    internal val editedLines: IntRange?
        get() {
            if (!hasFocus) return null
            val lines = Markdown.lines(value.text)
            return Markdown.lineAt(lines, value.selection.min).index..Markdown.lineAt(lines, value.selection.max).index
        }

    val text: String get() = value.text

    private var adoptedRevision: Int? = null

    /**
     * Adopts [text] when [revision] is new (undo, redo, loading a note). The same revision means [text] is
     * our own typing coming back, possibly older than what is on screen; adopting that would drop letters.
     */
    fun syncFrom(text: String, revision: Int) {
        if (revision == adoptedRevision) return
        adoptedRevision = revision
        if (text == value.text) return
        val sel = value.selection
        value = TextFieldValue(text, TextRange(sel.start.coerceAtMost(text.length), sel.end.coerceAtMost(text.length)))
    }

    /** A change typed by the user; lists continue on Enter and markers delete whole. */
    fun onUserChange(new: TextFieldValue, emit: (String) -> Unit) {
        val old = value
        var result = new
        if (new.text != old.text) {
            val adjusted = MarkdownEditing.afterEdit(old.toState(), new.toState())
            if (adjusted.text != new.text || adjusted.selStart != new.selection.start || adjusted.selEnd != new.selection.end) {
                result = adjusted.toValue()
            }
        }
        value = result
        if (result.text != old.text) emit(result.text)
    }

    /** Applies a toolbar action. */
    fun edit(emit: (String) -> Unit, op: (TextState) -> TextState) {
        val before = value.text
        val result = op(value.toState())
        value = result.toValue()
        if (result.text != before) emit(result.text)
    }

    /** Inserts text at the caret (dictation, scanned text), separated from what is before it. */
    fun insertAtCaret(text: String, emit: (String) -> Unit, newLine: Boolean = false) {
        val s = value.toState()
        val before = s.text.substring(0, s.start)
        val separator = when {
            before.isEmpty() -> ""
            newLine && !before.endsWith("\n") -> "\n"
            !newLine && !before.last().isWhitespace() -> " "
            else -> ""
        }
        val r = MarkdownEditing.replaceRange(s, s.start, s.end, separator + text)
        value = r.toValue()
        emit(r.text)
    }

    /** The link the caret is inside, if any (for editing it from the toolbar). */
    fun linkAtCaret(): MdSpan? = Markdown.spans(value.text)
        .firstOrNull { it.type == SpanType.LINK && value.selection.start in it.start..it.end }

    fun selectedText(): String = value.text.substring(value.selection.min.coerceAtLeast(0), value.selection.max.coerceAtMost(value.text.length))

    /** Ticks a checklist line and reorders the list. */
    fun toggleChecklist(lineIndex: Int, emit: (String) -> Unit) {
        val updated = Checklist.toggle(value.text, lineIndex)
        if (updated == value.text) return
        val sel = value.selection
        value = TextFieldValue(updated, TextRange(sel.start.coerceAtMost(updated.length), sel.end.coerceAtMost(updated.length)))
        emit(updated)
    }

    /** The checklist line whose checkbox was tapped at [position], or null if the tap was elsewhere. */
    internal fun checklistLineAt(position: Offset, density: Density): Int? {
        val layout = layout ?: return null
        val text = value.text
        val offset = layout.getOffsetForPosition(position).coerceIn(0, text.length)
        val line = Markdown.lineAt(Markdown.lines(text), offset)
        if (line.kind != LineKind.CHECK) return null
        val marker = line.markerStart
        val row = layout.getLineForOffset(marker)
        if (position.y < layout.getLineTop(row) || position.y > layout.getLineBottom(row)) return null
        val glyph = layout.getBoundingBox(marker)
        val left = glyph.left - with(density) { 14.dp.toPx() }
        val right = layout.getHorizontalPosition(marker + 1, true) + with(density) { 22.dp.toPx() }
        return if (position.x in left..right) line.index else null
    }

    private fun TextFieldValue.toState() = TextState(text, selection.start, selection.end)

    private fun TextState.toValue() =
        TextFieldValue(text, TextRange(selStart.coerceIn(0, text.length), selEnd.coerceIn(0, text.length)))
}

/** The note body: Markdown shown formatted as it is typed, with tappable checkboxes. */
@Composable
fun MarkdownField(
    state: MarkdownFieldState,
    text: String,
    textRevision: Int,
    onTextChange: (String) -> Unit,
    ink: Color,
    accent: Color,
    placeholder: String,
    modifier: Modifier = Modifier,
    minHeight: Dp = 360.dp
) {
    LaunchedEffect(state, textRevision) { state.syncFrom(text, textRevision) }
    val editedLines by remember(state) { derivedStateOf { state.editedLines } }
    val transformation = remember(ink, accent, editedLines) { MarkdownTransformation(ink, accent, editedLines) }
    val haptics = LocalHapticFeedback.current
    BasicTextField(
        value = state.value,
        onValueChange = { state.onUserChange(it, onTextChange) },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink.copy(alpha = 0.88f), lineHeight = 27.sp),
        cursorBrush = SolidColor(accent),
        visualTransformation = transformation,
        onTextLayout = { state.layout = it },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = minHeight)
            .onFocusChanged { state.hasFocus = it.isFocused }
            .checklistTaps(state) { line ->
                haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                state.toggleChecklist(line, onTextChange)
            },
        decorationBox = { inner ->
            Box {
                if (state.value.text.isEmpty()) {
                    Text(text = placeholder, style = MaterialTheme.typography.bodyLarge, color = ink.copy(alpha = 0.38f))
                }
                Box(Modifier.drawBehind { drawCheckCircles(state, ink, accent) }) { inner() }
            }
        }
    )
}

/** Draws the round checkboxes, matching the ones on cards, where the text reserves room for them. */
private fun DrawScope.drawCheckCircles(state: MarkdownFieldState, ink: Color, accent: Color) {
    val layout = state.layout ?: return
    val text = state.value.text
    if (layout.layoutInput.text.length != text.length) return // laid out for older text; the next frame draws it
    val radius = 9.5.dp.toPx()
    for (line in Markdown.lines(text)) {
        if (line.kind != LineKind.CHECK) continue
        val slot = layout.getBoundingBox(line.markerStart)
        val center = Offset(slot.center.x, slot.center.y)
        if (line.checked) {
            drawCircle(accent, radius, center)
            val tick = Path().apply {
                moveTo(center.x - radius * 0.42f, center.y + radius * 0.04f)
                lineTo(center.x - radius * 0.1f, center.y + radius * 0.36f)
                lineTo(center.x + radius * 0.46f, center.y - radius * 0.3f)
            }
            drawPath(
                tick,
                color = if (accent.luminance() > 0.45f) Color.Black.copy(alpha = 0.8f) else Color.White,
                style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        } else {
            drawCircle(ink.copy(alpha = 0.5f), radius - 1.dp.toPx(), center, style = Stroke(1.8.dp.toPx()))
        }
    }
}

/**
 * Watches taps on the text field without taking part in them, and claims one only when it lands
 * on a checkbox, so a tap anywhere else still places the cursor as usual.
 */
private fun Modifier.checklistTaps(state: MarkdownFieldState, onToggle: (lineIndex: Int) -> Unit): Modifier =
    pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val up = waitForUpOrCancellation(PointerEventPass.Initial) ?: return@awaitEachGesture
            if ((up.position - down.position).getDistance() > viewConfiguration.touchSlop) return@awaitEachGesture
            val line = state.checklistLineAt(down.position, this) ?: return@awaitEachGesture
            down.consume()
            up.consume()
            onToggle(line)
        }
    }

/**
 * Styles Markdown in place. The text is never changed, only drawn differently, one character for
 * one character, so the cursor and the IME behave exactly as with plain text. Markers (`##`, `**`,
 * link addresses) become zero-width except on [editedLines], where they show dimmed so they can be
 * changed; `- [ ]` leaves room for a round checkbox and `- ` becomes a bullet.
 */
class MarkdownTransformation(
    private val ink: Color,
    private val accent: Color,
    private val editedLines: IntRange? = null
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val chars = raw.toCharArray()
        val styles = ArrayList<AnnotatedString.Range<SpanStyle>>()
        fun add(start: Int, end: Int, style: SpanStyle) {
            if (end > start) styles += AnnotatedString.Range(style, start, end)
        }
        val dim = SpanStyle(color = ink.copy(alpha = 0.32f))
        val lines = Markdown.lines(raw)
        fun marker(start: Int, end: Int, line: Int) {
            if (editedLines != null && line in editedLines) add(start, end, dim)
            else for (i in start until end) chars[i] = ZERO_WIDTH
        }

        for (line in lines) {
            when (line.kind) {
                LineKind.CHECK -> {
                    val m = line.markerStart
                    chars[m] = CHECK_SLOT
                    // The rest of "- [ ] " becomes zero-width so the box sits right before the text.
                    for (i in 1..4) chars[m + i] = ZERO_WIDTH
                    add(m, m + 1, SpanStyle(color = Color.Transparent, fontSize = 22.sp)) // drawn by drawCheckCircles
                    if (line.checked) {
                        add(line.contentStart, line.end, SpanStyle(textDecoration = TextDecoration.LineThrough, color = ink.copy(alpha = 0.45f)))
                    }
                }
                LineKind.BULLET -> {
                    chars[line.markerStart] = '•'
                    add(line.markerStart, line.markerStart + 1, SpanStyle(color = accent, fontWeight = FontWeight.Bold))
                }
                LineKind.NUMBERED -> add(line.markerStart, line.contentStart, SpanStyle(color = accent, fontWeight = FontWeight.SemiBold))
                LineKind.HEADING -> {
                    val size = when (line.level) { 1 -> 24.sp; 2 -> 21.sp; else -> 19.sp }
                    add(line.start, line.end, SpanStyle(fontSize = size, fontWeight = FontWeight.SemiBold))
                    marker(line.start, line.contentStart, line.index)
                }
                LineKind.QUOTE -> {
                    add(line.start, line.end, SpanStyle(fontStyle = FontStyle.Italic, color = ink.copy(alpha = 0.7f)))
                    marker(line.start, line.contentStart, line.index)
                }
                LineKind.PLAIN -> Unit
            }
        }

        for (s in Markdown.spans(raw)) {
            val content = s.contentStart to s.contentEnd
            when (s.type) {
                SpanType.BOLD -> add(content.first, content.second, SpanStyle(fontWeight = FontWeight.Bold))
                SpanType.ITALIC -> add(content.first, content.second, SpanStyle(fontStyle = FontStyle.Italic))
                SpanType.STRIKE -> add(content.first, content.second, SpanStyle(textDecoration = TextDecoration.LineThrough))
                SpanType.CODE -> add(content.first, content.second, SpanStyle(fontFamily = FontFamily.Monospace, background = ink.copy(alpha = 0.08f)))
                SpanType.LINK, SpanType.WIKILINK ->
                    add(content.first, content.second, SpanStyle(color = accent, textDecoration = TextDecoration.Underline))
                SpanType.URL -> add(s.start, s.end, SpanStyle(color = accent, textDecoration = TextDecoration.Underline))
            }
            if (s.type != SpanType.URL) {
                val line = Markdown.lineAt(lines, s.start).index
                marker(s.start, s.contentStart, line)
                marker(s.contentEnd, s.end, line)
            }
        }
        return TransformedText(AnnotatedString(String(chars), styles), OffsetMapping.Identity)
    }

    companion object {
        const val ZERO_WIDTH = '\u200B'
        /** A box glyph, drawn transparent: it only holds the space for the round checkbox. */
        const val CHECK_SLOT = '\u2610'
    }
}

// ── Toolbar ───────────────────────────────────────────────────

class FormatActions(
    val onBold: () -> Unit = {},
    val onItalic: () -> Unit = {},
    val onHeading: () -> Unit = {},
    val onBullets: () -> Unit = {},
    val onNumbered: () -> Unit = {},
    val onChecklist: () -> Unit = {},
    val onIndent: () -> Unit = {},
    val onOutdent: () -> Unit = {},
    val onLink: () -> Unit = {},
    val onGallery: () -> Unit = {},
    val onCamera: () -> Unit = {},
    val onVoice: () -> Unit = {},
    val onScan: () -> Unit = {}
)

/**
 * The editor's one floating toolbar: formatting and insert tools that scroll sideways, and behind the
 * first button the note's colours. It sits below the text, never over it, so the caret stays in view.
 */
@Composable
fun EditorToolbar(
    actions: FormatActions,
    noteColor: Color?,
    colors: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val quill = QuillTheme.colors
    val ink = quill.dockSelectedContainer
    var showColors by rememberSaveable { mutableStateOf(false) }
    Surface(
        shape = CircleShape,
        color = quill.dockContainer,
        contentColor = ink,
        shadowElevation = 8.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { showColors = !showColors },
                contentAlignment = Alignment.Center
            ) {
                if (showColors) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.format_color_close), tint = ink, modifier = Modifier.size(22.dp))
                } else {
                    Icon(Icons.Rounded.Palette, contentDescription = stringResource(R.string.format_color), tint = noteColor ?: ink.copy(alpha = 0.82f), modifier = Modifier.size(22.dp))
                }
            }
            ToolDivider(ink)
            AnimatedContent(showColors, label = "toolbar", modifier = Modifier.weight(1f)) { picking ->
                if (picking) colors() else FormatTools(actions, ink)
            }
        }
    }
}

@Composable
private fun FormatTools(actions: FormatActions, ink: Color) {
    Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        ToolButton(Icons.Rounded.Checklist, R.string.format_checklist, ink, actions.onChecklist)
        ToolButton(Icons.Rounded.FormatBold, R.string.format_bold, ink, actions.onBold)
        ToolButton(Icons.Rounded.FormatItalic, R.string.format_italic, ink, actions.onItalic)
        ToolButton(Icons.Rounded.Title, R.string.format_heading, ink, actions.onHeading)
        ToolButton(Icons.AutoMirrored.Rounded.FormatListBulleted, R.string.format_bullets, ink, actions.onBullets)
        ToolButton(Icons.Rounded.FormatListNumbered, R.string.format_numbered, ink, actions.onNumbered)
        ToolButton(Icons.AutoMirrored.Rounded.FormatIndentDecrease, R.string.format_outdent, ink, actions.onOutdent)
        ToolButton(Icons.AutoMirrored.Rounded.FormatIndentIncrease, R.string.format_indent, ink, actions.onIndent)
        ToolDivider(ink)
        ToolButton(Icons.Rounded.Image, R.string.format_gallery, ink, actions.onGallery)
        ToolButton(Icons.Rounded.PhotoCamera, R.string.format_camera, ink, actions.onCamera)
        ToolButton(Icons.Rounded.Mic, R.string.format_voice, ink, actions.onVoice)
        ToolButton(Icons.Rounded.DocumentScanner, R.string.format_scan, ink, actions.onScan)
        ToolButton(Icons.Rounded.Link, R.string.format_link, ink, actions.onLink)
    }
}

@Composable
private fun ToolButton(icon: ImageVector, description: Int, ink: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = stringResource(description), onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = stringResource(description), tint = ink.copy(alpha = 0.82f), modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ToolDivider(ink: Color) {
    Spacer(Modifier.width(4.dp))
    Box(Modifier.width(1.dp).height(22.dp).background(ink.copy(alpha = 0.14f)))
    Spacer(Modifier.width(4.dp))
}

/** Add or edit a link: its text and address, with "Open" when the caret is in an existing one. */
@Composable
fun LinkDialog(
    initialLabel: String,
    initialUrl: String,
    onConfirm: (label: String, url: String) -> Unit,
    onDismiss: () -> Unit,
    onOpen: ((url: String) -> Unit)? = null
) {
    var label by remember { mutableStateOf(initialLabel) }
    var url by remember { mutableStateOf(initialUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.link_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.link_text)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.link_address)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(label.trim(), url.trim()) }, enabled = url.isNotBlank()) {
                Text(stringResource(R.string.link_apply))
            }
        },
        dismissButton = {
            Row {
                if (onOpen != null && initialUrl.isNotBlank()) {
                    TextButton(onClick = { onOpen(url.trim()) }) { Text(stringResource(R.string.link_open)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    )
}
