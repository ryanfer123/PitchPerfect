package com.honeypotato.pitchperfect

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*

private val title=FontFamily(Font(R.font.dm))
private val scrim=Color(0xff0e1019)
private val plate=Color(0xe81a1c27)

// Camera setup has its own indicator. A framing issue must never mask a voice cue.
internal fun liveSuggestion(status:String,visual:String?,meter:Meter,guide:String):String {
    if(status=="Posture on" && visual!=null)return cameraCueLabel(visual)
    return deliveryAdvice(meter) ?: guide
}

@Composable private fun FrameBadge(status:String,exposure:Exposure?){
    val ready=status=="Posture on"
    val progress=frameProgress(status)
    val tint=if(ready)leaf else gold
    Row(Modifier.clip(RoundedCornerShape(17.dp)).background(scrim.copy(.82f))
        .padding(horizontal=12.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
        if(progress!=null && !ready){
            CircularProgressIndicator(progress={progress},modifier=Modifier.size(17.dp),strokeWidth=2.dp,
                color=gold,trackColor=cream.copy(.25f))
        }else Glyph(if(ready)"Check" else "Camera",Modifier.size(18.dp),tint)
        Text(cameraAdvice(status,exposure),Modifier.padding(start=7.dp),fontFamily=title,
            fontSize=15.sp,lineHeight=19.sp,color=if(ready)leaf else cream)
    }
}

@Composable internal fun LiveStage(
    topic:String,question:String,limit:Int,meter:Meter,initial:String,ending:Boolean,
    session:Rehearsal?,step:Int,move:(Int)->Unit,hint:()->Unit,voice:()->Unit,end:()->Unit
){
    var status by remember(session,initial){mutableStateOf(initial.ifBlank{"Starting camera"})}
    var poseTip by rememberCue(status)
    var expand by remember(question){mutableStateOf(false)}
    val host=LocalView.current
    val failed=status=="Camera unavailable"
    val context=LocalContext.current.applicationContext
    val latest by rememberUpdatedState(meter.tick)
    var exposure by remember(session){mutableStateOf<Exposure?>(null)}
    var suggestion by remember(session){mutableStateOf<Pair<Int,NextMove>?>(null)}
    val inputs=remember(session,ending){
        if(session!=null && !ending && Gemma.ready(context))LiveInputs(session) else null
    }
    DisposableEffect(inputs,session){
        session?.liveInputs=inputs
        onDispose{
            session?.liveInputs=null
            inputs?.dispose()
        }
    }
    LaunchedEffect(inputs){
        inputs?.collect(context,{exposure=it},{suggestion=latest to it})
    }
    SideEffect{inputs?.stage=step}
    LaunchedEffect(step){suggestion=null}
    LaunchedEffect(exposure){
        if(exposure!=null){kotlinx.coroutines.delay(9000);exposure=null}
    }
    val next=suggestion?.takeIf{meter.tick-it.first in 0..65}?.second
    val guide=when{
        nearEnd(meter.tick,limit) && meter.count>=5->closingAdvice(topic)
        next!=null->moveAdvice(next,topic)
        step==0 && meter.tick>=100 && meter.count>=12 && topic=="Viva"->moveAdvice(NextMove.METHOD,topic)
        step==0 && meter.tick>=100 && meter.count>=12 && topic=="Interview"->moveAdvice(NextMove.ROLE,topic)
        step==0 && meter.tick>=100 && meter.count>=12 && topic=="Pitch"->moveAdvice(NextMove.AUDIENCE,topic)
        else->promptFor(topic,step,false)
    }
    val message=liveSuggestion(status,poseTip?.label,meter,guide)
    val visual=poseTip!=null && status=="Posture on"
    val look=when{
        visual->PipLook.Guide
        deliveryAdvice(meter)!=null->PipLook.Voice
        next!=null->PipLook.Thinking
        else->PipLook.Coach
    }
    LaunchedEffect(message,statusLabel(status)){
        session?.onLocalDecision?.invoke("tick=${meter.tick} camera=${cameraAdvice(status,exposure)} tip=$message")
    }
    val progress=animateFloatAsState((meter.tick.toFloat()/limit.coerceAtLeast(1)).coerceIn(0f,1f),
        tween(100,easing=LinearEasing),label="Live clock")
    Box(Modifier.fillMaxSize().background(if(session==null)Color.Transparent else scrim)){
        if(session!=null && !ending)CameraLayer(session,Modifier.fillMaxSize(),coach={poseTip=it},
            status={status=it},fullScreen=true)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to scrim.copy(.93f),.22f to scrim.copy(.60f),.36f to Color.Transparent,
            .54f to Color.Transparent,.78f to scrim.copy(.79f),1f to scrim)))
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=17.dp)){
            val compact=maxHeight<565.dp || LocalDensity.current.fontScale>1.25f
            val headerLimit=maxHeight*.34f
            val guideLimit=maxHeight*.45f
            Column(Modifier.fillMaxSize()){
                Column(Modifier.fillMaxWidth().heightIn(max=headerLimit).verticalScroll(rememberScrollState())){
                    Row(Modifier.fillMaxWidth().padding(top=4.dp),verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.size(9.dp).background(if(failed)gold else Color(0xffff7466),CircleShape))
                        Text(liveModeName,Modifier.padding(start=7.dp,end=12.dp),fontFamily=title,color=cream,fontSize=17.sp)
                        Text(stamp(meter.tick),fontFamily=title,color=cream,fontSize=19.sp)
                        if(!compact)Text(" / "+stamp(limit),fontSize=16.sp,color=cream.copy(.82f))
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.clip(CircleShape).background(plate)
                            .clickable(enabled=!ending,role=Role.Button,onClickLabel=tr("Switch to voice only","सिर्फ़ आवाज़ चुनें","फक्त आवाज निवडा","குரலுக்கு மாறவும்")){
                                host.navHaptic(false)
                                voice()
                            }.heightIn(min=48.dp).padding(horizontal=13.dp),
                            verticalAlignment=Alignment.CenterVertically){
                            Glyph("Practice",Modifier.size(20.dp),gold)
                            Text(voiceModeName,Modifier.padding(start=6.dp),fontSize=16.sp,color=cream,fontFamily=title)
                        }
                    }
                    if(question.isNotBlank())Text(question,Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .clickable(role=Role.Button){expand=!expand}.animateContentSize().padding(vertical=9.dp),
                        maxLines=if(expand)20 else if(compact)1 else 2,overflow=TextOverflow.Ellipsis,
                        fontSize=19.sp,lineHeight=24.sp,color=cream,fontFamily=title,
                        style=LocalTextStyle.current.copy(shadow=Shadow(Color.Black,blurRadius=7f)))
                }
                Spacer(Modifier.weight(1f))
                Column(Modifier.fillMaxWidth().heightIn(max=guideLimit).verticalScroll(rememberScrollState())){
                    FrameBadge(status,exposure)
                    Row(Modifier.fillMaxWidth().padding(vertical=8.dp).clip(RoundedCornerShape(24.dp)).background(plate)
                        .clickable(enabled=!ending,role=Role.Button,onClickLabel=sessionLabel("Hint"),onClick=hint)
                        .padding(horizontal=10.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
                        Penguin(Modifier.size(if(compact)43.dp else 59.dp),look=look,mode=step)
                        Column(Modifier.weight(1f).padding(horizontal=7.dp)){
                            Crossfade(if(ending)sessionLabel("Finishing…") else message,
                                Modifier.semantics{liveRegion=LiveRegionMode.Polite},tween(160),label="Pip live advice"){
                                Text(it,color=cream,fontFamily=title,fontSize=17.sp,lineHeight=22.sp)
                            }
                        }
                        Glyph("Pitch",Modifier.size(22.dp),gold)
                    }
                    StageGuide(topic,step,false){if(!ending && it!=step){host.navHaptic(true);move(it)}}
                }
                Row(Modifier.fillMaxWidth().padding(top=4.dp,bottom=12.dp),verticalAlignment=Alignment.CenterVertically){
                    if(!compact){
                        Column(Modifier.weight(.95f).padding(end=14.dp)){
                            VoiceRibbon(meter,Modifier.fillMaxWidth().height(39.dp))
                            LinearProgressIndicator(progress={progress.value},modifier=Modifier.fillMaxWidth().height(3.dp),
                                color=gold,trackColor=cream.copy(.26f))
                        }
                    }
                    Box(Modifier.weight(1.85f)){
                        MainButton(sessionLabel(if(ending)"Finishing…" else "End & review"),!ending,"Stop",end)
                    }
                }
            }
        }
    }
}
