package com.honeypotato.pitchperfect

import androidx.compose.foundation.layout.*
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

@Composable internal fun PracticeStart(live:Boolean,loading:Boolean,select:(Boolean)->Unit,start:()->Unit){
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val available=maxWidth.value/LocalDensity.current.fontScale
        val label=uiLabel("Start practice")
        if(available<299 || appLanguage!="en"){
            Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
                PracticeModeSwitch(live,!loading,select)
                MainButton(if(loading)sessionLabel("Getting ready") else label,!loading,if(live)"Camera" else "Mic",start)
            }
        }else Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Box(Modifier.weight(1f)){PracticeModeSwitch(live,!loading,select)}
            Box(Modifier.width(112.dp).semantics(mergeDescendants=true){contentDescription=label}){
                MainButton(if(loading)"…" else "Start",!loading,"Go",start)
            }
        }
    }
}
