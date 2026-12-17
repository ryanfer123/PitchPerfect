package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class PipRemindersTest {
    private val now = ZonedDateTime.parse("2026-12-15T19:05:00+05:30[Asia/Kolkata]")

    @Test fun onlyAllowedTimesAndFutureDays(){
        assertNull(nextPipTime(now,-1))
        assertNull(nextPipTime(now,27))
        assertEquals(now.plusDays(1).withMinute(0),nextPipTime(now,19))
        assertEquals(now.withMinute(0),nextPipTime(now.minusMinutes(10),19))
    }

    @Test fun skipLateDeliveryAndDuplicateNotifications(){
        assertTrue(shouldNudge(now,19,null,emptySet(),emptyList()))
        assertFalse(shouldNudge(now,16,null,emptySet(),emptyList()))
        assertFalse(shouldNudge(now,19,now.toLocalDate().toString(),emptySet(),emptyList()))
    }

    @Test fun anyDrillOrSpokenTakeTodaySuppressesTheNudge(){
        val day = now.toLocalDate().toString()
        val take = Report("Viva",100,20,emptyList(),true,date=now.minusHours(5).toInstant().toEpochMilli())
        assertFalse(shouldNudge(now,19,null,setOf(day),emptyList()))
        assertFalse(shouldNudge(now,19,null,emptySet(),listOf(take)))
        assertTrue(shouldNudge(now,19,null,emptySet(),listOf(take.copy(voice=false))))
    }
}
