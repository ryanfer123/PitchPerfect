package com.honeypotato.pitchperfect

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.*

private val face = FontFamily(Font(R.font.dm))

internal fun readingTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

// Continuous distance in lines. Each line gets the time of the words it contains.
// Average neighbouring slopes at the boundary to avoid a jump in scroll velocity.
internal class LineTravel(val starts: FloatArray) {
    val count = starts.lastIndex
    fun line(position: Float): Int {
        val i = starts.binarySearch(position)
        return (if (i < 0) -i - 2 else i).coerceIn(0, count - 1)
    }
    fun distance(position: Float): Float {
        val i = line(position)
        val length = starts[i+1] - starts[i]
        val t = ((position - starts[i]) / length).coerceIn(0f, 1f)
        val a = if (i == 0) 1f else 2f * length / (starts[i+1] - starts[i-1])
        val b = if (i + 1 == count) 1f else 2f * length / (starts[i+2] - starts[i])
        return i + t + t * (1f - t) * ((1f - t) * (a - 1f) - t * (b - 1f))
    }
}

private class LayoutPlan(val layout: TextLayoutResult, val words: List<IntRange>) {
    val lineHeight = layout.size.height.toFloat() / layout.lineCount
    val travel: LineTravel
    init {
        val counts = FloatArray(layout.lineCount)
        for (word in words) counts[layout.getLineForOffset(word.first)]++
        val starts = FloatArray(counts.size + 1)
        for (i in counts.indices) starts[i+1] = starts[i] + counts[i].coerceAtLeast(.35f)
        for (i in starts.indices) starts[i] /= starts.last()
        travel = LineTravel(starts)
    }
}

@Composable
internal fun PrompterClock(running: Boolean, duration: Long, progress: MutableDoubleState,
                           pause: () -> Unit, finish: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    val stop by rememberUpdatedState(pause)
    val done by rememberUpdatedState(finish)
    DisposableEffect(owner, view, running) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) stop() }
        val prior = view.keepScreenOn
        if (running) view.keepScreenOn = true
        owner.lifecycle.addObserver(observer)
        onDispose { view.keepScreenOn = prior; owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(running, duration) {
        if (!running || duration <= 0L) return@LaunchedEffect
        val initial = progress.doubleValue
        val start = withFrameNanos { it }
        while (progress.doubleValue < 1.0) {
            withFrameNanos { frame ->
                progress.doubleValue = (initial + (frame - start) / (duration * 1e6)).coerceAtMost(1.0)
            }
        }
        done()
    }
}

@Composable
internal fun RollingScript(
    title: String, script: String, fontSize: Int, duration: Long, running: Boolean,
    progress: MutableDoubleState, pause: () -> Unit
) {
    val text = remember(script) { script.trim().replace(Regex("[\\t ]+"), " ").replace(Regex("\\s*\\n\\s*"), "\n") }
    val words = remember(text) { Regex("\\S+").findAll(text).map { it.range }.toList() }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val elapsed by remember(duration) { derivedStateOf { (progress.doubleValue * duration).toLong() / 1000 } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, fontFamily = face, fontSize = 22.sp)
        Text("${readingTime(elapsed * 1000)} / ${readingTime(duration)}", fontSize = 16.sp, color = muted)
    }
    LinearProgressIndicator(progress = { progress.doubleValue.toFloat() },
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(5.dp).clip(RoundedCornerShape(4.dp)),
        color = gold, trackColor = wash, drawStopIndicator = {})
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        val inset = with(density) { 19.dp.roundToPx() }
        val width = (constraints.maxWidth - inset * 2).coerceAtLeast(1)
        val plan = remember(text, width, fontSize, measurer) {
            val style = TextStyle(fontFamily = face, fontSize = fontSize.sp, lineHeight = (fontSize + 10).sp,
                letterSpacing = (-.5).sp, color = cream)
            LayoutPlan(measurer.measure(text, style, constraints = Constraints(maxWidth = width)), words)
        }
        val travel = plan.travel
        val current by remember(plan) { derivedStateOf { travel.line(progress.doubleValue.toFloat()) } }
        val backdrop = panelInk
        fun seek(line: Int) {
            pause()
            progress.doubleValue = travel.starts[line.coerceIn(0, travel.count - 1)].toDouble()
        }
        Column {
            Canvas(Modifier.fillMaxWidth().height((screenHeight - 475).coerceIn(218, 455).dp)
                .clip(RoundedCornerShape(22.dp)).background(backdrop)
                .semantics { contentDescription = text }
                .pointerInput(plan) {
                    detectVerticalDragGestures(onDragStart = { pause() }) { change, delta ->
                        change.consume()
                        val pos = progress.doubleValue.toFloat()
                        val line = travel.line(pos)
                        val step = travel.starts[line + 1] - travel.starts[line]
                        progress.doubleValue = (pos - delta * step / plan.lineHeight).coerceIn(0f, .99999f).toDouble()
                    }
                }) {
                val fraction = progress.doubleValue.toFloat()
                val active = travel.line(fraction)
                val centre = size.height * .44f
                val y = centre - plan.lineHeight * travel.distance(fraction)
                val top = Offset(inset.toFloat(), y)
                drawText(plan.layout, color = cream.copy(alpha = .52f), topLeft = top)
                val textTop = y + plan.layout.getLineTop(active)
                val textBottom = y + plan.layout.getLineBottom(active)
                clipRect(top = textTop, bottom = textBottom) { drawText(plan.layout, color = cream, topLeft = top) }
                val range = words[(fraction * words.size).toInt().coerceIn(words.indices)]
                val first = plan.layout.getBoundingBox(range.first)
                val last = plan.layout.getBoundingBox(range.last)
                if (first.top == last.top) {
                    clipRect(inset + min(first.left,last.left) - 1f, y + first.top,
                        inset + max(first.right,last.right) + 1f, y + last.bottom) {
                        drawText(plan.layout, color = gold, topLeft = top)
                    }
                }
                val fade = size.height * .16f
                drawRect(Brush.verticalGradient(listOf(backdrop, Color.Transparent), endY = fade), size = Size(size.width,fade))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, backdrop), startY = size.height-fade, endY = size.height),
                    topLeft = Offset(0f, size.height-fade), size = Size(size.width,fade))
                drawLine(gold, Offset(6.dp.toPx(), centre - 9.dp.toPx()), Offset(6.dp.toPx(), centre + 9.dp.toPx()),
                    strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton({ seek(current - 1) }, enabled = current > 0) {
                    Text("Previous line", fontFamily = face, fontSize = 16.sp)
                }
                IconButton({ seek(0) }, Modifier.semantics { contentDescription = "Restart script" }) {
                    Glyph("History", Modifier.size(23.dp))
                }
                TextButton({ seek(current + 1) }, enabled = current < travel.count - 1) {
                    Text("Next line", fontFamily = face, fontSize = 16.sp)
                }
            }
        }
    }
}
