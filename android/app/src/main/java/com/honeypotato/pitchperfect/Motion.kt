package com.honeypotato.pitchperfect

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

// Only the incoming content exists. A quick second tap cancels the previous
// animation without keeping an obsolete review or a second set of buttons alive.
@Composable internal fun Modifier.arrive(
    token: Any? = Unit, horizontal: Int = 0, vertical: Int = 9,
    duration: Int = 225, startScale: Float = 1f
): Modifier {
    if (!ValueAnimator.areAnimatorsEnabled()) return this
    val progress = remember(token) { Animatable(0f) }
    LaunchedEffect(progress) {
        progress.animateTo(1f, tween(duration, easing = LinearOutSlowInEasing))
    }
    return graphicsLayer {
        val remaining = 1f - progress.value
        alpha = 1f - remaining * remaining
        translationX = horizontal.dp.toPx() * remaining
        translationY = vertical.dp.toPx() * remaining
        scaleX = 1f - (1f - startScale) * remaining
        scaleY = scaleX
    }
}

@Composable internal fun tabDirection(page: String): Int {
    val selected = when(page) {
        "home" -> 0
        "training" -> 1
        "history" -> 2
        "account" -> 3
        else -> -1
    }
    // Keep the last committed position outside snapshot state. It is needed
    // only when entering another tab and should not invalidate this frame.
    val previous = remember { intArrayOf(-1) }
    val direction = remember(page) {
        if (selected < 0 || previous[0] < 0) 0 else selected.compareTo(previous[0])
    }
    SideEffect { previous[0] = selected }
    return direction
}
