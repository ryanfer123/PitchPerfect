package com.honeypotato.pitchperfect

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.*

// The same engine handles next-question taps and the voice sheet. Release it
// when Practice leaves the screen, including when the app is backgrounded.
@Composable internal fun rememberPracticeModel(owner:String,enableAudio:Boolean=true):Gemma? {
    val app=LocalContext.current.applicationContext
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val model=remember(owner,app,enableAudio){if(Gemma.ready(app))Gemma(app,enableAudio=enableAudio) else null}
    LaunchedEffect(model,lifecycle){
        if(model!=null)lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
            try{awaitCancellation()}finally{model.release()}
        }
    }
    return model
}

internal val guidedLabel get()=tr("Guided question","निर्देशित सवाल","मार्गदर्शित प्रश्न","வழிகாட்டும் கேள்வி")
internal val preparingLabel get()=tr("Pip is preparing a question…","Pip सवाल बना रहा है…","Pip प्रश्न तयार करत आहे…","Pip கேள்வியை உருவாக்குகிறது…")
internal data class PracticeQuestion(val text:String,val guided:Boolean)

// Keep topics on this activity only. Restarting, signing out or forgetting learning clears them.
internal class PracticeSubjects {
    private val chosen=mutableStateMapOf<Pair<String,String>,String>()
    operator fun get(owner:String,mode:String)=chosen[owner to mode].orEmpty()
    fun select(owner:String,mode:String,raw:String){
        val subject=cleanPracticeSubject(raw)
        if(subject.isEmpty())chosen.remove(owner to mode) else chosen[owner to mode]=subject
    }
    fun clear()=chosen.clear()
}

internal fun cleanPracticeSubject(raw:String)=raw.replace(Regex("""[<>\s]+""")," ")
    .trim().take(110).trim().takeIf{it.any(Char::isLetterOrDigit)}.orEmpty()

internal fun openingRequest(mode:String,plan:OpeningPlan?,goal:Focus,recent:List<String>,seconds:Int,subject:String):InterviewRequest {
    val selected=cleanPracticeSubject(subject)
    require(selected.isNotBlank())
    return InterviewRequest(
        person=roleFor(mode),subject=selected,
        focus=buildString {
            append("Short spoken question for a ").append(seconds).append(" second answer.")
            if(goal!=Focus.Auto)append(" Speaking goal: ").append(goal.title).append(".")
        },
        history=recent.takeLast(5),tone=plan?.tone?:QuestionTone.Explore,index=recent.size+1
    )
}

// Used only when a model question is unavailable. Keep the chosen topic audible too.
internal fun subjectOpening(mode:String,subject:String,trail:QuestionTrail):String {
    require(subject.isNotBlank())
    val options=when(mode){
        "Interview"->listOf("Where have you applied $subject in your work?",
            "How would you explain $subject to a new teammate?",
            "What challenge would you expect when working on $subject?",
            "Which skill matters most for $subject?")
        "Pitch"->listOf("Who would benefit most from your idea about $subject?",
            "What problem would you solve first in $subject?",
            "How would you test your idea for $subject?",
            "What evidence would convince someone to invest in $subject?")
        else->listOf("How would you explain $subject using a real example?",
            "What is a common misconception about $subject?",
            "Where would you apply $subject in practice?",
            "Which part of $subject is hardest to get right?")
    }
    return trail.choose(listOf(guidedSubject(roleFor(mode),subject))+options)
}

internal fun guidedForSubject(subject:String,question:String):String {
    if(subject.isBlank() || question.contains(subject,ignoreCase=true))return question
    return "$subject · $question"
}

// A rejected or unavailable model turn is visibly marked. Never pass one
// of the guided questions into the model as its proposed next question.
internal suspend fun practiceQuestion(
    request:InterviewRequest,
    trail:QuestionTrail,
    guided:()->String,
    generate:suspend (InterviewRequest)->String?
):PracticeQuestion {
    val generated=try{
        withTimeoutOrNull(25000){
            val first=generate(request) ?: return@withTimeoutOrNull null
            if(first.isNotBlank() && !trail.repeated(first,request.current))return@withTimeoutOrNull first
            val retry=request.copy(history=(request.history+first).takeLast(6),
                focus=request.focus+" Ask about a different aspect.",index=request.index+1)
            generate(retry)?.takeIf{it.isNotBlank() && !trail.repeated(it,request.current)}
        }
    }catch(e:CancellationException){throw e}
    catch(_:Exception){null}
    currentCoroutineContext().ensureActive()
    return if(generated!=null)PracticeQuestion(generated,false) else PracticeQuestion(guided(),true)
}
