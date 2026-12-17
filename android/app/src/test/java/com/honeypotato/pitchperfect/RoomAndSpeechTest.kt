package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class RoomAndSpeechTest {
    private fun check(quiet:Int,voice:Int):RoomResult {
        val sample=RoomSample()
        repeat(50){i->sample.accept(ShortArray(1600){(if(i<20)quiet else voice).toShort()})}
        return sample.finish()
    }
    @Test fun testRoomConditions(){
        assertEquals(SoundCheck.MUTED,check(0,0).state)
        assertEquals(SoundCheck.LOW,check(10,120).state)
        assertEquals(SoundCheck.NOISY,check(500,900).state)
        assertEquals(SoundCheck.CLIPPING,check(20,-32768).state)
        assertEquals(SoundCheck.CLEAR,check(70,1200).state)
    }
    @Test fun ignoreSettlingAndTransientPeaks(){
        val sample=RoomSample()
        repeat(50){i->sample.accept(ShortArray(1600){if(i<3 || i==34)9000 else 20})}
        assertEquals(SoundCheck.LOW,sample.finish().state)
    }
    @Test fun expireAndIsolateRoomCalibration(){
        RoomCalibration.save(MicRoute(9),check(300,2100),1234L)
        assertNull(RoomCalibration.floor(MicRoute(8),1235L))
        assertNull(RoomCalibration.floor(MicRoute(9,48000),1235L))
        assertNull(RoomCalibration.floor(MicRoute(9),1233L))
        assertEquals(300.0,RoomCalibration.floor(MicRoute(9),1235L)!!,0.01)
        assertNull(RoomCalibration.floor(MicRoute(9),601234L))
        RoomCalibration.save(MicRoute(9),check(0,0),1235L)
        assertNull(RoomCalibration.floor(MicRoute(9),1236L))
    }
    @Test fun roomCalibrationStopsNoiseFromStartingTheTimer(){
        val coach=Coach("Pitch")
        coach.startNoise(400.0)
        repeat(10){coach.frame(405.0)}
        repeat(30){coach.frame(25.0)}
        assertEquals(0,coach.pauses)
        repeat(12){coach.frame(2500.0)}
        repeat(30){coach.frame(80.0)}
        assertEquals(1,coach.pauses)
    }
    @Test fun guardAgainstWrongLanguageAndInventedAmounts(){
        assertEquals("",checkedTranscript("మానవగలిడం గుర్తకెత్తом","ta"))
        assertEquals("மழை","மழை".let{checkedTranscript(it,"ta")})
        assertEquals("bus late",checkedTranscript("bus 90 late","en","bus late"))
        assertEquals("base",checkedTranscript("Here is your answer","en","base"))
        assertEquals("अपना काम",checkedTranscript("अपना काम","hi","अपना नाम"))
        assertEquals("we built the app",checkedTranscript("we built the app","en","we built the up"))
    }
    @Test fun retainUsefulTipsAndRejectUnsupportedClaims(){
        val fallback=spokenQuestion("hi","Viva",1)
        val tip="योजना का असर बताएं।"
        assertEquals("$tip $fallback",checkedTip(tip,"hi",fallback,""))
        assertEquals(fallback,checkedTip("You should explain this more.","hi",fallback,""))
        assertEquals(fallback,checkedTip("आपने 75 लोगों की मदद की?","hi",fallback,""))
        assertEquals("यह कैसे हुआ?",checkedTip("यह कैसे हुआ？ उदाहरण दें।","hi",fallback,""))
    }
    @Test fun resamplingPreservesSpeechAndFiltersAliasing(){
        fun signal(freq:Int):Double{
            val converter=VoiceDecimator()
            val output=ShortArray(1600)
            repeat(3){t->
                converter.convert(ShortArray(4800){(12000*sin(2*PI*freq*(it+t*4800)/48000)).toInt().toShort()},output)
            }
            return sqrt(output.sumOf{it.toDouble()*it}/output.size)
        }
        assertTrue(signal(1000) in 8200.0..8800.0)
        assertTrue(signal(12000)<100.0)
    }
    @Test fun noResamplingGapBetweenFrames(){
        val converter=VoiceDecimator()
        val output=ShortArray(1600)
        repeat(2){converter.convert(ShortArray(4800){1200},output)}
        assertTrue(output.all{it.toInt()==1200})
    }
    @Test fun lightingDoesNotFlicker(){
        assertNull(needsMoreLight(Float.NaN,null))
        assertEquals(true,needsMoreLight(30f,false))
        assertEquals(true,needsMoreLight(54f,true))
        assertEquals(false,needsMoreLight(89f,true))
        assertEquals(false,needsMoreLight(46f,false))
    }
    @Test fun oneRelevantTipAtATime(){
        val fast=Meter(120,.6f,"Slow down a little",40)
        assertEquals("Pause between your main points.",liveSuggestion("Calibrating · 3/15","Face the camera",fast,"Example"))
        assertEquals("Face the camera",liveSuggestion("Posture on","Face the camera",fast,"Example"))
        assertEquals("Example",liveSuggestion("Posture on",null,fast.copy(cue="One idea at a time"),"Example"))
        assertEquals("Pause between your main points.",liveSuggestion("Posture on",null,fast,"Example"))
        assertEquals("Take a breath. Then finish the thought.",liveSuggestion("Add light in front",null,fast.copy(cue="Long pause"),"Example"))
    }
}
