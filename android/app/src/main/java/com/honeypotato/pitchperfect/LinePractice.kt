package com.honeypotato.pitchperfect

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

// Only derived from an in-memory take. Never put excerpts in history or account state.
internal data class LinePractice(
    val moment:Moment, val before:String, val after:String, val guidance:String
) {
    fun readingMs(part:String, slow:Boolean):Int {
        val units = part.split(' ').sumOf { 380 + (it.length - 4).coerceIn(0,10) * 45 }
        return (if(slow) units * 5 / 4 else units).coerceIn(1450,6600)
    }
}

// Consecutive isolated letters are often spelling fragments from the recogniser.
// Keep the transcript untouched and avoid turning them into a reading drill.
private fun List<String>.fragmented() = zipWithNext().any { (a,b) ->
    a.length==1 && b.length==1 && a[0].isLetter() && b[0].isLetter() &&
        !(a.equals("i",true) || a.equals("a",true)) &&
        !(b.equals("i",true) || b.equals("a",true))
}

internal fun Report.practiceLines():Map<Moment,LinePractice> {
    if(transcript.isBlank() || words < 4 || wordStarts.size != words || duration <= 0) return emptyMap()
    val tokens=transcript.trim().split(Regex("""\s+"""))
    if(tokens.size != words || wordStarts.any{it !in 0..duration} ||
        wordStarts.zipWithNext().any{(a,b)->b<a}) return emptyMap()
    val result=linkedMapOf<Moment,LinePractice>()
    for(cue in events) {
        if(cue.at !in 0..duration) continue
        val word=cue.habitWord()
        val pause=cue.label=="Long pause"
        val pace=cue.label=="Slow down a little"
        if(!pause && !pace && word==null) continue
        // Silence can start at the same tick as the last recognised word.
        val split=when {
            word!=null -> wordStarts.indices.firstOrNull { i->
                wordStarts[i]==cue.at && tokens.drop(i).take(word.count{it==' '}+1)
                    .joinToString(" ").equals(word,ignoreCase=true)
            }
            pause -> wordStarts.indexOfFirst{it>cue.at}
            else -> wordStarts.indexOfFirst{it>=cue.at}
        } ?: continue
        if(split !in 2..words-2 || cue.at-wordStarts[split-1] > 20) continue
        val gap=wordStarts[split]-cue.at
        if(if(pause) gap !in 18..85 else gap !in 0..15) continue
        // Keep only a few words around this cue. Never bridge an unrelated long gap.
        var left=split-1
        while(left>0 && split-left<6 && wordStarts[left]-wordStarts[left-1]<=18) left--
        var right=split+1
        while(right<words && right-split<6 && wordStarts[right]-wordStarts[right-1]<=18) right++
        val lead=tokens.subList(left,split)
        val tail=tokens.subList(split,right)
        if(lead.fragmented() || tail.fragmented()){
            if(!pause) continue
            val useLead=!lead.fragmented() && lead.size>=4
            val clear=when {
                useLead -> lead
                !tail.fragmented() && tail.size>=4 -> tail
                else -> continue
            }
            // Rehearse a single clear side and say so. Never splice across missing words.
            val boundary=(2..clear.size-2).firstOrNull{clear[it].lowercase() in setOf("on","with","for","from","in","at","to","by")}
                ?: (clear.size+1)/2
            result[cue]=LinePractice(cue,clear.take(boundary).joinToString(" "),clear.drop(boundary).joinToString(" "),
                if(useLead)"Practise the words before the pause. Let the last phrase land."
                else "Start just after the pause. Keep the first few words steady.")
            continue
        }
        if(split-left<2 || right-split<2) continue
        val tip=when {
            pause -> "Join these two parts with one short breath."
            pace -> "Give each part its own beat. Let the last word land."
            cue.label.startsWith("Possible restart") -> "If “$word” was a restart, say it just once."
            else -> "Try a breath before “$word”. Keep the words that carry meaning."
        }
        result[cue]=LinePractice(cue,tokens.subList(left,split).joinToString(" "),
            tokens.subList(split,right).joinToString(" "),tip)
    }
    return result
}

private val lineFont=FontFamily(Font(R.font.dm))
private enum class Step { Ready, First, Breath, Second, Done }

@Composable internal fun LinePracticeButton(line:LinePractice,example:Boolean,compact:Boolean=false){
    var open by remember(line){mutableStateOf(false)}
    if(compact) {
        TextButton({open=true},contentPadding=PaddingValues(horizontal=0.dp)){
            Text("Practise this line",fontSize=17.sp,fontFamily=lineFont,color=ink)
        }
    }else{
        Surface(onClick={open=true},modifier=Modifier.fillMaxWidth().padding(top=14.dp),
            shape=RoundedCornerShape(20.dp),color=wash,contentColor=ink){
            Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                Penguin(Modifier.size(54.dp),mode=1)
                Column(Modifier.weight(1f).padding(horizontal=10.dp)){
                    Text("Practise this line",fontSize=19.sp,fontFamily=lineFont)
                    Text(stamp(line.moment.at)+"  ·  "+line.moment.label,fontSize=16.sp,lineHeight=21.sp,color=muted)
                }
                Glyph("Go",Modifier.size(24.dp))
            }
        }
    }
    if(open) LineGuide(line,example){open=false}
}

@Composable private fun LineGuide(line:LinePractice, example:Boolean, close:()->Unit){
    var step by remember(line){mutableStateOf(Step.Ready)}
    var slow by remember(line){mutableStateOf(false)}
    val active=step in Step.First..Step.Second
    val duration=when(step){
        Step.First->line.readingMs(line.before,slow)
        Step.Second->line.readingMs(line.after,slow)
        Step.Breath->if(slow)1100 else 800
        else->0
    }
    LaunchedEffect(step){
        if(active){
            delay(duration.toLong())
            step=when(step){
                Step.First->Step.Breath
                Step.Breath->Step.Second
                else->Step.Done
            }
        }
    }
    PitchDialog("One line with Pip",close){
        Text((if(example)"Example" else "From this take")+"  ·  "+stamp(line.moment.at),
            color=muted,fontSize=16.sp)
        Text(line.guidance,Modifier.padding(vertical=12.dp),fontSize=19.sp,lineHeight=25.sp,fontFamily=lineFont,color=ink)
        Phrase(line.before,step==Step.First)
        val label=when(step){
            Step.Ready->"One beat"
            Step.First->"Start here"
            Step.Breath->"Breathe"
            Step.Second->"Finish the thought"
            Step.Done->"Your turn without the guide"
        }
        Row(Modifier.fillMaxWidth().padding(vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
            HorizontalDivider(Modifier.weight(1f),color=muted.copy(alpha=.4f))
            Text(label,Modifier.padding(horizontal=10.dp).arrive(step,vertical=3,duration=125)
                .semantics{liveRegion=LiveRegionMode.Polite},fontFamily=lineFont,fontSize=16.sp,color=ink)
            HorizontalDivider(Modifier.weight(1f),color=muted.copy(alpha=.4f))
        }
        Phrase(line.after,step==Step.Second)
        Text("The guide runs without the microphone.",Modifier.padding(top=14.dp),color=muted,fontSize=16.sp)
        DialogAction(when {
            active -> "Stop guide"
            step==Step.Done -> "Repeat guide"
            else -> "Start guide"
        }){step=if(active)Step.Ready else Step.First}
        TextButton({slow=!slow},Modifier.fillMaxWidth().heightIn(min=48.dp),enabled=!active){
            Text(if(slow)"Use normal pace" else "Use slower pace",fontSize=17.sp,color=if(active)muted else ink)
        }
        if (!active) {
            val text = "${line.before} ${line.after}"
            QuickTake(text, 12, "Interview", line = text)
        }
        ReviewBackButton(Modifier.fillMaxWidth(),close)
    }
}

@Composable private fun Phrase(words:String,selected:Boolean){
    val tint by animateColorAsState(if(selected) gold else wash,tween(145),label="Reading highlight")
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tint).padding(15.dp)
        .semantics{this.selected=selected}){
        Text(words,color=if(selected) charcoal else ink,fontFamily=lineFont,fontSize=21.sp,lineHeight=27.sp)
    }
}
