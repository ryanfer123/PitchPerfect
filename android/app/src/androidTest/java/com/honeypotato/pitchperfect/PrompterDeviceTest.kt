package com.honeypotato.pitchperfect

import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class PrompterDeviceTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private fun log(message: String) {
        inst.sendStatus(0, android.os.Bundle().apply { putString("stream", message + "\n") })
    }

    @Test fun timedReading() {
        val context = inst.targetContext
        org.junit.Assume.assumeTrue(Gemma.ready(context))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            val model = Gemma(context)
            val topics = listOf("Saving water in a college hostel", "A student book exchange for our campus",
                "A rainy journey to a first job interview in Mumbai")
            runBlocking {
                try {
                    topics.forEachIndexed { i, topic ->
                        val seconds = (i+1)*30
                        var calls = 0
                        val draft = withTimeout(120000) {
                            composeTimedDraft(topic, ScriptStyle.entries[i], seconds, 120) { prompt, pass ->
                                calls++
                                val result = model.script(prompt, 57+i+pass) {}
                                log("Pass $calls produced ${wordCount(result.text)} words")
                                result.text
                            }
                        }
                        log("Target $seconds s. ${draft.count} words at ${draft.pace} wpm. ${draft.text}")
                        assertTrue(draft.fits)
                        val done = CountDownLatch(1)
                        var time = 0L
                        var frames = 0
                        var worst = 0L
                        scenario.onActivity { activity ->
                            activity.setContent {
                                MaterialTheme { key(seconds) {
                                    val progress = remember { mutableDoubleStateOf(0.0) }
                                    val duration = seconds * 1000L
                                    var playing by remember { mutableStateOf(true) }
                                    LaunchedEffect(Unit) {
                                        val start = withFrameNanos { it }
                                        var previous = start
                                        while (progress.doubleValue < 1.0) {
                                            val now = withFrameNanos { it }
                                            frames++
                                            worst = maxOf(worst, now-previous)
                                            previous = now
                                        }
                                        time = (previous-start)/1000000
                                        done.countDown()
                                    }
                                    PrompterClock(playing, duration, progress, { playing = false }) { playing = false }
                                    Column(Modifier.fillMaxSize().background(paper).safeDrawingPadding().padding(20.dp)) {
                                        RollingScript("Teleprompter", draft.text, 32, duration, playing, progress) { playing = false }
                                    }
                                } }
                            }
                        }
                        assertTrue(done.await(seconds + 6L, TimeUnit.SECONDS))
                        log("Playback $seconds s measured ${time}ms, $frames frame callbacks, max gap ${worst/1000000}ms")
                        assertEquals(seconds * 1000.0, time.toDouble(), 150.0)
                    }
                } finally { model.release() }
            }
        }
    }
}
