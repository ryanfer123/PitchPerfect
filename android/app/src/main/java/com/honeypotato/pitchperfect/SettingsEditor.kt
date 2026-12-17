package com.honeypotato.pitchperfect

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

private val face=FontFamily(Font(R.font.dm))

// Keep the actions outside the scrolling sheet, even when help text expands.
@Composable internal fun SettingsEditor(
    title:String, description:String, tip:String, pose:Int, action:String,
    close:()->Unit, save:()->Unit, look:PipLook=PipLook.Guide, content:@Composable ColumnScope.()->Unit
){
    Sheet(title,close,footer={
        HorizontalDivider(color=ink.copy(alpha=.12f))
        Row(Modifier.fillMaxWidth().padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
            TextButton(close,Modifier.heightIn(min=50.dp)){
                Text(uiLabel("Cancel"),fontFamily=face,fontSize=17.sp,color=ink)
            }
            Spacer(Modifier.width(14.dp))
            Button(save,Modifier.weight(1f).heightIn(min=54.dp),shape=RoundedCornerShape(17.dp),
                contentPadding=PaddingValues(horizontal=10.dp,vertical=10.dp),
                colors=ButtonDefaults.buttonColors(containerColor=gold,contentColor=charcoal)){
                Text(action,fontFamily=face,fontSize=18.sp,lineHeight=22.sp,
                    textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }){
        Text(description,color=muted,fontSize=17.sp,lineHeight=22.sp)
        Row(Modifier.fillMaxWidth().padding(vertical=14.dp).background(wash,RoundedCornerShape(20.dp))
            .heightIn(min=90.dp).padding(12.dp),verticalAlignment=Alignment.CenterVertically){
            Penguin(Modifier.size(if(look==PipLook.Greeting)70.dp else 56.dp),mode=pose,look=look)
            Crossfade(tip,Modifier.weight(1f).padding(start=10.dp).semantics{liveRegion=LiveRegionMode.Polite},
                animationSpec=tween(155),label="Pip preview"){message->
                Text(message,fontSize=17.sp,lineHeight=22.sp,color=ink)
            }
        }
        content()
    }
}

@Composable internal fun SettingsOption(
    label:String,selected:Boolean,change:()->Unit,detail:String?=null,roomy:Boolean=false,icon:@Composable (Color)->Unit
){
    val view=LocalView.current
    val colour by animateColorAsState(if(selected)gold else paper,tween(140),label="Selection")
    val text by animateColorAsState(if(selected)charcoal else ink,tween(140),label="Option text")
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colour)
        .selectable(selected,role=Role.RadioButton){
            if(!selected){view.navHaptic(false);change()}
        }.heightIn(min=if(detail==null && !roomy)52.dp else 62.dp).padding(horizontal=14.dp,vertical=9.dp),
        verticalAlignment=Alignment.CenterVertically){
        icon(text)
        Column(Modifier.weight(1f).padding(horizontal=12.dp)){
            Text(label,fontFamily=face,fontSize=18.sp,lineHeight=22.sp,color=text)
            if(detail!=null)Text(detail,fontSize=16.sp,lineHeight=21.sp,color=if(selected)charcoal else muted)
        }
        if(selected)Glyph("Check",Modifier.size(24.dp).arrive(label,vertical=2),text)
        else Box(Modifier.size(21.dp).border(1.6.dp,muted,CircleShape))
    }
}
