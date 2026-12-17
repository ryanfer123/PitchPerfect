package com.honeypotato.pitchperfect

import androidx.compose.animation.core.*
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

internal data class PaceInterval(val from:Int,val until:Int,val words:Int){
    val rate get()=(words*600.0/(until-from)).roundToInt()
}

// Keep the final fragment with its neighbour so a short last word cannot look like a sprint.
internal fun intervals(ticks:Int,starts:List<Int>):List<PaceInterval>{
    if(ticks<100 || starts.isEmpty()) return emptyList()
    val count=(ticks/50).coerceAtMost(8)
    return List(count){ i->
        val from=ticks*i/count
        val until=ticks*(i+1)/count
        PaceInterval(from,until,starts.count{it.coerceIn(0,ticks-1) in from until until})
    }
}

internal fun sectionText(r:Report, span:PaceInterval):String {
    val words=r.transcript.trim().split(Regex("""\s+"""))
    if(words.size!=r.wordStarts.size || r.transcript.isBlank()) return ""
    return words.filterIndexed{ i,_ ->
        r.wordStarts[i].coerceIn(0,(r.duration-1).coerceAtLeast(0)) in span.from until span.until
    }.joinToString(" ")
}

private val face=FontFamily(Font(R.font.dm))

@Composable internal fun Rhythm(report:Report){
    val spans=remember(report){intervals(report.duration,report.wordStarts)}
    if(spans.isEmpty()) return
    var selected by remember(report){mutableIntStateOf(spans.indices.maxBy{spans[it].rate})}
    var reading by remember(report){mutableStateOf(false)}
    val active=spans[selected]
    val excerpt=remember(report,active){sectionText(report,active)}
    val peak=spans.maxOf{it.rate}.coerceAtLeast(1)
    val grow=remember(report){Animatable(0f)}
    LaunchedEffect(report){grow.animateTo(1f,tween(480))}
    Column(Modifier.fillMaxWidth().padding(top=18.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("Speaking rhythm",Modifier.weight(1f),fontSize=21.sp,fontFamily=face)
            Text("${active.rate} wpm",fontSize=18.sp,fontFamily=face)
        }
        Text("${stamp(active.from)} to ${stamp(active.until)}  ·  ${active.words} words",
            Modifier.padding(top=4.dp).semantics{liveRegion=LiveRegionMode.Polite},fontSize=16.sp,color=muted)
        val view=LocalView.current
        PaceCurve(spans, selected, peak, grow) {
            if(it!=selected){
                selected=it
                view.navHaptic(true)
            }
        }
        Text(when{
            active.words==0 -> "No words detected here. Check whether you meant to pause."
            active.rate>report.target -> "Above your ${report.target} wpm alert. Pause after the main point."
            active.rate==peak && spans.any{it.rate<peak} -> "Your quickest stretch. Slide to compare."
            else -> "Estimated pace includes pauses. Slide to compare."
        },color=muted,fontSize=16.sp,lineHeight=22.sp)
        if(excerpt.isNotBlank()){
            Column(Modifier.fillMaxWidth().padding(top=12.dp)
                .background(wash,RoundedCornerShape(20.dp))
                .clickable(remember{MutableInteractionSource()},null,role=Role.Button,
                    onClickLabel="Rehearse selected words"){reading=true}
                .padding(horizontal=16.dp,vertical=14.dp)){
                Crossfade(excerpt,animationSpec=tween(150),label="Recognised words"){words->
                    Text("“$words”",color=ink,fontSize=18.sp,lineHeight=25.sp,
                        maxLines=4,overflow=TextOverflow.Ellipsis)
                }
                Row(Modifier.padding(top=12.dp),verticalAlignment=Alignment.CenterVertically){
                    Glyph("Training",Modifier.size(22.dp),if(night)gold else ink)
                    Text("Rehearse this part",Modifier.weight(1f).padding(horizontal=9.dp),
                        color=if(night)gold else ink,fontFamily=face,fontSize=17.sp)
                    Glyph("Go",Modifier.size(20.dp),if(night)gold else ink)
                }
            }
        }
    }
    if(reading)Dialog({reading=false},properties=DialogProperties(usePlatformDefaultWidth=false)){
        Column(Modifier.fillMaxSize().background(paper).safeDrawingPadding().imePadding().padding(horizontal=20.dp,vertical=12.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                ReviewBackButton { reading=false }
                Spacer(Modifier.weight(1f))
                Text("${stamp(active.from)} – ${stamp(active.until)}",fontSize=16.sp,color=muted)
            }
            Reader({}, {reading=false},excerpt)
        }
    }
}

// Each sample is the measured mean for one window. Hold the first and last
// values out to the edges rather than implying a stop at either end.
internal fun paceWindowAt(x: Float, width: Int, count: Int): Int =
    (x / width.coerceAtLeast(1) * count).toInt().coerceIn(0, count - 1)

@Composable
private fun PaceCurve(
    spans: List<PaceInterval>, selected: Int, peak: Int,
    grow: Animatable<Float, AnimationVector1D>, choose: (Int) -> Unit
) {
    val stroke = if (night) gold else Color(0xff9e6100)
    val scale = LocalDensity.current.fontScale
    val select by rememberUpdatedState(choose)
    val emphasis = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        emphasis.snapTo(.7f)
        emphasis.animateTo(1f, spring(.58f, 450f))
    }
    Column(Modifier.fillMaxWidth().padding(vertical=8.dp)) {
        Box(Modifier.fillMaxWidth().height(96.dp)
            .pointerInput(spans) {
                fun scrub(x: Float) = select(paceWindowAt(x, size.width, spans.size))
                detectHorizontalDragGestures(onDragStart = { scrub(it.x) }) { change, _ ->
                    change.consume()
                    scrub(change.position.x)
                }
            }) {
            Canvas(Modifier.matchParentSize()) {
                val dx = size.width / spans.size
                val margin = 13.dp.toPx()
                val base = size.height - margin
                val samples = spans.mapIndexed { i, span ->
                    Offset((i + .5f) * dx, base - (base - margin) * grow.value * span.rate / peak)
                }
                val focus = samples[selected]
                val curve = Path().apply {
                    moveTo(0f, samples.first().y)
                    lineTo(samples.first().x, samples.first().y)
                    // Horizontal endpoint tangents keep every cubic between its two measured rates.
                    for (i in 1 until samples.size) {
                        val p = samples[i - 1]
                        val q = samples[i]
                        val mid = (p.x + q.x) / 2f
                        cubicTo(mid, p.y, mid, q.y, q.x, q.y)
                    }
                    lineTo(size.width, samples.last().y)
                }
                val area = Path().apply {
                    addPath(curve)
                    lineTo(size.width, base)
                    lineTo(0f, base)
                    close()
                }
                drawPath(area, Brush.verticalGradient(
                    listOf(gold.copy(alpha = if (night) .34f else .50f), gold.copy(alpha = .02f)),
                    startY = margin, endY = base
                ))
                drawLine(muted.copy(alpha=.28f), Offset(0f,base), Offset(size.width,base), 1.dp.toPx())
                drawLine(stroke.copy(alpha=.48f), focus, Offset(focus.x,base), 1.5.dp.toPx())
                drawPath(curve, stroke, style=Stroke(width=3.dp.toPx(),cap=StrokeCap.Round))
                samples.forEachIndexed { i, p ->
                    if (i != selected) {
                        drawCircle(stroke, 5.dp.toPx(), p)
                        drawCircle(paper, 2.5.dp.toPx(), p)
                    }
                }
                val radius = 9.dp.toPx() * emphasis.value
                drawCircle(ink, radius + 1.5.dp.toPx(), focus)
                drawCircle(gold, radius, focus)
                drawCircle(charcoal, radius * .48f, focus)
            }
            // Keep native focus, keyboard activation and TalkBack for every segment.
            Row(Modifier.fillMaxSize().selectableGroup()) {
                spans.forEachIndexed { i, span ->
                    Spacer(Modifier.weight(1f).fillMaxHeight()
                        .selectable(i == selected,remember{MutableInteractionSource()},null,
                            role=Role.RadioButton) { choose(i) }
                        .semantics {
                            contentDescription = "${stamp(span.from)} to ${stamp(span.until)}, ${span.rate} words per minute"
                        })
                }
            }
        }
        val end = spans.last().until
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement=Arrangement.SpaceBetween) {
            Text(stamp(0), color=muted, fontSize=16.sp)
            if (scale <= 1.45f) Text(stamp(end / 2), color=muted, fontSize=16.sp)
            Text(stamp(end), color=muted, fontSize=16.sp)
        }
    }
}

internal data class Challenge(val title:String,val tip:String)

internal fun challengeFor(report:Report,last:Report?):Challenge?{
    val rate=report.pace ?: return null
    val fillers=report.events.count{it.label.startsWith("Possible filler")}
    val pauses=report.events.count{it.label=="Long pause"}
    val comparable=last?.takeIf{it.pace!=null && it.limit==report.limit && it.target==report.target}
    val previousFillers=comparable?.events?.count{it.label.startsWith("Possible filler")}
    val improved=when {
        comparable==null -> false
        comparable.pace!!>report.target && rate<=report.target -> true
        else -> previousFillers!=null && previousFillers>fillers && report.words>=comparable.words &&
            rate<=report.target
    }
    val title=if(improved)"You beat your last take" else "Your next challenge"
    val tip=when{
        rate>report.target -> "Aim for ${report.target} wpm or less. Take a breath between your main points."
        fillers>0 -> "Try the same answer with one fewer filler. Swap it for a short pause."
        pauses>0 -> "Join two ideas with a transition. See if you can cut one long pause."
        else -> "Keep this pace and finish with one specific example."
    }
    return Challenge(title,tip)
}

@Composable internal fun PersonalChallenge(report:Report,last:Report?){
    val challenge=challengeFor(report,last) ?: return
    Column(Modifier.fillMaxWidth().padding(top=16.dp)
        .background(wash,RoundedCornerShape(18.dp)).padding(16.dp)){
        Text(challenge.title,fontFamily=face,fontSize=19.sp)
        Text(challenge.tip,Modifier.padding(top=6.dp),fontSize=17.sp,lineHeight=23.sp)
    }
}
