package com.honeypotato.pitchperfect

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

private val face=FontFamily(Font(R.font.dm))

@Composable internal fun AccountHome(account:Account,focus:Focus,seconds:Int,pace:Int,update:(Focus)->Unit,
                                    settings:()->Unit,login:()->Unit){
    val context=LocalContext.current
    val practice=remember{context.getSharedPreferences("practice",0)}
    val training=remember{context.getSharedPreferences("training",0)}
    var goal by remember{mutableIntStateOf(training.getInt("weeklyGoal",3).coerceIn(1,7))}
    var choosing by remember{mutableStateOf(false)}
    val email=account.email
    Row(Modifier.fillMaxWidth().padding(top=0.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){
            Text(if(email==null)uiLabel("Guest") else account.profile.name.ifBlank{uiLabel("Your account")},fontFamily=face,fontSize=if(appLanguage=="en")32.sp else 26.sp,
                lineHeight=36.sp,letterSpacing=if(appLanguage=="en")(-1).sp else 0.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
            Text(email?:uiLabel("Save your streak and XP."),fontSize=17.sp,lineHeight=22.sp,color=muted,
                modifier=Modifier.padding(top=5.dp),maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        if(email==null)Penguin(Modifier.size(88.dp),mode=2,interactive=true)
        else ProfileIcon(account.profile.icon,Modifier.padding(start=10.dp).size(80.dp).clip(CircleShape)
            .clickable(role=Role.Button,onClick=login).semantics{contentDescription=uiLabel("View profile")})
    }
    Button(onClick=login,modifier=Modifier.fillMaxWidth().heightIn(min=54.dp),
        shape=RoundedCornerShape(18.dp),colors=ButtonDefaults.buttonColors(containerColor=gold,contentColor=charcoal)){
        Text(if(email==null)uiLabel("Sign in") else uiLabel("Manage account"),fontFamily=face,fontSize=18.sp)
        Glyph("Go",Modifier.padding(start=9.dp).size(20.dp),charcoal)
    }
    if (email != null) BackupStatus(account)
    SettingsHeading(uiLabel("Coaching"))
    Column(Modifier.fillMaxWidth().background(wash,RoundedCornerShape(22.dp))){
        SettingRow(uiLabel("Practice goal"),"trophy",uiLabel(focus.title)){choosing=true}
        SettingsDivider()
        SettingRow(uiLabel("Session settings"),"level","${stamp(seconds*10)} · $pace wpm",settings)
        if(email!=null)SettingsDivider()
        if(email!=null)Row(Modifier.fillMaxWidth().padding(start=16.dp,end=12.dp).padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(uiLabel("Weekly goal"),fontFamily=face,fontSize=18.sp)
                Text(tr("$goal ${if(goal==1)"day" else "days"} a week","हफ़्ते में $goal दिन","आठवड्यात $goal दिवस","வாரத்தில் $goal நாட்கள்"),color=muted,fontSize=16.sp,
                    modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite})
            }
            for(delta in listOf(-1,1)){
                IconButton({
                    goal=(goal+delta).coerceIn(1,7)
                    training.edit().putInt("weeklyGoal",goal).apply()
                    refreshWarmup(context)
                },enabled=goal+delta in 1..7,modifier=Modifier.padding(start=8.dp)
                    .background(paper,CircleShape).semantics{contentDescription=if(delta>0)uiLabel("Increase weekly goal") else uiLabel("Decrease weekly goal")}){
                    Text(if(delta>0)"+" else "−",fontSize=25.sp)
                }
            }
        }
    }
    SettingsHeading(uiLabel("Preferences"))
    Column(Modifier.fillMaxWidth().background(wash,RoundedCornerShape(22.dp))){
        ModelSetting()
        SettingsDivider()
        LanguageSetting()
        SettingsDivider()
        PipReminders()
        SettingsDivider()
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .toggleable(night,role=Role.Switch){night=it;practice.edit().putBoolean("night",it).apply()}
            .heightIn(min=64.dp).padding(horizontal=15.dp),verticalAlignment=Alignment.CenterVertically){
            Canvas(Modifier.size(36.dp)){
                drawCircle(if(night)gold else charcoal,size.minDimension*.38f)
                drawCircle(wash,size.minDimension*.33f,center+androidx.compose.ui.geometry.Offset(size.width*.14f,-size.height*.14f))
            }
            Text(uiLabel("Dark mode"),Modifier.weight(1f).padding(start=13.dp),fontFamily=face,fontSize=18.sp)
            Switch(night,null,colors=SwitchDefaults.colors(checkedThumbColor=charcoal,checkedTrackColor=gold))
        }
    }
    Text(uiLabel("Reviews stay on this phone."),Modifier.padding(top=14.dp),color=muted,fontSize=16.sp,lineHeight=22.sp)
    if(choosing)FocusEditor(update){choosing=false}
}

@Composable private fun SettingsHeading(label:String){
    Text(label,Modifier.padding(top=20.dp,bottom=10.dp).semantics{heading()},fontFamily=face,fontSize=22.sp)
}

@Composable private fun SettingsDivider(){
    HorizontalDivider(Modifier.padding(start=64.dp,end=16.dp),color=ink.copy(alpha=.1f))
}

@Composable internal fun SettingRow(label:String,art:String,detail:String,action:()->Unit){
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(role=Role.Button,onClick=action)
        .heightIn(min=76.dp).padding(horizontal=15.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
        Sticker(art,Modifier.size(36.dp))
        Column(Modifier.weight(1f).padding(horizontal=13.dp)){
            Text(label,fontFamily=face,fontSize=18.sp,lineHeight=23.sp)
            Text(detail,Modifier.padding(top=2.dp),fontSize=16.sp,lineHeight=21.sp,color=muted)
        }
        Glyph("Go",Modifier.size(21.dp),muted)
    }
}
