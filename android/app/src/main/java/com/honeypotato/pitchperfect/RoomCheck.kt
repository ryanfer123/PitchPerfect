package com.honeypotato.pitchperfect

import android.Manifest.permission.RECORD_AUDIO
import android.content.pm.PackageManager
import android.hardware.*
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import kotlin.math.*

private val labelFace=FontFamily(Font(R.font.dm))
private val roomTitle get()=tr("Room check","कमरे की जाँच","खोलीची तपासणी","அறை சோதனை")

@Composable internal fun RoomEntry(enabled:Boolean){
    var open by remember { mutableStateOf(false) }
    val title=roomTitle
    val host=LocalView.current
    IconButton({host.navHaptic(false);open=true},enabled=enabled,modifier=Modifier.semantics{contentDescription=title}){
        val tint=if(night)gold else charcoal
        Canvas(Modifier.size(37.dp).background(wash,CircleShape).padding(8.dp)){
            listOf(.24f,.59f,.92f,.45f,.23f).forEachIndexed { i,h->
                val x=size.width*(.10f+i*.2f)
                drawLine(tint,Offset(x,center.y*(1-h)),Offset(x,center.y*(1+h)),2.35.dp.toPx(),StrokeCap.Round)
            }
        }
    }
    if(open)RoomCheck{open=false}
}

@Composable private fun PositionGuide(){
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val view=LocalView.current
    var angle by remember{mutableStateOf<StandAngle?>(null)}
    var dim by remember{mutableStateOf<Boolean?>(null)}
    DisposableEffect(owner,view){
        val sm=context.getSystemService(SensorManager::class.java)
        val gravity=sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?:sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener=object:SensorEventListener{
            override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int)=Unit
            override fun onSensorChanged(event:SensorEvent){
                val v=event.values
                if(event.sensor.type==Sensor.TYPE_LIGHT){
                    if(v.isNotEmpty() && v[0].isFinite() && v[0]>=0) dim=needsMoreLight(v[0],dim)
                }else if(v.size>=3)angle=standAngle(v[0],v[1],v[2],view.display?.rotation?:0)
            }
        }
        val observer=LifecycleEventObserver{_,event->
            when(event){
                Lifecycle.Event.ON_RESUME->listOfNotNull(gravity,sm?.getDefaultSensor(Sensor.TYPE_LIGHT)).forEach{
                    runCatching{sm?.registerListener(listener,it,180000)}
                }
                Lifecycle.Event.ON_PAUSE->{sm?.unregisterListener(listener);angle=null;dim=null}
                else->Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer);sm?.unregisterListener(listener)}
    }
    val pose=angle
    val direction=when {
        pose==null->tr("Set your phone at eye level","फ़ोन आँखों की ऊँचाई पर रखें","फोन डोळ्यांच्या उंचीवर ठेवा","போனைக் கண் உயரத்தில் வைக்கவும்")
        pose.ready->tr("Phone is level","फ़ोन सीधा है","फोन सरळ आहे","போன் நேராக உள்ளது")
        pose.flat || abs(pose.roll)>90->tr("Stand your phone up","फ़ोन खड़ा करें","फोन उभा करा","போனை நிமிர்த்தவும்")
        abs(pose.roll)>5->tr("Straighten your phone","फ़ोन सीधा करें","फोन सरळ करा","போனை நேராக்கவும்")
        else->tr("Reduce the tilt","झुकाव कम करें","कल कमी करा","சாய்வைக் குறைக்கவும்")
    }
    Row(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically){
        Penguin(Modifier.size(68.dp),mode=if(dim==true)1 else 0,look=PipLook.Guide)
        Column(Modifier.weight(1f).padding(start=10.dp)){
            Text(direction,fontFamily=labelFace,fontSize=18.sp,lineHeight=23.sp)
            val tip=when(dim){
                null->tr("Face a window or lamp.","चेहरा रोशनी की ओर रखें।","चेहरा उजेडाकडे ठेवा.","ஒளியை நோக்கி அமரவும்.")
                true->tr("It’s a bit dark. Try facing a window.","थोड़ा अँधेरा है। खिड़की की तरफ़ मुड़ें।","थोडा अंधार आहे. खिडकीकडे तोंड करा.","வெளிச்சம் குறைவு. சன்னலை நோக்கி அமரவும்.")
                false->tr("The room looks bright enough.","यहाँ काफ़ी रोशनी है।","इथे पुरेसा उजेड आहे.","இங்கே போதுமான வெளிச்சம் உள்ளது.")
            }
            androidx.compose.animation.Crossfade(tip,Modifier.padding(top=3.dp).semantics{liveRegion=LiveRegionMode.Polite},label="Pip lighting tip"){
                Text(it,fontSize=16.sp,lineHeight=21.sp,color=muted)
            }
        }
    }
}

@Composable internal fun SoundPanel(meter:Meter?,result:RoomResult?,active:Boolean){
    val tick=meter?.tick?:0
    val title=when{
        active && tick<20->tr("Stay quiet","शांत रहें","शांत रहा","அமைதியாக இருங்கள்")
        active->tr("Say your first line","पहली लाइन बोलें","पहिलं वाक्य बोला","முதல் வரியைச் சொல்லவும்")
        else->when(result?.state){
            SoundCheck.CLEAR->tr("Voice stands out","आवाज़ साफ़ है","आवाज स्पष्ट आहे","குரல் தெளிவாக உள்ளது")
            SoundCheck.NOISY->tr("Move somewhere quieter","शांत जगह चुनें","शांत जागा निवडा","அமைதியான இடத்திற்குச் செல்லவும்")
            SoundCheck.CLIPPING->tr("Step back a little","थोड़ा पीछे हटें","थोडे मागे जा","சற்று பின்னால் செல்லவும்")
            SoundCheck.LOW->tr("Move closer to the mic","माइक के पास आएँ","माइकजवळ या","மைக் அருகில் வரவும்")
            SoundCheck.MUTED->tr("Check mic access","माइक की अनुमति जाँचें","माइकची परवानगी तपासा","மைக் அனுமதியைச் சரிபார்க்கவும்")
            null->tr("How do you sound?","आवाज़ कैसी है?","आवाज कसा आहे?","குரல் எப்படி உள்ளது?")
        }
    }
    Column(Modifier.fillMaxWidth().background(panelInk,RoundedCornerShape(23.dp)).padding(19.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(title,Modifier.weight(1f).semantics{liveRegion=LiveRegionMode.Polite},fontFamily=labelFace,fontSize=21.sp,lineHeight=26.sp,color=cream)
            if(active)Text("${((if(tick<20)20 else 50)-tick+9)/10} s",color=gold,fontSize=18.sp,fontFamily=labelFace)
        }
        if(meter!=null)VoiceRibbon(meter,Modifier.fillMaxWidth().height(63.dp))
        else Canvas(Modifier.fillMaxWidth().height(68.dp)){
            // Illustration of the two steps, never presented as a measurement.
            repeat(46){i->
                val x=(i+.5f)/46
                val a=if(x<.4f).04f else .08f+abs(sin(x*16f)*sin(x*123f))*.8f
                drawLine(if(x<.4f)cream.copy(.45f) else gold,Offset(size.width*x,center.y*(1-a)),
                    Offset(size.width*x,center.y*(1+a)),3.dp.toPx(),StrokeCap.Round)
            }
        }
        if(active) LinearProgressIndicator(progress={tick/50f},modifier=Modifier.fillMaxWidth(),color=gold,trackColor=cream.copy(.18f))
        else if(result?.state==SoundCheck.CLEAR)Text(tr("Ready to practise","अभ्यास शुरू करें","सरावासाठी तयार","பயிற்சிக்குத் தயார்"),color=leaf,fontSize=16.sp)
        else Text(tr("2 seconds of quiet, then speak for 3.","२ सेकंड शांत रहें, फिर ३ सेकंड बोलें।","२ सेकंद शांत रहा, मग ३ सेकंद बोला.","2 வினாடி அமைதி, பிறகு 3 வினாடி பேசவும்."),color=cream,fontSize=16.sp,lineHeight=21.sp)
    }
}

@Composable internal fun RoomCheck(close:()->Unit){
    val owner=LocalLifecycleOwner.current
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var job by remember{mutableStateOf<Job?>(null)}
    var meter by remember{mutableStateOf<Meter?>(null)}
    var result by remember{mutableStateOf<RoomResult?>(null)}
    var error by remember{mutableStateOf(false)}
    fun cancel(){job?.cancel();job=null;meter=null;result=null}
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP && job!=null)cancel()}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer);job?.cancel()}
    }
    fun start(){
        if(job!=null || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))return
        RoomCalibration.clear()
        error=false;result=null;meter=Meter(0,0f,"",0)
        job=scope.launch{
            try{
                val (input,check)=withContext(Dispatchers.IO){
                    val run=currentCoroutineContext().job
                    val sample=RoomSample()
                    var route:MicRoute?=null
                    captureFrames({run.isActive && sample.ticks<50},{id->
                        check(sample.ticks==0 || route==id)
                        route=id
                    }){frame->
                        val reading=sample.accept(frame)
                        if(run.isActive)meter=reading
                    }
                    ensureActive()
                    route to sample.finish()
                }
                RoomCalibration.save(input,check,SystemClock.elapsedRealtime())
                result=check
                job=null
            }catch(e:CancellationException){throw e}
            catch(_:Exception){error=true;job=null;meter=null}
        }
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){ok->
        if(ok)start() else error=true
    }
    val active=job!=null
    Sheet(roomTitle,{cancel();close()}){
        SoundPanel(meter,result,active)
        Spacer(Modifier.height(10.dp))
        MainButton(when{
            active->tr("Stop","रोकें","थांबा","நிறுத்து")
            result!=null->tr("Check again","फिर जाँचें","पुन्हा तपासा","மீண்டும் சோதிக்கவும்")
            else->tr("Test mic · 5 sec","माइक जाँचें · ५ सेकंड","माइक तपासा · ५ सेकंद","மைக் சோதனை · 5 வி")
        },true,if(active)"Stop" else "Mic"){
            if(active)cancel()
            else if(context.checkSelfPermission(RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)start()
            else permission.launch(RECORD_AUDIO)
        }
        Text(if(error)tr("Check microphone access and try again.","माइक की अनुमति जाँचें और फिर कोशिश करें।","माइकची परवानगी तपासा आणि पुन्हा करा.","மைக் அனுமதியைச் சரிபார்த்து மீண்டும் முயலவும்.")
            else tr("No audio is saved.","आवाज़ सेव नहीं होती।","ध्वनी जतन होत नाही.","ஒலி சேமிக்கப்படாது."),
            Modifier.padding(top=9.dp,bottom=12.dp),color=muted,fontSize=16.sp)
        HorizontalDivider(color=muted.copy(.2f))
        PositionGuide()
        if(!active && context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT))CameraCheckButton()
    }
}
