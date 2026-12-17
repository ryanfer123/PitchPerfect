package com.honeypotato.pitchperfect

import android.content.Context
import android.hardware.*
import android.view.Surface
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.*

internal data class StandAngle(val roll:Float,val lean:Float){
    val flat get()=abs(lean)>55
    val ready get()=abs(roll)<=5 && abs(lean)<=18
    val message get()=when{
        flat -> "Stand your phone upright"
        abs(roll)>90 -> "Turn the phone upright"
        abs(roll)>5 -> "Straighten the phone"
        abs(lean)>18 -> "Reduce the tilt"
        else -> "You’re lined up"
    }
}

internal fun standAngle(x:Float,y:Float,z:Float,rotation:Int):StandAngle?{
    if(!x.isFinite() || !y.isFinite() || !z.isFinite() || sqrt(x*x+y*y+z*z) !in 7f..12f)return null
    val (right,up)=when(rotation){
        Surface.ROTATION_90 -> -y to x
        Surface.ROTATION_180 -> -x to -y
        Surface.ROTATION_270 -> y to -x
        else -> x to y
    }
    val factor=180f/PI.toFloat()
    return StandAngle(atan2(right,up)*factor,atan2(z,hypot(right,up))*factor)
}

@Composable internal fun PhoneSetup(close:()->Unit){
    val context=LocalContext.current
    val view=LocalView.current
    val owner=LocalLifecycleOwner.current
    var angle by remember{mutableStateOf<StandAngle?>(null)}
    var unavailable by remember{mutableStateOf(false)}
    DisposableEffect(owner,view){
        val sensors=context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor=sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)?:sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener=object:SensorEventListener{
            val filtered=FloatArray(3)
            var initial=true
            override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
            override fun onSensorChanged(event:SensorEvent){
                for(i in 0..2)filtered[i]=if(initial)event.values[i] else filtered[i]*.65f+event.values[i]*.35f
                initial=false
                angle=standAngle(filtered[0],filtered[1],filtered[2],view.display?.rotation?:0)
            }
        }
        val observer=LifecycleEventObserver{_,event->
            when(event){
                Lifecycle.Event.ON_RESUME->{
                    listener.initial=true
                    unavailable=sensor==null || !sensors.registerListener(listener,sensor,SensorManager.SENSOR_DELAY_UI)
                }
                Lifecycle.Event.ON_PAUSE->{sensors.unregisterListener(listener);angle=null}
                else->Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer);sensors.unregisterListener(listener)}
    }
    val face=FontFamily(Font(R.font.dm))
    val reading=angle
    val roll by animateFloatAsState(if(reading?.flat==false)reading.roll.coerceIn(-45f,45f) else 0f,
        tween(115),label="phone angle")
    PitchDialog("Phone setup",close){
        Column(Modifier.fillMaxWidth().background(panelInk,RoundedCornerShape(22.dp)).padding(17.dp),
            horizontalAlignment=Alignment.CenterHorizontally){
            Canvas(Modifier.fillMaxWidth().height(134.dp)){
                val w=54.dp.toPx()
                val h=103.dp.toPx()
                val tint=if(reading?.ready==true)leaf else gold
                drawLine(cream.copy(.42f),Offset(0f,center.y),Offset(size.width,center.y),2.dp.toPx())
                for(i in -4..4){
                    val offset=i*24.dp.toPx()
                    drawLine(cream.copy(.32f),center+Offset(offset,-4.dp.toPx()),center+Offset(offset,4.dp.toPx()),1.dp.toPx())
                }
                rotate(-roll){
                    drawRoundRect(tint,center-Offset(w/2,h/2),Size(w,h),CornerRadius(11.dp.toPx()))
                    val inset=4.dp.toPx()
                    drawRoundRect(charcoal,center-Offset(w/2-inset,h/2-inset),Size(w-2*inset,h-2*inset),CornerRadius(8.dp.toPx()))
                    drawCircle(tint,2.dp.toPx(),center-Offset(0f,h*.40f))
                    drawLine(tint,center-Offset(w*.32f,0f),center+Offset(w*.32f,0f),3.dp.toPx())
                    drawCircle(tint,6.dp.toPx(),center)
                }
            }
            Text(when{unavailable->"Use a stable stand";reading==null->"Hold still for a moment";else->reading.message},
                fontFamily=face,fontSize=19.sp,color=cream)
            if(reading!=null&&!reading.flat)Text("Side ${abs(reading.roll).roundToInt()}°   ·   Tilt ${abs(reading.lean).roundToInt()}°",
                color=gold,fontSize=17.sp,modifier=Modifier.padding(top=6.dp))
        }
        Text("Prop the phone at eye level. Keep your face and shoulders in view.",Modifier.padding(vertical=12.dp),fontSize=17.sp,lineHeight=23.sp)
        Text("Camera and microphone stay off during setup.",fontSize=16.sp,color=muted)
        DialogAction("Back to settings",action=close)
    }
}
