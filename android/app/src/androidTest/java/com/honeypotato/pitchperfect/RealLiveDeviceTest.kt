package com.honeypotato.pitchperfect

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.*
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.camera.view.PreviewView
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

// Explicit device-only opt-in. Rehearsal.sample feeds packaged PCM, never AudioRecord.
// Only stream state and the app's displayed cues are retained. No screenshot or camera frame.
class RealLiveDeviceTest {
    private val inst=InstrumentationRegistry.getInstrumentation()
    private val context=inst.targetContext
    private fun preview(view:View):PreviewView?{
        if(view is PreviewView)return view
        if(view is ViewGroup)for(i in 0 until view.childCount)preview(view.getChildAt(i))?.let{return it}
        return null
    }
    private fun labels(node:AccessibilityNodeInfo?,out:MutableList<String>){
        if(node==null || node.packageName!=context.packageName)return
        node.text?.toString()?.takeIf{it.length>2 && !it.contains(":")}?.let{out.add(it)}
        for(i in 0 until node.childCount)labels(node.getChild(i),out)
    }
    @Test fun cameraWithFixture(){
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("frontCamera")=="fixture")
        assertEquals(PackageManager.PERMISSION_GRANTED,context.checkSelfPermission(Manifest.permission.CAMERA))
        val output=File(context.filesDir,"live-probe.txt")
        output.writeText("Live with synthetic viva audio\n")
        val model=Speech.load(context)
        val repeats=if(InstrumentationRegistry.getArguments().getString("extended")=="yes")2 else 1
        Rehearsal(model,"Viva","How did you test the project?",limit=161*repeats).use{run->
            run.onLocalDecision={line->synchronized(output){output.appendText("decision $line\n")}}
            ActivityScenario.launch(MainActivity::class.java).use{scenario->
                var meter by mutableStateOf(Meter(0,0f,"Getting ready",0))
                var showing by mutableStateOf(true)
                scenario.onActivity{activity->
                    activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    activity.setContent{
                        MaterialTheme(colorScheme=darkColorScheme()){
                            if(showing)SessionStage(run.topic,run.question,run.limit,meter,false,true,"Starting camera",false,run){
                                run.stopped=true
                                showing=false
                            }
                        }
                    }
                }
                var streamed=false
                var last=""
                try{
                    runBlocking{
                        val reader=launch(Dispatchers.IO){
                            while(isActive){
                                var state="waiting"
                                scenario.onActivity{activity->
                                    val view=preview(activity.window.decorView)
                                    if(view!=null){
                                        state="${view.previewStreamState.value} ${view.width}x${view.height}"
                                        if(view.previewStreamState.value==PreviewView.StreamState.STREAMING)streamed=true
                                    }
                                }
                                val words=mutableListOf<String>()
                                if(android.os.Build.VERSION.SDK_INT>=33)inst.uiAutomation.clearCache()
                                val root=inst.uiAutomation.rootInActiveWindow
                                root?.refresh()
                                labels(root,words)
                                val detail=state+" "+words.joinToString(" | ")
                                if(detail!=last){output.appendText("${meter.tick} $detail\n");last=detail}
                                delay(450)
                            }
                        }
                        try{
                            val audio=context.assets.open("viva.pcm").use{it.readBytes()}
                            val start=SystemClock.elapsedRealtime()
                            val frame=ShortArray(1600)
                            repeat(repeats){
                                val pcm=java.nio.ByteBuffer.wrap(audio).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                while(!run.stopped && pcm.remaining()>=frame.size){
                                    pcm.get(frame)
                                    meter=run.feed(frame)
                                    delay(start+meter.tick*100L-SystemClock.elapsedRealtime())
                                }
                            }
                            val report=run.finish()
                            output.appendText("ticks=${report.duration} words=${report.words} posture=${report.postureObserved} cues=${report.events.map{it.label}}\n")
                        }finally{reader.cancelAndJoin()}
                    }
                }finally{scenario.onActivity{showing=false}}
                assertTrue("CameraX did not report streaming",streamed)
            }
        }
    }
}
