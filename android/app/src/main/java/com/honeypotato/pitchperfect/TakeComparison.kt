package com.honeypotato.pitchperfect

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

// History has the question, while the current profile's memory determines
// which completed takes are safe to pair. Never persist the join or transcript.
internal fun comparableTakes(history:List<Report>,samples:List<Report>):Map<Long,Report> {
    val unique=history.groupingBy{it.date}.eachCount()
    val eligible=history.filter { take ->
        take.date>0 && unique[take.date]==1 && take.question.isNotBlank() &&
            take.voice && take.duration>=100 && take.words>=5 && samples.any {
                it.date==take.date && it.topic==take.topic && it.words==take.words &&
                    it.duration==take.duration && it.target==take.target
            }
    }
    return buildMap {
        for(now in eligible){
            val prior=eligible.filter {
                it.date<now.date && it.topic==now.topic && it.question.trim()==now.question.trim() &&
                    it.limit==now.limit && it.target==now.target
            }.maxByOrNull{it.date}
            if(prior!=null)put(now.date,prior)
        }
    }
}

internal val Report.fillerCount get()=events.count{it.label.startsWith("Possible filler")}
internal val Report.pauseCount get()=events.count{it.label=="Long pause"}

internal fun comparisonCue(now:Report,prior:Report):String {
    val pace=now.pace ?: return "Try a longer answer so I can compare your pace."
    val word=now.events.filter{it.label.startsWith("Possible filler")}.mapNotNull{it.habitWord()}
        .groupingBy{it}.eachCount().maxByOrNull{it.value}?.key
    return when {
        pace>now.target -> "Aim for ${now.target} wpm or less. Take a breath before your example."
        (prior.pace ?: 0)>now.target -> "Within your pace limit again. Keep that rhythm through your last sentence."
        now.fillerCount<prior.fillerCount && now.words>=prior.words ->
            "Fewer filler cues this time. Keep that space between ideas."
        word!=null -> "Try a short pause in place of “$word” before your next point."
        now.pauseCount>0 -> "Bridge the pause with “For example…” and go straight into the details."
        now.fillerCount>0 -> "Leave a beat between points instead of filling the gap."
        else -> when(now.topic){
            "Interview" -> "Keep this pace. Finish with what changed because of your work."
            "Pitch" -> "Keep this pace. Close with one clear ask."
            else -> "Keep this pace. End with one result from your project."
        }
    }
}

private val face=FontFamily(Font(R.font.dm))
private val soft=Color(0xffd1d0c8)

@Composable internal fun TakeSummary(now:Report,prior:Report?,single:@Composable ()->Unit) {
    if(prior==null){single();return}
    var compare by remember(now.date,prior.date){mutableStateOf(true)}
    SlidingChoices(2,if(compare)1 else 0,{ compare=it==1 },role=Role.Tab) { i,_,color ->
        Text(if(i==0)"This take" else "Compare",fontFamily=face,fontSize=17.sp,color=color)
    }
    Spacer(Modifier.height(10.dp))
    AnimatedContent(compare,transitionSpec={
        fadeIn(tween(155,65)) togetherWith fadeOut(tween(95))
    },label="Review detail"){ expanded ->
        if(!expanded)single()
        else Column(Modifier.fillMaxWidth().background(panelInk,RoundedCornerShape(25.dp)).padding(18.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Glyph("History",Modifier.size(22.dp),gold)
                Text("Last take · ${reviewDate(prior.date)}",Modifier.padding(start=8.dp),
                    fontSize=16.sp,lineHeight=21.sp,color=cream)
            }
            Spacer(Modifier.height(12.dp))
            TakeRow("","Last","Now",true)
            HorizontalDivider(Modifier.padding(vertical=6.dp),color=cream.copy(alpha=.2f))
            TakeRow("Pace (wpm)",prior.pace.toString(),now.pace.toString())
            TakeRow("Long pauses",prior.pauseCount.toString(),now.pauseCount.toString())
            TakeRow("Possible fillers",prior.fillerCount.toString(),now.fillerCount.toString())
            TakeRow("Words",prior.words.toString(),now.words.toString())
            TakeRow("Time",stamp(prior.duration),stamp(now.duration))
            HorizontalDivider(Modifier.padding(vertical=13.dp),color=cream.copy(alpha=.2f))
            Row(verticalAlignment=Alignment.CenterVertically){
                Penguin(Modifier.size(46.dp),mode=1)
                Text(comparisonCue(now,prior),Modifier.padding(start=10.dp),fontSize=16.sp,
                    lineHeight=22.sp,color=cream)
            }
        }
    }
}

@Composable private fun TakeRow(label:String,before:String,after:String,header:Boolean=false){
    val spoken=if(header)"Comparing the last take with this take" else "$label, last $before, now $after"
    Row(Modifier.fillMaxWidth().padding(vertical=3.dp).clearAndSetSemantics{contentDescription=spoken},
        verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1.7f),fontSize=16.sp,lineHeight=20.sp,color=soft)
        Text(before,Modifier.weight(1f),fontSize=17.sp,textAlign=TextAlign.End,color=soft)
        Text(after,Modifier.weight(1f),fontSize=18.sp,textAlign=TextAlign.End,color=gold,fontFamily=face)
    }
}
