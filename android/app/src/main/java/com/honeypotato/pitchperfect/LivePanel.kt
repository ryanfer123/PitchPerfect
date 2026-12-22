package com.honeypotato.pitchperfect

import androidx.compose.animation.core.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*

private val panelFont=FontFamily(Font(R.font.dm))
private enum class LivePhase { Setup, Preparing, Asking, Listening, Reviewing, Paused, Done }
internal data class PanelTurn(val question:String,val take:Report,val cue:String)

internal suspend fun panelProbe(model:Gemma?, person:Panel, level:Pressure, asked:String,
    answer:String, previous:String, trail:QuestionTrail, tone:QuestionTone):String {
    if(model==null)return frameQuestion(person,"en",answer,asked,trail,tone,previous).fallback
    val request=InterviewRequest(person,level,asked,answer,previous,tone=tone,index=2)
    return requireNotNull(model.interviewQuestion(request)?.takeUnless{trail.repeated(it,asked)})
}

// Reject generic model replies when an answer-specific question is already available.
// Never concatenate untrusted speech into the question presented to the user.
internal fun groundedProbe(candidate:String,backup:String,answer:String,previous:String):String{
    if(!candidate.endsWith("?") || candidate.count{it=='?'}!=1 || candidate.length>155)return backup
    val skip="where which would could should when what that this have there their then were first before after about think might".split(' ').toSet()
    fun terms(text:String)=questionKey(text).split(' ').filter{it.length>=4 && it !in skip}.map{it.removeSuffix("s")}.toSet()
    val focus=terms(answer).ifEmpty{terms(previous)}+terms(backup)
    return if(terms(candidate).any{it in focus})candidate else backup
}

// The interviewer speaks first. A completed utterance, never an arbitrary delay,
// transfers the floor to the microphone. Camera callbacks stay on the device.
@Composable internal fun ColumnScope.LivePanel(
    person:Panel, level:Pressure, opening:String, rotation:DrillRotation,
    complete:()->Unit, leave:()->Unit,
    learnAnswer:(Report)->Unit={},
    subject:String="", durationSeconds:Int=120, recap:PanelRecap?=null, engine:Gemma?=null, guided:Boolean=false,
    fixture:(suspend (String)->Report)?=null, cameraInitiallyOn:Boolean=fixture==null
){
    val budget=remember(durationSeconds){SpeakingBudget(durationSeconds)}
    val context=LocalContext.current
    val app=context.applicationContext
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val scope=rememberCoroutineScope()
    val speaker=rememberSpeaker()
    val trail=remember{rotation.trail(person)}
    val history=remember{rotation.delivery(person.topic,"en")}
    var usingGuide by remember {mutableStateOf(guided)}
    var retryDecision by remember {mutableStateOf<CompletableDeferred<Boolean>?>(null)}
    val model=engine
    val turns=remember{mutableStateListOf<PanelTurn>()}
    var question by remember{mutableStateOf(opening)}
    var phase by remember{mutableStateOf(LivePhase.Setup)}
    var camera by remember{mutableStateOf(cameraInitiallyOn)}
    var preview by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    var cue by remember{mutableStateOf("")}
    var problem by remember{mutableStateOf("")}
    var used by remember{mutableIntStateOf(0)}
    var meter by remember{mutableStateOf<Meter?>(null)}
    var tone by remember{mutableStateOf<QuestionTone?>(null)}
    var work by remember{mutableStateOf<Job?>(null)}
    var run by remember{mutableStateOf<Rehearsal?>(null)}
    val mic=Manifest.permission.RECORD_AUDIO
    val lens=Manifest.permission.CAMERA
    fun allowed(name:String)=app.checkSelfPermission(name)==PackageManager.PERMISSION_GRANTED
    fun pause(message:String=""){
        preview=false
        retryDecision?.cancel(); retryDecision=null
        speaker.stop()
        run?.stopped=true; run=null
        work?.cancel();work=null;meter=null;problem=message
        phase=LivePhase.Paused
    }
    BackHandler{pause();leave()}
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,event->
            if(event==Lifecycle.Event.ON_PAUSE && phase !in listOf(LivePhase.Setup,LivePhase.Done,LivePhase.Paused))pause()
        }
        lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer);pause()}
    }

    fun ask(){
        phase=LivePhase.Asking
        meter=null;cue="";problem=""
        trail.note(question)
        val check=if(fixture!=null)java.io.File(app.cacheDir,"panel-voice-check.wav") else null
        speaker.say(question,"en",output=check,rate=tone?.rate ?: .94f){spoken->
            if(phase!=LivePhase.Asking)return@say
            if(!spoken)problem="Voice unavailable. Read the question above."
            if(check!=null && (!spoken || check.length()<=44)){pause("Speech synthesis failed");return@say}
            work=scope.launch{
                try{
                    delay(320)
                    if(!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){pause();return@launch}
                    val result=if(fixture!=null)fixture(question) else {
                        phase=LivePhase.Preparing
                        val engine=withContext(Dispatchers.IO){Speech.load(app)}
                        val rec=Rehearsal(engine,person.topic,question,level.seconds*10)
                        run=rec
                        phase=LivePhase.Listening
                        withContext(Dispatchers.IO){
                            rec.use{r->r.record{m->
                                if(isActive)meter=m
                                // Let a deliberate pause pass. End only after a substantial answer.
                                if(!isActive || endOfResponse(m))r.stopped=true
                            }}
                        }
                    }
                    ensureActive()
                    run=null;meter=null
                    if(result.transcript.isBlank() || (!result.voice && result.words<3)){
                        pause(if(result.voice)"I heard sound but missed the words. Try one short sentence." else "I didn’t hear speech. Move closer and try again when Listening appears.");return@launch
                    }
                    phase=LivePhase.Reviewing
                    val delivery=Delivery.from(result)
                    val style=questionTone(result.transcript,delivery,history.samples(),level,tone)
                    val note=cue.ifBlank{quickTakeTip(result)}
                    // Commit only after a complete follow-up, so pausing never skips a turn.
                    val afterAnswer=used+result.duration
                    val next=if(budget.canAskAgain(afterAnswer)){
                        val prior=turns.lastOrNull()?.take?.transcript.orEmpty()
                        val request=InterviewRequest(person,level,question,result.transcript,prior,
                            history=turns.map{it.question},focus="About ${budget.left(afterAnswer)/10} seconds of speaking time left. "+style.direction,
                            tone=style,index=turns.size+2,subject=subject)
                        var follow:String?=null
                        while(!usingGuide && follow==null){
                            follow=model?.interviewQuestion(request)?.takeUnless{trail.repeated(it,question)}
                            ensureActive()
                            if(follow==null){
                                val decision=CompletableDeferred<Boolean>()
                                retryDecision=decision
                                usingGuide=decision.await()
                                retryDecision=null
                            }
                        }
                        follow ?: guidedForSubject(subject,panelProbe(null,person,level,question,result.transcript,prior,trail,style))
                    } else null
                    ensureActive()
                    used=afterAnswer
                    turns.add(PanelTurn(question,result,note))
                    history.add(delivery);tone=style
                    learnAnswer(result)
                    if(next==null){
                        preview=false;phase=LivePhase.Done
                        recap?.turns=turns.map{it.copy(take=it.take.copy(levels=emptyList(),wordStarts=emptyList(),events=emptyList()))}
                        rotation.finish("panel.${person.name}");complete()
                    }else{
                        question=next;ask()
                    }
                }catch(e:CancellationException){throw e}
                catch(_:Exception){pause("Couldn’t hear your answer. Check microphone access and retry.")}
            }
        }
    }
    var warmed by remember{mutableStateOf(false)}
    fun begin(){
        if(fixture==null && !allowed(mic)){pause("Allow microphone access in Android settings to practise aloud.");return}
        if(camera && !allowed(lens)) {
            camera=false
            pause("Camera access is off. Continue with voice or enable the camera in settings.")
            return
        }
        preview=camera && allowed(lens)
        if(!preview)camera=false
        status=""
        if(!warmed && model!=null && !usingGuide){
            warmed=true
            scope.launch{try{model.prepareLive()}catch(e:CancellationException){throw e}catch(_:Exception){}}
        }
        ask()
    }
    val permissions=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){
        if(phase==LivePhase.Setup||phase==LivePhase.Paused)begin()
    }
    fun request(){
        val missing=listOfNotNull(mic,lens.takeIf{camera}).filterNot(::allowed)
        if(missing.isEmpty()||fixture!=null)begin() else permissions.launch(missing.toTypedArray())
    }
    val idle=phase==LivePhase.Setup||phase==LivePhase.Paused
    val done=phase==LivePhase.Done
    val scroll=rememberScrollState()
    val host=androidx.compose.ui.platform.LocalView.current
    val current=turns.size+1
    val remaining=budget.left(used+(meter?.tick?:0))
    val speaking=phase==LivePhase.Asking
    val listening=phase==LivePhase.Listening
    DisposableEffect(host,idle,done){
        val before=host.keepScreenOn
        if(!idle&&!done)host.keepScreenOn=true
        onDispose {host.keepScreenOn=before}
    }
    LaunchedEffect(question,phase==LivePhase.Paused,done){scroll.scrollTo(0)}
    LaunchedEffect(listening){if(listening && fixture==null)host.navHaptic(true)}
    Row(Modifier.fillMaxWidth().padding(bottom=12.dp),verticalAlignment=Alignment.CenterVertically){
        if(!idle){
            if(done) Penguin(Modifier.size(58.dp),celebration=1)
            else StagePortrait(person,speaking,false)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)){
            Text(if(done)"Round review" else uiLabel(person.title),fontFamily=panelFont,fontSize=if(idle)28.sp else 21.sp,letterSpacing=(-.6).sp,color=ink)
            Text(if(done) "${turns.size} ${if(turns.size==1)"answer" else "answers"} · ${person.title}" else (if(phase==LivePhase.Setup)"Speaking time" else "Question $current")+"  ·  "+if(usingGuide)"Guided" else level.title,fontSize=16.sp,color=muted)
        }
        if(!done)Text(if(remaining==0)"Finish up" else stamp(remaining+9),fontSize=19.sp,fontFamily=panelFont,color=ink)
    }
    if(!done){
        val progress by animateFloatAsState(remaining.toFloat()/budget.total,tween(120),label="Speaking time")
        LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth().padding(bottom=14.dp)
            .height(5.dp).clip(CircleShape),color=gold,trackColor=wash,drawStopIndicator={})
    }
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)){
        if(done) PanelNotes(turns)
        else{
            if(preview){
                Box(Modifier.fillMaxWidth().heightIn(max=258.dp).aspectRatio(1.32f).clip(RoundedCornerShape(25.dp)).background(panelInk)){
                    CameraLayer(null,Modifier.fillMaxSize(),coach={if(phase==LivePhase.Listening)cue=it.tip},
                        status={status=it},fullScreen=true)
                    val hint=if(status.isBlank())"Framing…" else cameraAdvice(status,null)
                    Row(Modifier.align(Alignment.BottomStart).padding(12.dp).background(Color(0xdc121520),CircleShape).padding(horizontal=13.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
                        Glyph(if(status=="Posture on")"Check" else "Camera",Modifier.size(18.dp),if(status=="Posture on")leaf else gold)
                        Text(hint,Modifier.padding(start=7.dp),color=cream,fontSize=15.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if(idle){
                Column(Modifier.fillMaxWidth().arrive(question,vertical=12,duration=300,startScale=.98f)
                    .background(Color(0xffd6ccff),RoundedCornerShape(28.dp)).padding(horizontal=16.dp,vertical=13.dp),
                    horizontalAlignment=Alignment.CenterHorizontally){
                    StagePortrait(person,false,true)
                    Text(if(phase==LivePhase.Paused)"Resume this question" else "Your first question",Modifier.padding(top=12.dp),fontSize=16.sp,color=Color(0xff504675))
                    Text(question,Modifier.padding(top=6.dp,bottom=3.dp),fontFamily=panelFont,fontSize=21.sp,lineHeight=25.sp,
                        textAlign=TextAlign.Center,letterSpacing=(-.45).sp,color=charcoal)
                }
                if(problem.isNotEmpty()) Text(problem,Modifier.padding(top=14.dp),fontFamily=panelFont,fontSize=17.sp,color=ink)
                Row(Modifier.fillMaxWidth().padding(top=15.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically){
                    Glyph("Camera",Modifier.size(26.dp),ink)
                    Column(Modifier.weight(1f).padding(horizontal=12.dp)){
                        Text("Front camera",fontSize=18.sp,fontFamily=panelFont,color=ink)
                        Text(if(camera)"Posture tips. No video saved." else "Voice only",fontSize=15.sp,lineHeight=20.sp,color=muted)
                    }
                    Switch(camera,{camera=it},enabled=fixture==null,colors=SwitchDefaults.colors(checkedTrackColor=gold,checkedThumbColor=charcoal))
                }
                HorizontalDivider(color=wash)
                Text("Answer in English for up to ${level.seconds}s per turn. Only your answers use the timer.",
                    Modifier.padding(vertical=9.dp),fontSize=16.sp,lineHeight=21.sp,color=muted)
            } else {
                val label=when(phase){
                    LivePhase.Asking->"Speaking"
                    LivePhase.Preparing->"Getting ready…"
                    LivePhase.Listening->"Listening"
                    LivePhase.Reviewing->"Considering your answer…"
                    else->""
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(label,Modifier.arrive(phase,vertical=3).semantics{liveRegion=LiveRegionMode.Polite}
                        .background(if(listening)leaf else Color(0xffd6ccff),CircleShape).padding(horizontal=13.dp,vertical=6.dp),
                        color=charcoal,fontFamily=panelFont,fontSize=16.sp)
                    if(listening)Text("${((level.seconds*10-(meter?.tick?:0)+9)/10).coerceAtLeast(0)}s this turn",
                        Modifier.weight(1f),textAlign=TextAlign.End,color=ink,fontSize=17.sp,fontFamily=panelFont)
                }
                Text(question,Modifier.padding(vertical=12.dp).arrive(question,vertical=10),fontFamily=panelFont,
                    fontSize=if(preview)21.sp else 26.sp,lineHeight=if(preview)26.sp else 32.sp,letterSpacing=(-.4).sp,color=ink)
                if(problem.isNotEmpty())Text(problem,color=muted,fontSize=16.sp)
                if(listening){
                    val reading=meter
                    val guidance=cue.ifBlank{reading?.let{deliveryAdvice(it)}.orEmpty()}
                    if(guidance.isNotBlank())Text(guidance,Modifier.arrive(guidance,vertical=4),fontSize=17.sp,lineHeight=21.sp,color=muted)
                }
            }
        }
    }
    retryDecision?.let { decision ->
        Text("Pip couldn’t generate a new question. Your answer is still here.",Modifier.padding(vertical=8.dp),fontSize=16.sp,color=ink)
        MainButton("Retry question",icon="Go"){decision.complete(false)}
        TextButton({decision.complete(true)},Modifier.fillMaxWidth()){Text("Use guided prompts",fontSize=16.sp,color=ink)}
        return
    }
    if(listening){
        val m=meter?:Meter(0,0f,"",0)
        Row(Modifier.fillMaxWidth().padding(bottom=10.dp).background(panelInk,RoundedCornerShape(19.dp)).padding(14.dp),verticalAlignment=Alignment.CenterVertically){
            VoiceRibbon(m,Modifier.weight(1f).height(34.dp))
            Text(if(m.count==0)"Speak now" else "${m.count} ${if(m.count==1)"word" else "words"}",
                Modifier.padding(start=12.dp),fontSize=16.sp,fontFamily=panelFont,color=cream)
        }
    }
    when {
        done->MainButton("Back to panel",icon="Go",action=leave)
        idle->MainButton(if(phase==LivePhase.Paused)"Resume interview" else "Begin interview",icon="Mic",action=::request)
        listening->MainButton("Finish answer",icon="Stop"){run?.stopped=true}
        else->Box(Modifier.fillMaxWidth().height(55.dp),contentAlignment=Alignment.Center){
            if(speaking)Text("Your mic will open next",fontSize=17.sp,color=muted)
            else LinearProgressIndicator(Modifier.fillMaxWidth(),color=gold,trackColor=wash)
        }
    }
    if(!idle&&!done)Row(Modifier.fillMaxWidth()){
        TextButton({pause()},Modifier.weight(1f)){Text(uiLabel("Pause"),fontSize=17.sp,color=ink)}
        if(listening)TextButton({pause("Take a breath. I’ll repeat the same question.")},Modifier.weight(1f)){Text("Try again",fontSize=17.sp,color=ink)}
    }
    if(idle)TextButton(leave,Modifier.fillMaxWidth()){Text("Back to panel",fontSize=17.sp,color=ink)}
}

@Composable private fun StagePortrait(person:Panel,speaking:Boolean,hero:Boolean){
    val animate=android.animation.ValueAnimator.areAnimatorsEnabled()
    val pulse=if(speaking && animate)rememberInfiniteTransition(label="Question").animateFloat(0f,1f,
        infiniteRepeatable(tween(840,easing=LinearEasing)),label="Voice pulse") else null
    Box(if(hero)Modifier.fillMaxWidth().height(86.dp) else Modifier.size(58.dp),contentAlignment=Alignment.Center){
        Canvas(Modifier.matchParentSize()){
            val r=size.height*.46f
            if(hero){
                for(side in listOf(-1,1))repeat(10){i->
                    val dx=r+13.dp.toPx()+i*8.dp.toPx()
                    if(dx<center.x){
                        val h=(.09f+.25f*kotlin.math.abs(kotlin.math.sin(i*1.25f)))*(1-i*.055f)*size.height
                        val x=center.x+side*dx
                        drawLine(Color(0xff7461bc),Offset(x,center.y-h),Offset(x,center.y+h),4.dp.toPx(),StrokeCap.Round)
                    }
                }
            }
            pulse?.let{drawCircle(gold.copy(alpha=(1-it.value)*.5f),r*(1+it.value*.27f))}
            drawCircle(if(hero||speaking)gold else wash,r)
        }
        PanelPortrait(person,hero||speaking,Modifier.size(if(hero)70.dp else 48.dp),speaking=speaking)
    }
}

internal class PanelRecap { var turns by mutableStateOf<List<PanelTurn>>(emptyList()) }

@Composable internal fun LatestPanelReview(recap:PanelRecap) {
    var open by remember(recap){mutableStateOf(false)}
    if(recap.turns.isEmpty())return
    TextButton({open=true},Modifier.fillMaxWidth()){Text("Review last interview",fontSize=17.sp,color=ink)}
    if(open)Sheet("Round review",{open=false}){
        PanelNotes(recap.turns)
        TextButton({open=false;recap.turns=emptyList()},Modifier.fillMaxWidth()){Text("Clear review",fontSize=17.sp,color=ink)}
    }
}

@Composable private fun PanelNotes(turns:List<PanelTurn>){
    turns.forEachIndexed{i,t->
        var expanded by remember(t){mutableStateOf(false)}
        Column(Modifier.fillMaxWidth().padding(bottom=13.dp).arrive(t,vertical=10).background(wash,RoundedCornerShape(22.dp)).padding(16.dp)){
            Text("Question ${i+1}  ·  ${stamp(t.take.duration)}  ·  ${t.take.words} words",fontSize=15.sp,color=muted)
            Text(t.question,Modifier.padding(vertical=7.dp),fontFamily=panelFont,fontSize=19.sp,lineHeight=24.sp,color=ink)
            Row(Modifier.padding(top=6.dp),verticalAlignment=Alignment.CenterVertically){
                Penguin(Modifier.size(45.dp),look=PipLook.Coach)
                Text(t.cue,Modifier.padding(start=9.dp).weight(1f),fontSize=17.sp,lineHeight=22.sp,color=ink)
            }
            TextButton({expanded=!expanded}){
                Text(if(expanded)"Hide transcript" else "What Pip heard",fontSize=16.sp,color=if(night)gold else ink)
            }
            if(expanded)Text(t.take.transcript,Modifier.arrive(vertical=4),fontSize=17.sp,lineHeight=23.sp,color=muted)
        }
    }
}

internal fun endOfResponse(m:Meter)=m.count>=6 && m.tick>=60 && m.trace.size>=35 && m.trace.takeLast(35).all{it<.095f}
