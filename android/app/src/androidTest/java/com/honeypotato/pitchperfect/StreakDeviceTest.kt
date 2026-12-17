package com.honeypotato.pitchperfect

import android.os.SystemClock
import androidx.compose.runtime.*
import java.time.LocalDate
import org.junit.Test

class StreakDeviceTest:SheetDeviceTestBase() {
    private val today=LocalDate.now(rewardsZone)
    private val stats=RewardStats(15,185,4,8,true,(0..3).map{today.minusDays(it.toLong()).toString()}.toSet(),
        today,setOf("words"),14)

    @Test fun activeStreakAndRules(){
        render({
            var show by remember{mutableStateOf(false)}
            ProgressHeader(true,stats,null,{show=true},{},{})
            if(show)StreakDialog(stats){show=false}
        }){
            tab("185 XP in total")
            SystemClock.sleep(600)
            press("View details")
            tab("Last 7 days")
            SystemClock.sleep(620)
            capture("streak91")
            press("How to earn XP")
            tab("5 XP · Complete a solo drill. Each drill counts once a day.")
            press("Done")
            tab("Your progress")
        }
    }

    @Test fun iconSelectionSaveAndCancel(){
        val samples=listOf(Report("Viva",300,61,emptyList(),true),Report("Pitch",600,136,emptyList(),true))
        render({
            var profile by remember{mutableStateOf(SpeakerProfile("Aditi",Portrait.Pip))}
            var editing by remember{mutableStateOf(false)}
            ProfileHeading(profile,"aditi@example.invalid",true){editing=true}
            ProfileStats(stats,samples,null){}
            if(editing)ProfileEditor(profile,false,null,{editing=false}){profile=it;editing=false}
        }){
            press("Edit profile")
            tab("Save profile")
            SystemClock.sleep(550)
            press("Fox")
            SystemClock.sleep(340)
            capture("picker91")
            press("Save profile")
            tab("Change profile icon, Fox")
            SystemClock.sleep(510)
            capture("persona91")
            press("Edit profile")
            tab("Panda")
            SystemClock.sleep(550)
            press("Panda")
            press("Close")
            tab("Change profile icon, Fox")
        }
    }
}
