package com.honeypotato.pitchperfect

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.os.SystemClock
import org.junit.Test
import org.junit.Assert.*

class PipLookDeviceTest:SheetDeviceTestBase(){
    @Test fun rolesAndVoiceStates(){
        val looks=listOf(PipLook.Reader,PipLook.Interview,PipLook.Presenter,PipLook.Voice,
            PipLook.Thinking,PipLook.Listening,PipLook.Winner,PipLook.Coach,PipLook.Guide,PipLook.Greeting)
        assertEquals(3,(0..2).map{practiceLook(it)}.distinct().size)
        render({
            looks.chunked(2).forEachIndexed{i,pair->
                Row(Modifier.fillMaxWidth()){
                    pair.forEachIndexed{j,look->
                        Penguin(Modifier.weight(1f).height(122.dp),mode=(i*2+j)%3,look=look)
                    }
                }
            }
            Text("Pip looks")
        }){
            tab("Pip looks")
            SystemClock.sleep(1100)
            capture("piplooks")
        }
    }
    @Test fun dismissPreview(){
        val previous=appLanguage
        render({LanguageSetting()}){
            tab(uiLabel("App language"))
            SystemClock.sleep(480)
            press(uiLabel("App language"))
            tab("தமிழ்")
            SystemClock.sleep(380)
            press(if(previous=="ta")"मराठी" else "தமிழ்")
            press(uiLabel("Cancel"))
            assertEquals(previous,appLanguage)
            tab(uiLabel("App language"))
        }
    }
}
