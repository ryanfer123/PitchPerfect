package com.honeypotato.pitchperfect

import java.time.*

internal fun weekDays(days:Set<String>,records:List<Report>,today:LocalDate,zone:ZoneId):List<LocalDate>{
    val monday=today.minusDays(today.dayOfWeek.value-1L)
    val rehearsals=records.filter{it.date>0 && it.voice}
        .map{Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate()}.toSet()
    return (0L..6L).map{monday.plusDays(it)}.filter{it<=today && (it in rehearsals || it.toString() in days)}
}

internal val RewardStats.completedDrills get() = campusDrills.count { it.id in activities }
internal val RewardStats.nextDrill get() = campusDrills.firstOrNull { it.id !in activities }
