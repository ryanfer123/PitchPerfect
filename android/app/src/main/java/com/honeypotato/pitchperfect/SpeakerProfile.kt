package com.honeypotato.pitchperfect

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

private val face=FontFamily(Font(R.font.dm))

@Composable internal fun ProfileHeading(profile:SpeakerProfile,email:String,enabled:Boolean,edit:()->Unit){
    Column(Modifier.fillMaxWidth().padding(top=10.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Box(Modifier.size(106.dp).clip(CircleShape).clickable(enabled=enabled,role=Role.Button,onClick=edit)
            .semantics{contentDescription="Change profile icon, "+profile.icon.label},contentAlignment=Alignment.Center){
            ProfileIcon(profile.icon,Modifier.size(98.dp).arrive(profile.icon,startScale=.84f))
        }
        Text(profile.name.ifBlank{uiLabel("Your profile")},Modifier.padding(top=7.dp).semantics{heading()},fontFamily=face,
            fontSize=28.sp,lineHeight=32.sp,letterSpacing=(-.8).sp,maxLines=2,overflow=TextOverflow.Ellipsis,
            textAlign=androidx.compose.ui.text.style.TextAlign.Center)
        Text(email,Modifier.padding(top=3.dp),color=muted,fontSize=16.sp,lineHeight=21.sp)
        Button(edit,Modifier.padding(top=13.dp).heightIn(min=48.dp),enabled=enabled,
            colors=ButtonDefaults.buttonColors(containerColor=gold,contentColor=charcoal)){
            Text(uiLabel("Edit profile"),fontFamily=face,fontSize=17.sp)
        }
    }
}

@Composable internal fun ProfileEditor(profile:SpeakerProfile,busy:Boolean,error:String?,
                                      close:()->Unit,save:(SpeakerProfile)->Unit){
    var name by rememberSaveable{mutableStateOf(profile.name)}
    var chosen by rememberSaveable{mutableStateOf(profile.icon)}
    val draft=SpeakerProfile(name.trim(),chosen)
    val focus=LocalFocusManager.current
    val view=LocalView.current
    Sheet(uiLabel("Edit profile"),{if(!busy)close()},footer={
        Column(Modifier.padding(bottom=12.dp)){
            if(error!=null)Text(uiLabel(error),Modifier.semantics{liveRegion=LiveRegionMode.Polite}.padding(bottom=8.dp),
                color=if(night)orange else Color(0xffa3381a),fontSize=16.sp)
            Button({focus.clearFocus();save(draft)},Modifier.fillMaxWidth().heightIn(min=54.dp),
                enabled=!busy && draft.valid && draft!=profile,shape=RoundedCornerShape(17.dp),
                colors=ButtonDefaults.buttonColors(containerColor=gold,contentColor=charcoal)){
                Text(if(busy)uiLabel("Saving…") else uiLabel("Save profile"),fontFamily=face,fontSize=18.sp)
            }
        }
    }){
        Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
            ProfileIcon(chosen,Modifier.size(66.dp).arrive(chosen,vertical=4,startScale=.78f))
            Spacer(Modifier.width(13.dp))
            OutlinedTextField(name,{if(it.codePointCount(0,it.length)<=32)name=it},
                modifier=Modifier.weight(1f),enabled=!busy,singleLine=true,
                label={Text(uiLabel("Display name"),fontSize=16.sp)},placeholder={Text(uiLabel("Your name"))},
                textStyle=LocalTextStyle.current.copy(fontSize=18.sp,color=ink),
                keyboardOptions=KeyboardOptions(capitalization=KeyboardCapitalization.Words,imeAction=ImeAction.Done),
                keyboardActions=KeyboardActions(onDone={focus.clearFocus()}),
                isError=!draft.valid,shape=RoundedCornerShape(16.dp))
        }
        if(!draft.valid)Text("Use a name without control characters.",fontSize=16.sp)
        Text(uiLabel("Choose an icon"),Modifier.padding(top=13.dp,bottom=10.dp),fontFamily=face,fontSize=19.sp)
        Column(Modifier.selectableGroup(),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Portrait.entries.chunked(4).forEach{icons->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    icons.forEach{icon->
                        val selected=icon==chosen
                        val rim by animateColorAsState(if(selected)gold else Color.Transparent,tween(160),label="Icon outline")
                        Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).border(3.dp,rim,CircleShape)
                            .selectable(selected,enabled=!busy,role=Role.RadioButton){
                                focus.clearFocus()
                                if(chosen!=icon){view.navHaptic(false);chosen=icon}
                            }.semantics{contentDescription=icon.label},contentAlignment=Alignment.Center){
                            ProfileIcon(icon,Modifier.fillMaxSize().padding(6.dp))
                            if(selected)Box(Modifier.align(Alignment.BottomEnd).padding(7.dp).size(22.dp)
                                .background(gold,CircleShape),contentAlignment=Alignment.Center){
                                Glyph("Check",Modifier.size(16.dp),charcoal)
                            }
                        }
                    }
                }
            }
        }
    }
}

internal data class SpeechTotals(val ticks:Int,val words:Int){
    val pace get()=if(ticks>0 && words>0)(600.0*words/ticks).roundToInt() else null
}
internal fun speechTotals(rows:List<Report>):SpeechTotals {
    val voiced=rows.filter{it.voice && it.duration>0 && it.words>0}
    return SpeechTotals(voiced.sumOf{it.duration},voiced.sumOf{it.words})
}

@Composable private fun StatLine(title:String,value:String){
    Row(Modifier.fillMaxWidth().padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
        Text(title,Modifier.weight(1f).padding(end=8.dp),color=muted,fontSize=16.sp,lineHeight=21.sp)
        Text(value,fontFamily=face,fontSize=18.sp,lineHeight=22.sp)
    }
}

@Composable internal fun ProfileStats(stats:RewardStats?,samples:List<Report>,error:String?,retry:()->Unit){
    Text(uiLabel("Practice stats"),Modifier.padding(top=21.dp,bottom=10.dp).semantics{heading()},fontFamily=face,fontSize=22.sp)
    if(stats!=null){
        Column(Modifier.fillMaxWidth().background(wash,RoundedCornerShape(22.dp)).padding(16.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Sticker("trophy",Modifier.size(42.dp))
                Text("${stats.totalXp} XP",Modifier.weight(1f).padding(start=10.dp),fontFamily=face,fontSize=25.sp)
                Text(uiLabel("All time"),fontSize=16.sp,color=muted)
            }
            HorizontalDivider(Modifier.padding(vertical=10.dp),color=ink.copy(alpha=.12f))
            StatLine(uiLabel("Current streak"),dayCount(stats.streak))
            StatLine(uiLabel("Best streak"),dayCount(stats.bestStreak))
            StatLine(uiLabel("Spoken answers"),stats.spokenCount.toString())
        }
    }
    if(error!=null)Row(verticalAlignment=Alignment.CenterVertically){
        Text(uiLabel(error),Modifier.weight(1f),color=muted,fontSize=16.sp)
        TextButton(retry){Text(uiLabel("Retry"),fontFamily=face,fontSize=17.sp)}
    } else if(stats==null)Text(uiLabel("Loading your progress…"),fontSize=17.sp,color=muted)
    Row(Modifier.fillMaxWidth().padding(top=18.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically){
        Text(uiLabel("Recent speaking"),Modifier.weight(1f).semantics{heading()},fontFamily=face,fontSize=22.sp)
        Sticker("review",Modifier.size(38.dp))
    }
    val summary=speechTotals(samples)
    if(summary.pace==null){
        Text(uiLabel("Speak for at least 10 seconds and say 5 words to see your pace and practice time here."),
            color=muted,fontSize=16.sp,lineHeight=22.sp)
    }else{
        Text(uiLabel("Based on recent answers on this phone"),color=muted,fontSize=16.sp,lineHeight=22.sp)
        Spacer(Modifier.height(6.dp))
        StatLine(uiLabel("Time practising"),stamp(summary.ticks))
        StatLine(uiLabel("Words spoken"),summary.words.toString())
        StatLine(uiLabel("Average pace"),"${summary.pace} wpm")
        HorizontalDivider(Modifier.padding(vertical=9.dp),color=ink.copy(alpha=.12f))
        for(mode in listOf("Viva","Interview","Pitch")){
            val count=samples.count{it.topic==mode}
            if(count>0)Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                Sticker(mode,Modifier.size(30.dp))
                Text(uiLabel(mode),Modifier.weight(1f).padding(start=8.dp),fontSize=17.sp)
                Text(tr(if(count==1)"1 answer" else "$count answers","$count जवाब","$count उत्तरे","$count பதில்கள்"),fontFamily=face,fontSize=16.sp)
            }
        }
    }
}
