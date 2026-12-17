package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class SelectorTest {
    @Test fun allTracksRespectTheirOwnCellWidths() {
        for (count in 2..5) repeat(count) { index ->
            val x = (index + .5f) * 100
            assertEquals(index, navPreview(x, 30f, count*100, 60, false, null, 20f, 5f, count)?.index)
            assertEquals(count-1-index, navPreview(x, 30f, count*100, 60, true, null, 20f, 5f, count)?.index)
        }
    }

    @Test fun fullDraftSurvivesAQuestion() {
        val script = "Where does our water go? Start with the hostel taps."
        assertEquals(script, cleanScript("“$script”"))
        assertEquals("Where does our water go?", coachingTurn(script))
        for (style in ScriptStyle.entries) {
            val prompt = scriptPrompt("Water conservation", style, 90, 120)
            assertTrue(prompt.contains("180 words"))
            assertTrue(prompt.contains(style.brief))
            assertTrue(prompt.contains("Water conservation"))
        }
    }
}
