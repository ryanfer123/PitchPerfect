package com.honeypotato.pitchperfect

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private val bold=FontFamily(Font(R.font.dm))
private val clock=DateTimeFormatter.ofPattern("h:mm a",Locale.ENGLISH)
private val shortDate=DateTimeFormatter.ofPattern("d MMM",Locale.ENGLISH)
private val fullDate=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.ENGLISH)

internal fun reviewDate(epoch:Long,now:ZonedDateTime=ZonedDateTime.now()):String {
    if(epoch<=0)return ""
    val at=Instant.ofEpochMilli(epoch).atZone(now.zone)
    val label=when(at.toLocalDate()){
        now.toLocalDate()->"Today"
        now.toLocalDate().minusDays(1)->"Yesterday"
        else->at.format(if(at.year==now.year)shortDate else fullDate)
    }
    return "$label · ${at.format(clock).lowercase(Locale.ENGLISH)}"
}

internal fun Report.reviewSummary():String = when {
    !voice || words==0 -> "No speech detected"
    pace==null -> "Short take"
    else -> "$pace wpm"
}

@Composable internal fun RecentReviews(records:List<Report>,filter:String,select:(String)->Unit,
    practice:()->Unit,clear:()->Unit,comparable:Set<Long> = emptySet(),open:(Report)->Unit){
    val modes=remember(records){listOf("All")+records.map{it.topic}.distinct()}
    val chosen=filter.takeIf{it in modes}?:"All"
    val visible=remember(records,chosen){records.filter{chosen=="All" || it.topic==chosen}}
    Column(Modifier.fillMaxWidth().padding(top=15.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(uiLabel("Recent reviews"),Modifier.weight(1f).semantics{heading()},fontSize=24.sp,
                fontFamily=bold,letterSpacing=(-.7).sp)
            Sticker("review",Modifier.size(46.dp))
        }
        if(visible.isEmpty()){
            Text(uiLabel("Your first review will appear here after you practise."),color=muted,fontSize=17.sp,lineHeight=23.sp)
            TextButton(onClick=practice,contentPadding=PaddingValues(0.dp)){
                Text(uiLabel("Choose a question"),fontFamily=bold,fontSize=17.sp)
                Glyph("Go",Modifier.padding(start=8.dp).size(19.dp))
            }
            return@Column
        }
        if(modes.size>2)Row(Modifier.selectableGroup().horizontalScroll(rememberScrollState())
            .padding(vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            modes.forEach{mode->
                val active=chosen==mode
                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if(active)ink else wash)
                    .selectable(active,role=Role.Tab){select(mode)}.heightIn(min=46.dp).padding(horizontal=14.dp),
                    contentAlignment=Alignment.Center){
                    Text(uiLabel(mode),fontSize=16.sp,color=if(active)paper else ink,fontFamily=bold)
                }
            }
        }
        Text("${visible.size} ${if(visible.size==1)"take" else "takes"} · ${stamp(visible.sumOf{it.duration})} total",
            Modifier.padding(vertical=8.dp).semantics{liveRegion=LiveRegionMode.Polite},fontSize=16.sp,color=muted)
        PaceTrend(visible,open)
        Column(Modifier.arrive(chosen,vertical=6)){
            visible.forEachIndexed{i,r->
                if(i!=0)HorizontalDivider(color=ink.copy(alpha=.12f))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(
                    role=Role.Button,onClickLabel="Open review"){open(r)}.padding(vertical=14.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Sticker(r.topic,Modifier.size(40.dp))
                        Column(Modifier.weight(1f).padding(start=10.dp,end=6.dp)){
                            Text(uiLabel(r.topic), fontSize=19.sp,fontFamily=bold)
                            val date=reviewDate(r.date)
                            if(date.isNotBlank())Text(date,fontSize=16.sp,lineHeight=20.sp,color=muted)
                        }
                        Text(stamp(r.duration),fontSize=17.sp,fontFamily=bold)
                        Glyph("Go",Modifier.padding(start=10.dp).size(21.dp))
                    }
                    if(r.question.isNotBlank())Text(r.question,Modifier.padding(top=8.dp),
                        fontSize=18.sp,lineHeight=23.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                    if(r.date in comparable) Row(Modifier.padding(top=7.dp),verticalAlignment=Alignment.CenterVertically){
                        Glyph("History",Modifier.size(19.dp),if(night)gold else ink)
                        Text(uiLabel("Compare with last take"),Modifier.padding(start=6.dp),fontFamily=bold,
                            fontSize=16.sp,color=if(night)gold else ink)
                    }
                    val cues=r.events.size
                    Text(uiLabel(r.reviewSummary())+if(cues>0)"   ·   $cues ${if(cues==1)"cue" else "cues"}" else "",
                        Modifier.padding(top=6.dp),color=muted,fontSize=16.sp)
                }
            }
        }
        TextButton(onClick=clear,contentPadding=PaddingValues(horizontal=0.dp)){
            Text(uiLabel("Clear history"),color=muted,fontFamily=bold,fontSize=16.sp)
        }
    }
}

@Composable private fun PaceTrend(records:List<Report>,open:(Report)->Unit){
    val takes=remember(records){records.filter{it.voice && it.pace!=null}.take(7).reversed()}
    if(takes.size<2)return
    var index by remember(takes){mutableIntStateOf(takes.lastIndex)}
    val current=takes[index]
    val peak=takes.maxOf{it.pace!!}.coerceAtLeast(1).toFloat()
    val grow=remember(takes){Animatable(0f)}
    LaunchedEffect(grow){grow.animateTo(1f,tween(350))}
    Column(Modifier.fillMaxWidth().padding(vertical=5.dp).background(wash,RoundedCornerShape(20.dp)).padding(14.dp)){
        Row(Modifier.fillMaxWidth().clickable(role=Role.Button,onClickLabel="Open selected review"){open(current)},
            verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(uiLabel("Speaking pace"),fontFamily=bold,fontSize=19.sp)
                Text("${uiLabel(current.topic)} · ${current.pace} wpm",Modifier.semantics{liveRegion=LiveRegionMode.Polite},
                    fontSize=17.sp,color=muted)
            }
            Glyph("Go",Modifier.size(21.dp))
        }
        Box(Modifier.fillMaxWidth().padding(top=10.dp).height(72.dp)){
            val color=if(night)gold else Color(0xffad6200)
            val track=muted.copy(alpha=.18f)
            val fill=ink
            Canvas(Modifier.fillMaxSize()){
                val dx=size.width/takes.size
                val points=takes.mapIndexed{i,r->Offset((i+.5f)*dx,size.height-9.dp.toPx()-
                    (size.height-18.dp.toPx())*grow.value*r.pace!!/peak)}
                val path=Path().apply{
                    moveTo(points.first().x,points.first().y)
                    for(i in 1..points.lastIndex){
                        val a=points[i-1];val b=points[i];val mid=(a.x+b.x)/2
                        cubicTo(mid,a.y,mid,b.y,b.x,b.y)
                    }
                }
                points.forEach { p -> drawLine(track,p,Offset(p.x,size.height),1.dp.toPx()) }
                drawPath(path,color,style=Stroke(3.dp.toPx(),cap=StrokeCap.Round))
                points.forEachIndexed{i,p->
                    if(i==index)drawCircle(gold,9.dp.toPx(),p)
                    drawCircle(fill,4.5.dp.toPx(),p)
                }
            }
            Row(Modifier.fillMaxSize().selectableGroup()){
                takes.forEachIndexed{i,r->
                    Spacer(Modifier.fillMaxHeight().weight(1f).selectable(i==index,role=Role.RadioButton){index=i}
                        .semantics{contentDescription="Take ${i+1}, ${r.topic}, ${r.pace} words per minute"})
                }
            }
        }
        Text(if(index==takes.lastIndex)uiLabel("Latest take") else reviewDate(current.date).ifEmpty{"Take ${index+1}"},
            Modifier.padding(top=5.dp),fontSize=16.sp,color=muted)
    }
}
