package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class SpeakingBudgetTest {
    @Test fun countOnlyAcceptedSpeechTurns(){
        val budget=SpeakingBudget(60)
        assertEquals(600,budget.left(0))
        assertEquals(280,budget.left(161+159))
        assertTrue(budget.canAskAgain(550))
        assertFalse(budget.canAskAgain(551))
        assertEquals(0,budget.left(617))
        assertFalse(budget.canAskAgain(617))
    }
    @Test fun aLongInterviewCanGoPastTenBriefAnswers(){
        assertTrue(SpeakingBudget(300).canAskAgain(10*140))
    }
}
