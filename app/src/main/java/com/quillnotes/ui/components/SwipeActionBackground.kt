@file:OptIn(ExperimentalMaterial3Api::class)

package com.quillnotes.ui.components

import kotlinx.coroutines.flow.drop
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** One side of a swipe gesture: what it does and how it looks. */
data class SwipeAction(
    val icon: ImageVector,
    val label: String,
    val container: Color,
    val content: Color
)

/** Background revealed behind a swiped card; shows the action for the active direction. */
@Composable
fun SwipeActionBackground(
    direction: SwipeToDismissBoxValue,
    startToEnd: SwipeAction?,
    endToStart: SwipeAction?,
    modifier: Modifier = Modifier
) {
    val action = when (direction) {
        SwipeToDismissBoxValue.StartToEnd -> startToEnd
        SwipeToDismissBoxValue.EndToStart -> endToStart
        SwipeToDismissBoxValue.Settled -> null
    } ?: return
    val fromStart = direction == SwipeToDismissBoxValue.StartToEnd
    Row(
        modifier = modifier
            .fillMaxSize()
            .clip(MaterialTheme.shapes.medium)
            .background(action.container)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (fromStart) Arrangement.Start else Arrangement.End
    ) {
        Icon(action.icon, contentDescription = null, tint = action.content, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(action.label, style = MaterialTheme.typography.labelLarge, color = action.content)
    }
}

/**
 * Swipeable wrapper used by list rows.
 * Swiping toward the end runs [onSwipeToEnd] and springs back (e.g. pin, complete);
 * swiping toward the start runs [onSwipeToStart] and lets the row leave (e.g. trash).
 */
@Composable
fun QuillSwipeBox(
    modifier: Modifier = Modifier,
    toEndAction: SwipeAction? = null,
    onSwipeToEnd: (() -> Unit)? = null,
    toStartAction: SwipeAction? = null,
    onSwipeToStart: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val currentToEnd by rememberUpdatedState(onSwipeToEnd)
    val currentToStart by rememberUpdatedState(onSwipeToStart)
    // Deliberately not rememberSaveable: lazy lists keep saved state per key, so a trashed row brought back
    // by Undo would return already swiped away and trash itself again.
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val dismissState = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }
    val scope = rememberCoroutineScope()
    // A tick at the point where letting go will act.
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(dismissState) {
        snapshotFlow { dismissState.targetValue }.drop(1).collect { target ->
            if (target != SwipeToDismissBoxValue.Settled) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
    }
    // One stable instance: SwipeToDismissBox calls it again whenever the lambda changes while swiped.
    val onDismiss = remember(dismissState) {
        { value: SwipeToDismissBoxValue ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> currentToStart?.invoke()
                SwipeToDismissBoxValue.StartToEnd -> {
                    currentToEnd?.invoke()
                    scope.launch { dismissState.reset() }
                }
                SwipeToDismissBoxValue.Settled -> Unit
            }
            Unit
        }
    }
    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = onSwipeToEnd != null,
        enableDismissFromEndToStart = onSwipeToStart != null,
        onDismiss = onDismiss,
        backgroundContent = {
            SwipeActionBackground(
                direction = dismissState.dismissDirection,
                startToEnd = toEndAction,
                endToStart = toStartAction
            )
        },
        content = { content() }
    )
}
