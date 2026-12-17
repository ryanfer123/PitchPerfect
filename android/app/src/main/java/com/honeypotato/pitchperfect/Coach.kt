package com.honeypotato.pitchperfect

import kotlin.math.abs
import kotlin.math.roundToInt

data class Moment(val at:Int, val label:String, val tip:String)
data class Report(val topic:String, val duration:Int, val words:Int, val events:List<Moment>, val voice:Boolean, val levels:List<Float> = emptyList(), val question:String="", val limit:Int=900, val target:Int=175, val date:Long=0L, val transcript:String="", val wordStarts:List<Int> = emptyList(), val voiceFade:Boolean?=null, val postureObserved:Boolean=false) {
    val pace get() = if(duration>=50 && words>0) (words*600.0/duration).roundToInt() else null
}
fun stamp(t:Int) = "%02d:%02d".format(t/600,t/10%60)

// Times are tenths of a second, measured in captured samples, not UI frames.
class Coach(val topic:String, private val target:Int=175, ignored:Set<String> = emptySet()) {
    private val wordCues=WordCues(ignored)
    private val events=mutableListOf<Moment>()
    var ticks=0; private set
    var pauses=0; private set
    var fillers=0; private set
    private var quiet=0
    private var sound=0
    private var started=false
    private var lastCue=-100
    private var lastFast=-150
    private val starts=mutableListOf<Int>()
    private val spoken=StringBuilder()
    private var words=0
    private val trend=VoiceTrend()
    private var noise=100.0
    internal fun startNoise(floor:Double?){
        if(ticks==0 && floor!=null)noise=floor.coerceIn(20.0,550.0)
    }
    var message="Start when you’re ready"; private set
    private fun add(e:Moment) {
        events.add(e)
        if(e.label=="Long pause") pauses++
        if(e.label.startsWith("Possible filler")) fillers++
        if(ticks-lastCue>=45 && ticks-e.at<40) {
            message=e.label
            lastCue=ticks
        }
    }
    fun frame(rms:Double, partial:Int=0, posture:Boolean=false, visual:Moment?=null) {
        ticks++
        trend.frame(rms,noise)
        if(rms>maxOf(170.0,noise*3)) {
            sound++
            quiet=0
            if(sound>=3) started=true
        } else {
            sound=0
            noise=(noise*.97+.03*rms).coerceIn(20.0,550.0)
            if(started && ++quiet==25)
                add(Moment(ticks-25,"Long pause","Connect the two ideas with a short transition. Try “That matters because…”"))
        }
        if(visual!=null) add(visual.copy(at=ticks))
        if(posture) add(Moment(ticks,"Check your posture","Return to your starting position and repeat the line with relaxed shoulders."))
        if(ticks>=100 && ticks-lastFast>=150 && (words+partial)*600>target*ticks) {
            lastFast=ticks
            add(Moment(ticks,"Slow down a little","Finish one thought. Take a breath before you give the result."))
        }
        if(ticks-lastCue>45) message=when {
            !started -> "Start when you’re ready"
            quiet>=25 -> "Continue when ready"
            else -> "One idea at a time"
        }
    }
    fun word(token:String,at:Int,end:Int=at,confidence:Double=1.0){
        if(token.isBlank()) return
        words++
        starts.add(at)
        if(spoken.length<4000){
            if(spoken.isNotEmpty()) spoken.append(" ")
            spoken.append(token.trim())
        }
        wordCues.accept(token,at,end,confidence).forEach{add(it.copy(at=it.at.coerceIn(0,ticks)))}
    }
    fun report()=Report(topic,ticks,words,events.sortedBy{it.at},started,transcript=spoken.toString(),wordStarts=starts.toList(),voiceFade=trend.fade(starts))
}

// Use shoulder width as a scale reference. Reset the hold on lost landmarks.
class Posture {
    private val samples=mutableListOf<Double>()
    private var since:Long?=null
    private var alerted=false
    var status="Show both shoulders"; private set
    fun observe(ratio:Double?,now:Long):Boolean {
        if(ratio==null){
            since=null
            status="Show both shoulders"
            return false
        }
        if(samples.size<15){
            samples+=ratio
            status="Sit comfortably · calibrating"
            return false
        }
        status="Posture on"
        if(abs(ratio-samples.average())<0.18) {
            since=null
            alerted=false
        } else {
            val start=since?:now
            since=start
            if(!alerted && now-start>=1800){
                alerted=true
                return true
            }
        }
        return false
    }
}
