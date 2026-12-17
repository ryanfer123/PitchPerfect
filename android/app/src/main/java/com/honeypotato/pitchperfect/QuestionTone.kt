package com.honeypotato.pitchperfect

// These are choices for Pip's next turn, never grades for the speaker.
internal enum class QuestionTone(val direction:String, val rate:Float) {
    Guide("Be patient. Ask for one small, concrete detail in a short sentence.",.87f),
    Explore("Be curious. Probe one missing detail in the answer.",.94f),
    Stretch("Be respectful. Test one claim with a realistic counterexample.",.97f)
}

internal data class Delivery(val pace:Int, val pauses:Int, val repairs:Int, val fading:Boolean, val gapCount:Int=0) {
    companion object {
        fun from(r:Report):Delivery? {
            if(!r.voice || r.duration<70 || r.words<6)return null
            // Count only gaps followed by more speech. Saved summaries have no word timestamps.
            val pauses=r.events.count{it.label=="Long pause" &&
                (r.wordStarts.isEmpty() || r.wordStarts.last()>it.at+24)}
            val repairs=r.events.count{it.habitWord()!=null}
            return Delivery(r.pace?:return null,pauses*600/r.duration,repairs*600/r.duration,r.voiceFade==true,pauses)
        }
    }
}

// Store a short rolling baseline in the same per-profile namespace as drill progress.
// Only rates survive, with separate windows for each language and practice mode.
internal class DeliveryWindow(initial:List<Delivery> = emptyList(),
    private val save:(List<Delivery>)->Unit = {}) {
    private var recent=initial.take(8)
    fun samples()=recent
    fun add(d:Delivery?) {
        if(d==null)return
        recent=(listOf(d.copy(fading=false,gapCount=0))+recent).take(8)
        save(recent)
    }
}

private val stuck=Regex("""(?iu)\b(i (?:really )?(?:don['’]?t know|am stuck|can['’]?t remember)|no idea|give me a hint|pata nahi|samajh nahi)\b|पता नहीं|माहित नाही|தெரியவில்லை""")
private val tentative=Regex("""(?iu)\b(maybe|not sure|probably|i guess|perhaps|might|shayad)\b|शायद|कदाचित|ஒருவேளை""")
private val restart=Regex("""(?iu)\b(i|we|the|my|our|but|so|actually|matlab|um|uh)\s+\1\b|\bi mean\b|मतलब मतलब|म्हणजे म्हणजे|நான் நான்""")
private val reason=Regex("""(?iu)\b(because|therefore|instead|compared|whereas|so that|as a result|from .{1,40} to|kyunki)\b|क्योंकि|इसलिए|कारण|म्हणून|ஏனெனில்|அதனால்""")
private val evidence=Regex("""(?iu)\p{Nd}|%|₹|\b(measured|surveyed|tested|observed|verified|reduced|increased|saved|twice|half|doubled|fewer)\b|मापा|चाचणी|तपासले|சோதனை""")

internal fun questionTone(answer:String, now:Delivery?=null, baseline:List<Delivery> = emptyList(),
    pressure:Pressure=Pressure.Real, previous:QuestionTone?=null):QuestionTone {
    if(pressure==Pressure.Easy)return QuestionTone.Guide
    val words=answer.trim().split(Regex("\\s+")).size
    val justified=reason.containsMatchIn(answer) && evidence.containsMatchIn(answer) && words>=8
    if(words<=10 && stuck.containsMatchIn(answer))return QuestionTone.Guide
    fun typical(read:(Delivery)->Int):Int? {
        val values=baseline.take(8).map(read).sorted()
        return if(values.size<3)null else values[values.size/2]
    }
    val regular=typical{it.pace}
    val shifted=now!=null && regular!=null && kotlin.math.abs(now.pace-regular)>maxOf(25.0,regular*.25)
    val gaps=now!=null && now.pauses>(typical{it.pauses}?:0)+2
    val repairs=now!=null && now.repairs>(typical{it.repairs}?:0)+3
    // A repeated word may trigger both the recogniser and the text rule. Count it once.
    val repair=repairs || restart.containsMatchIn(answer)
    val unsure=tentative.containsMatchIn(answer)
    // One pause can itself slow the measured pace. Do not count it twice.
    val independentShift=shifted && !(gaps && now.gapCount==1)
    val cues=listOf(independentShift,gaps,repair,now?.fading==true,unsure).count{it}
    return when {
        cues>=2 && (gaps || repair || unsure) -> QuestionTone.Guide
        previous==QuestionTone.Guide -> QuestionTone.Explore
        !unsure && (justified || pressure==Pressure.Tough) -> QuestionTone.Stretch
        else -> QuestionTone.Explore
    }
}
