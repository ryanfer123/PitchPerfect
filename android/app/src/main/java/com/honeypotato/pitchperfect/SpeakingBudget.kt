package com.honeypotato.pitchperfect

// All speech reports and meters use tenths of a second. Only completed
// answers spend time. TTS, model generation, retries and pauses cost nothing.
internal class SpeakingBudget(seconds:Int){
    val total=seconds.coerceIn(1,300)*10
    fun left(used:Int)=(total-used).coerceIn(0,total)
    // Avoid asking another question for a few seconds. An answer in flight
    // can always finish within its normal turn, even after the clock hits zero.
    fun canAskAgain(used:Int)=left(used)>=50
}
