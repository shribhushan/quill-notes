@file:OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)

package com.quillnotes.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ── Card grows into the editor ────────────────────────────

private val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
private val LocalScreenScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Hosts screens between which a note's card can grow into its editor. */
@Composable
fun NoteTransitionHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SharedTransitionLayout(modifier) {
        CompositionLocalProvider(LocalSharedScope provides this, content = content)
    }
}

/** Marks [content] as one screen of the [NoteTransitionHost]; call inside its animated container. */
@Composable
fun AnimatedVisibilityScope.NoteTransitionScreen(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalScreenScope provides this, content = content)
}

/**
 * The card on one screen and the editor on the next share their bounds when both use the same [noteId].
 * Does nothing outside a [NoteTransitionHost]. Use it once per note on a screen: two elements with the
 * same key would fight over the transition.
 */
@Composable
fun Modifier.sharedNote(noteId: Long?, shape: Shape = MaterialTheme.shapes.medium): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val screen = LocalScreenScope.current ?: return this
    if (noteId == null) return this
    return with(shared) {
        this@sharedNote.sharedBounds(
            sharedContentState = rememberSharedContentState("note-$noteId"),
            animatedVisibilityScope = screen,
            // The old text leaves before the new text is readable, so the two never overlap legibly.
            enter = fadeIn(tween(durationMillis = 180, delayMillis = 40)),
            exit = fadeOut(tween(durationMillis = 90)),
            boundsTransform = { _, _ -> NoteBoundsSpring },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
            clipInOverlayDuringTransition = OverlayClip(shape)
        )
    }
}

private val NoteBoundsSpring = spring(
    dampingRatio = 0.86f,
    stiffness = 380f,
    visibilityThreshold = Rect.VisibilityThreshold
)

// ── Edge blur ─────────────────────────────────────────────

/**
 * Softly blurs a scrolling page where it passes under the status bar / compact header ([top]) and under
 * the floating dock ([bottom]).
 *
 * Only those two strips are drawn a second time, through the platform's own blur, and faded into the
 * sharp page. Compose's progressive blur would run a shader over the whole page on every frame.
 */
@Composable
fun Modifier.edgeBlur(top: Dp, bottom: Dp): Modifier {
    val background = MaterialTheme.colorScheme.background
    val page = rememberGraphicsLayer()
    val topStrip = rememberBlurStrip()
    val bottomStrip = rememberBlurStrip()
    return drawWithContent {
        page.record { this@drawWithContent.drawContent() }
        drawLayer(page)
        val topPx = top.toPx().coerceAtMost(size.height / 2)
        val bottomPx = bottom.toPx().coerceAtMost(size.height / 2)
        if (topPx >= 1f) {
            drawStrip(topStrip, page, background, y = 0f, height = topPx, strongAtTop = true)
        }
        if (bottomPx >= 1f) {
            drawStrip(bottomStrip, page, background, y = size.height - bottomPx, height = bottomPx, strongAtTop = false)
        }
    }
}

private class BlurStrip(val blurred: GraphicsLayer, val masked: GraphicsLayer)

@Composable
private fun rememberBlurStrip(): BlurStrip {
    val blurred = rememberGraphicsLayer()
    val masked = rememberGraphicsLayer()
    return remember(blurred, masked) { BlurStrip(blurred, masked) }
}

private fun DrawScope.drawStrip(
    strip: BlurStrip, page: GraphicsLayer, background: Color, y: Float, height: Float, strongAtTop: Boolean
) {
    val area = IntSize(size.width.toInt(), height.toInt())
    val radius = 10.dp.toPx()
    strip.blurred.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
    strip.blurred.record(area) {
        drawRect(background) // so the blurred copy hides the sharp text beneath it
        translate(top = -y) { drawLayer(page) }
    }
    strip.masked.compositingStrategy = CompositingStrategy.Offscreen
    strip.masked.record(area) {
        drawLayer(strip.blurred)
        drawRect(
            Brush.verticalGradient(
                if (strongAtTop) listOf(Color.Black, Color.Black, Color.Black, Color.Transparent)
                else listOf(Color.Transparent, Color.Black, Color.Black)
            ),
            blendMode = BlendMode.DstIn
        )
    }
    translate(top = y) { drawLayer(strip.masked) }
}

// ── Collapsing header ─────────────────────────────────────

private val CompactHeaderHeight = 52.dp

/**
 * The large title shrinks to this one-line bar once it has scrolled away, so the screen's name and
 * main action stay in reach without taking a third of the display.
 */
@Composable
fun BoxScope.CompactHeader(
    visible: Boolean,
    title: String,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val bg = MaterialTheme.colorScheme.background
    val solid = 0.94f // the title must not compete with text sliding beneath it
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically(spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)) { it / 3 },
        exit = fadeOut() + slideOutVertically { it / 3 },
        modifier = Modifier.align(Alignment.TopCenter)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to bg.copy(alpha = solid), 0.86f to bg.copy(alpha = solid), 1f to bg.copy(alpha = 0f)))
                .statusBarsPadding()
                .height(CompactHeaderHeight + 8.dp)
                .padding(start = ScreenGutter, end = ScreenGutter, bottom = 8.dp)
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

/** How far down the page the top blur reaches: the status bar, plus the compact header while it shows. */
@Composable
fun topBlurHeight(statusBar: Dp, headerVisible: Boolean): Dp {
    val height by animateDpAsState(if (headerVisible) statusBar + CompactHeaderHeight else statusBar, label = "topBlur")
    return height.coerceAtLeast(0.dp)
}

// ── Connected choice buttons ──────────────────────────────

data class Choice<T>(val value: T, val label: String, val sample: (@Composable (Color) -> Unit)? = null)

/** A pick-one control whose buttons sit together and change shape when pressed or chosen. */
@Composable
fun <T> ChoiceButtons(
    choices: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
    height: Dp = 42.dp
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        choices.forEachIndexed { index, choice ->
            val checked = choice.value == selected
            ToggleButton(
                checked = checked,
                onCheckedChange = {
                    if (!checked) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(choice.value)
                    }
                },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    choices.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = scheme.surfaceVariant,
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.onBackground,
                    checkedContentColor = scheme.background
                ),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = (if (fill) Modifier.weight(1f) else Modifier)
                    .height(height)
                    .semantics {
                        role = Role.RadioButton
                        this.selected = checked
                    }
            ) {
                choice.sample?.let {
                    it(if (checked) scheme.background else scheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                }
                Text(choice.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}
