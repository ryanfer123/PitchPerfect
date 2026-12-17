package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class FeedbackTest {
    @Test fun retainProjectStatus(){
        assertNotNull(fidelityIssue("we plan to make an app","We built an app."))
        assertNull(fidelityIssue("we want to start a club","We plan to start a club.\n\nWho built the prototype?"))
    }
    @Test fun keepIndividualWorkAndDigits(){
        assertNotNull(fidelityIssue("i wrote the code","We wrote the code."))
        assertNull(fidelityIssue("i wrote it we found 2 errors","I wrote it. We found 2 errors."))
        assertNotNull(fidelityIssue("we found 2 errors","We found 20 errors."))
        assertNull(fidelityIssue("i will explain our project","We will present our project."))
    }
    @Test fun interviewFollowUp(){
        assertTrue(nextQuestion("Interview","We worked as a team.").contains("personally"))
        assertTrue(nextQuestion("Viva","Within a MINUTE.").contains("measure"))
        assertTrue(nextQuestion("Pitch","A small budget").contains("expense"))
        assertFalse(nextQuestion("Viva","A contest").contains("repeat"))
    }
    @Test fun fixedAudienceAndBoundedSpeech(){
        val prompt=coachingPrompt("Pitch","abc".repeat(2000))
        assertTrue(prompt.contains("hackathon judge"))
        assertEquals(2800,prompt.substringAfterLast("Transcript: ").length)
    }
    @Test fun leaveTheFollowUpForTheStudent(){
        val turn="We tested it.\\n\\nHow did you measure the result?"
        assertEquals(turn,coachingTurn(turn+"\\n\\nI used a stopwatch."))
        assertEquals("We tested",coachingTurn(" We tested "))
    }
    @Test fun maskBrokenSpellingOnly(){
        val raw="we tested d r d r with a group of 15 students at IIT"
        assertEquals("we tested [unclear] with a group of 15 students at IIT",
            coachingPrompt("Viva",raw).substringAfterLast("Transcript: "))
    }
    @Test fun shortAnswerKeepsWordsButSkipsPace(){
        val coach=Coach("Viva")
        repeat(10){coach.frame(1000.0)}
        coach.word("we",2)
        coach.word("tested",3)
        assertEquals("we tested",coach.report().transcript)
        assertNull(coach.report().pace)
    }
    @Test fun chosenPaceDrivesCue(){
        for(limit in listOf(130,175)){
            val coach=Coach("Viva",limit)
            repeat(25){coach.word("test",0)}
            repeat(100){coach.frame(900.0)}
            assertEquals(limit==130,coach.report().events.any{it.label=="Slow down a little"})
        }
    }
}
