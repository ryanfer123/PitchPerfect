package com.honeypotato.pitchperfect

import java.time.LocalDate
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class RewardsTest {
    private val talk = Report("Pitch", 100, 5, emptyList(), true, date = 1)
    private val date = LocalDate.of(2026,12,15)
    private val partial = RewardStats(5,105,1,4,true,setOf(date.toString()),date,setOf("pace"),7)

    @Test fun eligibilityRequiresASpokenAnswer() {
        assertTrue(talk.qualifiesForCredit(false))
        assertFalse(talk.copy(voice=false).qualifiesForCredit(false))
    }
    @Test fun ignoresBackgroundedTakes() = assertFalse(talk.qualifiesForCredit(true))
    @Test fun tenSecondsIsTheLowerLimit() = assertFalse(talk.copy(duration=99).qualifiesForCredit(false))
    @Test fun fiveRecognisedWordsAreRequired() = assertFalse(talk.copy(words=4).qualifiesForCredit(false))
    @Test fun serverDayStartsAtMidnightInIndia() {
        val midnight=Instant.parse("2026-12-14T18:30:00Z")
        assertEquals(date,midnight.atZone(rewardsZone).toLocalDate())
        assertEquals(date.minusDays(1),midnight.minusSeconds(1).atZone(rewardsZone).toLocalDate())
    }
    @Test fun oneActivityIsSeparateFromTheDailyGoal() {
        assertTrue(partial.activeToday)
        assertFalse(partial.goalReached)
        assertTrue(partial.copy(todayXp=20).goalReached)
        assertTrue(partial.copy(todayXp=50).goalReached)
    }
    @Test fun soloTrainingOnly() {
        assertEquals(setOf("placement","viva","sparring","extempore","pitch","clarity","pace","posture",
            "voice","prompter","panel","words"),paidDrills)
        assertFalse("duel" in paidDrills)
        assertFalse("keywords" in paidDrills)
    }
}
