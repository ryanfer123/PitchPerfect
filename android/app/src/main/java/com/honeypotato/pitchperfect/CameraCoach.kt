package com.honeypotato.pitchperfect

import android.Manifest.permission.CAMERA
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

private val face=FontFamily(Font(R.font.dm))
private val lens=Color(0xff11121b)

internal fun statusLabel(status:String):String=when {
    status=="Posture on" -> tr("In frame","फ्रेम में हैं","फ्रेममध्ये आहात","சரியான நிலையில்")
    status=="Add light in front" -> tr("Face a light source","रोशनी की ओर मुँह करें","प्रकाशाकडे तोंड करा","வெளிச்சத்தை நோக்கித் திரும்புங்கள்")
    status=="Steady the phone" -> tr("Steady the phone","फ़ोन स्थिर रखें","फोन स्थिर ठेवा","போனைப் பிடித்த நிலையில் வைக்கவும்")
    status.startsWith("Calibrating") -> tr("Hold still","स्थिर रहें","स्थिर रहा","அசையாமல் இருங்கள்")
    status=="Starting camera" -> tr("Starting camera","कैमरा शुरू हो रहा है","कॅमेरा सुरू होत आहे","கேமரா தொடங்குகிறது")
    status=="Camera unavailable" -> tr("Camera unavailable","कैमरा उपलब्ध नहीं है","कॅमेरा उपलब्ध नाही","கேமரா கிடைக்கவில்லை")
    status=="Pose unavailable" -> tr("Preview only","केवल प्रीव्यू","फक्त पूर्वदृश्य","முன்னோட்டம் மட்டும்")
    else -> tr("Show face and shoulders","चेहरा और कंधे दिखाएँ","चेहरा आणि खांदे दिसू द्या","முகமும் தோள்களும் தெரியட்டும்")
}

internal fun cameraCueLabel(label:String)=when(label){
    "Face the camera"->tr("Face the camera","कैमरे की ओर देखें","कॅमेऱ्याकडे पाहा","கேமராவைப் பாருங்கள்")
    "Hand held high"->tr("Relax your hands","हाथ ढीले छोड़ें","हात सैल सोडा","கைகளைத் தளர்த்துங்கள்")
    else->tr("Relax your shoulders","कंधे ढीले छोड़ें","खांदे सैल सोडा","தோள்களைத் தளர்த்துங்கள்")
}

private val cameraMoments=setOf("Face the camera","Check your posture","Hand held high")
internal fun Report.cameraMoments()=events.filter{it.label in cameraMoments}

// Use the detector's own calibration samples so the indicator can't outpace the camera.
internal fun frameProgress(status:String):Float? {
    if(status=="Posture on")return 1f
    if(!status.startsWith("Calibrating · "))return null
    val samples=status.substringAfter(" · ").substringBefore("/").toIntOrNull() ?: return null
    return (samples/15f).coerceIn(0f,1f)
}

@Composable private fun FrameStatus(status:String,cue:String?){
    val ok=status=="Posture on"
    val label=if(ok && cue!=null)cameraCueLabel(cue) else statusLabel(status)
    val progress=frameProgress(status)
    val tint=if(ok && cue==null)leaf else gold
    Text(label,Modifier.semantics{liveRegion=LiveRegionMode.Polite},
        fontSize=17.sp,lineHeight=21.sp,fontFamily=face,color=tint)
    if(progress!=null && !ok){
        val animated by animateFloatAsState(progress,tween(115),label="Camera alignment")
        LinearProgressIndicator(progress={animated},modifier=Modifier.fillMaxWidth().padding(top=7.dp),
            color=gold,trackColor=cream.copy(alpha=.24f))
    }
}

@Composable private fun CameraViewport(
    session:Rehearsal?,startCamera:Boolean,status:String,
    onStatus:(String)->Unit,cue:(Moment)->Unit,modifier:Modifier
){
    val ready=status=="Posture on"
    val tint by animateColorAsState(if(ready)leaf else gold,tween(190),label="In frame")
    Box(modifier.aspectRatio(3/4f).clip(RoundedCornerShape(19.dp)).background(lens),contentAlignment=Alignment.Center){
        if(startCamera)CameraLayer(session,Modifier.fillMaxSize(),cue,onStatus)
        if(status=="Camera unavailable" || status=="Starting camera"){
            Glyph("Camera",Modifier.size(38.dp),secondaryCamera)
        }else{
            // Static corner guides indicate framing, never inferred eye contact.
            Canvas(Modifier.fillMaxSize().padding(9.dp)){
                val r=size.minDimension*.11f
                for(i in 0..3){
                    val x=if(i==0||i==3)0f else size.width-2*r
                    val y=if(i<=1)0f else size.height-2*r
                    drawArc(tint,180f+90*i,90f,false,Offset(x,y),Size(2*r,2*r),style=Stroke(3.dp.toPx(),cap=StrokeCap.Round))
                }
            }
        }
    }
}

private val secondaryCamera=Color(0xffc9cbd6)

@Composable internal fun rememberCue(status:String):MutableState<Moment?>{
    val cue=remember { mutableStateOf<Moment?>(null) }
    LaunchedEffect(cue.value,status=="Posture on"){
        if(status=="Posture on" && cue.value!=null)delay(3500)
        cue.value=null
    }
    return cue
}

@Composable internal fun CameraCheckButton(){
    val context=LocalContext.current
    var open by remember{mutableStateOf(false)}
    var denied by remember{mutableStateOf(false)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){
        open=it
        denied=!it
    }
    val label=tr("Check framing","फ्रेम जाँचें","फ्रेम तपासा","சட்டகத்தைச் சரிபார்க்கவும்")
    Row(Modifier.fillMaxWidth().padding(vertical=5.dp).clip(RoundedCornerShape(16.dp)).background(wash)
        .clickable(role=Role.Button){
            if(ContextCompat.checkSelfPermission(context,CAMERA)==PackageManager.PERMISSION_GRANTED){
                denied=false
                open=true
            }else permission.launch(CAMERA)
        }.heightIn(min=56.dp).padding(horizontal=14.dp,vertical=9.dp),
        verticalAlignment=Alignment.CenterVertically){
        Glyph("Camera",Modifier.size(24.dp))
        Text(label,Modifier.weight(1f).padding(horizontal=10.dp),fontSize=17.sp,fontFamily=face)
        Glyph("Go",Modifier.size(20.dp),muted)
    }
    if(denied){
        Text(tr("Allow camera access to check your framing.","फ्रेम जाँचने के लिए कैमरे की अनुमति दें।",
            "फ्रेम तपासण्यासाठी कॅमेऱ्याची परवानगी द्या.","சட்டகத்தைச் சரிபார்க்க கேமரா அனுமதி அளிக்கவும்."),fontSize=16.sp,color=muted)
        TextButton({context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+context.packageName)))}){
            Text(tr("App settings","ऐप सेटिंग्स","अ‍ॅप सेटिंग्ज","செயலி அமைப்புகள்"),fontFamily=face,fontSize=16.sp)
        }
    }
    if(open)FramingSheet{open=false}
}

@Composable private fun FramingSheet(close:()->Unit){
    var status by remember{mutableStateOf("Starting camera")}
    var cue by rememberCue(status)
    Sheet(tr("Camera check","कैमरा जाँच","कॅमेरा तपासणी","கேமரா சோதனை"),close,footer={
        Box(Modifier.padding(bottom=12.dp)){DialogAction(tr("Done","हो गया","झाले","முடிந்தது"),action=close)}
    }){
        Column(Modifier.fillMaxWidth().background(lens,RoundedCornerShape(22.dp)).padding(15.dp),
            horizontalAlignment=Alignment.CenterHorizontally){
            CameraViewport(null,true,status,{status=it},{cue=it},Modifier.widthIn(max=235.dp).fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            FrameStatus(status,cue?.label)
        }
        Text(tr("Rest your phone at eye level. Try your first line with relaxed shoulders.",
            "फ़ोन आँखों की ऊँचाई पर रखें। कंधे ढीले छोड़कर पहली पंक्ति बोलें।",
            "फोन डोळ्यांच्या उंचीवर ठेवा. खांदे सैल सोडून पहिले वाक्य बोला.",
            "போனை கண் உயரத்தில் வைக்கவும். தோள்களைத் தளர்த்தி முதல் வரியைச் சொல்லுங்கள்."),
            Modifier.padding(top=14.dp),fontSize=17.sp,lineHeight=23.sp)
        Text(tr("Mic off. No video saved.","माइक बंद है। वीडियो सेव नहीं होता।",
            "माइक बंद आहे. व्हिडिओ साठवला जात नाही.","மைக் அணைக்கப்பட்டுள்ளது. காணொளி சேமிக்கப்படாது."),
            Modifier.padding(top=6.dp),fontSize=16.sp,color=muted)
    }
}

@Composable internal fun CameraReview(report:Report){
    val cues=remember(report){report.cameraMoments()}
    if(!report.postureObserved && cues.isEmpty())return
    Column(Modifier.fillMaxWidth().padding(top=14.dp).background(wash,RoundedCornerShape(20.dp)).padding(16.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Glyph("Camera",Modifier.size(24.dp))
            Text(sessionLabel("Camera feedback"),Modifier.padding(start=9.dp),
                fontFamily=face,fontSize=19.sp)
        }
        if(cues.isEmpty())Text(tr("No posture cues while you were in frame.",
            "फ्रेम में रहते समय मुद्रा बदलने का कोई संकेत नहीं मिला।",
            "फ्रेममध्ये असताना शरीराची स्थिती बदलण्याची सूचना आली नाही.",
            "சட்டகத்தில் இருந்தபோது உடல்நிலை குறித்த குறிப்புகள் இல்லை."),
            Modifier.padding(top=9.dp),fontSize=16.sp,lineHeight=21.sp,color=muted)
        else cues.distinctBy{it.label}.forEach{event->
            Row(Modifier.fillMaxWidth().padding(top=10.dp),verticalAlignment=Alignment.CenterVertically){
                Text(stamp(event.at),color=muted,fontFamily=face,fontSize=16.sp)
                Text(cameraCueLabel(event.label),Modifier.padding(start=12.dp),fontSize=17.sp,lineHeight=22.sp)
            }
        }
    }
}
