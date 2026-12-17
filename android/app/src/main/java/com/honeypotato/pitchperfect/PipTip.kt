package com.honeypotato.pitchperfect

import android.content.SharedPreferences
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

internal data class PipTip(val label:String,val question:String)

internal fun reviewTip(report:Report):PipTip? {
    if(!report.voice || report.pace==null)return null
    val pause=report.events.firstOrNull{it.label=="Long pause" && it.at in 0..report.duration}
    return when {
        report.pace!!>report.target -> PipTip("Ask about pace",
            "How can I slow down without losing my main point?")
        pause!=null -> PipTip("Ask about ${stamp(pause.at)}",
            "How could I connect my ideas at ${stamp(pause.at)}?")
        report.fillerCount>0 -> PipTip("Ask about fillers",
            "What could I do instead of using filler words?")
        report.postureObserved && report.events.any{it.label=="Check your posture"} ->
            PipTip("Ask about posture","How can I keep my posture steady while speaking?")
        report.voiceFade==true -> PipTip("Ask about volume",
            "How can I keep my voice clear at the end of a sentence?")
        else -> null
    }
}

// Store timestamps only. The example has its own one-time hint and never
// consumes a reminder for an actual review.
internal fun canShowTip(now:Long,shown:Long,reviewed:Long,date:Long,sample:Boolean):Boolean =
    date>0 && date!=reviewed && (shown==0L || (!sample && now-shown>=6*60*60*1000L))

@Composable internal fun PipButton(report:Report?,prefs:SharedPreferences,key:String,
    sample:Boolean,open:(String)->Unit){
    val tip=remember(report){report?.let(::reviewTip)}
    val access=LocalAccessibilityManager.current
    var visible by remember(key,report?.date){mutableStateOf(false)}
    val room=LocalConfiguration.current.screenWidthDp/LocalDensity.current.fontScale>=329
    LaunchedEffect(key,report?.date,room){
        visible=false
        if(report==null || tip==null || !room)return@LaunchedEffect
        delay(1150)
        val now=System.currentTimeMillis()
        if(!canShowTip(now,prefs.getLong(key,0),prefs.getLong("$key.date",0),report.date,sample))return@LaunchedEffect
        prefs.edit().putLong(key,now).putLong("$key.date",report.date).apply()
        visible=true
        delay(access?.calculateRecommendedTimeoutMillis(4900L,containsText=true,containsControls=true)?:4900L)
        visible=false
    }
    Row(verticalAlignment=Alignment.CenterVertically){
        if(tip!=null) AnimatedVisibility(visible,modifier=Modifier.weight(1f,fill=false).padding(end=4.dp),
            enter=fadeIn(tween(170))+slideInHorizontally(tween(225)){it/8},
            exit=fadeOut(tween(145))+slideOutHorizontally(tween(160)){it/12}){
            Box(Modifier.heightIn(min=48.dp).clip(RoundedCornerShape(16.dp))
                .clickable(role=Role.Button){open(tip.question)},contentAlignment=Alignment.Center){
                Text(tip.label,Modifier.background(gold,RoundedCornerShape(16.dp,16.dp,4.dp,16.dp))
                    .padding(horizontal=11.dp,vertical=8.dp),color=charcoal,
                    fontSize=16.sp,lineHeight=19.sp,maxLines=2,fontFamily=FontFamily(Font(R.font.dm)))
            }
        }
        Box(Modifier.size(52.dp).clip(CircleShape)
            .clickable(role=Role.Button){open(if(visible)tip?.question.orEmpty() else "")}
            .semantics{contentDescription="Ask Pip"},contentAlignment=Alignment.Center){
            Penguin(Modifier.size(42.dp),mode=if(visible)1 else 0,celebration=if(visible)1 else 0)
        }
    }
}
