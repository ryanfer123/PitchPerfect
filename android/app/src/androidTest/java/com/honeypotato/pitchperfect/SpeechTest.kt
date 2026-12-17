package com.honeypotato.pitchperfect

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SpeechTest {
    @Test fun offlineSpeech(){
        val test=InstrumentationRegistry.getInstrumentation()
        val data=test.context.assets.open("speech.pcm").use{it.readBytes()}
        val samples=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        Rehearsal(Speech.load(test.targetContext),"Viva").use { session ->
            while(samples.remaining()>=1600) session.feed(ShortArray(1600).also{samples.get(it)})
            repeat(32){session.feed(ShortArray(1600))}
            val result=session.finish()
            android.util.Log.i("CoachTest","words="+result.words+" pace="+result.pace+" events="+result.events.map{it.label})
            assertTrue(result.words>=3)
            assertTrue(result.events.any{it.label=="Long pause"})
        }
    }

    @Test fun bundledVivaChangesDrillAndPipPromptWithoutSavingHistory(){
        val app=InstrumentationRegistry.getInstrumentation().targetContext
        val bytes=app.assets.open("viva.pcm").use{it.readBytes()}
        val samples=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val report=Rehearsal(Speech.load(app),"Viva").use { session ->
            while(samples.remaining()>=1600) session.feed(ShortArray(1600).also{samples.get(it)})
            session.finish()
        }
        // The synthetic viva contains a long pause. Use the same reduced record
        // the app keeps after a take, without touching the user's history.
        val record=report.copy(levels=emptyList(),transcript="",wordStarts=emptyList())
        val plan=suggestion(Focus.Auto,"Viva",listOf(record))
        assertEquals(Focus.Flow,plan.focus)
        assertTrue(campusDrills.any{it.id==plan.drill})
        val trainer=TrainerContext("Viva","Explain your project",90,175,report=record,plan=plan)
        assertTrue(trainerPrompt(trainer,emptyList(),"Help me practise").contains(Focus.Flow.cue))
        assertEquals(Focus.Auto,suggestion(Focus.Auto,"Pitch",listOf(record)).focus)
        val clean=record.copy(events=emptyList())
        assertEquals(Focus.Clarity,suggestion(Focus.Auto,"Viva",listOf(clean,record)).focus)
        assertEquals(Focus.Pace,suggestion(Focus.Pace,"Viva",listOf(clean,record)).focus)
    }
}
