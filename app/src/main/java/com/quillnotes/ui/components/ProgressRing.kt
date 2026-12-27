package com.quillnotes.ui.components

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Rounded circular progress indicator with an animated sweep and centred content. */
@Composable
fun ProgressRing(
    progress: Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    diameter: Dp = 76.dp,
    strokeWidth: Dp = 8.dp,
    content: @Composable () -> Unit = {}
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700),
        label = "progressRing"
    )
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        val stroke = with(LocalDensity.current) { Stroke(strokeWidth.toPx(), cap = StrokeCap.Round) }
        CircularWavyProgressIndicator(
            progress = { animated },
            color = color,
            trackColor = trackColor,
            stroke = stroke,
            trackStroke = stroke,
            waveSpeed = 0.dp, // a status, not an activity: the wave stands still
            modifier = Modifier.size(diameter)
        )
        content()
    }
}
