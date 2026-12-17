package com.honeypotato.pitchperfect

import android.content.Context
import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.time.LocalDate

private val bold = FontFamily(Font(R.font.dm))
private val italic = FontFamily(Font(R.font.instrument))
private const val reader = "prompter"

@Composable
internal fun Training(
    plan: Suggestion,
    reward: (String) -> Unit,
    initial: String?,
    consumed: () -> Unit,
    openPanel: (Panel, Pressure, String) -> Unit,
    startReward: (String) -> Unit = {},
    feedback: (String, Boolean) -> Unit = { _, _ -> },
    rotationKey: String = "guest",
    learnAnswer: (Report) -> Unit = {},
    onPractice: (topic: String, question: String) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("training", Context.MODE_PRIVATE) }
    val rotation = remember(prefs, rotationKey) { DrillRotation(prefs, rotationKey) }
    var done by remember { mutableStateOf(prefs.getStringSet("completed", null).orEmpty().toSet()) }
    DisposableEffect(prefs){
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener{store,key->
            if(key=="completed")done=store.getStringSet("completed",null).orEmpty().toSet()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose{prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    var active by remember { mutableStateOf<String?>(null) }
    val featured = rotation.featured(plan)
    LaunchedEffect(Unit){
        if(initial!=null) {
            active=if(initial=="daily") featured.id else initial
            consumed()
        }
    }
    fun complete(id: String) {
        if (campusDrills.any { it.id == id }) {
            rotation.finish(id)
            rotation.completeWarmup(plan.mode,id)
        }
        done = prefs.getStringSet("completed", null).orEmpty() + id
        // Keep only today for reminder suppression. It never contributes to account rewards.
        prefs.edit().putStringSet("completed", done)
            .putStringSet("days", setOf(LocalDate.now().toString())).apply()
        reward(id)
        refreshWarmup(context.applicationContext)
    }
    var drills by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(buildAnnotatedString {
                    if(appLanguage!="en")append(tr("Warm up","तैयारी","तयारी","தயாராகு")) else {
                        append("Warm ")
                        withStyle(SpanStyle(fontFamily = italic, fontSize = 47.sp)) { append("up") }
                    }
                }, Modifier.semantics { heading() }, fontFamily = bold, fontSize = if(appLanguage=="en")37.sp else 30.sp,
                    lineHeight = 49.sp, letterSpacing = (-1.3).sp)
                Text(if (plan.focus == Focus.Auto) uiLabel("Today’s drill") else uiLabel("Pip’s pick"),
                    Modifier.padding(top = 8.dp), color = muted, fontSize = 16.sp)
                Text(uiLabel(featured.title), fontFamily = bold, fontSize = 23.sp, lineHeight = 27.sp,
                    letterSpacing = (-.5).sp)
            }
            WarmupClock(Modifier.weight(.59f).height(124.dp)) { active = featured.id }
        }
        Text(uiLabel(if (plan.focus == Focus.Auto) featured.lesson else plan.tip),
            Modifier.padding(top = 8.dp, bottom = 13.dp), color = muted, fontSize = 17.sp, lineHeight = 23.sp)
        MainButton(tr("Start drill","शुरू करें","सुरू करा","தொடங்கு")+" · ${featured.turns.sumOf { it.seconds }} "+tr("sec","सेकंड","सेकंद","விநாடி"), icon = "Play") {
            active = featured.id
        }
        SlidingChoices(2, if (drills) 1 else 0, { drills = it == 1 }, role = Role.Tab, fill = ink,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)) { index, _, color ->
            Text(if (index == 0) uiLabel("Tools") else uiLabel("All drills"), color = color, fontFamily = bold, fontSize = 17.sp)
        }
        Column(Modifier.fillMaxWidth().arrive(token = drills, horizontal = if (drills) 16 else -16, vertical = 0)) {
            if (drills) DrillList(done, rotation) { active = it }
            else TrainingTools(plan) { active = it }
        }
    }
    active?.let { id ->
        LaunchedEffect(id) { startReward(id) }
        val close = { active = null }
        Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            val base = campusDrills.find { it.id == id }
            var selected by remember(id, rotation) { mutableStateOf(base?.let { rotation.begin(it) }) }
            val drill = selected
            Column(Modifier.fillMaxSize().background(paper).safeDrawingPadding().imePadding().padding(horizontal = 20.dp)) {
                Row(Modifier.heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                    val host = LocalView.current
                    Row(Modifier.clip(CircleShape).clickable(role = Role.Button) {
                        host.navHaptic(false)
                        close()
                    }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.background(wash, CircleShape).padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            CrossMark(Modifier.size(16.dp))
                            Text(uiLabel("Close"), Modifier.padding(start = 8.dp), fontFamily = bold, color = ink, fontSize = 16.sp)
                        }
                    }
                }
                if (id == "panel") Sparring(rotation, { complete(id) },feedback,learnAnswer,{who,level,prompt->close();openPanel(who,level,prompt)}) { mode, question ->
                    close()
                    onPractice(mode, question)
                }
                else if(id=="keywords") KeywordChallenge(rotation) { story->close();onPractice(story.mode,story.prompt) }
                else if (id == "words") WordGame(rotation) { score ->
                    val best = maxOf(score, prefs.getInt("bestWords", 0))
                    prefs.edit().putInt("bestWords", best).apply()
                    complete(id)
                    best
                }
                else if (drill == null) Reader({ complete(reader) }, close, feedback = feedback)
                else Exercise(drill, rotation, { complete(id) }, { task, easier ->
                    rotation.rate(task, easier)
                    feedback(task, easier)
                }, learnAnswer=learnAnswer, next = { rotation.preview(base ?: drill) }, retry = {
                    selected = rotation.begin(base ?: drill)
                    startReward(id)
                }) {
                    close()
                    onPractice(drill.topic, drill.question)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

// The dial frames Pip as the timekeeper. Only the mascot animates.
@Composable
private fun WarmupClock(modifier: Modifier, start: () -> Unit) {
    val tint = if (night) .16f else .25f
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * .46f
            drawCircle(gold.copy(alpha = tint), radius)
            repeat(12) { index ->
                rotate(index * 30f) {
                    val major = index % 3 == 0
                    drawLine(if (major) orange else gold, center - Offset(0f, radius * 1.03f),
                        center - Offset(0f, radius * (if (major) .90f else .97f)),
                        if (major) 3.dp.toPx() else 2.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        Penguin(Modifier.fillMaxSize().padding(5.dp), mode = 2, look=PipLook.Coach, interactive = true,
            actionLabel = uiLabel("Open today’s drill"), ask = start)
    }
}

@Composable
private fun TrainingTools(plan:Suggestion,open: (String) -> Unit) {
    PipGuidanceEntry(plan,open)
    HorizontalDivider(Modifier.padding(start = 64.dp), color = wash)
    listOf(
        Triple("panel", uiLabel("Sparring"), uiLabel("Face a practice panel")),
        Triple(reader, uiLabel("Teleprompter"), uiLabel("Read at your own pace")),
        Triple("words", uiLabel("Word game"), uiLabel("Solo or with a friend")),
        Triple("keywords", uiLabel("Keyword challenge"), uiLabel("Use three words in a story"))
    ).forEachIndexed { index, (id, label, detail) ->
        if (index > 0) HorizontalDivider(Modifier.padding(start = 64.dp), color = wash)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { open(id) }.padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Sticker(id, Modifier.size(52.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 6.dp)) {
                Text(label, fontFamily = bold, fontSize = 19.sp, lineHeight = 24.sp)
                Text(detail, color = muted, fontSize = 16.sp, lineHeight = 21.sp)
            }
            Glyph("Go", Modifier.size(22.dp), muted)
        }
    }
}

@Composable
private fun DrillList(done: Set<String>, rotation: DrillRotation, open: (String) -> Unit) {
    Text(completionLabel(campusDrills.count { it.id in done },campusDrills.size,"drills completed"),
        Modifier.padding(top = 12.dp, bottom = 4.dp), color = muted, fontSize = 16.sp)
    campusDrills.forEachIndexed { index, base ->
        val drill = rotation.preview(base)
        if (index > 0) HorizontalDivider(Modifier.padding(start = 56.dp), color = wash)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { open(drill.id) }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Sticker(drill.topic, Modifier.size(44.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(uiLabel(drill.title), fontFamily = bold, fontSize = 18.sp, lineHeight = 23.sp)
                Text("${uiLabel(drill.topic)} · ${drill.turns.sumOf { it.seconds }} "+tr("sec","सेकंड","सेकंद","விநாடி"), color = muted,
                    fontSize = 16.sp, lineHeight = 21.sp)
            }
            if (drill.id in done) {
                Glyph("Check", Modifier.size(28.dp).background(leaf, CircleShape).padding(5.dp)
                    .semantics { contentDescription = uiLabel("Completed") }, charcoal)
            } else Glyph("Play", Modifier.size(24.dp), muted)
        }
    }
}

@Composable
private fun DrillTitle(title: String, art: String, display: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(uiLabel(title), Modifier.weight(1f).semantics { heading() }, color = ink,
            fontFamily = if (display) italic else bold,
            fontSize = if (display) 40.sp else 28.sp, lineHeight = if (display) 45.sp else 33.sp)
        Sticker(art, Modifier.padding(start = 8.dp).size(if (display) 56.dp else 50.dp))
    }
}

// The adjacent text announces the current step. The segments are decorative.
@Composable internal fun RoundSteps(current: Int, count: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(count) { index ->
            val shade by animateColorAsState(
                if (index <= current) gold else cream.copy(alpha = .24f), tween(180), label = "Round progress"
            )
            Spacer(Modifier.weight(1f).height(6.dp).background(shade, CircleShape))
        }
    }
}

@Composable
private fun Action(label: String, enabled: Boolean = true, click: () -> Unit) {
    Button(click, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = charcoal)) {
        Text(label, fontFamily = bold, fontSize = 18.sp)
    }
}

// Keep timed reading independent of animation speed. Pause on app switch.
@Composable
private fun TimedTurn(running: Boolean, paused: () -> Unit, tick: (Long) -> Unit) {
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    val currentTick by rememberUpdatedState(tick)
    val pause by rememberUpdatedState(paused)
    DisposableEffect(owner, view, running) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) pause()
        }
        val prior = view.keepScreenOn
        if (running) view.keepScreenOn = true
        owner.lifecycle.addObserver(observer)
        onDispose {
            view.keepScreenOn = prior
            owner.lifecycle.removeObserver(observer)
        }
    }
    LaunchedEffect(running) {
        if (running) {
            var last = SystemClock.elapsedRealtime()
            while (true) {
                delay(50)
                val now = SystemClock.elapsedRealtime()
                currentTick(now - last)
                last = now
            }
        }
    }
}

@Composable
private fun PipCheckIn(id: String, title: String, reflection: String, feedback: (String, Boolean) -> Unit,
                       next: (() -> Drill)? = null) {
    var rating by remember(id) { mutableStateOf<Boolean?>(null) }
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(uiLabel(title), Modifier.semantics { heading() }, fontFamily = bold,
                    fontSize = 25.sp, lineHeight = 30.sp, letterSpacing = (-.8).sp)
                Text(when (rating) {
                    true -> uiLabel("Felt easier")
                    false -> uiLabel("Still tricky")
                    null -> uiLabel("How did it feel?")
                }, Modifier.padding(top = 5.dp), fontSize = 18.sp, color = muted)
            }
            Box(Modifier.size(90.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(78.dp).background(gold.copy(alpha = if (night) .15f else .25f), CircleShape))
                Penguin(Modifier.fillMaxSize(), mode = if (rating == false) 1 else 2, interactive = true,
                    celebration = if (rating == true) 1 else 0)
            }
        }
        val answer = rating
        Column(Modifier.fillMaxWidth().padding(top = 10.dp).background(wash,
            RoundedCornerShape(21.dp, 5.dp, 21.dp, 21.dp)).padding(16.dp).arrive(answer)) {
            Text(when (answer) {
                true -> uiLabel("Pip’s next challenge")
                false -> uiLabel("Let’s try a smaller step")
                null -> uiLabel("Think back")
            }, fontFamily = bold, fontSize = 18.sp)
            val preview = if (answer != null) next?.invoke()?.turns?.first() else null
            Text(when {
                answer == null -> reflection
                preview == null -> if (answer) "Try your opening from memory before you read the rest."
                    else "Move the speed slider down one step and read the first two lines again."
                answer -> preview.prompt
                else -> "Start with just the first round. " + preview.prompt
            },
                Modifier.padding(top = 5.dp).semantics { liveRegion = LiveRegionMode.Polite },
                fontSize = 17.sp, lineHeight = 23.sp)
        }
        if (answer == null) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(true, false).forEach { easier ->
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(if(easier) leaf else gold.copy(alpha = .83f))
                        .clickable(role = Role.Button) {
                            if (rating == null) {
                                rating = easier
                                feedback(id, easier)
                            }
                        }.heightIn(min = 52.dp).padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center) {
                        Text(if (easier) uiLabel("Felt easier") else uiLabel("Still tricky"), fontFamily = bold,
                            color = charcoal, fontSize = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Exercise(drill: Drill, rotation: DrillRotation, completed: () -> Unit, feedback: (String, Boolean) -> Unit,
                                   next: () -> Drill, retry: () -> Unit, panel: Panel? = timedRole(drill.id),
                                   level: Pressure = Pressure.Real, custom: Boolean = false, learnAnswer:(Report)->Unit={},
                                   practise: () -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(false) }
    var take by remember { mutableStateOf<Report?>(null) }
    var run by remember { mutableIntStateOf(0) }
    val questions = remember(run, drill, rotation) {
        panel?.let { TimedQuestions(it, level, rotation.trail(it), rotation.delivery(drill.topic, "en"), custom) }
    }
    val turns = remember(run, drill) { drill.turns.toMutableStateList() }
    val turn = turns.getOrNull(index)
    LaunchedEffect(questions, turn) { if (turn != null) questions?.shown(turn.prompt) }
    val total = (turn?.seconds ?: 0) * 1000L
    val finished = elapsed >= total || take != null
    TimedTurn(running, { running = false }) { delta ->
        elapsed = (elapsed + delta).coerceAtMost(total)
        if (elapsed >= total) running = false
    }
    fun go(i: Int) {
        take = null
        running = false
        index = i
        elapsed = 0L
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        if (turn != null) {
            DrillTitle(drill.title, drill.topic)
            if(drill.id=="posture" && !running) CameraCheckButton()
            Text(uiLabel(drill.lesson), Modifier.padding(vertical = 12.dp), fontSize = 18.sp, lineHeight = 24.sp, color = muted)
        }
        AnimatedContent(turn, transitionSpec = {
            (slideInVertically(tween(210)) { it / 16 } + fadeIn(tween(210))) togetherWith fadeOut(tween(120))
        }, label = "next round") { item ->
            if (item != null) {
                Column(Modifier.fillMaxWidth().background(panelInk, RoundedCornerShape(26.dp)).padding(20.dp)) {
                    Text(tr("Round ${turns.indexOf(item) + 1} of ${drill.turns.size}","दौर ${turns.indexOf(item)+1} / ${drill.turns.size}","फेरी ${turns.indexOf(item)+1} / ${drill.turns.size}","சுற்று ${turns.indexOf(item)+1} / ${drill.turns.size}"), color = gold, fontSize = 16.sp)
                    Text(item.instruction, Modifier.padding(top = 10.dp), color = cream, fontSize = 18.sp)
                    Text(item.prompt, Modifier.padding(vertical = 14.dp), color = cream,
                        fontFamily = bold, fontSize = 25.sp, lineHeight = 31.sp)
                    LinearProgressIndicator(progress = { (elapsed.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(), color = gold, trackColor = muted)
                    Text(if (take != null) uiLabel("Done") + " · " + stamp((elapsed / 100L).toInt()) else if (finished) uiLabel("Time’s up") else "${(total - elapsed + 999) / 1000} sec",
                        Modifier.padding(top = 10.dp), fontFamily = bold, color = cream, fontSize = 18.sp)
                }
            } else {
                PipCheckIn(drill.id, uiLabel("Drill complete"), drill.reflection, feedback, next)
            }
        }
    }
    if (turn != null && !running && elapsed == 0L && take == null) {
        QuickTake(turn.prompt, turn.seconds, drill.topic, line = turn.prompt.takeIf { drill.id in setOf("pace", "clarity") },
            onRound = { answer ->
                take = answer
                elapsed = (answer.duration * 100L).coerceAtMost(total)
            })
    } else TextButton({ if (turn == null) { run++; retry(); go(0) } else go(index) }, Modifier.fillMaxWidth(), enabled = elapsed > 0 || turn == null) {
        Text(if (turn == null) uiLabel("Next challenge") else uiLabel("Restart round"), fontSize = 16.sp)
    }
    val last = index == drill.turns.lastIndex
    val label = when {
        turn == null -> uiLabel("Practise with the coach")
        finished -> if (last) uiLabel("Finish drill") else uiLabel("Next round")
        running -> uiLabel("Pause")
        elapsed > 0 -> uiLabel("Resume")
        else -> uiLabel("Start round")
    }
    if(turn!=null && !running && elapsed==0L && take==null) {
        TextButton({running=true},Modifier.fillMaxWidth().heightIn(min=48.dp)){
            Text(tr("Timer only","सिर्फ़ टाइमर","फक्त टाइमर","டைமர் மட்டும்"),color=muted,fontSize=17.sp)
        }
    } else Action(label) {
        when {
            turn == null -> practise()
            finished -> {
                if(questions!=null)take?.let(learnAnswer)
                questions?.advance(turn.prompt, take, turns.getOrNull(index + 1))?.let { turns[index + 1] = it }
                if (last) completed()
                go(index + 1)
            }
            else -> running = !running
        }
    }
}

@Composable
internal fun ColumnScope.Reader(completed: () -> Unit, close: () -> Unit, excerpt:String="",
                                feedback: ((String, Boolean) -> Unit)? = null) {
    var script by remember { mutableStateOf(excerpt) }
    var undo by remember { mutableStateOf<String?>(null) }
    var writing by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val canWrite = remember(context) { excerpt.isBlank() && Gemma.ready(context) }
    var fontSize by remember { mutableIntStateOf(32) }
    var speed by remember { mutableIntStateOf(120) }
    var editing by remember { mutableStateOf(true) }
    var running by remember { mutableStateOf(false) }
    val progress = remember { mutableDoubleStateOf(0.0) }
    var timed by remember { mutableStateOf<TimedDraft?>(null) }
    var priorTiming by remember { mutableStateOf<TimedDraft?>(null) }
    if (writing) {
        ScriptWriter(speed, script.isNotBlank(), { writing = false }) { draft ->
            undo = script.takeIf { it.isNotBlank() }
            priorTiming = timed
            timed = draft
            script = draft.text
            writing = false
        }
        return
    }
    val words = remember(script) { wordCount(script) }
    val finished by remember { derivedStateOf { progress.doubleValue >= 1.0 } }
    fun reset(edit: Boolean) {
        progress.doubleValue = 0.0
        running = !edit
        editing = edit
    }
    val durationMs = timed?.let { it.seconds * 1000L } ?: cueMillis(words, speed)
    PrompterClock(running, durationMs, progress, { running = false }) {
        running = false
        completed()
    }
    val focus = LocalFocusManager.current
    val duration = readingTime(durationMs + 999)
    val title = if (excerpt.isBlank()) uiLabel("Teleprompter") else uiLabel("Rehearse this part")
    val bodyScroll = rememberScrollState()
    LaunchedEffect(editing, finished) { bodyScroll.scrollTo(0) }
    Column(Modifier.weight(1f).verticalScroll(bodyScroll)) {
        if (editing) {
            DrillTitle(title, reader)
            if (canWrite) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(18.dp))
                    .background(wash).clickable(role = Role.Button) { focus.clearFocus(); writing = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Penguin(Modifier.size(48.dp))
                    Text(uiLabel("Write with Pip"), Modifier.weight(1f).padding(start = 10.dp), fontFamily = bold,
                        color = if (night) gold else ink, fontSize = 18.sp)
                    Glyph("Go", Modifier.size(22.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(uiLabel("Your script"), Modifier.weight(1f), fontFamily = bold, fontSize = 20.sp)
                if (words == 0 && excerpt.isBlank()) {
                    TextButton(onClick = {
                        focus.clearFocus()
                        script = "Our campus bus leaves at six. By the time we finish our practicals, the last bus has already gone. Let’s try one later trip on lab days and count how many students use it."
                    }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text(uiLabel("Use a sample"), fontFamily = bold, fontSize = 16.sp)
                    }
                } else if (words > 0) {
                    Text("${if(words==1) "1 word" else "$words words"} · $duration", Modifier.heightIn(min=36.dp).padding(top=7.dp),
                        color = muted, fontSize = 16.sp)
                }
            }
            if (undo != null) TextButton({ script = undo.orEmpty(); timed = priorTiming; undo = null }) {
                Text(uiLabel("Undo replacement"), fontSize = 16.sp)
            }
            OutlinedTextField(script, { script = it.take(6000); timed = null; undo = null },
                Modifier.fillMaxWidth().padding(top = 5.dp).semantics { contentDescription = uiLabel("Your script") },
                placeholder = { Text(uiLabel("Paste or type your talk"), fontSize = 18.sp) },
                textStyle = LocalTextStyle.current.copy(fontSize = 18.sp, lineHeight = 25.sp),
                minLines = if (canWrite) 4 else 5, maxLines = 6, shape = RoundedCornerShape(19.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = wash, focusedContainerColor = wash,
                    unfocusedBorderColor = wash, focusedBorderColor = if (night) gold else ink))
            if (words > 0) {
                val opening = remember(script) { script.trim().split(Regex("\\s+")).take(40).joinToString(" ").take(300) }
                Spacer(Modifier.height(10.dp))
                QuickTake(opening, 30, "Pitch", line = opening,
                    title = tr("Practise the opening", "शुरुआत का अभ्यास करें", "सुरुवातीचा सराव करा", "தொடக்கத்தைப் பயிற்சி செய்யுங்கள்"))
            }
            Text(if (excerpt.isBlank()) uiLabel("Your script clears when you close this screen.")
                else uiLabel("Check the wording before you read it aloud."),
                Modifier.padding(top = 8.dp), color = muted, fontSize = 16.sp, lineHeight = 21.sp)
        } else if (!finished) {
            RollingScript(title, script, fontSize, durationMs, running, progress) { running = false }
        } else {
            if (feedback != null) {
                PipCheckIn(reader, uiLabel("End of script"), uiLabel("Was the scrolling pace comfortable?"), feedback)
            } else {
                Penguin(Modifier.size(106.dp))
                Text(uiLabel("End of script"), fontFamily = italic, fontSize = 38.sp)
            }
            TextButton(onClick = close) { Text(uiLabel("Done"), fontSize = 18.sp) }
        }
        if (editing || !finished) {
            Row(Modifier.fillMaxWidth().padding(top = if (editing) 16.dp else 2.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(uiLabel("Text size"), Modifier.weight(1f), fontFamily = bold, fontSize = 18.sp)
                for (delta in listOf(-4, 4)) {
                    if (delta > 0) Text("$fontSize", Modifier.padding(horizontal = 14.dp), fontFamily = bold, fontSize = 18.sp)
                    IconButton({ fontSize = (fontSize + delta).coerceIn(20, 48) }, enabled = fontSize + delta in 20..48,
                        modifier = Modifier.background(wash,CircleShape)
                            .semantics { contentDescription = if(delta < 0) "Smaller text" else "Larger text" }) {
                        Text(if(delta < 0) "−" else "+", fontSize = 24.sp)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(uiLabel("Speed"), Modifier.weight(1f), fontFamily = bold, fontSize = 18.sp)
                Text("${timed?.pace ?: speed} words per minute", color = muted, fontSize = 16.sp)
            }
            Slider(speed.toFloat(), { speed = it.toInt(); timed = null }, valueRange = 80f..180f, steps = 9,
                modifier = Modifier.semantics { contentDescription = "Reading speed in words per minute" },
                colors = SliderDefaults.colors(thumbColor = ink, activeTrackColor = gold, inactiveTrackColor = wash))
        }
    }
    if (!editing) TextButton({ reset(true) }, Modifier.fillMaxWidth()) { Text(uiLabel("Edit script"), fontSize = 16.sp) }
    val label = when {
        editing -> uiLabel("Start reading")
        finished -> uiLabel("Read again")
        running -> uiLabel("Pause")
        else -> uiLabel("Resume")
    }
    if (running || words == 0) Action(label, enabled = words > 0) { running = false }
    else MainButton(label, icon = "Play") {
        focus.clearFocus()
        if (editing || finished) reset(false) else running = true
    }
}

@Composable
private fun ColumnScope.Sparring(rotation: DrillRotation, completed: () -> Unit, feedback: (String, Boolean) -> Unit, learnAnswer:(Report)->Unit, openPanel:(Panel,Pressure,String)->Unit, practice: (String, String) -> Unit) {
    var panel by remember { mutableStateOf(Panel.Examiner) }
    var level by remember { mutableStateOf(Pressure.Real) }
    val drafts = remember { mutableStateMapOf<Panel, String>() }
    val draft = drafts[panel].orEmpty()
    var drill by remember { mutableStateOf<Drill?>(null) }
    var customRound by remember { mutableStateOf(false) }
    val installed=Gemma.ready(LocalContext.current)
    var liveOpening by remember { mutableStateOf<String?>(null) }
    liveOpening?.let { opening ->
        LivePanel(panel,level,opening,rotation,completed,{ liveOpening=null },learnAnswer=learnAnswer)
        return
    }
    val challenge=drill
    if(challenge!=null){
        Exercise(challenge, rotation, { rotation.finish("panel.${panel.name}"); completed() }, feedback,
            next = { rotation.panelRound(panel, level) },
            retry = { customRound = false; drill = rotation.panelRound(panel, level) },
            panel = panel, level = level, custom = customRound, learnAnswer=learnAnswer) { practice(challenge.topic, challenge.question) }
        return
    }
    val selected = remember(rotation, panel, level) { rotation.panelRound(panel, level) }.withOpening(draft)
    val focus = LocalFocusManager.current
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(uiLabel("Sparring"), Modifier.semantics { heading() }, fontFamily = bold, fontSize = 32.sp, letterSpacing = (-1).sp)
                Text(uiLabel("Choose a panel"), Modifier.padding(top = 4.dp), color = muted, fontSize = 17.sp)
            }
            Penguin(Modifier.size(76.dp), mode = level.ordinal, interactive = true)
        }
        SlidingChoices(Panel.entries.size, panel.ordinal, {
            focus.clearFocus()
            panel = Panel.entries[it]
        }, modifier = Modifier.padding(top = 6.dp), description = { uiLabel(Panel.entries[it].title) }) { index, active, _ ->
            PanelPortrait(Panel.entries[index], active, Modifier.height(62.dp).fillMaxWidth().padding(4.dp))
        }
        Crossfade(panel, animationSpec = tween(160), label = "Panel question") { person ->
            Column(Modifier.fillMaxWidth().padding(top = 13.dp, bottom = 12.dp)) {
                Text(uiLabel(person.title), color = if (night) gold else ink, fontFamily = bold, fontSize = 18.sp,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                val preview = if (person == panel) selected else remember(person, level) { rotation.panelRound(person, level) }
                Text(preview.turns.first().prompt, Modifier.padding(top = 4.dp), fontFamily = bold, fontSize = 20.sp,
                    lineHeight = 25.sp, letterSpacing = (-.4).sp, minLines = 3, maxLines = 4, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        Text(uiLabel("Pressure"), fontFamily = bold, fontSize = 19.sp)
        SlidingChoices(Pressure.entries.size, level.ordinal, {
            focus.clearFocus()
            level = Pressure.entries[it]
        }, modifier = Modifier.padding(top = 7.dp)) { index, _, color ->
            Text(uiLabel(Pressure.entries[index].title), fontFamily = bold, fontSize = 16.sp, color = color)
        }
        Text(when(level){
            Pressure.Easy -> uiLabel("Get a hint before a follow-up.")
            Pressure.Real -> uiLabel("Back up one point with evidence.")
            Pressure.Tough -> uiLabel("Defend a choice against an objection.")
        }, Modifier.padding(vertical = 10.dp).arrive(level, vertical = 4), color = muted, fontSize = 16.sp, lineHeight = 21.sp)
        key(panel) {
                OutlinedTextField(draft, { drafts[panel] = it.take(220) },
                    Modifier.fillMaxWidth().semantics { contentDescription = uiLabel("Custom question") },
                    placeholder = { Text(uiLabel("Ask your own question"), color = muted, fontSize = 17.sp) },
                    leadingIcon = { PencilMark() }, maxLines = 4,
                    trailingIcon = if (draft.isEmpty()) null else {{
                        IconButton({ drafts.remove(panel); focus.clearFocus() },
                            Modifier.semantics { contentDescription = uiLabel("Clear question") }) {
                            CrossMark(Modifier.size(18.dp))
                        }
                    }},
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    textStyle = LocalTextStyle.current.copy(fontSize = 17.sp, lineHeight = 22.sp),
                    shape = RoundedCornerShape(18.dp), colors = trainingFieldColors())
                Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp)) {
                    Text(if (draft.isBlank()) "Optional opening question" else "For your panel",
                        color = muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    if (draft.isNotEmpty()) Text("${draft.length}/220", color = muted, fontSize = 16.sp)
                }
        }
    }
    Spacer(Modifier.height(8.dp))
    val timed = tr("Timed drill","समयबद्ध अभ्यास","वेळेत सराव","நேரப் பயிற்சி")+"  ·  3 × ${level.seconds} "+tr("sec","सेकंड","सेकंद","விநாடி")
    val startTimed = { focus.clearFocus(); customRound = draft.isNotBlank(); drill = selected }
    val prompt = selected.turns.first().prompt
    MainButton(tr("Live interview","लाइव इंटरव्यू","थेट मुलाखत","நேரலை நேர்காணல்"),icon="Mic") {
        focus.clearFocus()
        liveOpening=prompt
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        TextButton(startTimed,Modifier.weight(1f).heightIn(min=50.dp)){
            Text(timed,fontFamily=bold,fontSize=16.sp,color=ink)
        }
        if (installed) TextButton({
            focus.clearFocus()
            if (draft.isBlank()) rotation.finish("panel.${panel.name}")
            openPanel(panel,level,prompt)
        },Modifier.heightIn(min=50.dp)){
            Text(tr("Type instead","लिखें","लिहा","தட்டச்சு"),fontSize=16.sp,color=muted)
        }
    }
}

@Composable
internal fun trainingFieldColors() = OutlinedTextFieldDefaults.colors(
    unfocusedContainerColor = wash, focusedContainerColor = wash, unfocusedBorderColor = wash,
    focusedBorderColor = if (night) gold else ink, cursorColor = if (night) gold else ink
)

@Composable
internal fun CrossMark(modifier: Modifier) {
    val tint = ink
    Canvas(modifier) {
        val inset = size.minDimension * .18f
        drawLine(tint, Offset(inset, inset), Offset(size.width-inset, size.height-inset), 2.2.dp.toPx(), StrokeCap.Round)
        drawLine(tint, Offset(size.width-inset, inset), Offset(inset, size.height-inset), 2.2.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun PencilMark() {
    val tint = if (night) gold else ink
    Canvas(Modifier.size(23.dp)) {
        rotate(43f) {
            val w = 6.dp.toPx()
            drawLine(tint, Offset(center.x, 7.dp.toPx()), Offset(center.x, 17.dp.toPx()), w)
            drawLine(tint, Offset(center.x, 2.dp.toPx()), Offset(center.x, 5.dp.toPx()), w)
            drawLine(tint, Offset(center.x, 18.dp.toPx()), Offset(center.x, 21.dp.toPx()), w * .5f)
        }
    }
}

@Composable
private fun ColumnScope.WordGame(rotation: DrillRotation, finish: (Int) -> Int) {
    var mode by remember { mutableStateOf("") }
    var picks by remember { mutableStateOf(emptyList<WordPick>()) }
    var firstScore by remember { mutableIntStateOf(-1) }
    var passing by remember { mutableStateOf(false) }
    val pair=mode=="Word duel"
    fun start(name:String) {
        mode=name
        picks = rotation.wordRound(name).shuffled()
    }
    if(mode.isEmpty()){
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.Center){
            DrillTitle(uiLabel("Word game"), "words", display = true)
            Text(uiLabel("Play five questions solo or take turns with a friend."), Modifier.padding(vertical=12.dp),
                color=muted,fontSize=18.sp,lineHeight=24.sp)
            (wordModes.keys+"Word duel").forEach{ name->
                Row(Modifier.fillMaxWidth().padding(vertical=5.dp).clip(RoundedCornerShape(17.dp))
                    .background(if(name=="Word duel")panelInk else wash).clickable{start(name)}
                    .padding(horizontal=16.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)) {
                        Text(uiLabel(name),fontFamily=bold,fontSize=20.sp,color=if(name=="Word duel")gold else ink)
                        Text(when(name) {
                            "Usage" -> uiLabel("Complete the sentence")
                            "Word stress" -> uiLabel("Pick the stressed syllable")
                            "Word meaning" -> uiLabel("Match a word to its meaning")
                            else -> uiLabel("Two players, four words each")
                        }, color=if(name=="Word duel")cream else muted, fontSize=16.sp,lineHeight=21.sp)
                    }
                    Glyph("Go",Modifier.size(22.dp),if(name=="Word duel")cream else ink)
                }
            }
        }
        return
    }
    var index by remember { mutableIntStateOf(0) }
    var answer by remember { mutableStateOf<String?>(null) }
    var points by remember { mutableIntStateOf(0) }
    var best by remember { mutableIntStateOf(0) }
    if(passing){
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).arrive(horizontal=20,vertical=0),verticalArrangement=Arrangement.Center){
            Penguin(Modifier.size(120.dp))
            Text(uiLabel("Pass the phone"),fontFamily=bold,fontSize=28.sp)
            Text("Player 2 gets four new questions. Scores stay hidden until the end.",fontSize=19.sp,lineHeight=25.sp)
        }
        Action("Player 2 is ready"){passing=false}
        return
    }
    val pick = picks.getOrNull(index)
    key(index) {
        WordRoundContent(pick, pair, index, points, firstScore, best, mode, answer) { word ->
            if (answer == null && pick != null) {
                answer = word
                if (word == pick.answer) points++
                if (index == picks.lastIndex) {
                    rotation.finishWords(mode)
                    if (!pair) best = finish(points)
                }
            }
        }
    }
    if (pick == null) Action(uiLabel("Play again")) {
        start(mode)
        firstScore=-1
        points = 0
        answer = null
        index = 0
    } else Action(if (index == picks.lastIndex) uiLabel("See score") else if(pair && index==3)uiLabel("Pass the phone") else uiLabel("Next word"), answer != null) {
        if(pair && index==3){firstScore=points;points=0;passing=true}
        answer = null
        index++
    }
}

@Composable private fun ColumnScope.WordRoundContent(
    pick:WordPick?, pair:Boolean, index:Int, points:Int, firstScore:Int, best:Int,
    mode:String, answer:String?, choose:(String)->Unit
) {
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
        .arrive(horizontal=if(pick==null)0 else 18,vertical=if(pick==null)14 else 0,
            startScale=if(pick==null).95f else 1f),
        verticalArrangement = if (pick == null) Arrangement.Center else Arrangement.Top) {
        if (pick == null) {
            Penguin(Modifier.size(120.dp),mode=2,interactive=true)
            if(pair){
                Text(when{firstScore>points->"Player 1 wins";points>firstScore->"Player 2 wins";else->"It’s a draw"},fontFamily=bold,fontSize=32.sp)
                Text("Player 1   $firstScore / 4     ·     Player 2   $points / 4",fontSize=18.sp)
            }else{
            Text("$points out of 5", fontFamily = italic, fontSize = 44.sp, lineHeight = 50.sp)
            Text("Best score on this phone · $best", fontSize = 18.sp)
            }
        } else {
            val words = remember(pick) { (pick.others + pick.answer).shuffled() }
            if(answer!=null){
                val sentence=pick.clue.replace("___",pick.answer)
                QuickTake(sentence,15,"Interview",line=sentence,title="Say the full sentence")
            }
            Column(Modifier.fillMaxWidth().background(panelInk, RoundedCornerShape(24.dp))
                .padding(horizontal=18.dp, vertical=16.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(if(pair)"Player ${1+index/4}   ·   Word ${index%4+1} of 4" else "$mode   ·   ${index + 1} of 5   ·   $points pts",
                        Modifier.weight(1f),color=gold,fontSize=17.sp,fontFamily=bold)
                    Sticker("words",Modifier.size(40.dp))
                }
                Text(pick.clue, Modifier.padding(top=8.dp,bottom=18.dp), fontFamily=bold, color=cream,
                    fontSize=24.sp,lineHeight=30.sp)
                RoundSteps(if(pair)index%4 else index, if(pair)4 else 5)
            }
            Spacer(Modifier.height(12.dp))
            words.forEach { word ->
                val colour = when {
                    answer == null -> wash
                    word == pick.answer -> leaf
                    word == answer -> orange
                    else -> wash
                }
                val tint by animateColorAsState(colour,tween(155),label="Word feedback")
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp))
                    .background(tint).clickable(enabled = answer == null) { choose(word) }
                    .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(word, Modifier.weight(1f), fontFamily = bold, fontSize = 19.sp, color=if(colour==wash)ink else charcoal)
                    if (answer != null && word == pick.answer) Glyph("Check", Modifier.size(22.dp).arrive(vertical=0,startScale=.55f),charcoal)
                }
            }
            AnimatedVisibility(answer != null) {
                Row(Modifier.fillMaxWidth().padding(vertical=12.dp)) {
                    Penguin(Modifier.size(58.dp),mode=if(answer==pick.answer)2 else 1)
                    Text((if (answer == pick.answer) "Correct. " else "Try “${pick.answer}”. ") + pick.tip,
                        Modifier.weight(1f).padding(start=10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        fontSize = 17.sp, lineHeight = 23.sp)
                }
            }
        }
    }

}
