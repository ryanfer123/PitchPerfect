package com.honeypotato.pitchperfect
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.*

class LivePanelTest {
    @Test fun genericModelOutputYieldsToAnAnswerSpecificProbe(){
        val backup="How would you check who read the WhatsApp update?"
        val reply="I would send a WhatsApp message"
        assertEquals(backup,groundedProbe("What guided that decision?",backup,reply,""))
        val good="What if nobody saw your message?"
        assertEquals(good,groundedProbe(good,backup,reply,""))
        assertEquals(backup,groundedProbe("Who saw the message? Why?",backup,reply,""))
    }
    @Test fun waitForAnAnswerAndARealPause(){
        val m=Meter(91,0f,"",18,trace=List(35){0f})
        assertTrue(endOfResponse(m))
        assertFalse(endOfResponse(m.copy(count=0)))
        assertFalse(endOfResponse(m.copy(trace=m.trace+0.8f)))
        assertFalse(endOfResponse(m.copy(trace=List(19){0f})))
    }
    @Test fun followUpChangesAcrossEveryPanelAndLevel()=runBlocking {
        for(panel in Panel.entries) for(level in Pressure.entries){
            val trail=QuestionTrail()
            val answer="We surveyed students in our college to find the longest queues."
            val tone=questionTone(answer,pressure=level)
            var question=panel.opening
            val seen=mutableSetOf(questionKey(question))
            repeat(2){
                trail.note(question)
                question=panelProbe(null,panel,level,question,answer,"",trail,tone)
                assertTrue(question.endsWith("?"))
                assertTrue(seen.add(questionKey(question)))
            }
        }
    }
    @Test fun probeRespondsToWhatTheSpeakerActuallySaid()=runBlocking {
        val opener="Tell me about a challenge."
        for((answer,expected) in listOf(
            "I surveyed our students" to "viewpoint",
            "I missed the deadline" to "schedule",
            "I planned the budget" to "money",
            "I tested the model on a new dataset" to "test data",
            "I fixed a bug" to "trace",
            "I completed an internship" to "feedback"
        )){
            val probe=panelProbe(null,Panel.Recruiter,Pressure.Real,opener,answer,"",QuestionTrail(),QuestionTone.Explore)
            assertTrue(probe,probe.contains(expected))
        }
    }
}
