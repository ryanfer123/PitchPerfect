package com.honeypotato.pitchperfect

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

/** Exercise the populated view with ephemeral synthetic history. No storage writes. */
class HabitScreenTest {
    @Test fun warmupAdvancesOnCompletionAndKeepsProfilesSeparate(){
        val app=InstrumentationRegistry.getInstrumentation().targetContext
        val tag=java.util.UUID.randomUUID().toString()
        try {
            val prefs=app.getSharedPreferences(tag,0)
            val first=DrillRotation(prefs,"first")
            val other=DrillRotation(prefs,"other")
            val initial=Suggestion(Focus.Auto,"","Interview")
            val start=first.featured(initial)
            assertEquals("placement",start.id)
            assertEquals(start,first.begin(start))
            assertEquals(start,first.featured(initial))
            first.finish(start.id)
            first.completeWarmup(initial.mode,start.id)
            assertNotEquals(start.id,DrillRotation(prefs,"first").featured(initial).id)
            assertEquals(start,other.featured(initial))
            assertEquals("pitch",first.featured(initial.copy(mode="Pitch")).id)
            assertEquals("pace",first.featured(initial.copy(focus=Focus.Pace)).id)
            first.clear()
            assertEquals(start,first.featured(initial))
        } finally { app.deleteSharedPreferences(tag) }
    }

    @Test fun memoryRestoresOnlySummariesAndIsolatesProfiles(){
        val app=InstrumentationRegistry.getInstrumentation().targetContext
        val tag=java.util.UUID.randomUUID().toString()
        val isolated=object:android.content.ContextWrapper(app){
            override fun getSharedPreferences(name:String,mode:Int)=app.getSharedPreferences(tag,mode)
        }
        try{
            val answer=Report("Viva",180,40,listOf(Moment(3,"Possible filler · um","private")),true,
                question="private",transcript="private",date=12,voiceFade=true)
            val memory=PipMemory().learn(answer).rate("Viva","pace",false)
            assertFalse(memory.encode().contains("private"))
            PipStore(isolated).save(null,memory)
            assertEquals(memory,PipStore(isolated).load(null))
            assertEquals(PipMemory(),PipStore(isolated).load("test@example.invalid"))
            PipStore(isolated).save(null,PipMemory())
            assertEquals(PipMemory(),PipStore(isolated).load(null))
        }finally{app.deleteSharedPreferences(tag)}
    }

    @Test fun ignoreAndRestoreInMemory(){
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
        val cue=Moment(28,"Possible filler · basically","Try pausing.")
        val one=Report("Viva",150,34,listOf(cue),true,voiceFade=false)
        val records=listOf(one,one.copy(events=listOf(cue,cue.copy(at=98))),one.copy(events=emptyList()))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    var ignored by remember{mutableStateOf(emptySet<String>())}
                    val filtered=records.withoutIgnored(ignored)
                    MaterialTheme(colorScheme=if(night) darkColorScheme(primary=gold) else lightColorScheme(primary=ink)){
                        Surface(color=paper,contentColor=ink,modifier=Modifier.fillMaxSize()){
                            Column(Modifier.safeDrawingPadding().padding(20.dp)){
                                Text("Viva review",color=ink,fontSize=30.sp)
                                HabitDetails("Viva",filtered,suggestion(Focus.Auto,"Viva",filtered),ignored,drill={}){ignored=it}
                            }
                        }
                    }
                }
            }
            find("What Pip noticed")
            SystemClock.sleep(700)
            java.io.File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir,"test-note.png").outputStream().use{
                automation.takeScreenshot()?.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
            }
            click("What Pip noticed")
            find("Possible filler")
            SystemClock.sleep(550)
            if(locate(automation.rootInActiveWindow,"Possible filler")!=null){
                val app=InstrumentationRegistry.getInstrumentation().targetContext
                java.io.File(app.filesDir,"habit-example.png").outputStream().use{
                    automation.takeScreenshot()?.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
                }
            }
            click("Ignore “basically”")
            find("Track “basically” again")
            click("Track “basically” again")
            find("Possible filler")
            var ancestor:AccessibilityNodeInfo?=find("Possible filler")
            while(ancestor!=null && !ancestor.isScrollable) ancestor=ancestor.parent
            ancestor?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            SystemClock.sleep(500)
            click("Done")
            find("What Pip noticed")
        }
    }
}
