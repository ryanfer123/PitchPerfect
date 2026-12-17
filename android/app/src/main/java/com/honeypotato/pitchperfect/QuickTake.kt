package com.honeypotato.pitchperfect

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*

// A take never enters history or sync. The user can explicitly copy the words to a draft.
internal fun quickTakeTip(result: Report, story: Story? = null, line: String? = null): String {
    if (!result.voice || result.transcript.isBlank()) return "I didn’t catch that. Move closer or try somewhere quieter."
    if (story != null) {
        val remaining = story.keys - story.matches(result.transcript).toSet()
        return if (remaining.isEmpty()) "I heard all three words. Try telling the story in one sentence."
        else "I missed ${remaining.joinToString(", ")}. Try those words again or correct the draft."
    }
    if (line != null) {
        val tokens = Regex("[a-z]+")
        val heard = tokens.findAll(result.transcript.lowercase()).map { it.value }.toSet()
        val missed = tokens.findAll(line.lowercase()).map { it.value }.firstOrNull { it.length >= 4 && it !in heard }
        if (missed != null) return "I didn’t pick up “$missed”. Check the transcript and repeat the phrase slowly."
    }
    if (result.voiceFade == true) return "Keep the last few words as clear as the first."
    result.events.firstOrNull { it.tip.isNotBlank() }?.let { return it.tip }
    return if (result.words < 4) "Try one complete thought this time."
    else "Try it again without looking. Leave one breath between ideas."
}

internal fun appendTake(draft: String, transcript: String): String? {
    val addition = transcript.trim()
    if (addition.isEmpty()) return null
    return listOf(draft.trimEnd(), addition).filter { it.isNotBlank() }
        .joinToString(" ").takeIf { it.length <= 650 }
}

@Composable internal fun QuickTake(
    prompt: String, seconds: Int, topic: String,
    story: Story? = null, line: String? = null,
    draft: String = "", onDraft: ((String) -> Unit)? = null,
    onRound: ((Report) -> Unit)? = null,
    title: String = tr("Practise aloud", "बोलकर अभ्यास करें", "बोलून सराव करा", "பேசிப் பழகுங்கள்")
) {
    var open by remember(prompt) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    MainButton(title,icon="Mic") { focus.clearFocus(); open=true }
    if (!open) return

    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var active by remember { mutableStateOf<Rehearsal?>(null) }
    var work by remember { mutableStateOf<Job?>(null) }
    var meter by remember { mutableStateOf<Meter?>(null) }
    var result by remember { mutableStateOf<Report?>(null) }
    var error by remember { mutableStateOf("") }
    var denied by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    fun cancel() {
        work?.cancel()
        active?.stopped = true
        active = null
        work = null
        meter = null
    }
    fun close() { cancel(); open = false }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) cancel()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); cancel() }
    }
    fun start() {
        if (work != null || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        result = null
        error = ""
        finishing = false
        denied = false
        meter = null
        work = scope.launch {
            try {
                val model = withContext(Dispatchers.IO) { Speech.load(context.applicationContext) }
                result = withContext(Dispatchers.IO) {
                    Rehearsal(model, topic, prompt, seconds * 10).use { run ->
                        // Register on main before opening the mic so cancellation during
                        // model loading or screen dismissal cannot start a late take.
                        withContext(Dispatchers.Main.immediate) { ensureActive(); active = run }
                        ensureActive()
                        run.record { frame -> if (isActive) meter = frame }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                denied = true
            } catch (_: Exception) {
                error = "Couldn’t start the voice check. Close other recording apps and try again."
            } finally {
                if (isActive) { active = null; work = null }
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else denied = true
    }
    val mic = Manifest.permission.RECORD_AUDIO
    val take = result
    val usable = take != null && take.voice && take.transcript.isNotBlank()
    PitchDialog(title, ::close) {
        Text(prompt, fontSize = 19.sp, lineHeight = 25.sp, color = ink)
        Spacer(Modifier.height(12.dp))
        if (work != null) {
            val live = meter
            val status = when {
                finishing -> "Checking your words…"
                live == null -> "Getting ready…"
                else -> "Listening"
            }
            Column(Modifier.fillMaxWidth().background(panelInk, RoundedCornerShape(18.dp)).padding(16.dp)) {
                Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = gold, fontSize = 18.sp)
                if (live != null) {
                    VoiceRibbon(live, Modifier.fillMaxWidth().height(58.dp))
                    Text("${stamp(live.tick)} / ${stamp(seconds * 10)}", color = cream, fontSize = 17.sp)
                }
            }
            if (live != null && !finishing) DialogAction(tr("Finish answer", "उत्तर समाप्त करें", "उत्तर पूर्ण करा", "பதிலை முடிக்கவும்")) {
                finishing = true
                active?.stopped = true
            }
        } else {
            if (denied) {
                Text("Allow microphone access to practise aloud. You can still use the exercise without it.",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = muted, fontSize = 16.sp)
                TextButton({
                    runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }
                }) { Text(uiLabel("Settings"), fontSize = 17.sp) }
            } else if (error.isNotEmpty()) {
                Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, fontSize = 17.sp, color = ink)
            } else if (take != null) {
                if (usable) {
                    val pace = take.pace?.let { " · $it words/min" }.orEmpty()
                    Text("What Pip heard · ${stamp(take.duration)}$pace", fontSize = 16.sp, color = muted)
                    Text(take.transcript, Modifier.fillMaxWidth().background(wash, RoundedCornerShape(16.dp)).padding(13.dp),
                        color = ink, fontSize = 18.sp, lineHeight = 24.sp)
                }
                Text(quickTakeTip(take, story, line), Modifier.padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    fontSize = 17.sp, lineHeight = 23.sp, color = ink)
                if (usable && onDraft != null) {
                    val merged = appendTake(draft, take.transcript)
                    if (merged == null) Text("The draft would exceed 650 characters. Try a shorter take.", color = muted, fontSize = 16.sp)
                    else DialogAction(tr("Add to draft", "ड्राफ़्ट में जोड़ें", "मसुद्यात जोडा", "வரைவில் சேர்க்கவும்")) {
                        onDraft(merged); close()
                    }
                }
                if (usable && onRound != null) DialogAction(uiLabel("Done")) { onRound(take); close() }
            } else Text("Up to $seconds seconds in English. Audio stays on this phone and isn’t saved.",
                color = muted, fontSize = 16.sp, lineHeight = 22.sp)
            fun request() {
                if (context.checkSelfPermission(mic) == PackageManager.PERMISSION_GRANTED) start()
                else permission.launch(mic)
            }
            if (take == null) DialogAction(tr("Start speaking", "बोलना शुरू करें", "बोलायला सुरुवात करा", "பேசத் தொடங்குங்கள்"), action = ::request)
            else TextButton(::request, Modifier.fillMaxWidth()) { Text(uiLabel("Retry"), fontSize = 17.sp, color = ink) }
        }
        TextButton(::close, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(uiLabel(if (work != null) "Cancel" else "Close"), fontSize = 17.sp, color = ink)
        }
    }
}
