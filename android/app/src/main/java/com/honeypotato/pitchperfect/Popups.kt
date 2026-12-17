package com.honeypotato.pitchperfect

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val displayFont=FontFamily(Font(R.font.dm))
private val fullDay=DateTimeFormatter.ofPattern("EEE, d MMM yyyy",Locale.ENGLISH)
private val monthLabel=DateTimeFormatter.ofPattern("MMMM yyyy",Locale.ENGLISH)

@Composable internal fun PitchDialog(title:String,close:()->Unit,art:String="Pip",content:@Composable ColumnScope.()->Unit){
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        val appear=remember{Animatable(0f)}
        LaunchedEffect(Unit){appear.animateTo(1f,tween(200,easing=LinearOutSlowInEasing))}
        Column(Modifier.safeDrawingPadding().imePadding().padding(16.dp).widthIn(max=424.dp).fillMaxWidth()
            .graphicsLayer{
                alpha=appear.value
                scaleX=.96f+.04f*appear.value
                scaleY=scaleX
                translationY=16.dp.toPx()*(1f-appear.value)
            }.clip(RoundedCornerShape(28.dp)).background(paper)
            .semantics{paneTitle=title}.verticalScroll(rememberScrollState()).padding(18.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                if(art=="Pip")Penguin(Modifier.size(66.dp),interactive=true)
                else Sticker(art,Modifier.size(58.dp))
                Text(title,Modifier.weight(1f).padding(start=9.dp).semantics{heading()},
                    fontSize=24.sp,lineHeight=28.sp,fontFamily=displayFont,letterSpacing=(-.6).sp,color=ink)
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable internal fun DialogAction(label:String,destructive:Boolean=false,action:()->Unit){
    Button(action,Modifier.fillMaxWidth().padding(top=10.dp).heightIn(min=53.dp),
        shape=RoundedCornerShape(17.dp),
        colors=ButtonDefaults.buttonColors(containerColor=if(destructive)Color(0xffaa3325) else gold,
            contentColor=if(destructive)cream else charcoal)){
        Text(label,fontFamily=displayFont,fontSize=18.sp)
    }
}

@Composable internal fun CancelAction(close:()->Unit){
    TextButton(close,Modifier.fillMaxWidth().heightIn(min=48.dp)){
        Text("Cancel",fontFamily=displayFont,fontSize=17.sp,color=ink)
    }
}

@Composable internal fun PopupRow(label:String,art:String?=null,extra:String?=null,action:()->Unit){
    Row(Modifier.fillMaxWidth().padding(vertical=4.dp).clip(RoundedCornerShape(17.dp)).background(wash)
        .clickable(onClick=action).heightIn(min=55.dp).padding(horizontal=14.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically){
        if(art!=null)Sticker(art,Modifier.size(38.dp))
        Text(label,Modifier.weight(1f).padding(start=if(art==null)0.dp else 10.dp),
            fontFamily=displayFont,fontSize=18.sp,color=ink)
        if(extra!=null)Text(extra,fontSize=16.sp,color=muted)
        else Glyph("Go",Modifier.size(22.dp))
    }
}

internal fun calendarCells(month:YearMonth):List<LocalDate?> {
    val offset=month.atDay(1).dayOfWeek.value-1
    val days=month.lengthOfMonth()
    return List((offset+days+6)/7*7){i->
        (i-offset+1).takeIf{it in 1..days}?.let{month.atDay(it)}
    }
}

@Composable internal fun EventCalendar(event:String,today:LocalDate,prior:LocalDate?,close:()->Unit,save:(LocalDate)->Unit){
    var selected by remember{mutableStateOf(prior?.takeIf{it>=today}?:today.plusDays(7))}
    var month by remember{mutableStateOf(YearMonth.from(selected))}
    PitchDialog("Choose a date",close,event){
        Row(verticalAlignment=Alignment.CenterVertically){
            IconButton({month=month.minusMonths(1)},enabled=month>YearMonth.from(today),
                modifier=Modifier.background(wash,CircleShape).semantics{contentDescription="Previous month"}){
                Glyph("Back",Modifier.size(21.dp),if(month>YearMonth.from(today))ink else muted.copy(alpha=.4f))
            }
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center){
                Text(month.format(monthLabel),fontFamily=displayFont,fontSize=18.sp,color=ink,
                    modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite})
            }
            IconButton({month=month.plusMonths(1)},modifier=Modifier.background(wash,CircleShape)
                .semantics{contentDescription="Next month"}){Glyph("Go",Modifier.size(21.dp))}
        }
        Row(Modifier.padding(top=12.dp,bottom=4.dp)){
            listOf("M","T","W","T","F","S","S").forEach{ day->
                Box(Modifier.weight(1f),contentAlignment=Alignment.Center){
                    Text(day,fontSize=16.sp,fontFamily=displayFont,color=muted)
                }
            }
        }
        AnimatedContent(month,transitionSpec={
            val step=if(targetState>initialState)1 else -1
            (slideInHorizontally(tween(170)){it/6*step}+fadeIn(tween(160))) togetherWith fadeOut(tween(90))
        },label="calendar month"){ view->
            Column {
                for(week in calendarCells(view).chunked(7))Row(Modifier.fillMaxWidth()){
                    for(day in week){
                        if(day==null){Spacer(Modifier.weight(1f));continue}
                        val chosen=selected==day
                        val available=day>=today
                        Box(Modifier.weight(1f).heightIn(min=46.dp).clip(RoundedCornerShape(12.dp))
                            .background(if(chosen)gold else Color.Transparent)
                            .selectable(chosen,enabled=available,role=Role.RadioButton){selected=day}
                            .semantics{contentDescription=day.format(fullDay)},contentAlignment=Alignment.Center){
                            Text(day.dayOfMonth.toString(),fontSize=17.sp,fontFamily=if(chosen)displayFont else FontFamily.Default,
                                color=when{chosen->charcoal;available->ink;else->muted.copy(alpha=.45f)})
                            if(day==today)Spacer(Modifier.align(Alignment.BottomCenter).padding(bottom=3.dp)
                                .size(5.dp).background(if(chosen)charcoal else orange,CircleShape))
                        }
                    }
                }
            }
        }
        DialogAction("Save  ·  "+selected.format(fullDay)){save(selected)}
        CancelAction(close)
    }
}

@Composable internal fun SheetHandle(){
    Box(Modifier.fillMaxWidth().padding(vertical=14.dp),contentAlignment=Alignment.Center){
        Spacer(Modifier.size(44.dp,5.dp).background(muted.copy(alpha=.42f),CircleShape))
    }
}
