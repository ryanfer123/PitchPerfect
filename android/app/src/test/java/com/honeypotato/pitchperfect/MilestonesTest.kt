package com.honeypotato.pitchperfect

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class MilestonesTest {
    private val now=LocalDate.of(2026,12,15)
    @Test fun activityAcrossMidnight(){
        val zone=ZoneId.of("Asia/Kolkata")
        val date=Instant.parse("2026-12-14T19:00:00Z").toEpochMilli()
        val r=Report("Viva",100,20,emptyList(),true,date=date)
        val days=setOf("2026-12-13","2026-12-14","2026-12-16")
        assertEquals(listOf(now.minusDays(1),now),weekDays(days,listOf(r,r),now,zone))
        assertEquals(listOf(now.minusDays(1)),weekDays(days,listOf(r.copy(voice=false)),now,zone))
    }
    @Test fun drillsHaveSeparateGoals(){
        val stats=RewardStats(10,10,1,1,true,setOf(now.toString()),now,setOf("words",campusDrills[0].id),0)
        assertEquals(1,stats.completedDrills)
        assertEquals(campusDrills[1].id,stats.nextDrill?.id)
        assertNull(stats.copy(activities=paidDrills).nextDrill)
    }
}
