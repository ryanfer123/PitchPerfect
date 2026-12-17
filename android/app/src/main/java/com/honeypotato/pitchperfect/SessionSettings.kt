package com.honeypotato.pitchperfect

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

private val face=FontFamily(Font(R.font.dm))
private val durations=listOf(30,60,90,180)
private val rates=listOf(130,150,175,200)

internal fun sessionTip(seconds:Int)=when {
    seconds<=30 -> tr("Lead with one point and give a quick example.","एक बात कहें और छोटा उदाहरण दें।",
        "एक मुद्दा मांडा आणि छोटे उदाहरण द्या.","ஒரு கருத்தைச் சொல்லி சிறிய உதாரணம் கொடுங்கள்.")
    seconds<=60 -> tr("Make your point, then show why it matters.","अपनी बात कहें, फिर उसका महत्व बताएँ।",
        "मुद्दा मांडा, मग त्याचे महत्त्व सांगा.","கருத்தைச் சொல்லி அது ஏன் முக்கியம் என விளக்குங்கள்.")
    seconds<=120 -> tr("Give one example and leave time for the result.","एक उदाहरण दें और नतीजे के लिए समय रखें।",
        "एक उदाहरण द्या आणि निकालासाठी वेळ ठेवा.","ஓர் உதாரணம் கொடுத்து முடிவைச் சொல்ல நேரம் ஒதுக்குங்கள்.")
    else -> tr("Break your answer into three parts. Pause between them.","जवाब को तीन भागों में बाँटें। बीच में रुकें।",
        "उत्तराचे तीन भाग करा. प्रत्येकानंतर थांबा.","பதிலை மூன்று பகுதிகளாகப் பிரித்து இடையில் நிறுத்துங்கள்.")
}

@Composable internal fun PracticeOptions(seconds:Int,pace:Int,camera:Boolean,headphones:Boolean,
    close:()->Unit,save:(Int,Int,Boolean,Boolean)->Unit){
    var duration by rememberSaveable{mutableIntStateOf(seconds)}
    var rate by rememberSaveable{mutableIntStateOf(pace)}
    var video by rememberSaveable{mutableStateOf(camera)}
    var tones by rememberSaveable{mutableStateOf(headphones)}
    var levelling by remember{mutableStateOf(false)}
    SettingsEditor(sessionLabel("Session settings"),tr("Choose a timer and pace alert.","टाइमर और गति की चेतावनी चुनें।",
        "टायमर आणि बोलण्याच्या वेगाची सूचना निवडा.","நேரத்தையும் வேக எச்சரிக்கையையும் தேர்ந்தெடுக்கவும்."),
        sessionTip(duration),if(duration<=30)1 else if(duration>120)2 else 0,
        sessionLabel("Save settings"),close,save={save(duration,rate,video,tones)}){
        TimeLimit(duration){duration=it}
        Presets(durations,duration,{stamp(it*10)}){duration=it}
        Row(Modifier.fillMaxWidth().padding(top=18.dp,bottom=9.dp),verticalAlignment=Alignment.CenterVertically){
            Text(sessionLabel("Pace alert"),Modifier.weight(1f).semantics{heading()},fontFamily=face,fontSize=18.sp)
            Text(sessionLabel("words per minute"),color=muted,fontSize=16.sp)
        }
        Presets(rates,rate,{it.toString()}){rate=it}
        HorizontalDivider(Modifier.padding(top=18.dp,bottom=6.dp),color=ink.copy(alpha=.12f))
        Text(tr("Practice mode","अभ्यास का मोड","सरावाची पद्धत","பயிற்சி முறை"),
            Modifier.padding(vertical=10.dp),fontSize=18.sp,fontFamily=face)
        PracticeModeSwitch(video,true){video=it}
        Text(if(video)tr("Use the front camera for live framing and posture tips.",
            "चेहरे और मुद्रा के सुझावों के लिए सामने का कैमरा इस्तेमाल करें।",
            "शरीराच्या स्थितीबद्दल सूचनांसाठी समोरचा कॅमेरा वापरा.",
            "உடல் நிலை பற்றிய குறிப்புகளுக்கு முன் கேமராவைப் பயன்படுத்தவும்.")
            else tr("Practise with just your voice. The camera stays off.",
            "सिर्फ़ बोलकर अभ्यास करें। कैमरा बंद रहेगा।",
            "फक्त आवाजासह सराव करा. कॅमेरा बंद राहील.",
            "குரல் மட்டும். கேமரா அணைந்திருக்கும்."),
            Modifier.padding(vertical=9.dp),fontSize=16.sp,lineHeight=21.sp,color=muted)
        if(video)CameraCheckButton()
        if(android.os.Build.VERSION.SDK_INT>=36){
            FeedbackSwitch(sessionLabel("Headphone cues"),tones,tr("Listen for short tones on supported wired or LE Audio headsets.",
                "समर्थित वायर्ड या LE Audio हेडफ़ोन पर संकेत सुनें।",
                "समर्थित वायर्ड किंवा LE Audio हेडफोनवर सूचना ऐका.",
                "ஆதரிக்கும் வயர்டு அல்லது LE Audio ஹெட்ஃபோன்களில் அறிவிப்பு ஒலிகளைக் கேளுங்கள்."),
                change={tones=it}){
                Canvas(Modifier.size(24.dp)){
                    val w=size.width/24
                    drawArc(ink,180f,180f,false,Offset(3*w,3*w),Size(18*w,18*w),style=Stroke(2*w))
                    for(x in listOf(3,16))drawRoundRect(ink,Offset(x*w,12*w),Size(5*w,8*w),
                        CornerRadius(1.8f*w),style=Stroke(2*w))
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(role=Role.Button){levelling=true}
            .heightIn(min=54.dp).padding(horizontal=8.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
            Sticker("level",Modifier.size(32.dp))
            Text(sessionLabel("Phone setup"),Modifier.weight(1f).padding(start=10.dp),fontFamily=face,fontSize=18.sp)
            Glyph("Go",Modifier.size(22.dp),muted)
        }
    }
    if(levelling)PhoneSetup{levelling=false}
}

@Composable private fun TimeLimit(seconds:Int,change:(Int)->Unit){
    val view=LocalView.current
    val controls:@Composable ()->Unit={
        Row(verticalAlignment=Alignment.CenterVertically){
            for(delta in listOf(-5,5)){
                if(delta>0)Text(stamp(seconds*10),Modifier.padding(horizontal=12.dp)
                    .semantics{liveRegion=LiveRegionMode.Polite},fontSize=22.sp,fontFamily=face)
                IconButton({
                    view.navHaptic(false)
                    change((seconds+delta).coerceIn(15,300))
                },enabled=seconds+delta in 15..300,modifier=Modifier.size(48.dp)
                    .semantics{contentDescription=sessionLabel(if(delta>0)"Add five seconds" else "Subtract five seconds")}){
                    Box(Modifier.size(36.dp).background(wash,CircleShape),contentAlignment=Alignment.Center){
                        Text(if(delta>0)"+" else "−",fontSize=24.sp,lineHeight=26.sp,
                            modifier=Modifier.clearAndSetSemantics{})
                    }
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom=6.dp)){
        val compact=maxWidth.value/LocalDensity.current.fontScale<295
        if(compact)Column{
            Text(sessionLabel("Time limit"),Modifier.semantics{heading()},fontSize=18.sp,fontFamily=face)
            controls()
        }else Row(verticalAlignment=Alignment.CenterVertically){
            Text(sessionLabel("Time limit"),Modifier.weight(1f).semantics{heading()},fontSize=18.sp,fontFamily=face)
            controls()
        }
    }
}

@Composable private fun Presets(values:List<Int>,value:Int,label:(Int)->String,change:(Int)->Unit){
    val index=values.indexOf(value)
    val view=LocalView.current
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val large=maxWidth.value/LocalDensity.current.fontScale<255
        if(!large){
            SlidingChoices(values.size,index,{change(values[it])}){i,_,color->
                Text(label(values[i]),fontFamily=face,fontSize=17.sp,color=color)
            }
        }else{
            Column(Modifier.fillMaxWidth().selectableGroup(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                values.chunked(2).forEach{group->
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        group.forEach{n->
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                .background(if(n==value)gold else wash)
                                .selectable(n==value,role=Role.RadioButton){view.navHaptic(false);change(n)}
                                .heightIn(min=56.dp),contentAlignment=Alignment.Center){
                                Text(label(n),fontSize=17.sp,fontFamily=face,color=if(n==value)charcoal else ink)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun FeedbackSwitch(label:String,checked:Boolean,detail:String,
    change:(Boolean)->Unit,icon:@Composable ()->Unit){
    val view=LocalView.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .toggleable(checked,role=Role.Switch){view.navHaptic(false);change(it)}
        .heightIn(min=56.dp).padding(horizontal=8.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.size(32.dp),contentAlignment=Alignment.Center){icon()}
        Text(label,Modifier.weight(1f).padding(horizontal=10.dp),fontSize=18.sp,lineHeight=23.sp,fontFamily=face)
        Switch(checked,null,colors=SwitchDefaults.colors(checkedThumbColor=charcoal,checkedTrackColor=gold))
    }
    AnimatedVisibility(checked){
        Text(detail,Modifier.padding(start=8.dp,end=8.dp,bottom=8.dp),fontSize=16.sp,lineHeight=21.sp,color=muted)
    }
}
