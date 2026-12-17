package com.honeypotato.pitchperfect

import kotlin.math.*

// Only frame energies survive the audio callback. No PCM or device identifiers on disk.
internal enum class SoundCheck { MUTED, CLIPPING, LOW, NOISY, CLEAR }
internal data class RoomResult(val state:SoundCheck,val floor:Double,val speech:Double) {
    val marginDb get()=(20*log10(speech.coerceAtLeast(1.0)/floor.coerceAtLeast(1.0))).roundToInt()
}
internal class RoomSample {
    private val levels=ArrayList<Double>(50)
    private var overloaded=0
    val ticks get()=levels.size
    fun accept(pcm:ShortArray):Meter {
        require(pcm.size==1600 && ticks<50)
        levels.add(sqrt(pcm.sumOf{it.toDouble()*it}/pcm.size))
        if(pcm.count{abs(it.toInt())>=32760}>=8)overloaded++
        val trace=levels.map{sqrt(it/6000).toFloat().coerceIn(0f,1f)}
        return Meter(ticks,trace.last(),"",0,trace=trace)
    }
    fun finish():RoomResult {
        check(ticks==50)
        // Skip device gain settling, the transition cue and isolated peaks.
        val floor=levels.subList(4,19).sorted()[10]
        val voice=levels.subList(23,50).sorted()[20]
        val state=when{
            levels.max()<=1 -> SoundCheck.MUTED
            overloaded>=2 -> SoundCheck.CLIPPING
            voice<170 -> SoundCheck.LOW
            voice<floor*4 || floor>550 -> SoundCheck.NOISY
            else->SoundCheck.CLEAR
        }
        return RoomResult(state,floor,voice)
    }
}

internal object RoomCalibration {
    private data class Entry(val input:MicRoute,val time:Long,val floor:Double)
    @Volatile private var latest:Entry?=null
    fun clear(){ latest=null }
    fun save(input:MicRoute?,result:RoomResult,now:Long){
        latest=if(input!=null && result.state==SoundCheck.CLEAR)
            Entry(input,now,result.floor.coerceIn(20.0,550.0)) else null
    }
    fun floor(input:MicRoute?,now:Long)=latest?.takeIf{
        it.input==input && now-it.time in 0L..599999L
    }?.floor
}

// Hold the previous suggestion near the boundary as auto-brightness settles.
internal fun needsMoreLight(lux:Float,previous:Boolean?):Boolean?=when{
    !lux.isFinite() || lux<0 -> previous
    lux<40f -> true
    lux>=65f -> false
    else -> previous ?: (lux<50f)
}
