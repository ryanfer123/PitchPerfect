package com.honeypotato.pitchperfect

import kotlin.math.abs

/** 100 ms audio frames. These prompts are transient and never affect XP or a report. */
enum class VoiceSignal { None, Clipping, Soft, Fading, Silent, Rushing }

internal class VoiceDynamics(private val target:Int){
    private var tick=0
    private var clipped=0
    private var lastSound=0
    private val wordHistory=IntArray(61)
    private val levels=DoubleArray(90)
    private var signal=VoiceSignal.None
    private var until=0
    private var next=0
    private var rushed=0
    fun observe(pcm:ShortArray,rms:Double,words:Int):VoiceSignal{
        val index=tick++%levels.size
        levels[index]=rms
        if(rms>=125)lastSound=tick
        val slot=tick%wordHistory.size
        val delta=words-wordHistory[slot]
        wordHistory[slot]=words
        if(tick>61 && delta*600>61*(target+10))rushed++ else rushed=0
        clipped=if(rms>1800 && pcm.count{abs(it.toInt())>=32760}>=8)clipped+1 else maxOf(0,clipped-1)
        if(tick<until && !(signal==VoiceSignal.Silent && rms>180))return signal
        if(tick<next || tick%5!=0)return VoiceSignal.None
        fun typical(from:Int,end:Int):Double?{
            val voiced=(from until end).map{levels[(index-it+levels.size)%levels.size]}.filter{it>80}.sorted()
            if(voiced.size<(end-from)*.45)return null
            return voiced[voiced.size/2]
        }
        val recent=typical(0,25)
        val previous=if(tick>=90)typical(35,90) else null
        signal=when{
            clipped>=3->VoiceSignal.Clipping
            tick>=45 && words==0 && tick-lastSound>=40->VoiceSignal.Silent
            rushed>=10->VoiceSignal.Rushing
            words>=4 && tick>=40 && recent!=null && recent<235->VoiceSignal.Soft
            words>=10 && recent!=null && previous!=null && recent<previous*.43 && recent<1200->VoiceSignal.Fading
            else->VoiceSignal.None
        }
        if(signal!=VoiceSignal.None){until=tick+32;next=tick+95}
        return signal
    }
}
