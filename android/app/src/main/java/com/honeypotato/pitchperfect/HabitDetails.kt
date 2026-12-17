package com.honeypotato.pitchperfect

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

private val strong=FontFamily(Font(R.font.dm))

@Composable internal fun HabitDetails(mode:String,records:List<Report>,plan:Suggestion,
    ignored:Set<String>, drill:((String)->Unit)?=null, forget:(()->Unit)?=null,
    change:(Set<String>)->Unit){
    var open by remember(mode){mutableStateOf(false)}
    var confirming by remember(mode){mutableStateOf(false)}
    val recent=records.filter{it.topic==mode && it.voice && it.pace!=null}.take(12)
    val habits=wordHabits(mode,recent)
    val win=progressNote(mode,recent)
    val lesson=campusDrills.firstOrNull{it.id==plan.drill}
    val observation=observationFor(mode,recent,plan)
    Column(Modifier.fillMaxWidth().padding(vertical=12.dp).clip(RoundedCornerShape(22.dp))
        .background(if(win!=null)leaf.copy(alpha=if(night).16f else .18f) else wash)
        .padding(horizontal=15.dp,vertical=13.dp).arrive(observation,vertical=6,duration=260)){
        Row(Modifier.fillMaxWidth().clickable(role=Role.Button,onClickLabel="View coaching memory"){open=true},
            verticalAlignment=Alignment.CenterVertically){
            Penguin(Modifier.size(58.dp),mode=if(win!=null)2 else 1,celebration=if(win!=null)1 else 0)
            Column(Modifier.weight(1f).padding(horizontal=8.dp)){
                Text("What Pip noticed",fontSize=19.sp,lineHeight=23.sp,fontFamily=strong,letterSpacing=(-.55).sp)
                Text(if(win!=null)"Nice progress" else "$mode · See details",
                    fontSize=16.sp,lineHeight=21.sp,color=muted)
            }
            Glyph("Go",Modifier.size(21.dp))
        }
        Text(observation,Modifier.padding(top=10.dp).semantics{liveRegion=LiveRegionMode.Polite},
            fontSize=18.sp,lineHeight=24.sp,fontFamily=strong)
        if(plan.focus!=Focus.Auto){
            Text(plan.tip,Modifier.padding(top=6.dp),fontSize=17.sp,lineHeight=22.sp,color=muted)
        }
        if(drill!=null && lesson!=null){
            Row(Modifier.fillMaxWidth().padding(top=12.dp).clip(RoundedCornerShape(14.dp)).background(paper)
                .clickable(role=Role.Button){drill(lesson.id)}.heightIn(min=52.dp).padding(horizontal=12.dp),
                verticalAlignment=Alignment.CenterVertically){
                Glyph("Play",Modifier.size(18.dp))
                Text(lesson.title,Modifier.weight(1f).padding(horizontal=9.dp),fontSize=17.sp,fontFamily=strong)
                Text("${lesson.turns.size} rounds",fontSize=16.sp,color=muted)
            }
        }
    }
    if(!open)return
    if(confirming){
        PitchDialog("Forget this coaching history?",{confirming=false}){
            Text("This clears Pip’s observations and drill feedback for all modes in this profile on this phone. Reviews, ignored words and XP stay.",fontSize=17.sp,lineHeight=23.sp)
            DialogAction("Clear Pip’s memory",destructive=true){forget?.invoke();confirming=false;open=false}
            CancelAction{confirming=false}
        }
        return
    }
    PitchDialog("Pip’s memory",{open=false}){
        Text(observation,color=muted,fontSize=17.sp,lineHeight=23.sp)
        if(habits.isNotEmpty() || ignored.isNotEmpty()){
            Text("Words and restarts",Modifier.padding(top=14.dp),fontFamily=strong,fontSize=20.sp)
        }
        habits.forEach{h->
            Column(Modifier.padding(top=9.dp).fillMaxWidth().background(wash,RoundedCornerShape(17.dp)).padding(13.dp)){
                Text("“${h.word}”",fontSize=22.sp,fontFamily=strong)
                Text(if(h.restart)"Possible restart" else "Possible filler",fontSize=16.sp,color=muted)
                Text(h.cue,Modifier.padding(top=6.dp),fontSize=17.sp,lineHeight=22.sp)
                TextButton(onClick={change(ignored+h.word)},contentPadding=PaddingValues(0.dp)){
                    Text("Ignore “${h.word}”",fontSize=16.sp,fontFamily=strong)
                }
            }
        }
        ignored.sorted().forEach{word->
            TextButton({change(ignored-word)}){Text("Track “$word” again",fontSize=16.sp,fontFamily=strong)}
        }
        if(recent.isNotEmpty()){
            val readings=listOf(
                "Above pace alert" to recent.map{(it.pace ?: 0)>it.target},
                "Long pauses" to recent.map{r->r.events.any{it.label=="Long pause"}},
                "Possible fillers" to recent.map{r->r.events.any{it.label.startsWith("Possible filler")}},
                "Quieter endings" to recent.map{it.voiceFade},
                "Posture shifts" to recent.map{r->if(r.postureObserved) r.events.any{it.label=="Check your posture"} else null}
            )
            Text("Patterns",Modifier.padding(top=14.dp),fontFamily=strong,fontSize=20.sp)
            Text("Oldest to newest. Gold marks a cue. A dash means no reading.",Modifier.padding(top=5.dp),
                color=muted,fontSize=16.sp,lineHeight=21.sp)
            readings.forEach{(name,values)->
                val measured=values.filterNotNull()
                if(measured.isNotEmpty()){
                    Row(Modifier.padding(top=12.dp),verticalAlignment=Alignment.CenterVertically){
                        Text(name,Modifier.weight(1f),fontSize=17.sp)
                        Text(when(measured.count{it}){0->"Clear";1->"Once";else->"Recurring"},fontFamily=strong,fontSize=16.sp)
                    }
                    Row(Modifier.fillMaxWidth().padding(top=6.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        values.asReversed().forEach{hit->
                            Box(Modifier.size(16.dp).background(when(hit){true->gold;false->wash;null->paper},CircleShape),
                                contentAlignment=Alignment.Center){
                                if(hit==true)Box(Modifier.size(5.dp).background(charcoal,CircleShape))
                                if(hit==null)Box(Modifier.size(9.dp,2.dp).background(muted))
                            }
                        }
                    }
                }
            }
            if(recent.any{it.voiceFade==true})Text("Moving away from the phone can make an ending sound quieter.",
                Modifier.padding(top=10.dp),color=muted,fontSize=16.sp,lineHeight=21.sp)
        }
        Text("Your coaching notes stay on this phone. You can clear them whenever you like.",
            Modifier.padding(top=15.dp),color=muted,fontSize=16.sp,lineHeight=21.sp)
        if(forget!=null)TextButton(onClick={confirming=true}){Text("Clear Pip’s memory",fontSize=16.sp,fontFamily=strong)}
        DialogAction("Done"){open=false}
    }
}
