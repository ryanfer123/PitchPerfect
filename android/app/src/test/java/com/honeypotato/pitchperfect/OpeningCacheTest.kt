package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class OpeningCacheTest {
    private val entry=InterviewRequest(Panel.Examiner)
    private val question="What measurement would you repeat in this experiment?"
    private val trail=QuestionTrail()
    private val cache=OpeningCache()
    @Test fun previewOnlyMatchesTheSameUnusedContext(){
        cache.save(entry,question)
        assertEquals(question,cache.lookup(entry,trail))
        assertNull(cache.lookup(entry.copy(level=Pressure.Tough),trail))
        assertNull(cache.lookup(entry.copy(focus="pace"),trail))
        cache.used(question)
        assertNull(cache.lookup(entry,trail))
        cache.save(entry,question)
        trail.note(question)
        assertNull(cache.lookup(entry,trail))
    }
    @Test fun neverStoreAnAnswerOrCustomRequest(){
        for(r in listOf(entry.copy(current="Custom question"),entry.copy(answer="sample"),
            entry.copy(previous="prior"),entry.copy(history=listOf("sample")))){
            cache.save(r,question)
            assertNull(cache.lookup(r,trail))
        }
    }
}
