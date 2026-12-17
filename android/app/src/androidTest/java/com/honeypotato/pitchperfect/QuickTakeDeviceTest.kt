package com.honeypotato.pitchperfect

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

// Follow the real English decoder through to the feedback and draft actions.
// No permission request or microphone access is necessary for this test.
class QuickTakeDeviceTest {
    @Test fun bundledAnswerToDraft() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val audio = context.assets.open("viva.pcm").use { it.readBytes() }
        val buffer = ByteBuffer.wrap(audio).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val take = Rehearsal(Speech.load(context), "Viva", "What did you study?", 450).use { run ->
            val frame = ShortArray(1600)
            while (buffer.remaining() >= frame.size) {
                buffer.get(frame)
                run.feed(frame)
            }
            run.finish()
        }
        assertTrue(take.voice)
        assertTrue(take.words > 5)
        val story = Story("Viva", take.question, listOf("study", "group", "photograph"))
        val tip = quickTakeTip(take, story)
        assertTrue(tip.contains("photograph"))
        assertFalse(tip.contains("all three"))
        assertEquals("First, ${take.transcript}", appendTake("First,", take.transcript))
    }
}
