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
    @Test fun threeSpokenTurns(){
        val app=inst.targetContext
        val store="test-panel-only"
        val questions=mutableListOf<String>()
        val done=java.util.concurrent.atomic.AtomicInteger()
        val probe=java.io.File(app.cacheDir,"panel-voice-check.wav")
        try {
            render({
                val rotation=remember{DrillRotation(app.getSharedPreferences(store,0))}
                LivePanel(Panel.Recruiter,Pressure.Real,"What did you learn from your campus project?",
                    rotation,{done.incrementAndGet()}, {}, fixture={question ->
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
                capture("officer")
                press("Begin interview")
                val until=SystemClock.elapsedRealtime()+65000L
                while(done.get()==0 && SystemClock.elapsedRealtime()<until)SystemClock.sleep(150)
                tab("Round review")
                capture("panel-result")
                assertEquals(1,done.get())
                assertEquals(3,questions.map(::questionKey).distinct().size)
            }
        }finally{probe.delete();app.deleteSharedPreferences(store)}
    }
}
