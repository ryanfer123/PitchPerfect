package com.honeypotato.pitchperfect

import android.os.SystemClock
import androidx.compose.runtime.remember
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LivePanelDeviceTest:SheetDeviceTestBase(){
    @Test fun threeSpokenTurns()=runRound(3)
    @Test fun oneSpokenTurn()=runRound(1)
    // Explicit opt-in for the front camera. Never request permissions, access
    // AudioRecord or take screenshots in this test.
    @Test fun cameraWithSampleAndModel(){
        org.junit.Assume.assumeTrue(androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("frontCamera")=="fixture")
        val ctx=inst.targetContext
        assertTrue(Gemma.ready(ctx))
        assertEquals(android.content.pm.PackageManager.PERMISSION_GRANTED,ctx.checkSelfPermission(android.Manifest.permission.CAMERA))
        val engine=Gemma(ctx)
        try { runRound(2,engine) } finally {kotlinx.coroutines.runBlocking{engine.release()}}
    }

    private fun runRound(count:Int,engine:Gemma?=null){
        val app=inst.targetContext
        val store="test-panel-only"
        val questions=mutableListOf<String>()
        val done=java.util.concurrent.atomic.AtomicInteger()
        val recap=PanelRecap()
        val probe=java.io.File(app.cacheDir,"panel-voice-check.wav")
        try {
            render({
                val rotation=remember{DrillRotation(app.getSharedPreferences(store,0))}
                LivePanel(Panel.Recruiter,Pressure.Real,"What did you learn from your campus project?",
                    rotation,{done.incrementAndGet()}, {}, durationSeconds=count*16,recap=recap,engine=engine,guided=engine==null,cameraInitiallyOn=engine!=null,fixture={question ->
                        questions.add(question)
                        withContext(Dispatchers.IO){
                            val bytes=app.assets.open("viva.pcm").use{it.readBytes()}
                            val pcm=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            Rehearsal(Speech.load(app),"Interview",question,200).use{r->
                                val frame=ShortArray(1600)
                                while(pcm.remaining()>=1600){pcm.get(frame);r.feed(frame)}
                                r.finish().also{assertTrue(it.voice && it.words>5)}
                            }
                        }
                    })
            }){
                tab("Begin interview")
                SystemClock.sleep(650)
                if(engine==null && count==3)capture("officer")
                press("Begin interview")
                val until=SystemClock.elapsedRealtime()+65000L
                while(done.get()==0 && SystemClock.elapsedRealtime()<until)SystemClock.sleep(150)
                tab("Round review")
                if(engine==null && count==3)capture("panel-result")
                if(engine!=null){
                    assertEquals(2,recap.turns.size)
                    val first=recap.turns.first().take
                    java.io.File(app.cacheDir,"sample-round.txt").writeText(
                        "Sample: ${first.transcript}\nFollow-up: ${recap.turns.last().question}\n")
                }
                assertEquals(1,done.get())
                assertEquals(count,recap.turns.size)
                assertEquals(count,questions.map(::questionKey).distinct().size)
            }
        }finally{probe.delete();app.deleteSharedPreferences(store)}
    }

    @Test fun modelRespondsToDifferentActions()=kotlinx.coroutines.runBlocking {
        val app=inst.targetContext
        org.junit.Assume.assumeTrue(Gemma.ready(app))
        val engine=Gemma(app)
        val output=java.io.File(app.cacheDir,"panel-fixtures.txt")
        val start="Your placement cell has to move 80 interviews to a new hall. What do you do first?"
        val seen=mutableSetOf<String>()
        output.writeText("")
        try {
            engine.prepareLive()
            for(answer in listOf("I would reschedule the interviews in batches","I would send a WhatsApp message","I would ask the placement coordinator for approval")){
                val trail=QuestionTrail()
                trail.note(start)
                val begin=SystemClock.elapsedRealtime()
                val local=panelProbe(null,Panel.Recruiter,Pressure.Real,start,answer,"",trail,QuestionTone.Explore)
                val q=panelProbe(engine,Panel.Recruiter,Pressure.Real,start,answer,"",trail,QuestionTone.Explore)
                output.appendText("time=${SystemClock.elapsedRealtime()-begin}ms matchedLocal=${local==q} answer=$answer question=$q\n")
                assertTrue(q.endsWith("?"))
                assertTrue(seen.add(questionKey(q)))
            }
            val cache=OpeningCache()
            val request=InterviewRequest(Panel.Examiner)
            val started=SystemClock.elapsedRealtime()
            val opening=requireNotNull(engine.interviewQuestion(request))
            val elapsed=SystemClock.elapsedRealtime()-started
            cache.save(request,opening)
            val trail=QuestionTrail()
            val lookup=SystemClock.elapsedRealtimeNanos()
            val hit=cache.lookup(request,trail)
            val micros=(SystemClock.elapsedRealtimeNanos()-lookup)/1000
            assertEquals(opening,hit)
            cache.used(opening)
            assertNull(cache.lookup(request,trail))
            output.appendText("openingMs=$elapsed unusedPreviewLookupUs=$micros\n")
        } finally {engine.release()}
    }
}
