package com.honeypotato.pitchperfect

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import org.junit.Assert.*
import org.junit.Test

// Exercise real sheets with in-memory save handlers. Never schedule a real
// reminder, request notification access or start the microphone or camera.
class SettingsDeviceTest:SheetDeviceTestBase(){
    private fun ready(action:String){
        tab(action)
        SystemClock.sleep(420)
    }

    @Test fun sessionControls(){
        render({
            var result by remember{mutableStateOf("")}
            if(result.isEmpty())PracticeOptions(60,175,false,false,{result="Cancelled"}){s,p,c,h->
                result="Saved $s $p $c $h"
            } else Text(result)
        }){
            ready("Save settings")
            capture("session89")
            slide("00:30","03:00")
            tab(sessionTip(180))
            press("Subtract five seconds")
            tab("02:55")
            slide("03:00","00:30")
            tab(sessionTip(30))
            press("Add five seconds")
            tab("00:35")
            slide("175","130")
            press("Live")
            capture("feedback89")
            press("Voice")
            if(android.os.Build.VERSION.SDK_INT>=36){
                // Use the real scrollable area, starting on the heading rather than a slider.
                val anchor=tab("Practice mode")
                val y=anchor.centerY()
                val x=anchor.centerX()
                touch(MotionEvent.ACTION_DOWN,x,y)
                for(i in 1..12)touch(MotionEvent.ACTION_MOVE,x,y-i*y/24)
                touch(MotionEvent.ACTION_UP,x,y/2)
                SystemClock.sleep(500)
                capture("session-bottom")
                press("Headphone cues")
            }
            press("Save settings")
            tab("Saved 35 130 false ${android.os.Build.VERSION.SDK_INT>=36}")
        }
    }

    @Test fun sessionDismissDiscardsEdits(){
        render({
            var showing by remember{mutableStateOf(true)}
            if(showing)PracticeOptions(90,175,false,false,{showing=false}){_,_,_,_->error("Unexpected save")}
            else TextButton({showing=true}){Text("Reopen")}
        }){
            ready("Save settings")
            press("Add five seconds")
            tab("01:35")
            press("Cancel")
            press("Reopen")
            ready("Save settings")
            tab(sessionTip(90))
            assertNull(bounds(ui.rootInActiveWindow,"01:35"))
            press("Close")
            tab("Reopen")
        }
    }

    @Test fun reminderTimesAndSave(){
        render({
            var choice by remember{mutableIntStateOf(-1)}
            var saved by remember{mutableStateOf(false)}
            if(!saved)ReminderEditor(choice,false,{choice=it},{error("Unexpected cancel")},{},{saved=true})
            else Text("Saved time $choice")
        }){
            ready("Save")
            capture("off89")
            for((hour,label) in listOf(8 to "Morning",16 to "Afternoon",19 to "Evening")){
                press(label)
                tab(reminderTip(hour))
            }
            capture("evening89")
            press("Set reminder")
            tab("Saved time 19")
        }
    }

    @Test fun blockedReminderRecovery(){
        render({
            var choice by remember{mutableIntStateOf(8)}
            var blocked by remember{mutableStateOf(true)}
            var open by remember{mutableStateOf(true)}
            if(open)ReminderEditor(choice,blocked,{choice=it;blocked=false},{open=false},{},{error("Unexpected save")})
            else Text("Dismissed")
        }){
            ready("Notification settings")
            capture("blocked89")
            press("Off")
            tab(reminderTip(-1))
            assertNull(bounds(ui.rootInActiveWindow,"Notification settings"))
            press("Cancel")
            tab("Dismissed")
        }
    }

    @Test fun largeTypeKeepsActionsReachable(){
        render({
            var stage by remember{mutableIntStateOf(0)}
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,2f)){
                when(stage){
                    0->PracticeOptions(90,175,false,false,{stage=1}){_,_,_,_->error("Unexpected save")}
                    1->ReminderEditor(16,false,{},{stage=2},{},{})
                    else->Text("Closed")
                }
            }
        }){
            ready("Save settings")
            capture("largeSession89")
            val textHeight=tab("Cancel").height()/inst.targetContext.resources.displayMetrics.density
            assertTrue("Expected enlarged text, saw $textHeight dp",textHeight>30f)
            press("Cancel")
            ready("Set reminder")
            capture("largeReminder89")
            press("Cancel")
            tab("Closed")
        }
    }
}
