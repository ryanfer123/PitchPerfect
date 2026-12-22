package com.honeypotato.pitchperfect

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import android.Manifest.permission.*
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import kotlin.math.*

private val dm=FontFamily(Font(R.font.dm))
private val serif=FontFamily(Font(R.font.instrument))
private val options=listOf("Viva","Interview","Pitch")

class MainActivity:ComponentActivity(){
    private val history by lazy { History(this) }
    private var awarded by mutableIntStateOf(0)
    private var showStreak by mutableStateOf(false)
    private var setup by mutableStateOf(false)
    private var interrupted = false
    private var syncWarning by mutableStateOf(false)
    private var authReturn="account"
    private val rewards by lazy {
        RewardSync(lifecycleScope,account,{amount ->
            if(active && page!="live"){awarded=amount;showStreak=true}
        },{syncWarning=true})
    }
    private var records by mutableStateOf(emptyList<Report>())
    private var topic by mutableStateOf("Viva")
    private val prefs by lazy { getSharedPreferences("practice",MODE_PRIVATE) }
    private val account by lazy { Account(applicationContext) }
    private var question by mutableStateOf("")
    private var suggested by mutableStateOf<PracticeQuestion?>(null)
    private val subjects=PracticeSubjects()
    private var choosingSubject by mutableStateOf(false)
    private val currentSubject get()=subjects[pipStore.key(account.email),topic]
    private var seconds by mutableIntStateOf(90)
    private var pace by mutableIntStateOf(175)
    private var headphones by mutableStateOf(false)
    private var trainingRequested=false
    private var openExercise:String?=null
    private var camera by mutableStateOf(false)
    private var focusChoice by mutableStateOf(Focus.Auto)
    private var ignoredWords by mutableStateOf(emptySet<String>())
    private val pipStore by lazy { PipStore(applicationContext) }
    private var memory by mutableStateOf(PipMemory())
    private var memoryOwner:String?=null
    private val coachingHistory get()=memory.samples.withoutIgnored(ignoredWords)
    private val comparisons get()=if(memoryOwner==account.email)comparableTakes(records,memory.samples) else emptyMap()
    private fun choose(mode:String,focus:Focus=focusChoice)=memory.choose(focus,mode,ignoredWords)
    private val plan get()=choose(topic)
    private fun clearLearning(){
        subjects.clear()
        suggested=null
        question=""
        updateMemory(PipMemory())
        DrillRotation(getSharedPreferences("training",0),pipStore.key(account.email)).clear()
    }
    private fun updateMemory(value:PipMemory){
        if(account.email!=memoryOwner)return
        memory=value
        pipStore.save(memoryOwner,value)
    }
    @Composable private fun PipFeedback(){
        HabitDetails(topic,coachingHistory,plan,ignoredWords,drill={id->
            openExercise=id;review=null;page="training"
        },forget={clearLearning()}){words->
            ignoredWords=words
            prefs.edit().putStringSet("ignoredWords",words).apply()
        }
    }
    private var trainer by mutableStateOf<TrainerContext?>(null)
    private var page by mutableStateOf("home")
    private var error by mutableStateOf("")
    private var review by mutableStateOf<Report?>(null)
    private var session by mutableStateOf<Rehearsal?>(null)
    private var meter by mutableStateOf(Meter(0,0f,"Get ready",0))
    private var loading by mutableStateOf(false)
    private var active=false
    private var returnPage="home"
    private fun allowed(permission:String)=checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED
    private val grants=registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){
        when{
            !allowed(RECORD_AUDIO)->error=tr("Allow microphone access to practise.","अभ्यास के लिए माइक की अनुमति दें।","सरावासाठी माइकची परवानगी द्या.","பயிற்சிக்கு மைக் அனுமதி தேவை.")
            camera && !allowed(CAMERA)->error=liveAccessMessage()
            else->begin()
        }
    }
    private fun request(){
        if(loading || session!=null || question.isBlank()) return
        error=""
        if(camera && !packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)){
            error=liveAccessMessage()
            return
        }
        if(allowed(RECORD_AUDIO) && (!camera || allowed(CAMERA))) begin()
        else grants.launch(if(camera) arrayOf(RECORD_AUDIO,CAMERA) else arrayOf(RECORD_AUDIO))
    }
    private var sample by mutableStateOf(false)
    private fun begin(example:Boolean=false){
        if(loading || session!=null || (!example && question.isBlank())) return
        error=""
        interrupted=false
        loading=true
        meter=Meter(0,0f,"Getting ready",0)
        lifecycleScope.launch {
            try {
                if(!example) rewards.start("answer")
                val model=withContext(Dispatchers.IO){Speech.load(applicationContext)}
                if(!active) return@launch
                sample=example
                val run=withContext(Dispatchers.IO){ if(example) Rehearsal(model,"Viva",limit=161)
                    else Rehearsal(model,topic,question,seconds*10,pace,ignoredWords) }
                if(!active) {run.close();return@launch}
                session=run
                page="live"
                loading=false
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val result=withContext(Dispatchers.IO) {
                    run.use {
                        val emit:(Meter)->Unit={ value ->
                            runOnUiThread { if(session===run) meter=value }
                        }
                        if(example) it.sample(applicationContext,emit) else it.record(update=emit)
                    }
                }
                if(result.duration>0) {
                    review=result
                    if(!example){
                        if(!interrupted)question=""
                        records=(listOf(result.copy(levels=emptyList(),transcript="",wordStarts=emptyList()))+records).take(10)
                        if(result.qualifiesForCredit(interrupted))rewards.finish("answer",result)
                        updateMemory(memory.learn(result,interrupted))
                        history.save(records)
                    }
                    returnPage="home"
                    page="review"
                } else page="home"
            } catch(e:Exception) {
                if(e is CancellationException) throw e
                android.util.Log.e("PitchPerfect","Practice unavailable",e)
                page="home"
                error="Couldn’t start practice. Check microphone access and device storage, then try again."
            } finally {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                session=null
                loading=false
                if(waitingForRestore)readPracticeSettings()
            }
        }
    }
    override fun onStart(){super.onStart(); active=true;rewards.refresh();if(account.backupState==BackupState.Pending)account.retryBackup()}
    override fun onStop(){
        active=false
        interrupted=true
        session?.stopped=true
        super.onStop()
    }
    private fun back(){
        when(page){
            "live" -> session?.stopped=true
            "review" -> {page=returnPage;review=null}
            else -> page="home"
        }
    }
    private var linkMessage by mutableStateOf<String?>(null)
    private var linking by mutableStateOf(false)

    private fun handleEmailLink(source:Intent){
        if(source.action!=Intent.ACTION_VIEW)return
        val uri=source.data ?: return
        if(!isEmailCallback(uri))return
        source.data=null
        if(linking || account.email!=null)return
        val code=emailCode(uri)
        if(code==null){linkMessage=linkExpired;return}
        linking=true
        lifecycleScope.launch {
            try {
                account.openPasswordReset(code)
                linkMessage=null
            }catch(e:AccountError){
                linkMessage=e.message?:linkExpired
            }finally{linking=false}
        }
    }

    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        handleEmailLink(intent)
        if(intent.action=="com.honeypotato.pitchperfect.TRAIN" && !loading && session==null){
            if(page=="welcome") trainingRequested=true else {
                trainer=null
                openExercise="daily"
                page="training"
            }
        }
    }
    private var waitingForRestore=false
    private fun readPracticeSettings(){
        if(loading || session!=null){waitingForRestore=true;return}
        waitingForRestore=false
        val goal=prefs.getString("goal","Viva")?.takeIf{it in options} ?: "Viva"
        if(topic!=goal){topic=goal;question=""}
        camera=prefs.getBoolean("camera",false)
        appLanguage=prefs.getString("language","en").orEmpty()
        night=prefs.getBoolean("night",false)
        focusChoice=savedFocus(this)
        seconds=prefs.getInt("seconds",90)
        pace=prefs.getInt("pace",175)
        headphones=prefs.getBoolean("headphones",false)
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        reschedulePipReminder(this)
        ignoredWords=prefs.getStringSet("ignoredWords",emptySet()).orEmpty().toSet()
        enableEdgeToEdge()
        records=history.read()
        memoryOwner=account.email
        memory=pipStore.load(memoryOwner)
        readPracticeSettings()
        account.enableBackup(lifecycleScope){readPracticeSettings()}
        lifecycleScope.launch { account.restore(); handleEmailLink(intent) }
        trainingRequested=intent.action=="com.honeypotato.pitchperfect.TRAIN"
        if(trainingRequested)openExercise="daily"
        page=when {
            !prefs.getBoolean("welcomed",false)->"welcome"
            trainingRequested -> "training"
            else -> "home"
        }
        if(page!="welcome") trainingRequested=false
        night=prefs.getBoolean("night",false)
        setContent {
            MaterialTheme(colorScheme=if(night)darkColorScheme(primary=gold,onPrimary=charcoal,background=paper,surface=paper,onSurface=cream,onBackground=cream) else lightColorScheme(primary=ink,onPrimary=paper,background=paper,surface=paper,onSurface=ink)){
                CompositionLocalProvider(LocalContentColor provides ink) {
                LaunchedEffect(account.email){
                    showStreak=false
                    syncWarning=false
                    if(memoryOwner!=account.email){
                        subjects.clear()
                        choosingSubject=false
                        suggested=null
                        if(session==null)question=""
                        memoryOwner=account.email
                        memory=pipStore.load(memoryOwner)
                    }
                    rewards.changeAccount()
                    if(account.email==null)return@LaunchedEffect
                    while(true){
                        val now=java.time.ZonedDateTime.now(rewardsZone)
                        delay(java.time.Duration.between(now,now.toLocalDate().plusDays(1).atStartOfDay(now.zone)).toMillis().coerceAtLeast(1000))
                        rewards.refresh()
                    }
                }
                BackHandler(enabled=page !in listOf("home","welcome","auth") || loading){ if(!loading) back() }
                SideEffect {
                    val bars=androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                    bars.isAppearanceLightStatusBars=page!="live" && !night
                    bars.isAppearanceLightNavigationBars=page!="live" && !night
                }
                if(linking)PitchDialog(uiLabel("Reset password"),{}){
                    LinearProgressIndicator(Modifier.fillMaxWidth(),color=gold,trackColor=wash)
                }else linkMessage?.let{message->
                    PitchDialog(uiLabel("Reset password"),{linkMessage=null}){
                        Text(uiLabel(message),fontSize=17.sp,lineHeight=23.sp,color=ink)
                        DialogAction(uiLabel("Got it")){linkMessage=null}
                    }
                }
                account.resetEmail?.let { address ->
                    NewPasswordDialog(account, address, lifecycleScope) { message ->
                        linkMessage = message
                        if (!loading && session == null && page != "welcome") {
                            trainer = null
                            authReturn = "account"
                            page = "auth"
                        }
                    }
                }
                val coaching=trainer
                if(coaching!=null){
                    Trainer(coaching, {trainer=null},{value->
                        focusChoice=value
                        trainer=coaching.copy(plan=choose(coaching.mode,value))
                    }, rotationKey=pipStore.key(account.email)){next->
                        topic=coaching.mode
                        subjects.select(pipStore.key(account.email),topic,coaching.subject)
                        suggested=null
                        question=next
                        review=null
                        sample=false
                        page="home"
                        trainer=null
                    }
                } else if(page=="welcome" || page=="auth") {
                    Welcome(page=="welcome",account,guest=if(page=="auth"){{page="home"}}else null,
                        statsContent={
                            ProfileStats(rewards.stats,if(memoryOwner==account.email)coachingHistory else emptyList(),
                                rewards.error){rewards.refresh()}
                        }){
                        focusChoice=savedFocus(this@MainActivity)
                        if(page=="welcome"){
                            prefs.edit().putBoolean("welcomed",true).apply()
                            topic=prefs.getString("goal","Viva")?.takeIf { it in options }?:"Viva"
                        }
                        page=when{
                            trainingRequested -> "training"
                            page=="auth" -> authReturn
                            else -> "home"
                        }
                        trainingRequested=false
                    }
                } else if(page=="live") session?.let {
                    if(!sample) HeadsetCues(headphones,meter.cue)
                    Live(it,meter,camera && !sample,sample,voiceOnly={
                        camera=false
                        prefs.edit().putBoolean("camera",false).apply()
                    }){back()}
                }
                else Column(Modifier.fillMaxSize().background(paper).safeDrawingPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal=20.dp).height(62.dp),verticalAlignment=Alignment.CenterVertically){
                        if(page=="review"){
                            ReviewBackButton { back() }
                            Spacer(Modifier.weight(1f))
                        }else{
                            Image(painterResource(R.drawable.mark),null,Modifier.size(31.dp).clip(RoundedCornerShape(10.dp)))
                            Text("PitchPerfect",Modifier.padding(start=8.dp).weight(1f),fontFamily=dm,fontSize=21.sp,letterSpacing=(-1).sp,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        if(page=="review" || page=="history"){
                            val activeReview=review?.takeIf{page=="review"}
                            val tipKey="pip.tip."+pipStore.key(account.email)+if(sample && activeReview!=null)".example" else ".practice"
                            PipButton(activeReview,prefs,tipKey,sample && activeReview!=null){openTrainer(it)}
                        }
                        if(page=="home") RoomEntry(!loading)
                    }
                    val progressScroll=rememberScrollState()
                    val tabScroll=rememberScrollState()
                    val scroll=if(page=="history")progressScroll else tabScroll
                    val direction=tabDirection(page)
                    LaunchedEffect(page){if(page!="history")scroll.scrollTo(0)}
                    Box(Modifier.weight(1f)){
                    Column(Modifier.fillMaxSize().padding(horizontal=20.dp).verticalScroll(scroll)) {
                        Box(Modifier.fillMaxWidth()) {
                            when(page) {
                                "home" -> Entrance(direction) { Home() }
                                "review" -> Entrance(direction) { Review(review!!,if(sample)null else comparisons[review!!.date],sample,feedback={ previous ->
                                    val view=review!!
                                    if(view.date>0 && coachingHistory.firstOrNull{it.topic==topic}?.date==view.date)PipFeedback()
                                    else if(view.pace!=null)PersonalChallenge(view,previous)
                                },owner=pipStore.key(account.email),priorTakes=coachingHistory,subject=currentSubject) { followUp ->
                                    topic=review!!.topic
                                    suggested=null
                                    question=followUp
                                    sample=false
                                    review=null
                                    page="home"
                                } }
                                "history" -> Entrance(direction) { HistoryList() }
                                "account" -> Entrance(direction) {
                                    key(account.backupRevision){AccountHome(account,focusChoice,seconds,pace,{focusChoice=it},{setup=true},{authReturn="account";page="auth"})}
                                }
                                "training" -> Entrance(direction) {
                                    Training(plan,{id -> rewards.finish(id)},openExercise,{openExercise=null},{panel,level,scenario,subject->
                                        trainer=TrainerContext(panel.topic,scenario,seconds,pace,panel=panel,pressure=level,plan=choose(panel.topic),subject=subject)
                                    },startReward=rewards::start,rotationKey=pipStore.key(account.email),learnAnswer={updateMemory(memory.learn(it))},feedback={id,easier->
                                        updateMemory(memory.rate(topic,id,easier))
                                    }) { mode,prompt ->
                                        topic=mode
                                        subjects.select(pipStore.key(account.email),mode,"")
                                        suggested=null
                                        question=prompt
                                        page="home"
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(if(page=="home") 4.dp else 24.dp))
                    }
                    if(scroll.canScrollForward) Spacer(Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth().height(12.dp).background(Brush.verticalGradient(listOf(paper.copy(alpha=0f),paper))))
                    }
                    Column(Modifier.fillMaxWidth().padding(horizontal=20.dp)){
                    if(error.isNotEmpty()){
                        Text(error,color=if(night)orange else Color(0xff912a19))
                        TextButton(onClick={startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))}){Text("Open settings")}
                    }
                    if(page=="home"){
                        Spacer(Modifier.height(8.dp))
                        PracticeStart(camera,loading,{selected->
                            if(camera!=selected){
                                camera=selected
                                error=""
                                prefs.edit().putBoolean("camera",selected).apply()
                            }
                        },questionReady=question.isNotBlank() || currentSubject.isBlank()){
                            if(question.isBlank())choosingSubject=true else request()
                        }
                    }else if(page=="review"){
                        Spacer(Modifier.height(8.dp))
                        val replay=page=="review" && sample
                        MainButton(when {
                            loading -> "Getting ready…"
                            replay -> "Replay example"
                            else -> "Try again"
                        },!loading,if(replay)"Play" else if(camera)"Camera" else "Mic"){
                            if(replay) begin(true) else {
                                question=review!!.question
                                request()
                            }
                        }
                    }
                    Spacer(Modifier.height(if(page=="home") 16.dp else 6.dp))
                    }
                    if(page!="review") Navigation(page,!loading){ next ->
                        error=""
                        if(next=="account")rewards.refresh()
                        if(next=="history"){
                            rewards.refresh()
                            if(page=="history")lifecycleScope.launch{progressScroll.animateScrollTo(0)}
                        }
                        page=next
                    }
                    if(setup)PracticeOptions(seconds,pace,camera,headphones,{setup=false}){s,p,c,h->
                        seconds=s;pace=p;camera=c;headphones=h
                        prefs.edit().putInt("seconds",s).putInt("pace",p).putBoolean("headphones",h).putBoolean("camera",c).apply()
                        setup=false
                    }
                    if(showStreak) rewards.stats?.let { StreakDialog(it,awarded,practice={
                        showStreak=false;awarded=0;page="home"
                    }){showStreak=false;awarded=0} }
                    if(syncWarning && page!="live")PitchDialog("Check your progress",{syncWarning=false},"trophy"){
                        Text("Pip couldn’t confirm XP for this activity. Open Progress to check your saved totals.",
                            fontSize=17.sp,lineHeight=23.sp)
                        DialogAction("Got it"){syncWarning=false}
                    }
                }
                }
            }
        }
    }
    private fun openTrainer(draft:String=""){
        if(loading || session!=null)return
        val selected=review?.takeIf{page=="review"}
        val mode=selected?.topic?:topic
        val prompt=selected?.question ?: question
        trainer=TrainerContext(mode,prompt,selected?.let{it.limit/10}?:seconds,selected?.target?:pace,
            selected?:coachingHistory.firstOrNull{it.topic==mode},selected!=null,plan=choose(mode),initialDraft=draft,subject=currentSubject)
    }
    @Composable private fun Home(){
        var picking by remember { mutableStateOf(false) }
        val owner=pipStore.key(account.email)
        val rotation=remember(owner){DrillRotation(getSharedPreferences("training",0),owner)}
        val source=questionBank(topic,picking)
        val opening=if(memoryOwner==account.email)memory.openings[topic] else null
        val trail=remember(topic,owner){rotation.trail(roleFor(topic),"practice")}
        var refresh by remember(topic,owner){mutableIntStateOf(0)}
        val bank=remember(source,opening,trail,refresh){practiceDeck(topic,source,opening,trail)}
        val subject=subjects[owner,topic]
        val needsSubject=question.isBlank() && subject.isBlank()
        val pending=question.isBlank() && !needsSubject
        val model=if(needsSubject)null else rememberPracticeModel(owner)
        val prompt=if(pending)preparingLabel else question
        val automatic=suggested?.takeIf{it.text==question}
        val guided=question.isNotBlank() && (automatic?.guided ?: (question in bank))
        var recent by remember(topic,owner,subject){mutableStateOf(emptyList<String>())}
        val goal=plan.focus
        LaunchedEffect(topic,owner,subject,pending,picking,choosingSubject,opening,refresh,seconds,goal){
            if(!pending || picking || choosingSubject || memoryOwner!=account.email)return@LaunchedEffect
            val mode=topic
            if(model!=null)delay(240) // Skip intermediate tabs during a drag.
            val result=practiceQuestion(openingRequest(mode,opening,goal,recent,seconds,subject),trail,
                {subjectOpening(mode,subject,trail)}){model?.interviewQuestion(it)}
            if(question.isBlank() && topic==mode && memoryOwner==account.email && !picking &&
                !choosingSubject && currentSubject==subject){
                suggested=result
                question=result.text
            }
        }
        LaunchedEffect(topic,owner,question){
            if(question.isNotBlank() && memoryOwner==account.email){
                trail.note(question)
                recent=(recent+question).takeLast(6)
            }
        }
        var step by remember(topic,prompt){mutableIntStateOf(-1)}
        Row(Modifier.fillMaxWidth().padding(top=2.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1.32f)){
                if(appLanguage!="en"){
                    Text(tr("Let’s practise","चलिए अभ्यास करें","चला सराव करूया","பயிற்சி செய்வோம்"),fontFamily=dm,
                        fontSize=29.sp,lineHeight=38.sp,modifier=Modifier.padding(bottom=9.dp))
                }else when(plan.focus){
                    Focus.Pace->Heading("Find your","pace.")
                    Focus.Fillers->Heading("Pause","first.")
                    Focus.Flow->Heading("Find your","flow.")
                    Focus.Clarity->Heading("Keep it","clear.")
                    Focus.Posture->Heading("Find your","stance.")
                    Focus.Voice->Heading("Finish","strong.")
                    Focus.Auto->Heading("Let’s","practise.")
                }
                Row(Modifier.clip(CircleShape).background(wash),verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.weight(1f,fill=false).clip(CircleShape).clickable(enabled=!loading,role=Role.Button){openTrainer()}
                        .heightIn(min=48.dp).padding(start=15.dp,end=10.dp),contentAlignment=Alignment.Center){
                        Text(tr("Ask Pip","Pip से पूछें","Pip ला विचारा","Pip இடம் கேள்"),fontFamily=dm,fontSize=17.sp)
                    }
                    Spacer(Modifier.width(1.dp).height(22.dp).background(muted.copy(alpha=.35f)))
                    VoiceCoachEntry(topic,question,compact=true,enabled=!loading && question.isNotBlank(),
                        rotation=rotation,sharedModel=model,initialGuided=guided,subject=subject){followUp->
                        // Only advance automatically generated prompts. A chosen question stays pinned.
                        if(automatic!=null && question==automatic.text){
                            suggested=followUp
                            question=followUp.text
                        }
                    }
                }
            }
            PipStage(options.indexOf(topic),Modifier.weight(1.12f).height(142.dp),ask={openTrainer()})
        }
        ModePicker(topic,!loading){
            if(topic!=it){topic=it; question="";prefs.edit().putString("goal",it).apply()}
        }
        val custom=remember(owner){mutableStateMapOf<String,String>()}
        val extra=if(question.isBlank() || prompt in bank || automatic!=null)custom[topic] else prompt
        val deck=remember(bank,extra){(bank+listOfNotNull(extra)).distinct()}
        var direction by remember{mutableIntStateOf(1)}
        val host=androidx.compose.ui.platform.LocalView.current
        var pull by remember(topic,prompt,loading){mutableFloatStateOf(0f)}
        val offset by animateFloatAsState(pull.coerceIn(-1.4f,1.4f),
            if(pull==0f)spring(stiffness=480f,dampingRatio=.83f) else tween(50),label="Question swipe")
        val armed=abs(pull)>=1f
        val actionTint by animateColorAsState(if(armed)gold else ink.copy(alpha=.075f),tween(105),label="Next question")
        fun advance(delta:Int){
            if(loading || pending)return
            if(subject.isBlank()){choosingSubject=true;return}
            if(automatic==null && prompt !in bank)custom[topic]=prompt
            host.navHaptic(true)
            direction=delta
            refresh++
            question=""
        }
        val questionPaper=if(night)Color(0xff21222b) else Color(0xfff5f2ea)
        Column(Modifier.fillMaxWidth().padding(top=12.dp)
            .background(questionPaper,RoundedCornerShape(24.dp))
            .padding(horizontal=14.dp,vertical=7.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Row(Modifier.weight(1f).heightIn(min=48.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(enabled=!loading,role=Role.Button,onClickLabel=chooseTopicLabel){choosingSubject=true},
                    verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f,fill=false)){
                        Text(subject.ifBlank{chooseTopicLabel},fontSize=17.sp,lineHeight=21.sp,maxLines=1,
                            overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,fontFamily=dm,color=if(night)gold else ink)
                        if(guided)Text(guidedLabel,fontSize=15.sp,lineHeight=18.sp,color=muted)
                    }
                    Glyph("Down",Modifier.padding(start=5.dp).size(18.dp),if(night)gold else ink)
                }
                Row(Modifier.heightIn(min=48.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled=!loading,
                    onClickLabel=uiLabel("Session settings")){setup=true},verticalAlignment=Alignment.CenterVertically){
                    Text(stamp(seconds*10),color=ink,fontSize=16.sp,fontFamily=dm)
                    Glyph("Tune",Modifier.padding(start=5.dp).size(19.dp),muted)
                }
            }
            if(needsSubject) Box(Modifier.fillMaxWidth().heightIn(min=practiceHeight())){
                EmptyPracticeTopic(topic,{choosingSubject=true},{picking=true})
            }
            else Row(Modifier.fillMaxWidth().pointerInput(deck,prompt,loading){
                if(loading || pending)return@pointerInput
                val threshold=44.dp.toPx()
                detectHorizontalDragGestures(onDragStart={pull=0f},onDragCancel={pull=0f},onDragEnd={
                    val delta=pull
                    pull=0f
                    if(abs(delta)>=1f)advance(if(delta<0)1 else -1)
                }){_,dx->pull+=dx/threshold}
            },verticalAlignment=Alignment.CenterVertically){
                AnimatedContent(topic to prompt,modifier=Modifier.weight(1f).padding(end=6.dp)
                    .graphicsLayer{translationX=offset*11.dp.toPx();alpha=1f-.12f*abs(offset)}
                    .clickable(enabled=!loading,onClickLabel="Choose question"){picking=true}
                    .semantics{liveRegion=LiveRegionMode.Polite},transitionSpec={
                        if (initialState.first != targetState.first) {
                            fadeIn(tween(155, delayMillis = 65)) togetherWith fadeOut(tween(90))
                        } else {
                            (slideInHorizontally(tween(220)){direction*it/5}+fadeIn(tween(180))) togetherWith
                                (slideOutHorizontally(tween(145)){-direction*it/6}+fadeOut(tween(125)))
                        }
                    },label="practice prompt"){ (_, q) ->
                    PracticePrompt(q)
                }
                IconButton(onClick={advance(1)},enabled=!loading && !pending,
                    modifier=Modifier.size(48.dp).background(actionTint,CircleShape)
                        .semantics{contentDescription=tr("Next question","अगला सवाल","पुढचा प्रश्न","அடுத்த கேள்வி")}){
                    Glyph("Go",Modifier.size(24.dp).graphicsLayer{
                        scaleX=if(offset>.12f)-1f else 1f
                        translationX=-offset*2.dp.toPx()
                    },if(armed)charcoal else ink)
                }
            }
            Spacer(Modifier.height(1.dp))
            PathSteps(topic){step=it}
        }
        if(choosingSubject)PracticeTopicSheet(topic,subject,{choosingSubject=false},{
            choosingSubject=false
            picking=true
        }){selection->
            subjects.select(owner,topic,selection)
            if(selection!=subject){
                suggested=null
                question=""
            }
            choosingSubject=false
        }
        if(picking) Questions(topic,question,deck,{picking=false}){
            if(question.isNotBlank() && automatic==null && prompt !in bank)custom[topic]=prompt
            subjects.select(owner,topic,"")
            direction=1
            suggested=null
            question=it
            picking=false
        }
        if(step>=0) Hint(topic,step){step=-1}
    }
    private var reviewFilter by mutableStateOf("All")
    @Composable private fun HistoryList(){
        var confirm by remember {mutableStateOf(false)}
        val signedIn=account.email!=null
        val stats=rewards.stats
        ProgressHeader(signedIn,stats,rewards.error,
            open={awarded=0;showStreak=true},
            login={authReturn="history";page="auth"},
            retry=rewards::refresh)
        val hasNotes=memory.notes.containsKey(topic) || coachingHistory.any{it.topic==topic}
        if(hasNotes)PipFeedback()
        key(account.backupRevision){PracticePlan(stats,onSpeak={page="home"}){id -> openExercise=id;page="training"}}
        if(!hasNotes)PipFeedback()
        RecentReviews(records,reviewFilter,{reviewFilter=it},practice={page="home"},clear={confirm=true},comparable=comparisons.keys){r->
            review=r; sample=false;topic=r.topic;question=r.question;seconds=r.limit/10
            subjects.select(pipStore.key(account.email),topic,"")
            suggested=null
            pace=r.target;returnPage="history";page="review"
        }
        if(confirm)PitchDialog("Clear all reviews?",{confirm=false}){
            Text("This removes the saved reviews on this phone and clears Pip’s memory for this profile. Your XP, drills and focus stay.",fontSize=17.sp,lineHeight=23.sp,color=muted)
            DialogAction("Clear reviews",destructive=true){records=emptyList();reviewFilter="All";history.save(records);clearLearning();confirm=false}
            CancelAction{confirm=false}
        }
    }
}

@Composable private fun Entrance(direction:Int,content:@Composable ColumnScope.()->Unit){
    Column(
        Modifier.fillMaxWidth().arrive(
            horizontal=direction*22, vertical=if(direction==0)14 else 0, duration=250
        ), content=content
    )
}

@Composable private fun Heading(first:String,second:String){
    val measure=rememberTextMeasurer()
    val style=LocalTextStyle.current.copy(fontFamily=dm,fontSize=40.sp,lineHeight=41.sp,letterSpacing=(-1.8).sp)
    val titleHeight=remember(style,measure){measure.measure("Ag",style).size.height}
    Box(Modifier.heightIn(min=with(LocalDensity.current){titleHeight.toDp()}),contentAlignment=Alignment.CenterStart){
        Text(first,style=style,fontSize=if(first.length>7)33.sp else 40.sp)
    }
    Text(second,Modifier.offset(y=(-7).dp),fontFamily=serif,fontSize=51.sp,lineHeight=51.sp,letterSpacing=(-1).sp)
}

@Composable internal fun MainButton(label:String,enabled:Boolean=true,icon:String="Mic",action:()->Unit){
    val interaction=remember{androidx.compose.foundation.interaction.MutableInteractionSource()}
    val pressed by interaction.collectIsPressedAsState()
    val depth by animateDpAsState(if(pressed || !enabled) 0.dp else 4.dp,tween(95),label="button depth")
    val shape=RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth().padding(top=4.dp-depth)
        .background(if(enabled)Color(0xffdfa408) else wash,shape).padding(bottom=depth)){
    Button(action,Modifier.fillMaxWidth().heightIn(min=55.dp),enabled=enabled,shape=shape,
        interactionSource=interaction,contentPadding=if(icon=="Go" || icon=="Stop")PaddingValues(horizontal=13.dp,vertical=8.dp) else ButtonDefaults.ContentPadding,colors=ButtonDefaults.buttonColors(containerColor=gold,contentColor=charcoal)){
        if(!enabled && (label=="…" || label==sessionLabel("Getting ready")))
            CircularProgressIndicator(Modifier.size(19.dp),strokeWidth=2.dp)
        else Glyph(icon,Modifier.size(22.dp),if(enabled)charcoal else muted)
        Text(label,Modifier.padding(start=8.dp),fontFamily=dm,fontSize=18.sp)
    }
    }
}
@Composable private fun ModePicker(topic:String,enabled:Boolean,select:(String)->Unit){
    val names = options
    SlidingChoices(names.size, names.indexOf(topic), { select(names[it]) }, enabled) { index, selected, color ->
        Column(Modifier.heightIn(min = 71.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Sticker(names[index], Modifier.size(37.dp), selected)
            Text(uiLabel(names[index]), Modifier.padding(top = 1.dp), color = color, fontSize = 16.sp, fontFamily = dm)
        }
    }
}

internal fun stages(topic:String)=when(topic){
    "Viva" -> listOf("Problem","Method","Result")
    "Interview" -> listOf("Challenge","Action","Impact")
    else -> listOf("Need","Solution","Next step")
}
@Composable private fun practiceHeight(): androidx.compose.ui.unit.Dp {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.copy(fontFamily = dm, lineHeight = 28.sp, letterSpacing = (-.65).sp)
    val reservedPx = remember(style, measurer) {
        // Include the font's actual ascent and descent at the largest prompt size.
        measurer.measure("Ag\nAg\nAg\nAg", style.copy(fontSize = 23.sp)).size.height
    }
    return with(LocalDensity.current) { reservedPx.toDp() }
}

@Composable private fun PracticePrompt(question: String) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.copy(fontFamily = dm, lineHeight = 28.sp, letterSpacing = (-.65).sp)
    val reserved=practiceHeight()
    val reservedPx=with(LocalDensity.current){reserved.roundToPx()}
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = constraints.maxWidth
        val size = remember(question, width, style, measurer) {
            // Keep short prompts at display size. Let very long or enlarged text grow
            // beyond the reserved space rather than truncating a student's question.
            (23 downTo 18).firstOrNull { sp ->
                measurer.measure(question, style.copy(fontSize = sp.sp, lineHeight = (sp+5).sp),
                    constraints = Constraints(maxWidth = width)).size.height <= reservedPx
            } ?: 18
        }
        Text(question, Modifier.fillMaxWidth().heightIn(min = reserved),
            style = style, fontSize = size.sp, lineHeight = (size+5).sp, color = ink)
    }
}

@Composable private fun PathSteps(topic: String, hint: (Int) -> Unit) {
    val labels = stages(topic)
    val dots = muted.copy(alpha = .38f)
    Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        // The connectors and the touch targets share the same three centres.
        Canvas(Modifier.fillMaxWidth().height(23.dp)) {
            val cell = size.width / labels.size
            val gap = 21.dp.toPx()
            val span = cell - 2 * gap
            val count = (span / 9.dp.toPx()).toInt().coerceAtLeast(0)
            repeat(labels.lastIndex) { i ->
                val start = cell * (i + .5f) + gap
                repeat(count) { j ->
                    drawCircle(dots, 1.5.dp.toPx(), Offset(start + span * (j + .5f) / count, center.y))
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { index, name ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .clickable(onClickLabel = "Try a phrase for $name") { hint(index) }
                    .heightIn(min = 54.dp).padding(horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(23.dp).background(gold, CircleShape), contentAlignment = Alignment.Center) {
                        Text((index + 1).toString(), color = charcoal, fontSize = 15.sp, lineHeight = 16.sp, fontFamily = dm)
                    }
                    Text(sessionLabel(name), Modifier.padding(top = 4.dp), fontSize = 16.sp, lineHeight = 19.sp,
                        textAlign = TextAlign.Center, color = ink, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable private fun Metrics(pace:Int?,pauses:Int,fillers:Int){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
        listOf("WPM" to pace,"Pauses" to pauses,"Fillers" to fillers).forEach { (label,value)->
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                Text(value?.toString()?:"–",color=cream,fontSize=26.sp,lineHeight=30.sp,fontFamily=dm)
                Text(sessionLabel(label),color=Color(0xffd1d0c8),fontSize=16.sp,lineHeight=20.sp,textAlign=TextAlign.Center)
            }
        }
    }
}

@Composable private fun Live(run:Rehearsal,meter:Meter,camera:Boolean,sample:Boolean,voiceOnly:()->Unit,end:()->Unit){
    var pose by remember { mutableStateOf("Starting camera") }
    var ending by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(panelInk)){
        SessionStage(run.topic,run.question,run.limit,meter,sample,camera,pose,ending,liveSession=run,onVoice=voiceOnly){
            ending=true
            end()
        }
    }
}

@Composable internal fun ReviewBackButton(modifier:Modifier=Modifier,onBack:()->Unit){
    TextButton(onClick=onBack,modifier=modifier.heightIn(min=48.dp),
        contentPadding=PaddingValues(horizontal=8.dp),shape=RoundedCornerShape(16.dp)){
        val color=if(night)gold else ink
        Glyph("Back",Modifier.size(22.dp),color)
        Text(uiLabel("Back"),Modifier.padding(start=6.dp),fontFamily=dm,fontSize=17.sp,color=color)
    }
}

@Composable internal fun Review(r:Report,previous:Report?,sample:Boolean,feedback:@Composable (Report?)->Unit,
    owner:String?=null,priorTakes:List<Report> = emptyList(),subject:String="",onFollowUp:(String)->Unit){
    val last=if(sample)null else previous
    val title=if(sample)"Example" else r.topic
    val context=androidx.compose.ui.platform.LocalContext.current
    Row(Modifier.fillMaxWidth().padding(bottom=14.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){
            Text(if(appLanguage=="en")"$title review" else uiLabel(title)+tr(" review"," समीक्षा"," आढावा"," மதிப்பீடு"),fontFamily=dm,fontSize=31.sp,lineHeight=35.sp,letterSpacing=(-1.2).sp)
            if(!sample && r.date>0)Text(reviewDate(r.date),Modifier.padding(top=4.dp),fontSize=16.sp,color=muted)
            Text("${stamp(r.duration)}  ·  ${r.words} ${if(r.words==1)"word" else "words"}",Modifier.padding(top=4.dp),fontSize=16.sp,color=muted)
        }
        Sticker(if(sample)"review" else r.topic,Modifier.size(62.dp).arrive(r,vertical=4,startScale=.73f,duration=350))
    }
    if(r.question.isNotBlank()) Text(r.question,fontFamily=dm,fontSize=21.sp,lineHeight=26.sp,letterSpacing=(-.48).sp,modifier=Modifier.padding(bottom=17.dp))
    TakeSummary(r,last){
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp)).background(panelInk).padding(vertical=20.dp,horizontal=14.dp)){
            Metrics(r.pace,r.pauseCount,r.fillerCount)
            HorizontalDivider(Modifier.padding(vertical=16.dp),color=Color(0xff4c4b41))
            Row(verticalAlignment=Alignment.CenterVertically){
                Glyph("Practice",Modifier.padding(end=7.dp).size(25.dp),gold)
                Text(when {
                    r.duration<50 -> "Speak for at least five seconds to estimate pace."
                    r.words==0 -> "No clear speech. Try a quieter spot and check the mic."
                    (r.pace ?: 0)>r.target -> "Above your ${r.target} wpm alert. Pause between points."
                    r.pace!=null -> "Your average was at or below ${r.target} wpm."
                    else -> "Pace includes time spent pausing."
                },Modifier.weight(1f),color=cream,fontSize=16.sp,lineHeight=21.sp)
            }
        }
    }
    val role=roleFor(r.topic)
    val trail=remember(owner,r){owner?.let{
        DrillRotation(context.getSharedPreferences("training",0),it).trail(role)
    }?:QuestionTrail()}
    val tone=remember(r,owner){
        questionTone(r.transcript,Delivery.from(r),priorTakes.filter{it.topic==r.topic && it.date!=r.date}.mapNotNull(Delivery::from))
    }
    val reviewModel=if(r.transcript.isNotBlank())rememberPracticeModel(owner.orEmpty(),enableAudio=false) else null
    if(!sample && r.voice && r.transcript.isNotBlank()){
        var next by remember(trail,tone){mutableStateOf<PracticeQuestion?>(null)}
        LaunchedEffect(trail,tone,reviewModel){
            trail.note(r.question)
            val request=InterviewRequest(person=role,current=r.question,answer=r.transcript,tone=tone,index=2,subject=subject)
            val result=practiceQuestion(request,trail,
                {guidedForSubject(subject,frameQuestion(role,"en",r.transcript,r.question,trail,tone).fallback)}){reviewModel?.interviewQuestion(it)}
            trail.note(result.text)
            next=result
        }
        val result=next
        if(result==null)Text(preparingLabel,color=muted,fontSize=17.sp,modifier=Modifier.padding(vertical=15.dp))
        else {
            if(result.guided)Text(guidedLabel,color=muted,fontSize=16.sp)
            FollowUpRow(role,result.text){onFollowUp(result.text)}
        }
    }
    CameraReview(r)
    val lines=remember(r){r.practiceLines()}
    lines.values.firstOrNull()?.let { LinePracticeButton(it,sample) }
    if(!sample)feedback(last)
    stories.firstOrNull{it.prompt==r.question}?.let{KeywordTracker(it,r.transcript,true)}
    if(r.transcript.isNotBlank()) AnswerCoach(r,onFollowUp,trail,tone,reviewModel,subject)
    Rhythm(r)
    if(!sample) TextButton(onClick={
        val summary=buildString {
            append("My PitchPerfect ").append(r.topic).append(" practice · ").append(stamp(r.duration))
            r.pace?.let { append(" · ").append(it).append(" words/min") }
            append(" · ").append(r.events.count { it.label=="Long pause" }).append(" long pauses")
            append(" · ").append(r.events.count { it.label.startsWith("Possible filler") }).append(" possible fillers")
        }
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,summary),"Share practice stats"))
    }){Text("Share my stats  ↗",fontFamily=dm,fontSize=16.sp)}
    Text("Moments to revisit",Modifier.padding(top=24.dp,bottom=12.dp),fontFamily=dm,fontSize=21.sp)
    if(r.events.isEmpty()) Text(if(r.words==0)"No cues recorded." else "No cues flagged. Try explaining the same idea in fewer words.",color=muted)
    else {
        var selected by remember(r){mutableIntStateOf(0)}
        val position by animateFloatAsState(r.events[selected].at.toFloat()/r.duration.coerceAtLeast(1),tween(280),label="moment")
        val sweep=remember{Animatable(0f)}
        LaunchedEffect(r){sweep.animateTo(1f,tween(520))}
        if(r.levels.isNotEmpty()){
            val peaks=remember(r){
                val bins=min(60,r.levels.size)
                List(bins){i->
                    r.levels.subList(i*r.levels.size/bins,(i+1)*r.levels.size/bins).average().toFloat()
                }
            }
            Canvas(Modifier.fillMaxWidth().height(66.dp).padding(horizontal=8.dp)){
                val dx=size.width/peaks.size
                peaks.forEachIndexed { i,peak ->
                    val x=(i+.5f)*dx
                    val h=size.height*.43f*peak*min(1f,max(0f,(sweep.value-i.toFloat()/peaks.size)*5))
                    drawLine(if(peak<.05f)muted else ink,Offset(x,center.y-h),Offset(x,center.y+h),dx*.60f,StrokeCap.Round)
                }
                val x=position*size.width
                drawLine(Color(0xffdf9300),Offset(x,0f),Offset(x,size.height),3.dp.toPx(),StrokeCap.Round)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(22.dp).padding(horizontal=8.dp)){
            drawLine(Color(0xffe1ded3),Offset(0f,center.y),Offset(size.width,center.y),6.dp.toPx(),StrokeCap.Round)
            drawLine(gold,Offset(0f,center.y),Offset(size.width*sweep.value,center.y),6.dp.toPx(),StrokeCap.Round)
            r.events.forEach { drawCircle(ink,4.dp.toPx(),Offset(size.width*it.at/r.duration.coerceAtLeast(1),center.y)) }
            drawCircle(ink,8.dp.toPx(),Offset(size.width*position,center.y))
            drawCircle(gold,4.dp.toPx(),Offset(size.width*position,center.y))
        }
        r.events.forEachIndexed { index,e ->
            val open=selected==index
            val background by animateColorAsState(if(open)wash else paper,label="review highlight")
            Column(Modifier.fillMaxWidth().padding(top=8.dp).clip(RoundedCornerShape(18.dp)).background(background)
                .clickable{selected=index}.padding(15.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(stamp(e.at),Modifier.padding(end=14.dp),fontFamily=dm,fontSize=16.sp)
                    Text(e.label,Modifier.weight(1f),fontFamily=dm)
                    if(!open)Text("+",fontSize=19.sp)
                }
                AnimatedVisibility(open){
                    Column{
                        Text(e.tip,Modifier.padding(top=10.dp),color=muted,fontSize=16.sp,lineHeight=22.sp)
                        lines[e]?.let { LinePracticeButton(it,sample,compact=true) }
                    }
                }
            }
        }
    }
}
