package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class PipTipTest {
    private val take=Report("Interview",300,70,listOf(Moment(81,"Long pause","")),true)
    @Test fun tiedToMeasuredCue(){
        assertTrue(reviewTip(take)!!.question.contains("00:08"))
        assertTrue(reviewTip(take.copy(words=100))!!.label.contains("pace"))
        assertTrue(reviewTip(take.copy(events=listOf(Moment(90,"Possible filler · um",""))))!!.label.contains("fillers"))
        assertNull(reviewTip(take.copy(events=emptyList())))
        assertNull(reviewTip(take.copy(voice=false)))
        assertNull(reviewTip(take.copy(words=0)))
    }
    @Test fun onlyHintsOnMeasuredPosture(){
        val pose=take.copy(events=listOf(Moment(2,"Check your posture","")))
        assertNull(reviewTip(pose))
        assertTrue(reviewTip(pose.copy(postureObserved=true))!!.label.contains("posture"))
    }
    @Test fun doesNotNagOnReturnOrRepeatExample(){
        val day=86400000L
        assertTrue(canShowTip(day,0,0,1,true))
        assertFalse(canShowTip(day,1,1,2,true))
        assertFalse(canShowTip(day,1,1,1,false))
        assertFalse(canShowTip(day,day-100,1,2,false))
        assertTrue(canShowTip(day,1,1,2,false))
        assertFalse(canShowTip(day,0,0,0,false))
    }
}
