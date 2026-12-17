package com.honeypotato.pitchperfect

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.random.Random

internal enum class ScriptStyle(val title: String, val brief: String) {
    Talk("Talk", "Open with a concrete question. Explain one idea with an everyday example. End with a takeaway."),
    Pitch("Pitch", "Start with the listener's problem. Show a practical solution and finish with one specific ask."),
    Story("Story", "Tell a short illustrative story with a setting, a setback, a turning point and a clear ending.")
}

internal fun scriptPrompt(topic: String, style: ScriptStyle, seconds: Int, wpm: Int): String {
    require(topic.isNotBlank() && seconds in listOf(30, 60, 90) && wpm in 80..180)
    return """
        Write a spoken ${style.title.lowercase()} for a student to read aloud in India.
        Use the supplied topic as the subject. Write ${wpm * seconds / 60} words in natural conversational English.
        Use about ${(wpm * seconds / 60 + 8) / 9} short, complete sentences. Include specific details about the topic.
        ${style.brief} Use short sentences. Avoid invented statistics, credentials or claims about the speaker.
        Return only the words to speak. No preface, title, stage directions, markdown, lists or sign-off.
        Topic follows on the next line.
        ${topic.trim().take(300)}
    """.trimIndent()
}

internal fun cleanScript(raw: String): String = raw.trim()
    .removeSurrounding("\"").removeSurrounding("“", "”")
    .replace("**", "").replace(Regex("(?m)^#{1,6} +"), "").trim()

private val writerFont = FontFamily(Font(R.font.dm))

@Composable
internal fun ColumnScope.ScriptWriter(
    speed: Int, replacing: Boolean, back: () -> Unit, apply: (TimedDraft) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var topic by remember { mutableStateOf("") }
    var style by remember { mutableStateOf(ScriptStyle.Talk) }
    var length by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf("") }
    var fitted by remember { mutableStateOf<TimedDraft?>(null) }
    var fitting by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    val busy = job != null
    var showPrompt by remember { mutableStateOf(true) }
    val preview = !showPrompt && draft.isNotEmpty() && !busy
    val scroll = rememberScrollState()
    fun generate() {
        if (busy || topic.isBlank()) return
        focus.clearFocus()
        failure = ""
        fitting = false
        val old = draft
        draft = ""
        job = scope.launch {
            val model = Gemma(context)
            try {
                val result = withTimeout(120_000) {
                    composeTimedDraft(topic, style, (length + 1) * 30, speed) { prompt, pass ->
                        fitting = pass > 0
                        model.script(prompt, Random.nextInt(1, 100000)) { partial ->
                            if (pass == 0) draft = cleanScript(partial)
                        }.text
                    }
                }
                fitted = result
                draft = result.text
                showPrompt = false
            } catch (e: Exception) {
                draft = old
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                failure = "Pip couldn’t finish this draft. Try again or edit your script."
            } finally {
                try { model.release() } finally { job = null }
            }
        }
    }

    LaunchedEffect(preview) { scroll.scrollTo(0) }
    BackHandler { if (preview) showPrompt = true else back() }
    Column(Modifier.weight(1f).verticalScroll(scroll)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Write with Pip", Modifier.weight(1f).semantics { heading() }, fontFamily = writerFont,
                fontSize = 29.sp, letterSpacing = (-.8).sp)
            Penguin(Modifier.size(70.dp), look=PipLook.Reader, talking = busy)
        }
        if (!preview) {
            OutlinedTextField(topic, {
                topic = it.take(300)
                draft = ""
                failure = ""
            }, Modifier.fillMaxWidth().semantics { contentDescription = "Script topic" },
                enabled = !busy, minLines = 2, maxLines = 4,
                placeholder = { Text("What do you want to speak about?", fontSize = 18.sp, color = muted) },
                textStyle = LocalTextStyle.current.copy(fontSize = 18.sp, lineHeight = 24.sp),
                shape = RoundedCornerShape(18.dp), colors = trainingFieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }))
            Text("Style", Modifier.padding(top = 14.dp, bottom = 6.dp), fontFamily = writerFont, fontSize = 18.sp)
            SlidingChoices(3, style.ordinal, {
                focus.clearFocus()
                if (it != style.ordinal) { style = ScriptStyle.entries[it]; draft = "" }
            }, enabled = !busy) { i, _, tint ->
                Text(ScriptStyle.entries[i].title, color = tint, fontSize = 17.sp, fontFamily = writerFont)
            }
            Text("Target length", Modifier.padding(top = 14.dp, bottom = 6.dp), fontFamily = writerFont, fontSize = 18.sp)
            SlidingChoices(3, length, {
                focus.clearFocus()
                if (length != it) { length = it; draft = "" }
            }, enabled = !busy) { i, _, tint ->
                Text(listOf("30 sec", "1 min", "90 sec")[i], color = tint, fontSize = 17.sp, fontFamily = writerFont)
            }
        } else {
            val result = requireNotNull(fitted)
            Row(Modifier.fillMaxWidth().background(wash, RoundedCornerShape(16.dp))
                .padding(start = 14.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${result.count} words · ${result.seconds} sec", Modifier.weight(1f),
                    fontSize = 16.sp, color = ink)
                TextButton({ showPrompt = true }) { Text("Edit topic", fontSize = 16.sp) }
            }
        }
        if (failure.isNotEmpty()) Text(failure, Modifier.padding(top = 12.dp), fontSize = 17.sp)
        if (busy || draft.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (busy && fitting) "Fitting the time…" else if (busy) "Pip is writing…" else "Your draft", Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    fontFamily = writerFont, fontSize = 19.sp)
                if (busy) CircularProgressIndicator(Modifier.size(21.dp), strokeWidth = 2.dp, color = ink)
                else TextButton(onClick = { generate() }) { Text("Try again", fontSize = 16.sp) }
            }
            Text(draft, Modifier.padding(top = 4.dp, bottom = 12.dp), fontSize = 19.sp, lineHeight = 28.sp)
        } else {
            Text("Aim for about ${speed * (length + 1) / 2} words at your reading speed.",
                Modifier.padding(top = 16.dp), color = muted, fontSize = 17.sp)
        }
    }
    TextButton(back, Modifier.fillMaxWidth()) { Text("Back to script", fontSize = 17.sp) }
    when {
        busy -> MainButton("Stop writing", icon = "Stop") { job?.cancel() }
        preview -> MainButton(if (replacing) "Replace script" else "Use draft", icon = "Check") { apply(requireNotNull(fitted)) }
        else -> Button(onClick = { generate() }, enabled = topic.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = charcoal)) {
            Text("Generate script", fontSize = 18.sp, fontFamily = writerFont)
        }
    }
}
