package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class LanguageTest {
    private fun checkIn(language:String,check:()->Unit){
        val previous=appLanguage
        try {
            appLanguage=language
            check()
        } finally {
            appLanguage=previous
        }
    }

    @Test fun coreJourneysCoverThreeIndianLanguages(){
        val controls=listOf("Practice","Training","Progress","Account","App language","Viva","Interview","Pitch",
            "Save","Continue","Next","Close","Back","Practice goal","Session settings","Pip reminders",
            "Start practice","Sign in","Create account","Forgot password?","Send reset link","New password","Your progress","Weekly goal","Start round")
        val labels=controls+Focus.entries.map{it.title}+campusDrills.map{it.title}
        for(code in listOf("hi","mr","ta")) checkIn(code){
            assertEquals(code,appLocale.language)
            for(label in labels){
                val translation=uiLabel(label)
                assertTrue("$code: $label",translation.isNotBlank() && translation!=label)
            }
            assertEquals(4,controls.take(4).map{uiLabel(it)}.distinct().size)
            assertEquals("pace",campusDrills.first{it.id=="pace"}.id)
            assertEquals("viva",eventDrill("Viva",4))
        }
    }

    @Test fun englishAndUnknownLanguagesAreSafeFallbacks(){
        for(code in listOf("en","", "zz"))checkIn(code){
            assertEquals("Practice",uiLabel("Practice"))
            assertEquals("2 days",dayCount(2))
            assertEquals("1 of 5 complete",completionLabel(1,5,"complete"))
        }
        checkIn("ta"){assertEquals("Student’s own answer",uiLabel("Student’s own answer"))}
    }
}
