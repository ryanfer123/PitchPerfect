package com.honeypotato.pitchperfect

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

internal fun eventDrill(mode:String?,daysLeft:Long):String? = when {
    daysLeft<0 -> null
    daysLeft==0L -> "clarity"
    daysLeft==1L -> "panel"
    mode=="Interview" -> "placement"
    mode=="Viva" -> "viva"
    else -> "pitch"
}

private val planFont = FontFamily(Font(R.font.dm))
private val india get() = appLocale
private val eventFormat get() = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", india)
private val quickFormat get() = DateTimeFormatter.ofPattern("EEE, d MMM", india)
private val eventTypes = listOf("Viva", "Interview", "Pitch")
private val dateOptions = listOf("Today" to 0L, "Tomorrow" to 1L, "In three days" to 3L, "In a week" to 7L)

// The dotted route joins drills and milestones without implying a locked sequence.
@Composable
private fun PathStep(art:String,title:String,detail:String,first:Boolean,last:Boolean,
                     done:Boolean=false,action:()->Unit){
    val track=muted.copy(alpha=.5f)
    Row(Modifier.fillMaxWidth().drawBehind {
        val spacing=7.dp.toPx()
        val x=if(layoutDirection==LayoutDirection.Ltr)24.dp.toPx() else size.width-24.dp.toPx()
        val gap=26.dp.toPx()
        var y=spacing/2
        while(y < center.y-gap){
            if(!first)drawCircle(track,1.5.dp.toPx(),Offset(x,y))
            if(!last)drawCircle(track,1.5.dp.toPx(),Offset(x,size.height-y))
            y+=spacing
        }
    }.clip(RoundedCornerShape(15.dp)).clickable(role=Role.Button,onClick=action)
        .heightIn(min=76.dp).padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.size(48.dp).background(if(done)leaf.copy(alpha=.22f) else wash,CircleShape),
            contentAlignment=Alignment.Center){
            Sticker(art,Modifier.size(41.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal=12.dp)){
            Text(uiLabel(title),fontSize=18.sp,lineHeight=23.sp,fontFamily=planFont)
            Text(detail,fontSize=16.sp,lineHeight=21.sp,color=muted)
        }
        if(done)Glyph("Check",Modifier.size(29.dp).background(leaf,CircleShape).padding(5.dp)
            .semantics{contentDescription="Reached"},charcoal)
        else Glyph("Play",Modifier.size(33.dp).background(wash,CircleShape).padding(8.dp))
    }
}

@Composable
private fun DateTile(date:LocalDate?){
    Column(Modifier.size(54.dp,58.dp).clearAndSetSemantics{}
        .clip(RoundedCornerShape(13.dp)).background(cream),horizontalAlignment=Alignment.CenterHorizontally){
        Box(Modifier.fillMaxWidth().height(17.dp).background(Color(0xffff955e)),
            contentAlignment=Alignment.Center){
            Row(horizontalArrangement=Arrangement.spacedBy(18.dp)){
                repeat(2){Spacer(Modifier.size(5.dp,10.dp).background(Color(0xff203452),CircleShape))}
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center){
            if(date==null)Glyph("Check",Modifier.size(28.dp),Color(0xff178a79))
            else Text(date.dayOfMonth.toString(),fontFamily=planFont,fontSize=23.sp,color=charcoal)
        }
    }
}

@Composable
private fun DatePrompt(choose:()->Unit){
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(wash)
        .clickable(role=Role.Button,onClick=choose).padding(14.dp),
        verticalAlignment=Alignment.CenterVertically){
        DateTile(null)
        Column(Modifier.weight(1f).padding(horizontal=12.dp)){
            Text(uiLabel("Set a date"),fontFamily=planFont,fontSize=19.sp,lineHeight=23.sp)
            Text(uiLabel("Plan for a viva, interview or pitch."),fontSize=16.sp,lineHeight=21.sp,color=muted)
        }
        Canvas(Modifier.size(32.dp).background(gold,CircleShape).padding(9.dp)){
            drawLine(charcoal,Offset(0f,center.y),Offset(size.width,center.y),2.dp.toPx(),StrokeCap.Round)
            drawLine(charcoal,Offset(center.x,0f),Offset(center.x,size.height),2.dp.toPx(),StrokeCap.Round)
        }
    }
}

@Composable
private fun EventEditor(today:LocalDate,prior:String?,target:LocalDate?,close:()->Unit,save:(String,LocalDate)->Unit){
    var name by remember{mutableStateOf(prior?.takeIf{it in eventTypes}?:eventTypes.first())}
    var selected by remember { mutableStateOf(target?.takeIf{it>=today} ?: today.plusDays(7)) }
    var calendar by remember{mutableStateOf(false)}
    if(calendar){
        EventCalendar(name,today,selected,{calendar=false}){save(name,it)}
        return
    }
    PitchDialog(if(prior==null)uiLabel("Set a date") else uiLabel("Change event"),close){
        Row(Modifier.fillMaxWidth().selectableGroup().clip(RoundedCornerShape(18.dp))
            .background(wash).padding(4.dp)){
            eventTypes.forEach { type ->
                val chosen=type==name
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if(chosen)gold else wash).selectable(chosen,role=Role.RadioButton){name=type}
                    .padding(vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Sticker(type,Modifier.size(33.dp),chosen)
                    Text(uiLabel(type),color=if(chosen)charcoal else muted,fontFamily=planFont,fontSize=16.sp,
                        lineHeight=21.sp,letterSpacing=(-.45).sp,textAlign=TextAlign.Center)
                }
            }
        }
        Text(uiLabel("When is it?"),Modifier.padding(top=17.dp,bottom=4.dp).semantics{heading()},
            fontFamily=planFont,fontSize=20.sp)
        Column(Modifier.selectableGroup()){
            dateOptions.forEach{(label,days)->
                val day=today.plusDays(days)
                val chosen=selected==day
                Row(Modifier.fillMaxWidth().heightIn(min=49.dp).clip(RoundedCornerShape(12.dp))
                    .selectable(chosen,role=Role.RadioButton){selected=day}.padding(vertical=6.dp),
                    verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.size(23.dp).background(if(chosen)gold else wash,CircleShape),contentAlignment=Alignment.Center){
                        if(chosen)Glyph("Check",Modifier.size(16.dp),charcoal)
                    }
                    Text(uiLabel(label),Modifier.weight(1f).padding(horizontal=9.dp),fontSize=17.sp,fontFamily=planFont)
                    Text(day.format(quickFormat),fontSize=16.sp,color=muted)
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(wash)
            .clickable(role=Role.Button){calendar=true}.heightIn(min=50.dp)
            .padding(horizontal=13.dp),verticalAlignment=Alignment.CenterVertically){
            Text(uiLabel("Choose a date"),Modifier.weight(1f),fontSize=17.sp,fontFamily=planFont)
            Glyph("Go",Modifier.size(22.dp))
        }
        DialogAction(uiLabel("Save")+" · "+selected.format(eventFormat)){save(name,selected)}
        CancelAction(close)
    }
}

@Composable
private fun Week(stats:RewardStats,goal:Int){
    val today=stats.today
    val monday=today.minusDays(today.dayOfWeek.value-1L)
    val completed=weekDays(stats.days,emptyList(),today,ZoneId.of("Asia/Kolkata"))
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(uiLabel("Weekly goal"),Modifier.weight(1f).semantics{heading()},fontFamily=planFont,fontSize=22.sp)
        Text(tr(if(completed.size>goal)"${completed.size} days · Goal $goal" else "${completed.size} of $goal ${if(goal==1)"day" else "days"}",
            "${completed.size} / $goal दिन","${completed.size} / $goal दिवस","${completed.size} / $goal நாட்கள்"),
            color=muted,fontSize=16.sp,modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite})
    }
    Row(Modifier.fillMaxWidth().padding(vertical=13.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        listOf("M","T","W","T","F","S","S").forEachIndexed{i,label->
            val day=monday.plusDays(i.toLong())
            val done=day in completed
            Column(Modifier.weight(1f).clearAndSetSemantics{
                contentDescription=day.format(DateTimeFormatter.ofPattern("EEEE d MMM",appLocale))+
                    (if(day==today)", today" else "")+
                    (if(done)", complete" else if(day<=today)", no practice" else "")
            },horizontalAlignment=Alignment.CenterHorizontally){
                Text(if(appLanguage=="en")label else day.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW,appLocale),fontFamily=planFont,fontSize=16.sp,color=if(day==today)ink else muted)
                Box(Modifier.padding(top=6.dp).widthIn(max=46.dp).aspectRatio(1f)
                    .background(when{done->gold;day==today->ink;else->wash},CircleShape),
                    contentAlignment=Alignment.Center){
                    if(done)Glyph("Check",Modifier.size(21.dp),charcoal)
                    else Text(day.dayOfMonth.toString(),fontSize=16.sp,fontFamily=planFont,color=if(day==today)paper else ink)
                }
            }
        }
    }
    val remaining=goal-completed.size
    Text(when{
        remaining<=0 -> uiLabel("You’ve reached this week’s goal.")
        today in completed -> tr("Today counts. $remaining more ${if(remaining==1)"day" else "days"} to go.","आज का अभ्यास पूरा। $remaining दिन बाकी।","आजचा सराव झाला. आणखी $remaining दिवस.","இன்று முடிந்தது. இன்னும் $remaining நாட்கள்.")
        else -> uiLabel("Finish a drill or record an answer to count today.")
    },fontSize=16.sp,lineHeight=22.sp,color=muted)
}

@Composable
private fun AccountMilestones(stats:RewardStats,onSpeak:(()->Unit)?,open:(String)->Unit){
    val next=stats.nextDrill
    val drills=stats.completedDrills
    Text(uiLabel("Milestones"),Modifier.padding(top=22.dp,bottom=4.dp).semantics{heading()},fontFamily=planFont,fontSize=22.sp)
    PathStep("trophy",uiLabel("Three days in a row"),tr("Best streak","रिकॉर्ड","विक्रम","சிறந்த தொடர்")+" · "+dayCount(stats.bestStreak),
        first=true,last=false,done=stats.bestStreak>=3){open("daily")}
    PathStep("review",uiLabel("Five spoken answers"),completionLabel(stats.spokenCount.coerceAtMost(5),5,"complete"),
        first=false,last=false,done=stats.spokenCount>=5){
        if(onSpeak!=null)onSpeak() else open("viva")
    }
    PathStep("Viva",uiLabel("Every campus drill"),completionLabel(drills,campusDrills.size,"done"),
        first=false,last=true,done=next==null){
        open(next?.id?:"daily")
    }
}

@Composable
internal fun PracticePlan(stats:RewardStats?,onSpeak:(()->Unit)?=null,open:(String)->Unit) {
    val context=LocalContext.current
    val prefs=remember(context){context.getSharedPreferences("training",Context.MODE_PRIVATE)}
    // Personal event dates are local. Account rewards always use the day supplied by the server.
    val today=LocalDate.now()
    var event by remember { mutableStateOf(prefs.getString("event", null)) }
    var date by remember {
        mutableStateOf(prefs.getString("eventDate", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() })
    }
    var choosing by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical=12.dp)) {
        if(stats!=null){
            Week(stats,prefs.getInt("weeklyGoal",3).coerceIn(1,7))
            AccountMilestones(stats,onSpeak,open)
        }else{
            Text(uiLabel("Your practice path"),Modifier.semantics{heading()},fontFamily=planFont,fontSize=22.sp)
            listOf("pace" to "Pace","viva" to "Clarity").forEachIndexed{index,(id,skill)->
                val drill=campusDrills.first{it.id==id}
                PathStep(drill.topic,drill.title,"${uiLabel(skill)} · ${drill.turns.size} "+tr("rounds","दौर","फेऱ्या","சுற்றுகள்"),
                    first=index==0,last=index==1){open(id)}
            }
        }
        Spacer(Modifier.height(12.dp))
        val target=date
        val mode=event
        if(target==null || mode==null){
            DatePrompt{choosing=true}
        }else{
            val left=ChronoUnit.DAYS.between(today,target)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(wash)
                .padding(start=14.dp,end=14.dp,top=14.dp,bottom=4.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    DateTile(target)
                    Column(Modifier.weight(1f).padding(start=12.dp)){
                        Text("${uiLabel(mode)} · ${target.format(eventFormat)}",color=muted,fontSize=16.sp,lineHeight=21.sp)
                        Text(when{
                            left<0 -> uiLabel("How did it go?")
                            left==0L -> uiLabel("Today’s the day")
                            left==1L -> uiLabel("Tomorrow")
                            else -> tr("$left days to go","$left दिन बाकी","आणखी $left दिवस","இன்னும் $left நாட்கள்")
                        },fontFamily=planFont,fontSize=23.sp,lineHeight=27.sp)
                    }
                }
                Text(when{
                    left<0 -> uiLabel("Ready to plan your next event?")
                    left==0L -> uiLabel("Warm up your voice, then say your opening line once.")
                    left==1L -> uiLabel("Try one panel question without your notes.")
                    mode=="Viva" -> uiLabel("Explain a result to a first-year student.")
                    mode=="Interview" -> uiLabel("Pick one project and explain your part in it.")
                    else -> uiLabel("Open with the problem your idea solves.")
                },Modifier.padding(top=12.dp),fontSize=17.sp,lineHeight=23.sp)
                eventDrill(mode,left)?.let{ id->
                    val title=campusDrills.firstOrNull{it.id==id}?.title?:"Sparring"
                    Row(Modifier.fillMaxWidth().padding(top=12.dp).clip(RoundedCornerShape(15.dp))
                        .background(gold).clickable(role=Role.Button){open(id)}.heightIn(min=52.dp)
                        .padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically){
                        Glyph("Play",Modifier.size(20.dp),charcoal)
                        Text(uiLabel(title),Modifier.weight(1f).padding(start=9.dp),
                            fontFamily=planFont,fontSize=18.sp,color=charcoal)
                    }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    TextButton(onClick={choosing=true},contentPadding=PaddingValues(horizontal=4.dp)){
                        Text(uiLabel("Change event"),fontSize=16.sp,fontFamily=planFont,color=ink)
                    }
                    TextButton(onClick={removing=true},contentPadding=PaddingValues(horizontal=4.dp)){
                        Text(uiLabel("Remove"),fontSize=16.sp,color=muted)
                    }
                }
            }
        }
    }
    if(choosing)EventEditor(today,event,date,{choosing=false}){name,target->
        if(target>=LocalDate.now()){
            event=name
            date=target
            prefs.edit().putString("event",name).putString("eventDate",target.toString()).apply()
        }
        choosing=false
    }
    if(removing)PitchDialog(uiLabel("Remove event?"),{removing=false},event?:"Pip"){
        Text(uiLabel("Your reviews and practice history will stay."),fontSize=17.sp,lineHeight=23.sp,color=muted)
        DialogAction(uiLabel("Remove event"),destructive=true){
            date=null
            event=null
            prefs.edit().remove("event").remove("eventDate").apply()
            removing=false
        }
        CancelAction{removing=false}
    }
}
