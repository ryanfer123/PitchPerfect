package com.honeypotato.pitchperfect

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

import android.content.Context
import android.content.ContextWrapper
import java.time.LocalDate
import java.util.UUID
import androidx.compose.ui.platform.LocalContext

// A temporary preference namespace keeps rehearsals and XP out of the owner’s history.
class RewardScreenTest {
    @Test fun completeTrainingAndReturnToTheGoal(){
        val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
        fun locate(node:AccessibilityNodeInfo?,label:String):AccessibilityNodeInfo? {
            if(node==null)return null
            if(node.packageName=="com.honeypotato.pitchperfect" && node.text?.toString()==label)return node
            for(i in 0 until node.childCount) locate(node.getChild(i),label)?.let{return it}
            return null
        }
        fun find(label:String):AccessibilityNodeInfo {
            val until=SystemClock.uptimeMillis()+6000
            do {
                val root=automation.rootInActiveWindow
                locate(root,label)?.let{return it}
                SystemClock.sleep(120)
            } while(SystemClock.uptimeMillis()<until)
            error("Missing control $label")
        }
        fun click(label:String){
            var target=find(label)
            while(!target.isClickable) target=target.parent ?: error("Missing action on $label")
            assertTrue(target.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        }

        val app=InstrumentationRegistry.getInstrumentation().targetContext
        val id="isolated."+UUID.randomUUID().toString()
        val stores=mutableSetOf<String>()
        fun capture(label:String){
            find("+5 XP")
            java.io.File(app.filesDir,label+".png").outputStream().use {
                automation.takeScreenshot()?.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
            }
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use{scenario->
                scenario.onActivity { activity ->
                    val test=object:ContextWrapper(activity){
                        override fun getSharedPreferences(name:String,mode:Int):android.content.SharedPreferences{
                            val key=id+name
                            stores+=key
                            return app.getSharedPreferences(key,Context.MODE_PRIVATE)
                        }
                    }
                    val today=LocalDate.now(rewardsZone)
                    val days=(0L..3L).map{today.minusDays(it).toString()}.toSet()
                    val prior=RewardStats(15,30,4,4,true,days,today,setOf("words"),1)
                    activity.setContent{
                        var summary by remember{mutableStateOf(false)}
                        var memory by remember{mutableStateOf(PipMemory())}
                        var earned by remember{mutableIntStateOf(0)}
                        var stats by remember{mutableStateOf(prior)}
                        MaterialTheme(colorScheme=if(night) darkColorScheme(primary=gold) else lightColorScheme(primary=ink)){
                            CompositionLocalProvider(LocalContentColor provides ink,LocalContext provides test){
                                Surface(color=paper,contentColor=ink,modifier=Modifier.fillMaxSize()){
                                    Column(Modifier.safeDrawingPadding().padding(20.dp)){
                                        if(summary){
                                            ProgressHeader(true,stats,null,{},{},{})
                                            PracticePlan(stats){}
                                        }else Training(Suggestion(Focus.Pace,"","Viva"),{activityId->
                                            assertEquals("pace",activityId)
                                            assertEquals(0,earned)
                                            earned=5
                                            stats=prior.copy(todayXp=20,totalXp=35,activities=setOf("pace","words"))
                                        },"pace",{},{_,_,_,_->},feedback={task,easy->
                                            memory=memory.rate("Viva",task,easy)
                                            assertEquals("pace",memory.choose(Focus.Auto,"Viva",emptySet()).drill)
                                        }){_,_->}
                                        if(!summary && memory.notes.isNotEmpty())LaunchedEffect(memory){
                                            kotlinx.coroutines.delay(3400)
                                            summary=true
                                        }
                                    }
                                    if(earned>0)StreakDialog(stats,earned){earned=0}
                                }
                            }
                        }
                    }
                }
                for(turn in 1..3){
                    click("Timer only")
                    click(if(turn==3)"Finish drill" else "Next round")
                }
                find("Daily goal reached!")
                find("4 day streak")
                find("20 / 20 XP")
                SystemClock.sleep(220)
                capture("test-reward")
                SystemClock.sleep(1100)
                capture("test-reward-settled")
                click("Continue")
                find("Drill complete")
                SystemClock.sleep(400)
                java.io.File(app.filesDir,"test-checkin.png").outputStream().use {
                    automation.takeScreenshot()?.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
                }
                click("Still tricky")
                find("Let’s try a smaller step")
                SystemClock.sleep(450)
                java.io.File(app.filesDir,"test-response.png").outputStream().use {
                    automation.takeScreenshot()?.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
                }
                find("35 XP in total")
                SystemClock.sleep(800)
                java.io.File(app.filesDir,"test-progress.png").outputStream().use {
                    automation.takeScreenshot()?.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
                }
            }
        }finally{
            stores.forEach{app.deleteSharedPreferences(it)}
        }
    }
}
