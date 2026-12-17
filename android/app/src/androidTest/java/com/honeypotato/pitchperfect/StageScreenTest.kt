package com.honeypotato.pitchperfect

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.*

class StageScreenTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val automation=instrumentation.uiAutomation
    private fun locate(node:AccessibilityNodeInfo?,label:String):AccessibilityNodeInfo?{
        if(node==null)return null
        if(node.packageName==instrumentation.targetContext.packageName && node.text?.toString()==label){
            // The mode name is shared by the filter and the matching review further down.
            if(label!="Interview" || android.graphics.Rect().also{node.getBoundsInScreen(it)}.centerY() <
                instrumentation.targetContext.resources.displayMetrics.heightPixels/3)return node
        }
        for(i in 0 until node.childCount)locate(node.getChild(i),label)?.let{return it}
        return null
    }
    private fun find(label:String):AccessibilityNodeInfo{
        val stop=SystemClock.uptimeMillis()+5000
        do{
            locate(automation.rootInActiveWindow,label)?.let{return it}
            SystemClock.sleep(100)
        }while(SystemClock.uptimeMillis()<stop)
        error("Missing $label")
    }
    private fun click(label:String){
        instrumentation.waitForIdleSync()
        // Rows are replaced when the filter changes. Resolve the action against
        // the latest accessibility tree, even when the text itself is unchanged.
        if(android.os.Build.VERSION.SDK_INT>=33)automation.clearCache()
        var target=find(label)
        while(!target.isClickable)target=target.parent?:error("No action for $label")
        assertTrue(target.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        SystemClock.sleep(360)
    }
    private fun capture(name:String){
        SystemClock.sleep(420)
        File(instrumentation.targetContext.filesDir,"ui-$name.png").outputStream().use{
            automation.takeScreenshot().compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
        }
    }

    @Test fun isolatedPlanningAndRotation(){
        val app=instrumentation.targetContext
        val id="fixture."+java.util.UUID.randomUUID()
        val prefs=app.getSharedPreferences(id,0)
        try{
            for(name in listOf("pace","viva")){
                val base=campusDrills.single{it.id==name}
                val local=DrillRotation(prefs)
                val first=local.preview(base)
                assertEquals(first,local.begin(base))
                assertNotEquals(first,DrillRotation(prefs).preview(base))
                assertEquals(first,DrillRotation(prefs,"another").preview(base))
                local.finish(name)
                local.rate(name,false)
                assertEquals(DrillPosition(1,0).material(base),DrillRotation(prefs).preview(base))
                local.clear()
                assertEquals(first,local.preview(base))
            }
            ActivityScenario.launch(MainActivity::class.java).use{scenario->
                scenario.onActivity{activity->
                    val isolated=object:android.content.ContextWrapper(activity){
                        override fun getSharedPreferences(name:String,mode:Int)=prefs
                    }
                    activity.setContent{
                        MaterialTheme(colorScheme=if(night)darkColorScheme(primary=gold) else lightColorScheme(primary=ink)){
                            CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides isolated){
                                Surface(color=paper,contentColor=ink,modifier=Modifier.fillMaxSize()){
                                    Column(Modifier.safeDrawingPadding().padding(horizontal=20.dp).verticalScroll(rememberScrollState())){
                                        PracticePlan(null){}
                                    }
                                }
                            }
                        }
                    }
                }
                click("Set a date")
                click("Interview")
                click("Tomorrow")
                val tomorrow=java.time.LocalDate.now().plusDays(1)
                val fmt=java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM yyyy",java.util.Locale.forLanguageTag("en-IN"))
                click("Save · "+tomorrow.format(fmt))
                find("Try one panel question without your notes.")
                assertEquals("Interview",prefs.getString("event",null))
                assertEquals(tomorrow.toString(),prefs.getString("eventDate",null))
                capture("event")
                click("Change event")
                click("Cancel")
                click("Remove")
                click("Remove event")
                find("Set a date")
                assertFalse(prefs.contains("eventDate"))
            }
        }finally{app.deleteSharedPreferences(id)}
    }

    // A view-only fixture. No Rehearsal, permission requests, speech capture or saved history.
    @Test fun sessionControlsAndFilteredHistory(){
        val now=System.currentTimeMillis()
        fun entry(mode:String,question:String,hours:Int,words:Int)=Report(mode,300,words,emptyList(),true,
            question=question,date=now-hours*3600000L)
        val reviews=listOf(entry("Viva","How did you test your prototype?",0,61),
            entry("Interview","Tell me about a challenge you solved.",4,82),
            entry("Viva","Explain your project. What did you find?",26,68),
            entry("Pitch","Who needs your idea and why now?",50,59))
        val trace=List(56){i->(.15+.75*abs(cos(i*.34)*sin(i*.73))).toFloat()}
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            scenario.onActivity{activity->activity.setContent{
                var running by remember{mutableStateOf(true)}
                var filter by remember{mutableStateOf("All")}
                var opened by remember{mutableStateOf("")}
                MaterialTheme(colorScheme=if(night)darkColorScheme(primary=gold) else lightColorScheme(primary=ink)){
                    Surface(color=paper,contentColor=ink,modifier=Modifier.fillMaxSize()){
                        if(running)SessionStage("Viva","Explain your project. What did you find?",900,
                            Meter(286,.6f,"One idea at a time",63,1,2,trace),false,false,"",false){running=false}
                        else if(opened.isNotBlank())Text(opened,Modifier.safeDrawingPadding())
                        else Column(Modifier.safeDrawingPadding()){
                            Column(Modifier.weight(1f).padding(horizontal=20.dp).verticalScroll(rememberScrollState())){
                                RecentReviews(reviews,filter,{filter=it},{},{}){opened="Opened "+it.topic}
                            }
                            Navigation("history",true){}
                        }
                    }
                }
            }}
            find("What did you set out to solve?")
            capture("stage")
            click("Next")
            find("How did you test your idea?")
            click("Hint")
            find("Build your point")
            capture("hint")
            click("Got it")
            click("Result")
            find("What did you find?")
            capture("result")
            click("Back")
            find("How did you test your idea?")
            click("End & review")
            find("Recent reviews")
            capture("reviews")
            click("Interview")
            capture("filtered")
            find("1 take · 00:30 total")
            click("Tell me about a challenge you solved.")
            find("Opened Interview")
        }
    }

    @Test fun bundledLinePractice(){
        val app=instrumentation.targetContext
        val samples=java.nio.ByteBuffer.wrap(app.assets.open("viva.pcm").use{it.readBytes()})
            .order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val report=Rehearsal(Speech.load(app),"Viva").use { session ->
            val frame=ShortArray(1600)
            while(samples.remaining()>=frame.size){samples.get(frame);session.feed(frame)}
            session.finish()
        }
        val lines=report.practiceLines()
        assertTrue("Packaged viva should produce a usable pause",lines.isNotEmpty())
        val line=lines.values.first{it.moment.label=="Long pause"}
        assertTrue(report.transcript.contains(line.before+" "+line.after))
        assertFalse((line.before+" "+line.after).contains("d r"))
        assertTrue((line.before+" "+line.after).contains("study group"))
        assertTrue(report.copy(transcript="",wordStarts=emptyList()).practiceLines().isEmpty())
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            scenario.onActivity{activity->activity.setContent{
                MaterialTheme(colorScheme=if(night)darkColorScheme(primary=gold) else lightColorScheme(primary=ink)){
                    Surface(color=paper,contentColor=ink,modifier=Modifier.fillMaxSize()){
                        Column(Modifier.safeDrawingPadding().padding(20.dp)){
                            LinePracticeButton(line,true)
                        }
                    }
                }
            }}
            click("Practise this line")
            find(line.before)
            find(line.after)
            find("Start guide")
            capture("line")
            click("Use slower pace")
            find("Use normal pace")
            click("Start guide")
            find("Stop guide")
            capture("line-active")
            click("Stop guide")
            click("Use normal pace")
            click("Start guide")
            SystemClock.sleep((line.readingMs(line.before,false)+line.readingMs(line.after,false)+850).toLong())
            find("Repeat guide")
            capture("line-done")
            click("Repeat guide")
            click("Back")
            find("Practise this line")
        }
    }
}
