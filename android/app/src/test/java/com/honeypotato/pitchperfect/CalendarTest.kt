package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test
import java.time.YearMonth

class CalendarTest {
    @Test fun mondayFirstAndLeapYears(){
        for(year in 2024..2032)for(m in 1..12){
            val month=YearMonth.of(year,m)
            val days=calendarCells(month)
            assertEquals(0,days.size%7)
            assertEquals(month.lengthOfMonth(),days.filterNotNull().size)
            days.forEachIndexed{i,day->if(day!=null)assertEquals(i%7+1,day.dayOfWeek.value)}
            assertEquals(month.atEndOfMonth(),days.filterNotNull().last())
        }
    }
}
