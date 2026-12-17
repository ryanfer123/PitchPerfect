package com.honeypotato.pitchperfect

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlin.math.*

private val title=FontFamily(Font(R.font.dm))
private val stage=Color(0xff14151d)
private val secondary=Color(0xffc9cbd6)
private val surface=Color(0xff282a36)

internal fun livePart(sample:Boolean,tick:Int,manual:Int):Int =
    if(sample) when {tick<96->0;tick<126->1;else->2} else manual.coerceIn(0,2)

internal fun promptFor(mode:String,step:Int,sample:Boolean):String {
    val lines=when{
        sample -> listOf("Our project helps students find a study group on campus.","We tested the idea with students in our class.","They could find a study partner in less than a minute.")
        mode=="Viva" -> listOf("What did you set out to solve?", "How did you test your idea?", "What did you find?")
        mode=="Interview" -> listOf("Describe the challenge.", "What did you do personally?", "What changed as a result?")
        else -> listOf("Who has the problem?", "How does your idea help?", "What will you test next?")
    }
    return if(sample)"“${lines[step]}”" else lines[step]
}

// Keep one display clock for the session. Only the drawing layer reads its
// position, so the prompt, controls and readings do not recompose every frame.
@Composable internal fun VoiceRibbon(meter:Meter,modifier:Modifier){
    val latest by rememberUpdatedState(meter)
    val cursor=remember {mutableFloatStateOf(meter.tick-1.5f)}
    val animate=android.animation.ValueAnimator.areAnimatorsEnabled()
    LaunchedEffect(animate){
        if(!animate)return@LaunchedEffect
        val clock=WaveformClock()
        while(true)withFrameNanos { time ->
            cursor.floatValue=clock.advance(time,latest.tick)
        }
    }
    val wave=remember {Path()}
    val brush=remember {Brush.horizontalGradient(listOf(gold.copy(alpha=.17f),gold,gold,Color(0xffffa54d)))}
    val stroke=with(androidx.compose.ui.platform.LocalDensity.current){remember(density){
        Stroke(2.8.dp.toPx(),cap=StrokeCap.Round)
    }}
    Canvas(modifier.clip(RectangleShape)){
        val now=latest
        val head=if(animate)cursor.floatValue else now.tick.toFloat()
        val dx=size.width/50f
        val base=center.y
        val oldest=now.tick-now.trace.size+1
        wave.reset()
        var x=-7f*dx
        var y=base
        wave.moveTo(x,y)
        // Draw beyond the clip so entering and leaving peaks have both neighbours.
        for(i in 0 until now.trace.size){
            val tick=oldest+i
            val nextX=size.width+(tick-head)*dx
            val nextY=base+signedLevel(tick,now.trace[i])*base*.94f
            if(i==0 && nextX>dx) { x=nextX-dx;wave.lineTo(x,base) }
            val mid=(x+nextX)*.5f
            wave.cubicTo(mid,y,mid,nextY,nextX,nextY)
            x=nextX
            y=nextY
        }
        if(now.trace.isEmpty())wave.lineTo(size.width,base)
        drawPath(wave,brush,style=stroke)
    }
}

@Composable private fun SessionReadings(wpm:Int?,pauses:Int,fillers:Int){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        listOf("WPM" to wpm,"Pauses" to pauses,"Fillers" to fillers).forEachIndexed{i,(label,value)->
            if(i>0)Box(Modifier.size(1.dp,28.dp).background(secondary.copy(alpha=.23f)))
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                Text(value?.toString()?:"–",color=cream,fontSize=24.sp,lineHeight=27.sp,fontFamily=title)
                Text(sessionLabel(label),color=secondary,fontSize=16.sp,lineHeight=21.sp,textAlign=TextAlign.Center)
            }
        }
    }
}

@Composable internal fun StageGuide(topic:String,step:Int,sample:Boolean,move:(Int)->Unit){
    val labels=stages(topic)
    Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        labels.forEachIndexed{index,label->
            val selected=index==step
            val tint by animateColorAsState(when{selected->gold;index<step->leaf;else->surface},tween(205),label="guide colour")
            Column(Modifier.weight(if(index==0 && topic=="Interview")1.15f else 1f)
                .clip(RoundedCornerShape(10.dp)).then(if(sample)Modifier else Modifier.selectable(
                    selected,role=Role.Tab,onClick={move(index)})).heightIn(min=49.dp).padding(vertical=5.dp),
                horizontalAlignment=Alignment.CenterHorizontally){
                Box(Modifier.fillMaxWidth().height(5.dp).background(tint,CircleShape))
                Text(sessionLabel(label),Modifier.padding(top=7.dp),color=if(selected)gold else if(index<step)leaf else secondary,
                    fontSize=16.sp,fontFamily=title,letterSpacing=(-.4).sp,textAlign=TextAlign.Center)
            }
        }
    }
}

@Composable internal fun SessionStage(
    topic:String,question:String,limit:Int,meter:Meter,sample:Boolean,camera:Boolean,
    pose:String,ending:Boolean,liveSession:Rehearsal?=null,onVoice:()->Unit={},end:()->Unit
){
    var manual by remember(topic,question){mutableIntStateOf(0)}
    var help by remember{mutableStateOf(false)}
    val step=livePart(sample,meter.tick,manual)
    val wpm=if(meter.tick>=50 && meter.count>0)(meter.count*600.0/meter.tick).roundToInt() else null
    val progress=animateFloatAsState((meter.tick.toFloat()/limit.coerceAtLeast(1)).coerceIn(0f,1f),
        tween(100,easing=LinearEasing),label="elapsed")
    val scroll=rememberScrollState()
    var cameraOff by remember(liveSession){mutableStateOf(false)}
    val showCamera=camera && !sample && !cameraOff
    if(help)Hint(topic,step){help=false}
    if(showCamera){
        LiveStage(topic,question,limit,meter,pose,ending,liveSession,step,move={manual=it},
            hint={help=true},voice={
                liveSession?.visual?.set(null)
                cameraOff=true
                onVoice()
            },end=end)
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(stage).safeDrawingPadding()){
        val compact=maxHeight<650.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale>1.16f
        Column(Modifier.fillMaxSize()){
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)){
                Column(Modifier.fillMaxWidth().background(stage).padding(horizontal=20.dp,vertical=10.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Sticker(topic,Modifier.size(38.dp))
                        Text(sessionLabel(if(topic=="Viva")"Project viva" else topic),Modifier.weight(1f).padding(horizontal=8.dp),
                            fontSize=20.sp,fontFamily=title,color=cream,letterSpacing=(-.6).sp)
                        Box(Modifier.size(9.dp).background(if(sample)gold else Color(0xffff7267),CircleShape))
                        Text(if(sample)tr("Example","उदाहरण","उदाहरण","எடுத்துக்காட்டு") else voiceModeName,Modifier.padding(start=7.dp),fontSize=16.sp,color=cream)
                    }
                    Row(Modifier.fillMaxWidth().padding(top=if(compact)4.dp else 14.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
                        Text(stamp(meter.tick),color=cream,fontFamily=title,letterSpacing=(-1.6).sp,
                            fontSize=if(compact)34.sp else 51.sp)
                        Text(" / "+stamp(limit),color=secondary,fontFamily=title,fontSize=20.sp)
                    }
                    Box(Modifier.fillMaxWidth().padding(top=8.dp).height(6.dp).clip(CircleShape).background(surface)){
                        Canvas(Modifier.fillMaxSize()){
                            drawRoundRect(gold,size=Size(size.width*progress.value,size.height),
                                cornerRadius=CornerRadius(size.height/2))
                        }
                    }
                    VoiceRibbon(meter,Modifier.fillMaxWidth().height(if(compact)46.dp else 76.dp).padding(vertical=6.dp))
                    SessionReadings(wpm,meter.pauses,meter.fillers)
                }
                Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=4.dp)){
                    if(!sample && question.isNotBlank())Text(question,Modifier.padding(top=10.dp,bottom=10.dp),
                        fontSize=18.sp,lineHeight=23.sp,color=secondary)
                    StageGuide(topic,step,sample){manual=it}
                    AnimatedContent(step,label="speaking guide",transitionSpec={
                        val dir=if(targetState>initialState)1 else -1
                        (fadeIn(tween(170))+slideInHorizontally(tween(220)){it*dir/6}) togetherWith
                            (slideOutHorizontally(tween(150)){-it*dir/7}+fadeOut(tween(125)))
                    }){ i ->
                        Text(promptFor(topic,i,sample),Modifier.fillMaxWidth().padding(top=6.dp,bottom=8.dp),
                            color=cream,fontSize=if(compact)21.sp else 24.sp,lineHeight=if(compact)26.sp else 30.sp,
                            fontFamily=title,letterSpacing=(-.6).sp)
                    }
                }
            }
            Column(Modifier.background(stage).padding(horizontal=20.dp).padding(bottom=12.dp)){
                Row(Modifier.fillMaxWidth().padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
                    Penguin(Modifier.size(if(compact)49.dp else 62.dp),mode=step,interactive=true,actionLabel="Show hint",
                        ask=if(sample)null else {{help=true}})
                    AnimatedContent(if(ending)"Finishing…" else deliveryAdvice(meter) ?: meter.cue,
                        Modifier.weight(1f).padding(start=10.dp),label="live coaching cue"){cue->
                        Text(sessionLabel(cue),fontSize=17.sp,lineHeight=21.sp,fontFamily=title,color=gold)
                    }
                }
                if(!sample)Row(Modifier.fillMaxWidth().padding(bottom=9.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    listOf("Back","Hint",if(step==2)"Last part" else "Next").forEachIndexed{i,text->
                        val active=!ending && !(i==0 && step==0 || i==2 && step==2)
                        Row(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(surface)
                            .clickable(enabled=active,role=Role.Button){
                                when(i){0->manual--;1->help=true;else->manual++}
                            }.heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
                            val tint=if(active)cream else Color(0xff999baa)
                            if(i==0)Glyph("Back",Modifier.padding(end=5.dp).size(17.dp),tint)
                            if(i==1)Glyph("Pitch",Modifier.padding(end=5.dp).size(18.dp),gold)
                            Text(sessionLabel(text),fontSize=16.sp,color=tint,fontFamily=title,textAlign=TextAlign.Center)
                            if(i==2 && active)Glyph("Go",Modifier.padding(start=5.dp).size(17.dp),tint)
                        }
                    }
                }
                MainButton(sessionLabel(if(ending)"Finishing…" else "End & review"),!ending,"Stop",end)
            }
        }
    }
}
