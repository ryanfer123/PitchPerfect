package com.honeypotato.pitchperfect

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlin.math.abs

private data class NavTab(val page: String, val label: String, val glyph: String)
private val tabs = listOf(
    NavTab("home", "Practice", "NavMic"),
    NavTab("training", "Training", "NavBook"),
    NavTab("history", "Progress", "NavGraph"),
    NavTab("account", "Account", "NavUser")
)
private val tabFace = FontFamily(Font(R.font.dm))

internal data class NavPreview(val index: Int, val position: Float)

internal fun navPreview(
    x: Float, y: Float, width: Int, height: Int, rtl: Boolean,
    previous: Int?, margin: Float, slop: Float, count: Int
): NavPreview? {
    if (count <= 0 || width <= 0 || height <= 0 || y < -margin || y > height + margin) return null
    val cell = width.toFloat() / count
    val local = (if (rtl) width - x else x).coerceIn(0f, width.toFloat())
    // Keep the current target while a finger wobbles on a divider.
    val index = if (previous != null &&
        abs(local - (previous + .5f) * cell) <= cell / 2 + slop
    ) previous else (local / cell).toInt().coerceIn(0, count - 1)
    val position = (local / cell - .5f).coerceIn(0f, (count - 1).toFloat())
    return NavPreview(index, position)
}

internal fun View.navHaptic(sliding: Boolean): Boolean = performHapticFeedback(
    when {
        !sliding -> HapticFeedbackConstants.VIRTUAL_KEY
        Build.VERSION.SDK_INT >= 34 -> HapticFeedbackConstants.SEGMENT_TICK
        else -> HapticFeedbackConstants.CLOCK_TICK
    }
)

@Composable
internal fun Navigation(
    page: String, enabled: Boolean,
    feedback: ((Boolean) -> Unit)? = null,
    onPage: (String) -> Unit
) {
    val current = tabs.indexOfFirst { it.page == page }.coerceAtLeast(0)
    val track = rememberTrack(tabs.size, current, enabled, feedback) { onPage(tabs[it].page) }
    val marker = track.marker
    BoxWithConstraints(Modifier.fillMaxWidth().background(if (night) Color(0xff1c1d25) else Color.White)) {
        val width = maxWidth / tabs.size
        val mark = minOf(58.dp, width - 10.dp)
        HorizontalDivider(color = ink.copy(alpha = .09f))
        Box(Modifier.offset {
            IntOffset((width * marker.value + (width - mark) / 2).roundToPx(), 8.dp.roundToPx())
        }.width(mark).height(35.dp).background(gold, CircleShape))
        Row(Modifier.fillMaxWidth().selectableGroup().then(track.drag)) {
            tabs.forEachIndexed { index, tab ->
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                val focused by source.collectIsFocusedAsState()
                val selected = index == track.target
                val down = pressed && !track.sliding
                val scale = animateFloatAsState(
                    when {
                        down -> .88f
                        selected -> 1.08f
                        else -> 1f
                    }, spring(.64f, 860f), label = "Tab press"
                )
                val covered by remember(width, mark) {
                    derivedStateOf { abs(marker.value - index) * width.value < mark.value * .45f }
                }
                Column(
                    Modifier.weight(1f).selectable(
                        selected = current == index, interactionSource = source, indication = null,
                        enabled = enabled, role = Role.Tab,
                        onClick = { track.tap(index) }
                    ).padding(top = 8.dp, bottom = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val ring = if (focused) Modifier.border(2.dp, ink, CircleShape) else Modifier
                    Box(Modifier.size(mark, 35.dp).then(ring)
                        .background(if (down) ink.copy(alpha = .12f) else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Glyph(tab.glyph, Modifier.size(25.dp).graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                        }, if (covered) charcoal else muted)
                    }
                    Text(uiLabel(tab.label), Modifier.padding(top = 3.dp), fontSize = 16.sp, lineHeight = 21.sp,
                        textAlign = TextAlign.Center, letterSpacing = if(appLanguage=="en")(-.45).sp else 0.sp,
                        fontFamily = if (selected) tabFace else FontFamily.Default,
                        color = if (selected) ink else muted,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

private class Track(
    val target: Int, val sliding: Boolean, val marker: State<Float>,
    val drag: Modifier, val tap: (Int) -> Unit
)

@Composable
private fun rememberTrack(
    count: Int, current: Int, enabled: Boolean, feedback: ((Boolean) -> Unit)?,
    select: (Int) -> Unit
): Track {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val view = LocalView.current
    val pulse by rememberUpdatedState(feedback ?: { sliding: Boolean -> view.navHaptic(sliding); Unit })
    val open by rememberUpdatedState(select)
    var preview by remember(enabled, rtl, current, count) { mutableStateOf<NavPreview?>(null) }
    val target = preview?.index ?: current
    val marker = animateFloatAsState(
        preview?.position ?: current.toFloat(),
        spring(.88f, if (preview != null) 2600f else 620f), label = "Tab marker"
    )
    val drag = Modifier.pointerInput(enabled, rtl, current, count) {
        if (!enabled) return@pointerInput
        val margin = 20.dp.toPx()
        val slop = 5.dp.toPx()
        var last = current
        detectHorizontalDragGestures(
            onDragStart = { last = current },
            onDragCancel = { preview = null },
            onDragEnd = {
                val destination = preview?.index
                preview = null
                if (destination != null && destination != current) open(destination)
            }
        ) { change, _ ->
            change.consume()
            val point = change.position
            val next = navPreview(point.x, point.y, size.width, size.height, rtl, preview?.index, margin, slop, count)
            preview = next
            if (next != null && next.index != last) {
                last = next.index
                pulse(true)
            }
        }
    }
    return Track(target, preview != null, marker, drag) { pulse(false); open(it) }
}

/** Preview while dragging. A current index of -1 means a custom value outside the presets. */
@Composable
internal fun SlidingChoices(
    count: Int, current: Int, select: (Int) -> Unit, enabled: Boolean = true,
    modifier: Modifier = Modifier, role: Role = Role.RadioButton,
    fill: Color = gold, description: ((Int) -> String)? = null,
    feedback: ((Boolean) -> Unit)? = null,
    item: @Composable (index: Int, active: Boolean, color: Color) -> Unit
) {
    require(count>0 && current in -1 until count)
    val track = rememberTrack(count, current, enabled, feedback, select)
    val shape = RoundedCornerShape(16.dp)
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(wash).padding(4.dp)
        .selectableGroup().then(track.drag).height(IntrinsicSize.Min).drawBehind {
            if(track.target<0)return@drawBehind
            val cell = size.width / count
            val slot = if (layoutDirection == LayoutDirection.Rtl) count - 1 - track.marker.value else track.marker.value
            drawRoundRect(fill, Offset(slot * cell, 0f), Size(cell, size.height), CornerRadius(16.dp.toPx()))
        }) {
        repeat(count) { index ->
            val interactions = remember { MutableInteractionSource() }
            val pressed by interactions.collectIsPressedAsState()
            val focused by interactions.collectIsFocusedAsState()
            val scale = animateFloatAsState(if (pressed && !track.sliding) .91f else 1f,
                spring(.65f, 870f), label = "Choice press")
            val marker = track.marker
            val covered by remember(marker) { derivedStateOf { abs(marker.value - index) < .5f } }
            val label = description?.invoke(index)
            Box(Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                .then(if (focused) Modifier.border(2.dp, ink, shape) else Modifier)
                .selectable(current == index, interactions, null, enabled, role) { track.tap(index) }
                .semantics { if (label != null) contentDescription = label }
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
                contentAlignment = Alignment.Center) {
                item(index, index == track.target, if (track.target<0 || !covered) muted else if (fill == gold) charcoal else paper)
            }
        }
    }
}
