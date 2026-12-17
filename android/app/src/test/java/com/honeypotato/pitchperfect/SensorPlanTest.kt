package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class SensorPlanTest {
    private val unknown = Report("Viva", 100, 20, emptyList(), true)
    private val fade = unknown.copy(voiceFade = true)
    private val level = unknown.copy(voiceFade = false)
    private val stable = unknown.copy(postureObserved = true)
    private val movement = stable.copy(events = List(3) { Moment(it, "Check your posture", "") })

    private fun plan(vararg takes: Report) = suggestion(Focus.Auto, "Viva", takes.toList())

    @Test fun repeatedFadesUseMeasuredCountOnly() {
        val result = plan(fade, unknown, fade)
        assertEquals(Focus.Voice, result.focus)
        assertTrue("2 of 2" in result.reason)
        assertTrue("2 of 3" in plan(fade, level, fade).reason)
        assertNotEquals(Focus.Voice, plan(level, fade, fade).focus)
    }

    @Test fun missingCameraIsNotARecoveryButTwoMissingTakesRetireTheCue() {
        val result = plan(unknown, movement, movement)
        assertEquals(Focus.Posture, result.focus)
        assertTrue("2 of 2" in result.reason)
        assertNotEquals(Focus.Posture, plan(unknown, unknown, movement, movement).focus)
        assertNotEquals(Focus.Posture, plan(stable, movement, movement).focus)
    }

    @Test fun onlyOneVotePerObservedTakeInTheSameMode() {
        assertNotEquals(Focus.Posture, plan(movement).focus)
        assertNotEquals(Focus.Posture, plan(movement, movement.copy(postureObserved = false)).focus)
        assertNotEquals(Focus.Voice, plan(fade, fade.copy(topic = "Pitch")).focus)
        assertNotEquals(Focus.Voice, plan(fade, fade.copy(voice = false)).focus)
    }

    @Test fun mostRecentSignalBreaksTies() {
        val both = movement.copy(voiceFade = true)
        assertEquals(Focus.Voice, plan(fade, both, movement).focus)
        assertEquals(Focus.Posture, plan(movement, both, fade).focus)
    }

    @Test fun manualChoicesAlwaysSelectTheMatchingDrill() {
        for (choice in listOf(Focus.Voice, Focus.Posture)) {
            val result = suggestion(choice, "Viva", listOf(fade, fade))
            assertEquals(choice, result.focus)
            assertEquals(1, campusDrills.count { it.id == result.drill })
        }
        assertEquals(Focus.Flow, suggestion(Focus.Flow, "Viva", listOf(fade, fade)).focus)
    }
}
