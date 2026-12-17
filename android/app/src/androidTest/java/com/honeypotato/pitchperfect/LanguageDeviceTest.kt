package com.honeypotato.pitchperfect

import android.content.ContextWrapper
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class LanguageDeviceTest:SheetDeviceTestBase() {
    private fun applyChoice(code:String){
        val label=when(code){"hi"->"हिन्दी चुनें";"mr"->"मराठी निवडा";"ta"->"தமிழில் தொடரவும்";else->"Use English"}
        tab(label)
        SystemClock.sleep(420)
        capture("preview-$code")
        press(label)
    }
    @Test fun accountAndOnboardingUseTheSameLanguage(){
        val app=inst.targetContext
        val id="language-test-"+UUID.randomUUID()
        val sandbox=app.getSharedPreferences(id,0)
        val actual=app.getSharedPreferences("practice",0)
        val previous=actual.getString("language","en").orEmpty()
        try {
            render({
                val source=LocalContext.current
                val testContext=remember(source){object:ContextWrapper(source){
                    override fun getSharedPreferences(name:String,mode:Int)=sandbox
                }}
                CompositionLocalProvider(LocalContext provides testContext){
                    val guest=remember{Account(testContext)}
                    AccountHome(guest,Focus.Auto,90,175,{},{},{})
                }
            }){
                val options=linkedMapOf("hi" to "हिन्दी","mr" to "मराठी","ta" to "தமிழ்","en" to "English")
                val order=options.keys.filter{it!=previous}+previous
                for(code in order){
                    press(uiLabel("App language"))
                    tab(options.getValue(code))
                    SystemClock.sleep(520)
                    if(code=="mr")capture("language100")
                    val initial=appLanguage
                    press(options.getValue(code))
                    assertEquals(initial,appLanguage)
                    applyChoice(code)
                    SystemClock.sleep(480)
                    assertEquals(code,sandbox.getString("language",null))
                    assertEquals(code,appLanguage)
                    tab(uiLabel("Practice goal"))
                    tab(uiLabel("App language"))
                    if(code!="en")capture("language100-$code")
                }
            }
            render({
                val source=LocalContext.current
                val testContext=remember(source){object:ContextWrapper(source){
                    override fun getSharedPreferences(name:String,mode:Int)=sandbox
                }}
                CompositionLocalProvider(LocalContext provides testContext){
                    Box(Modifier.fillMaxWidth().height((LocalConfiguration.current.screenHeightDp-104).dp)){Welcome(true,remember{Account(testContext)}){}}
                }
            }){
                val next=if(appLanguage=="ta")"mr" else "ta"
                press(when(appLanguage){"hi"->"हिन्दी";"mr"->"मराठी";"ta"->"தமிழ்";else->"English"})
                tab("मराठी")
                SystemClock.sleep(550)
                press(if(next=="ta")"தமிழ்" else "मराठी")
                applyChoice(next)
                SystemClock.sleep(480)
                capture("language100-intro")
                tab(uiLabel("Campus interview"))
                assertEquals(next,sandbox.getString("language",null))
                assertEquals(next,appLanguage)
            }
            assertEquals(previous,actual.getString("language","en"))
        }finally{
            appLanguage=previous
            app.deleteSharedPreferences(id)
        }
    }
}
