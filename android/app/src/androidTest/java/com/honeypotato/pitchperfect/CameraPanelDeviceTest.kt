package com.honeypotato.pitchperfect

import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import org.junit.Assert.*
import org.junit.Test

/** No liveSession or permission request. Only synthetic positions and audio levels. */
class CameraPanelDeviceTest:SheetDeviceTestBase(){
    @Test fun cameraModeOffAndReview(){
        val sample=Report("Interview",300,56,listOf(
            Moment(70,"Face the camera",""),
            Moment(120,"Hand held high","")
        ),true,postureObserved=true)
        val meter=Meter(298,.5f,"One idea at a time",56,1,0,List(50){i->(.1+.65*kotlin.math.abs(kotlin.math.sin(.17*i)*kotlin.math.cos(.41*i))).toFloat()})
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            scenario.onActivity{activity->activity.setContent{
                var live by remember{mutableStateOf(true)}
                MaterialTheme(colorScheme=if(night)darkColorScheme(primary=gold) else lightColorScheme(primary=ink)){
                    Surface(color=paper,contentColor=ink,modifier=Modifier.fillMaxSize()){
                        if(live)Box(Modifier.fillMaxSize()){
                            // Test-only placeholder, no camera or saved frames.
                            Canvas(Modifier.fillMaxSize()){
                                val w=size.width
                                val h=size.height
                                drawRect(Brush.linearGradient(listOf(Color(0xffb8c7d9),Color(0xff78685f))))
                                drawCircle(Color(0xff574c50),w*.235f,Offset(center.x,h*.36f))
                                drawRoundRect(Color(0xff574c50),Offset(w*.405f,h*.43f),Size(w*.19f,h*.15f))
                                drawRoundRect(Color(0xff334665),Offset(.04f*w,h*.52f),Size(w*.92f,h*.64f),CornerRadius(.32f*w))
                            }
                            SessionStage("Interview","What did your team learn?",600,meter,
                                false,true,"Posture on",false,liveSession=null){live=false}
                        }else Column(Modifier.safeDrawingPadding().padding(20.dp)){
                            CameraReview(sample)
                        }
                    }
                }
            }}
            val off=voiceModeName
            tab(off)
            tab(sessionLabel("End & review"))
            capture("camera-panel")
            press("Action")
            tab(promptFor("Interview",1,false))
            capture("live-action")
            press(off)
            SystemClock.sleep(350)
            tab(sessionLabel("Pauses"))
            tab(voiceModeName)
            tab(promptFor("Interview",1,false))
            tab(stamp(298))
            capture("back-voice")
            press(sessionLabel("End & review"))
            tab(sessionLabel("Camera feedback"))
            tab(stamp(70))
            tab(stamp(120))
            tab(cameraCueLabel("Hand held high"))
        }
    }

    @Test fun pickAndSlide(){
        render({
            var live by remember{mutableStateOf(false)}
            var started by remember{mutableStateOf("")}
            PracticeStart(live,false,{live=it}){started=if(live)"Started live" else "Started voice"}
            Text(started)
        }){
            tab("Voice")
            SystemClock.sleep(500)
            press("Live")
            slide("Live","Voice")
            slide("Voice","Live")
            press("Start practice")
            tab("Started live")
        }
    }
    @Test fun framingNeverHidesPause(){
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            scenario.onActivity{activity->activity.setContent{
                MaterialTheme(colorScheme=darkColorScheme()){
                    Box(Modifier.fillMaxSize()){
                        Canvas(Modifier.fillMaxSize()){
                            drawRect(Brush.linearGradient(listOf(Color(0xff393c48),Color(0xff19161c))))
                            val w=size.width
                            val h=size.height
                            drawCircle(Color(0xff272632),w*.235f,Offset(center.x,h*.36f))
                            drawRoundRect(Color(0xff272632),Offset(w*.405f,h*.43f),Size(w*.19f,h*.15f))
                            drawRoundRect(Color(0xff181c2a),Offset(.04f*w,h*.52f),Size(w*.92f,h*.64f),CornerRadius(.32f*w))
                        }
                        SessionStage("Viva","How did you test the project?",322,
                            Meter(87,.1f,"Long pause",16,1,0,List(48){if(it>24).04f else .47f}),
                            false,true,"Add light in front",false){}
                    }
                }
            }}
            tab(statusLabel("Add light in front"))
            tab("Take a breath. Then finish the thought.")
            capture("dim-pause")
        }
    }
}
