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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.*
import org.junit.Test

class NavGestureTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ui = inst.uiAutomation
    private var start = 0L

    private fun bounds(node: AccessibilityNodeInfo?, name: String): Rect? {
        if (node == null) return null
        if (node.packageName == inst.targetContext.packageName && (node.text?.toString() == name || node.contentDescription?.toString() == name)) {
            return Rect().also { node.getBoundsInScreen(it) }
        }
        for (i in 0 until node.childCount) bounds(node.getChild(i), name)?.let { return it }
        return null
    }

    private fun tab(name: String): Rect {
        repeat(40) {
            bounds(ui.rootInActiveWindow, name)?.let { return it }
            SystemClock.sleep(100)
        }
        error("Missing tab $name")
    }

    private fun touch(action: Int, x: Int, y: Int) {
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

    private fun capture(name: String) {
        SystemClock.sleep(220)
        assertEquals(inst.targetContext.packageName, ui.rootInActiveWindow?.packageName)
        File(inst.targetContext.filesDir, "nav-$name.png").outputStream().use {
            ui.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun press(name: String) {
        val r = tab(name)
        touch(MotionEvent.ACTION_DOWN, r.centerX(), r.centerY())
        touch(MotionEvent.ACTION_UP, r.centerX(), r.centerY())
    }

    private fun slide(from: String, to: String, beforeRelease: () -> Unit = {}) {
        val a = tab(from)
        val b = tab(to)
        val y = a.centerY()
        touch(MotionEvent.ACTION_DOWN, a.centerX(), y)
        for (i in 1..12) touch(MotionEvent.ACTION_MOVE, a.centerX() + (b.centerX()-a.centerX())*i/12, y)
        beforeRelease()
        touch(MotionEvent.ACTION_UP, b.centerX(), y)
    }

    private fun fill(value: String) {
        fun find(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null) return null
            if (node.packageName == inst.targetContext.packageName && node.isEditable) return node
            for (i in 0 until node.childCount) find(node.getChild(i))?.let { return it }
            return null
        }
        val input = requireNotNull(find(ui.rootInActiveWindow))
        val args = android.os.Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        assertTrue(input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args))
        SystemClock.sleep(400)
    }

    private fun expectOpening(person: Panel) {
        tab(person.title)
        val until=SystemClock.elapsedRealtime()+35000
        if(Gemma.ready(inst.targetContext)){
            while(SystemClock.elapsedRealtime()<until){
                if(bounds(ui.rootInActiveWindow,"Type instead")!=null)return
                SystemClock.sleep(200)
            }
            capture("failed-panel")
            error("Generation failed for ${person.title}")
        }
    }

    @Test fun slideModesAndPanel() {
        ActivityScenario.launch(MainActivity::class.java).use {
            tab("Start practice")
            SystemClock.sleep(500)
            press("Viva")
            tab("Problem")
            capture("before-swipe")
            slide("Viva", "Pitch") { tab("Problem") }
            capture("after-swipe")
            tab("Solution")
            slide("Pitch", "Interview")
            tab("Impact")
            press("Viva")
            tab("Problem")
        }
    }

    @Test fun panelTopicsAndSpeakingTime(){
        ActivityScenario.launch(MainActivity::class.java).use {
            tab("Start practice")
            SystemClock.sleep(600)
            press("Training")
            tab("Talk to Pip")
            assertNull(bounds(ui.rootInActiveWindow,"Ask Pip"))
            capture("training")
            slide("Tools", "All drills")
            slide("All drills", "Tools")
            press("Sparring")
            tab("Choose a panel")
            tab("Study groups")
            capture("panel-topic")
            press("Study groups")
            capture("generating")
            if(Gemma.ready(inst.targetContext)){
                val until=SystemClock.elapsedRealtime()+35000
                while(bounds(ui.rootInActiveWindow,"Type instead")==null && SystemClock.elapsedRealtime()<until)SystemClock.sleep(200)
                tab("Type instead")
            }else press("Use guided prompts")
            capture("panel")
            tab("Timed drill · 2 min")
            // The generated opening can reflow the panel above the slider.
            if(android.os.Build.VERSION.SDK_INT>=33)ui.clearCache()
            slide("2 minutes speaking time","5 minutes speaking time")
            capture("duration")
            tab("Timed drill · 5 min")
            SystemClock.sleep(400)
            if(android.os.Build.VERSION.SDK_INT>=33)ui.clearCache()
            press("1 minute speaking time")
            capture("duration-one")
            tab("Timed drill · 1 min")
            press("Live interview")
            tab("Front camera")
            tab("01:00")
            tab("Begin interview")
            capture("live-setup")
            press("Back to panel")
            tab("Speaking time")
            for (person in Panel.entries.drop(1)) {
                slide(Panel.entries[person.ordinal - 1].title, person.title)
                press(when(person){
                    Panel.Recruiter->"Software engineering"
                    Panel.Client->"Library booking"
                    Panel.Judge->"Campus transport"
                    Panel.Debater->"Digital privacy"
                    else->"Study groups"
                })
                expectOpening(person)
            }
            slide("Debate rival", "Placement officer")
            expectOpening(Panel.Recruiter)
            slide("Standard", "Tough")
            tab("Defend a choice against an objection.")
            if (Gemma.ready(inst.targetContext)) {
                expectOpening(Panel.Recruiter)
                press("Set your own opening")
                fill("What did you learn at your internship?")
                tab("Clear question")
                capture("custom")
                press("Hackathon judge")
                expectOpening(Panel.Judge)
                tab("Set your own opening")
                assertNull(bounds(ui.rootInActiveWindow, "Clear question"))
                press("Placement officer")
                tab("What did you learn at your internship?")
                press("Clear question")
                expectOpening(Panel.Recruiter)
                tab("Ask your own question")
                assertNull(bounds(ui.rootInActiveWindow, "Clear question"))
            }
            press("Close")
            tab("Teleprompter")
        }
    }

    @Test fun generateAndReadLocalTalk() {
        org.junit.Assume.assumeTrue(Gemma.ready(inst.targetContext))
        ActivityScenario.launch(MainActivity::class.java).use {
            tab("Start practice")
            SystemClock.sleep(500)
            press("Training")
            press("Teleprompter")
            capture("editor")
            press("Use a sample")
            press("Write with Pip")
            tab("Generate script")
            capture("topic")
            fill("Saving water in a college hostel")
            tab("Saving water in a college hostel")
            slide("Talk", "Story")
            press("Talk")
            capture("writer")
            press("Generate script")
            tab("Stop writing")
            val started = SystemClock.uptimeMillis()
            while (bounds(ui.rootInActiveWindow, "Replace script") == null) {
                check(SystemClock.uptimeMillis() - started < 125000)
                check(bounds(ui.rootInActiveWindow, "Generate script") == null)
                SystemClock.sleep(350)
            }
            inst.sendStatus(0, android.os.Bundle().apply {
                putString("stream", "Draft ready in ${SystemClock.uptimeMillis()-started} ms\n")
            })
            tab("Edit topic")
            capture("draft")
            press("Replace script")
            tab("Undo replacement")
            capture("accepted")
            press("Start reading")
            SystemClock.sleep(2850)
            capture("moving")
            SystemClock.sleep(500)
            capture("moved")
            press("Pause")
            tab("Resume")
            press("Next line")
            press("Previous line")
            press("Restart script")
            capture("reader")
            press("Edit script")
            press("Undo replacement")
            press("Close")
            tab("Sparring")
        }
    }

    @Test fun coachAndGoals() {
        ActivityScenario.launch(MainActivity::class.java).use {
            tab("Start practice")
            SystemClock.sleep(500)
            press("Ask Pip")
            tab("Practice goal")
            capture("coach")
            press("Practice goal")
            tab("Let Pip choose")
            capture("goal")
            press("Cancel")
            SystemClock.sleep(420)
            tab("Message to Pip")
            fill("How do I explain a result to the examiner?")
            capture("message")
            press("Send to Pip")
            tab("Stop reply")
            capture("typing")
            val start = SystemClock.uptimeMillis()
            while (bounds(ui.rootInActiveWindow, "Send to Pip") == null) {
                check(SystemClock.uptimeMillis()-start < 95000)
                SystemClock.sleep(200)
            }
            tab("Pip")
            SystemClock.sleep(400)
            capture("reply")
            press("Back")
            tab("Start practice")
        }
    }

    @Test fun freshChallenges() {
        val app = inst.targetContext
        val name = "rotation-test-" + java.util.UUID.randomUUID()
        val prefs = app.getSharedPreferences(name, 0)
        fun rotation() = DrillRotation(prefs, "fixture")
        try {
            val angles = mutableSetOf<String>()
            repeat(6) {
                assertTrue(angles.add(rotation().challengePrompt("Interview")))
                rotation().finish("coach.Interview")
            }
            for (mode in wordModes.keys + "Word duel") {
                val previous = rotation().wordRound(mode)
                rotation().finishWords(mode)
                assertTrue(previous.intersect(rotation().wordRound(mode).toSet()).isEmpty())
            }
            for (base in campusDrills) {
                val drill = rotation().begin(base)
                rotation().finish(base.id)
                assertNotEquals(drill.turns, rotation().begin(base).turns)
            }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                fun open(key: Int) {
                    scenario.onActivity { activity ->
                        activity.setContent {
                            MaterialTheme {
                                key(key) {
                                    Column(Modifier.fillMaxSize().background(paper).safeDrawingPadding()) {
                                        KeywordChallenge(remember { rotation() }) {}
                                    }
                                }
                            }
                        }
                    }
                }
                open(0)
                tab(stories.first().question)
                fill("A lunch token saves time.")
                tab("Next challenge")
                press("Next challenge")
                tab(stories[1].question)
                open(1)
                tab(stories[1].question)
                assertEquals(1, rotation().nextStory())
                assertEquals(0, DrillRotation(prefs, "other").nextStory())
                val seen = mutableSetOf(0)
                repeat(stories.size - 1) {
                    val current = rotation().nextStory()
                    assertTrue(seen.add(current))
                    rotation().completeStory(current)
                }
                assertEquals(0, rotation().nextStory())
            }
        } finally { app.deleteSharedPreferences(name) }
    }

    @Test fun practiceStepsStayAligned() {
        ActivityScenario.launch(MainActivity::class.java).use {
            fun press(rect: Rect) {
                touch(MotionEvent.ACTION_DOWN, rect.centerX(), rect.centerY())
                touch(MotionEvent.ACTION_UP, rect.centerX(), rect.centerY())
            }
            fun centres(mode: String) = stages(mode).map {
                val rect = tab(it)
                rect.centerX() to rect.centerY()
            }
            fun displayed(node: AccessibilityNodeInfo?, next: Rect): String? {
                if (node == null || node.packageName != inst.targetContext.packageName) return null
                val r = Rect().also { node.getBoundsInScreen(it) }
                val text = node.text?.toString()
                if (!text.isNullOrBlank() && text != preparingLabel && r.right <= next.left &&
                    r.top <= next.centerY() && next.centerY() <= r.bottom) return text
                for (i in 0 until node.childCount) displayed(node.getChild(i), next)?.let { return it }
                return null
            }
            fun awaitPrompt(previous: String?): String {
                val deadline = SystemClock.uptimeMillis() + 30000L
                while (SystemClock.uptimeMillis() < deadline) {
                    val root = ui.rootInActiveWindow
                    val next = bounds(root, "Next question")
                    val current = next?.let { displayed(root, it) }
                    if (current != null && current != previous) {
                        SystemClock.sleep(280)
                        if (bounds(ui.rootInActiveWindow, current) != null) return current
                    }
                    SystemClock.sleep(100)
                }
                error("Practice did not display a new question")
            }
            tab("Start practice")
            SystemClock.sleep(500)
            press(tab("Viva"))
            val initial = centres("Viva")
            val button = tab("Start practice")
            var last: String? = null
            for (mode in listOf("Viva", "Interview", "Pitch")) {
                press(tab(mode))
                press(tab("Choose a topic"))
                if(mode=="Viva")capture("subject")
                press(tab(when(mode){"Viva"->"Database design";"Pitch"->"Campus transport";else->"Software engineering"}))
                repeat(2) { index ->
                    if (index > 0) press(tab("Next question"))
                    val q = awaitPrompt(last)
                    if(index==0)capture("subject-$mode")
                    assertEquals(mode, initial, centres(mode))
                    assertEquals(mode, button, tab("Start practice"))
                    last = q
                }
            }
            press(tab("Viva"))
        }
    }

    @Test fun hapticsAcrossThreeAndFiveChoices() {
        val pulses = CopyOnWriteArrayList<Pair<Boolean, Boolean>>()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme {
                        val host = LocalView.current
                        Column(Modifier.fillMaxSize().background(paper).safeDrawingPadding()) {
                            for (count in listOf(3, 5)) {
                                var choice by remember { mutableIntStateOf(0) }
                                SlidingChoices(count, choice, { choice = it }, feedback = { slide ->
                                    pulses.add(slide to host.navHaptic(slide))
                                }) { i, _, color ->
                                    androidx.compose.material3.Text("C$count-$i", color = color)
                                }
                            }
                        }
                    }
                }
            }
            tab("C3-0")
            slide("C3-0", "C3-2")
            press("C3-1")
            slide("C5-0", "C5-4")
            press("C5-0")
            assertEquals(listOf(true,true,false,true,true,true,true,false), pulses.map { it.first })
            inst.sendStatus(0, android.os.Bundle().apply {
                putString("stream", "Selector haptic API accepted ${pulses.count { it.second }}/${pulses.size} events\n")
            })
        }
    }

    @Test fun tapDragReverseCancelAndDisable() {
        val pages = CopyOnWriteArrayList<String>()
        val pulses = CopyOnWriteArrayList<Pair<Boolean, Boolean>>()
        val enabled = mutableStateOf(true)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme {
                        var page by remember { mutableStateOf("home") }
                        val host = LocalView.current
                        Column(Modifier.fillMaxSize().background(paper).safeDrawingPadding()) {
                            Spacer(Modifier.weight(1f))
                            Navigation(page, enabled.value, feedback = { slide ->
                                pulses.add(slide to host.navHaptic(slide))
                            }) { pages.add(it); page = it }
                        }
                    }
                }
            }
            val home = tab("Practice")
            val training = tab("Training").centerX()
            val progress = tab("Progress").centerX()
            val account = tab("Account").centerX()
            val y = home.centerY()
            fun down(x: Int) = touch(MotionEvent.ACTION_DOWN, x, y)
            fun move(x: Int) = touch(MotionEvent.ACTION_MOVE, x, y)
            fun up(x: Int) = touch(MotionEvent.ACTION_UP, x, y)
            down(training)
            capture("held")
            up(training)
            assertEquals(listOf("training"), pages.toList())
            down(training)
            move(progress)
            capture("slide")
            move(account)
            assertEquals(1, pages.size)
            up(account)
            capture("landed")
            assertEquals(listOf("training", "account"), pages.toList())
            assertEquals(listOf(false, true, true), pulses.map { it.first })
            down(account)
            move(progress)
            move(training)
            move(progress)
            up(progress)
            assertEquals(listOf("training", "account", "history"), pages.toList())
            down(progress)
            move(training)
            touch(MotionEvent.ACTION_CANCEL, training, y)
            SystemClock.sleep(300)
            assertEquals(3, pages.size)
            down(progress)
            up(progress)
            assertEquals(listOf("training", "account", "history", "history"), pages.toList())
            val count = pulses.size
            scenario.onActivity { enabled.value = false }
            SystemClock.sleep(300)
            down(training)
            up(training)
            down(progress)
            move(training)
            up(training)
            assertEquals(4, pages.size)
            assertEquals(count, pulses.size)
            inst.sendStatus(0, android.os.Bundle().apply {
                putString("stream", "Haptic API accepted ${pulses.count { it.second }}/${pulses.size} events\n")
            })
        }
    }
}
