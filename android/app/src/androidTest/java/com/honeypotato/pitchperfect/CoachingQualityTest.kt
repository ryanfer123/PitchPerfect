package com.honeypotato.pitchperfect

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Additional invented transcripts. Keep the timed audio run independent. */
class CoachingQualityTest {
    @Test fun checkDetails(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(Gemma.ready(context))
        val rows=JSONArray()
        val coach=Gemma(context)
        val cases=listOf(
            "Viva" to "our weather station [unclear] recorded data for 9 days the first day was incomplete",
            "Interview" to "i wrote the test cases the team found 3 bugs before the demo",
            "Pitch" to "we want to deliver books to hostels we have not decided the fee"
        )
        runBlocking {
            try {
                for((mode,words) in cases){
                    val text=withTimeout(90000){coach.answer(coachingPrompt(mode,words))}.text
                    val rewrite=text.substringBefore("\n\n")
                    val digits=Regex("\\d+")
                    fun numbers(value:String)=digits.findAll(value).map{it.value}.sorted().toList()
                    rows.put(JSONObject().put("mode",mode).put("input",words).put("output",text)
                        .put("accepted",fidelityIssue(words,text)==null)
                        .put("sameDigits",numbers(words)==numbers(rewrite))
                        .put("oneQuestion",text.contains("\n\n") && text.endsWith("?") && text.count{it=='?'}==1))
                    File(context.filesDir,"quality.json").writeText(rows.toString(2))
                    assertTrue(text.isNotBlank())
                }
            } finally {coach.release()}
        }
    }
}
