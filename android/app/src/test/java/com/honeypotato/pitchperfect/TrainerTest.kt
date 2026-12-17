package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class TrainerTest {
    @Test fun keepsOnlyTwoRecentTurns(){
        val chat=(1..4).map{Exchange("user$it","reply$it")}
        val prompt=trainerPrompt(TrainerContext("Viva","water",90,175),chat,"x".repeat(500))
        assertFalse("user2" in prompt)
        assertTrue("user3" in prompt && "reply4" in prompt)
        assertFalse("x".repeat(421) in prompt)
        assertFalse("reply4" in trainerPrompt(TrainerContext("Pitch","canteen",90,175),emptyList(),"hello"))
    }
    @Test fun extractsOnlyTheLastQuestion(){
        assertEquals("Who tested it?",extractPracticeQuestion("Be precise. Who tested it?"))
        assertNull(extractPracticeQuestion("Be precise."))
        assertEquals("Who tested it?",coachingTurn("Who tested it? I did."))
    }
    @Test fun avoidsAssumingTheSearchSucceeded(){
        val words="we are looking for 2 partners"
        val output="We are looking for 2 partners.\n\nHow did you find them?"
        assertEquals("We are looking for 2 partners.\n\nWhat will you do next to find the right fit?",guardFollowUp(words,output))
        assertEquals(output,guardFollowUp("we found 2 partners",output))
        assertEquals("How will you choose?",guardFollowUp(words,"How will you choose?"))
    }
    @Test fun panelIsCarriedIntoTheConversation(){
        for (who in Panel.entries) for(level in Pressure.entries){
            val c=TrainerContext(who.topic,who.opening,60,160,panel=who,pressure=level)
            val prompt=trainerPrompt(c,emptyList(),"I would ask the staff.")
            assertTrue(who.title in prompt && level.direction in prompt && who.opening in prompt)
            assertTrue(who.exercise(level).turns.all{it.seconds==level.seconds})
        }
    }
    @Test fun eachWordModeHasEnoughDistinctQuestions(){
        assertTrue(wordPicks.size>=8)
        wordModes.values.forEach { deck->
            assertTrue(deck.distinctBy{it.clue}.size>=5)
            deck.forEach{assertEquals(3,(it.others+it.answer).toSet().size)}
        }
    }
}
