package com.honeypotato.pitchperfect

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DrillsTest {
    @Test fun countsDailyPracticeAcrossNewYear() {
        val today = LocalDate.of(2027, 1, 2)
        val days = setOf("2026-12-29", "2026-12-31", "2027-01-01")
        assertEquals(3, weekDays(days, emptyList(), today, rewardsZone).size)
        assertEquals(4, weekDays(days + today.toString(), emptyList(), today, rewardsZone).size)
        assertEquals(0, weekDays(days, emptyList(), today.plusDays(2), rewardsZone).size)
    }

    @Test fun readingPreservesWordsAndExplicitLineBreaks() {
        val groups = cueGroups("   The last bus\nleft campus at   six. ")
        assertTrue(cueGroups(" \n ").isEmpty())
        assertEquals(listOf("left","campus","at","six."), groups.last())
        assertEquals(3500L, groups.sumOf { cueMillis(it.size, 120) })
    }

    @Test fun readingUsesPunctuationAndDoesNotStrandTheFinalWord() {
        val line = "Our campus bus leaves at six. By the time we finish our practicals, the last bus has already gone."
        val groups=cueGroups(line)
        assertEquals("Our campus bus leaves at six.",groups.first().joinToString(" "))
        assertEquals("By the time we finish our practicals,",groups[1].joinToString(" "))
        assertEquals(line,groups.flatten().joinToString(" "))
        for(n in 8..50){
            val words=List(n){"word$it"}
            val turns=cueGroups(words.joinToString(" "))
            assertEquals(words,turns.flatten())
            assertTrue(turns.all{it.size in 3..7})
        }
    }

    @Test fun nineCampusDrillsHaveDistinctIdsAndPracticeQuestions() {
        assertEquals(9, campusDrills.size)
        assertEquals(9, campusDrills.map { it.id }.toSet().size)
        campusDrills.forEach {
            assertTrue(it.topic in listOf("Viva", "Interview", "Pitch"))
            assertTrue(it.question.length in 1..140)
            assertEquals(3, it.turns.size)
            assertTrue(it.turns.all { turn -> turn.seconds > 0 })
        }
    }

    @Test fun panelsHaveDistinctFollowUpsAndShorterToughTimers() {
        Panel.entries.forEach { role ->
            val easy = role.exercise(false)
            val tough = role.exercise(true)
            assertEquals(3, easy.turns.size)
            assertEquals(3, tough.turns.size)
            assertTrue(easy.question.length in 1..140)
            assertNotEquals(easy.turns.last().prompt, tough.turns.last().prompt)
            assertTrue(tough.turns.sumOf { it.seconds } < easy.turns.sumOf { it.seconds })
        }
    }

    @Test fun wordRoundsHaveThreeDistinctOptions() {
        assertTrue(wordPicks.size >= 5)
        wordPicks.forEach { assertEquals(3, (it.others + it.answer).distinct().size) }
    }
}
