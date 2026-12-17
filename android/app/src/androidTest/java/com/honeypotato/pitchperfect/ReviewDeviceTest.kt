package com.honeypotato.pitchperfect

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.unit.*
import androidx.compose.foundation.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Test

abstract class SheetDeviceTestBase {
    protected val inst = InstrumentationRegistry.getInstrumentation()
    protected val ui = inst.uiAutomation
    private var start = 0L

    protected fun bounds(node: AccessibilityNodeInfo?, name: String): Rect? {
        if (node == null) return null
        if (node.packageName == inst.targetContext.packageName && (node.text?.toString() == name || node.contentDescription?.toString() == name)) {
            return Rect().also { node.getBoundsInScreen(it) }
        }
        for (i in 0 until node.childCount) bounds(node.getChild(i), name)?.let { return it }
        return null
    }

    protected fun tab(name: String): Rect {
        repeat(40) {
            bounds(ui.rootInActiveWindow, name)?.let { return it }
            SystemClock.sleep(100)
        }
        error("Missing tab $name")
    }

    protected fun touch(action: Int, x: Int, y: Int) {
        if (action == MotionEvent.ACTION_DOWN) {
            assertEquals(inst.targetContext.packageName, ui.rootInActiveWindow?.packageName)
            start = SystemClock.uptimeMillis()
        }
        val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x.toFloat(), y.toFloat(), 0)
        try {
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            assertTrue(ui.injectInputEvent(event, true))
        } finally { event.recycle() }
        SystemClock.sleep(if (action == MotionEvent.ACTION_UP) 320 else 32)
    }

    protected fun capture(name: String) {
        SystemClock.sleep(220)
        assertEquals(inst.targetContext.packageName, ui.rootInActiveWindow?.packageName)
        File(inst.targetContext.filesDir, "rev87-$name.png").outputStream().use {
            ui.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    protected fun press(name: String) {
        val r = tab(name)
        touch(MotionEvent.ACTION_DOWN, r.centerX(), r.centerY())
        touch(MotionEvent.ACTION_UP, r.centerX(), r.centerY())
    }

    protected fun slide(from: String, to: String, beforeRelease: () -> Unit = {}) {
        val a = tab(from)
        val b = tab(to)
        val y = a.centerY()
        touch(MotionEvent.ACTION_DOWN, a.centerX(), y)
        for (i in 1..12) touch(MotionEvent.ACTION_MOVE, a.centerX() + (b.centerX()-a.centerX())*i/12, y)
        beforeRelease()
        touch(MotionEvent.ACTION_UP, b.centerX(), y)
    }

    protected fun render(content:@Composable ColumnScope.()->Unit,check:()->Unit){
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            scenario.onActivity{activity->activity.setContent {
                MaterialTheme(colorScheme=if(night)darkColorScheme(primary=gold,onSurface=cream)
                    else lightColorScheme(primary=ink,onSurface=ink)){
                    Surface(color=paper,contentColor=ink,modifier=Modifier.fillMaxSize()){
                        Column(Modifier.safeDrawingPadding().padding(horizontal=20.dp, vertical=16.dp)
                            .verticalScroll(rememberScrollState()),content=content)
                    }
                }
            }}
            check()
        }
    }

}

class ReviewDeviceTest:SheetDeviceTestBase() {
    @Test fun compareFromHistoryAndSlideToSingleTake(){
        val now=Report("Interview",300,77,listOf(Moment(120,"Long pause","Pause")),true,
            question="Tell me about a challenge you solved.",date=System.currentTimeMillis())
        val past=now.copy(date=now.date-240000,words=93,
            events=List(3){Moment(it*20,"Possible filler · um","Pause")})
        val rows=listOf(now,past)
        val pairs=comparableTakes(rows,rows.mapNotNull{it.summary()})
        render({
            var review by remember{ mutableStateOf<Report?>(null) }
            if(review==null)RecentReviews(rows,"All",{},{},{},pairs.keys){review=it}
            else Review(review!!,pairs[review!!.date],false,{}){}
        }){
            tab("Compare with last take")
            capture("progress")
            press("Compare with last take")
            tab("Pace (wpm), last 186, now 154")
            tab("Possible fillers, last 3, now 0")
            capture("compare")
            slide("Compare","This take")
            tab("WPM")
            capture("single")
            press("Compare")
            tab("Long pauses, last 0, now 1")
        }
    }

    @Test fun scrubAndRehearseSelectedWords(){
        val take=Report("Viva",150,15,emptyList(),true,
            transcript="we started with one question could shorter queues help students we tested this at lunch",
            wordStarts=List(15){it*10})
        render({Rhythm(take)}){
            tab("“we started with one question”")
            slide("00:00 to 00:05, 60 words per minute","00:10 to 00:15, 60 words per minute")
            tab("“we tested this at lunch”")
            capture("excerpt")
            press("Rehearse this part")
            tab("Back")
            capture("reader")
            press("Back")
            tab("“we tested this at lunch”")
            press("00:05 to 00:10, 60 words per minute")
            tab("“could shorter queues help students”")
        }
    }

    @Test fun sampleCannotDisplayComparison(){
        val take=Report("Viva",180,34,emptyList(),true)
        render({Review(take,take.copy(words=42),true,{error("Unexpected coaching")}){}}){
            tab("Example review")
            tab("WPM")
            assertNull(bounds(ui.rootInActiveWindow,"Compare"))
        }
    }

    @Test fun tipOpensDraftAndOnlyAppearsOnce(){
        val prefs=inst.targetContext.getSharedPreferences("pip-test-"+java.util.UUID.randomUUID(),0)
        val take=Report("Viva",300,72,listOf(Moment(85,"Long pause","")),true,date=System.currentTimeMillis())
        val question=reviewTip(take)!!.question
        try {
            render({
                var draft by remember{mutableStateOf<String?>(null)}
                if(draft!=null){
                    Trainer(TrainerContext("Viva","What changed?",30,175,take,true,initialDraft=draft!!),
                        {draft=null},{},"fixture"){}
                }else{
                    Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                        ReviewBackButton{}
                        Spacer(Modifier.weight(1f))
                        PipButton(take,prefs,"tip",false){draft=it}
                    }
                    Review(take,null,false,{}){}
                }
            }){
                val resting=tab("Ask Pip")
                tab("Ask about 00:08")
                capture("tip")
                assertEquals(resting,tab("Ask Pip"))
                press("Ask about 00:08")
                tab(question)
                tab("Send to Pip")
                capture("draft")
                inst.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
                tab("Viva review")
                SystemClock.sleep(1550)
                assertNull(bounds(ui.rootInActiveWindow,"Ask about 00:08"))
                capture("icon")
                press("Ask Pip")
                tab("Message to Pip")
                assertNull(bounds(ui.rootInActiveWindow,question))
            }
        } finally {prefs.edit().clear().commit()}
    }

    @Test fun chooseGoalWithoutChangingUserSettings(){
        val app=inst.targetContext
        val name="goal-test-"+java.util.UUID.randomUUID()
        val prefs=app.getSharedPreferences(name,0)
        try {
            render({
                val context=androidx.compose.ui.platform.LocalContext.current
                val isolated=remember{object:android.content.ContextWrapper(context){
                    override fun getSharedPreferences(name:String,mode:Int)=prefs
                }}
                CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides isolated){
                    var goal by remember{mutableStateOf(Focus.Auto)}
                    val guest=remember{Account(isolated)}
                    AccountHome(guest,goal,90,175,{goal=it},{},{})
                }
            }){
                tab("Practice goal")
                capture("settings")
                press("Practice goal")
                tab("Save goal")
                SystemClock.sleep(400)
                capture("goal")
                press("Steady volume")
                tab(Focus.Voice.tip)
                capture("voice")
                press("Cancel")
                tab("Session settings")
                assertNull(prefs.getString("pipFocus",null))
                press("Practice goal")
                tab("Save goal")
                SystemClock.sleep(450)
                press("Comfortable posture")
                tab(Focus.Posture.tip)
                press("Save goal")
                tab("Session settings")
                tab("Comfortable posture")
                assertEquals("Posture",prefs.getString("pipFocus",null))
                capture("posture")
            }
        } finally {app.deleteSharedPreferences(name)}
    }
}
