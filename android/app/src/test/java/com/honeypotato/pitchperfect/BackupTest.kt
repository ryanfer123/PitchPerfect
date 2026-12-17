package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class BackupTest {
    private val base=PracticeBackup(mapOf("goal" to "Viva","weeklyGoal" to 3,"night" to false),setOf("pace"))
    @Test fun cloudWinsOverOnboarding(){
        val stored=PracticeBackup(mapOf("weeklyGoal" to 6,"night" to true,"language" to "mr"),setOf("panel","voice"))
        val onboarding=PracticeBackup(mapOf("goal" to "Viva","weeklyGoal" to 3))
        assertEquals(stored,onboarding.merge(onboarding,stored))
    }

    @Test fun offlineChangesMergeWithoutRevertingOtherSettings(){
        val local=PracticeBackup(base.values+("night" to true),setOf("pace","posture"))
        val remote=PracticeBackup(base.values+("weeklyGoal" to 5),setOf("pace","voice"))
        val merged=local.merge(base,remote)
        assertEquals(5,merged.values["weeklyGoal"])
        assertEquals(true,merged.values["night"])
        assertEquals(setOf("pace","posture","voice"),merged.completed)
    }

    @Test fun eventDateAndTypeAlwaysMoveTogether(){
        val scheduled=PracticeBackup(mapOf("event" to "Viva","eventDate" to "2027-01-02"))
        val remote=PracticeBackup(mapOf("event" to "Interview","eventDate" to "2027-03-09"))
        val edited=PracticeBackup(mapOf("event" to "Viva","eventDate" to "2027-02-05"))
        assertEquals(edited,edited.merge(scheduled,remote))
        assertEquals(PracticeBackup(),PracticeBackup().merge(scheduled,remote))
        assertEquals(PracticeBackup(),PracticeBackup.read(mapOf("event" to "Pitch")::get,emptyList()))
    }

    @Test fun incomingSettingsAreValidated(){
        val bad=mapOf("seconds" to -30,"weeklyGoal" to 99,"hour" to "8","pace" to 980,"camera" to "yes",
            "eventDate" to "2026-02-31","event" to "Viva","language" to "other","pipFocus" to "free text",
            "ignoredWords" to "private","history" to "private","session" to "private","speakFeedback" to true)
        val safe=PracticeBackup.read(bad::get,listOf("panel","voice","posture","keywords","words","unknown"))
        assertEquals(mapOf("speakFeedback" to true),safe.values)
        assertEquals(setOf("panel","voice","posture","keywords","words"),safe.completed)
    }

    @Test fun localEditsDuringUploadAreRetried(){
        val edited=PracticeBackup(base.values+("seconds" to 45),setOf("pace","words"))
        val acknowledged=PracticeBackup(base.values+("goal" to "Pitch"),setOf("pace","clarity"))
        val pending=edited.merge(base,acknowledged)
        assertEquals("Pitch",pending.values["goal"])
        assertEquals(45,pending.values["seconds"])
        assertEquals(setOf("pace","words","clarity"),pending.completed)
        assertEquals(pending,pending.merge(acknowledged,acknowledged))
    }
}
