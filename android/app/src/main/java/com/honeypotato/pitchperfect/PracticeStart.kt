package com.honeypotato.pitchperfect

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

private val title=FontFamily(Font(R.font.dm))
internal val voiceModeName get()=tr("Voice","आवाज़","आवाज","குரல்")
internal val liveModeName get()=tr("Live","लाइव","लाइव्ह","லைவ்")
internal fun liveAccessMessage()=tr(
    "Live needs the front camera. Choose Voice or allow camera access.",
    "लाइव के लिए सामने का कैमरा चाहिए। आवाज़ चुनें या कैमरे की अनुमति दें।",
    "लाइव्हसाठी समोरचा कॅमेरा हवा. आवाज निवडा किंवा कॅमेऱ्याची परवानगी द्या.",
    "லைவுக்கு முன் கேமரா தேவை. குரலைத் தேர்வு செய்யவும் அல்லது கேமரா அனுமதி வழங்கவும்.")

@Composable internal fun PracticeModeSwitch(live:Boolean,enabled:Boolean,select:(Boolean)->Unit){
    SlidingChoices(2,if(live)1 else 0,{select(it==1)},enabled,fill=ink){i,_,tint->
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
            Glyph(if(i==0)"Practice" else "Camera",Modifier.size(20.dp),tint)
            Text(if(i==0)voiceModeName else liveModeName,Modifier.padding(start=6.dp),
                color=tint,fontFamily=title,fontSize=17.sp,lineHeight=22.sp)
        }
    }
}

@Composable internal fun PracticeStart(live:Boolean,loading:Boolean,select:(Boolean)->Unit,questionReady:Boolean=true,start:()->Unit){
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val available=maxWidth.value/LocalDensity.current.fontScale
        val label=uiLabel("Start practice")
        if(available<299 || appLanguage!="en"){
            Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
                PracticeModeSwitch(live,!loading,select)
                MainButton(if(loading)sessionLabel("Getting ready") else label,!loading && questionReady,if(live)"Camera" else "Mic",start)
            }
        }else Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Box(Modifier.weight(1f)){PracticeModeSwitch(live,!loading,select)}
            Box(Modifier.width(112.dp).semantics(mergeDescendants=true){contentDescription=label}){
                MainButton(if(loading)"…" else "Start",!loading && questionReady,"Go",start)
            }
        }
    }
}

internal val chooseTopicLabel get()=tr("Choose a topic","विषय चुनें","विषय निवडा","தலைப்பைத் தேர்ந்தெடுக்கவும்")
private val ownQuestionLabel get()=tr("Use your own question","अपना सवाल लिखें","स्वतःचा प्रश्न लिहा","உங்கள் கேள்வியை எழுதுங்கள்")

@Composable internal fun EmptyPracticeTopic(mode:String,choose:()->Unit,manual:()->Unit){
    val hint=when(mode){
        "Interview"->tr("Which role are you applying for?","आप किस पद के लिए आवेदन कर रहे हैं?","कोणत्या पदासाठी अर्ज करत आहात?","எந்த வேலைக்கு விண்ணப்பிக்கிறீர்கள்?")
        "Pitch"->tr("What idea are you pitching?","आपका आइडिया क्या है?","तुमची कल्पना काय आहे?","என்ன யோசனையை முன்வைக்கிறீர்கள்?")
        else->tr("What are you studying?","आप क्या पढ़ रहे हैं?","तुम्ही काय शिकत आहात?","என்ன படிக்கிறீர்கள்?")
    }
    Column(Modifier.fillMaxWidth().heightIn(min=with(LocalDensity.current){112.sp.toDp()}),
        verticalArrangement=Arrangement.Center){
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .clickable(role=Role.Button,onClick=choose).heightIn(min=56.dp),verticalAlignment=Alignment.CenterVertically){
            Text(hint,Modifier.weight(1f).padding(end=8.dp),fontFamily=title,fontSize=23.sp,lineHeight=28.sp,letterSpacing=(-.6).sp)
            Surface(color=gold,shape=RoundedCornerShape(24.dp)){
                Glyph("Go",Modifier.size(46.dp).padding(11.dp),charcoal)
            }
        }
        TextButton(onClick=manual,contentPadding=PaddingValues(horizontal=2.dp)){
            Text(ownQuestionLabel,color=muted,fontSize=16.sp,fontFamily=title)
        }
    }
}

@Composable internal fun PracticeTopicSheet(mode:String,selected:String,close:()->Unit,manual:()->Unit,choose:(String)->Unit){
    var invalid by remember(mode){mutableStateOf(false)}
    Sheet(chooseTopicLabel,close,mode){
        PanelSubject(roleFor(mode),selected){raw->
            val cleaned=cleanPracticeSubject(raw)
            if(cleaned.isBlank())invalid=true else choose(cleaned)
        }
        if(invalid)Text(tr("Include a word or number.","एक शब्द या अंक लिखें।","शब्द किंवा अंक लिहा.","ஒரு சொல் அல்லது எண்ணைச் சேர்க்கவும்."),
            color=muted,fontSize=16.sp)
        TextButton(onClick=manual,modifier=Modifier.fillMaxWidth().padding(top=8.dp)){
            Text(ownQuestionLabel,fontFamily=title,fontSize=17.sp,color=ink)
        }
    }
}
