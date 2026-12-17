package com.honeypotato.pitchperfect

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
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.platform.LocalView
import java.time.format.TextStyle

private val bold=FontFamily(Font(R.font.dm))

// Hand-drawn status marks use the same colours and rounded silhouettes as Pip.
@Composable private fun Mark(flame:Boolean,modifier:Modifier){
    Canvas(modifier){
        val factor=size.minDimension/40
        translate((size.width-size.minDimension)/2,(size.height-size.minDimension)/2){
            scale(factor,factor,Offset.Zero){
                if(flame){
                    drawPath(Path().apply{
                        moveTo(19f,1f);cubicTo(23f,13f,6f,11f,6f,25f)
                        cubicTo(6f,43f,35f,43f,35f,23f)
                        quadraticTo(35f,16f,30f,12f);quadraticTo(30f,18f,27f,19f)
                        quadraticTo(30f,8f,19f,1f);close()
                    },Color(0xffff6a34))
                    drawPath(Path().apply{
                        moveTo(19f,16f);cubicTo(19f,22f,12f,23f,12f,29f)
                        cubicTo(12f,41f,30f,40f,29f,28f)
                        quadraticTo(27f,23f,25f,22f);lineTo(24f,26f)
                        quadraticTo(24f,19f,19f,16f)
                    },gold)
                    drawCircle(cream,3.8f,Offset(20f,32f))
                }else{
                    val star=Path().apply{
                        moveTo(20f,1f);lineTo(26f,12f);lineTo(39f,15f);lineTo(30f,24f)
                        lineTo(31f,36f);lineTo(20f,31f);lineTo(9f,36f);lineTo(10f,24f)
                        lineTo(1f,15f);lineTo(14f,12f);close()
                    }
                    translate(0f,3f){drawPath(star,Color(0xffdf8300))}
                    drawPath(star,gold)
                    drawLine(cream,Offset(10f,17f),Offset(16f,15f),3f,StrokeCap.Round)
                }
            }
        }
    }
}

@Composable internal fun ProgressHeader(
    signedIn:Boolean, stats:RewardStats?, error:String?,
    open:()->Unit, login:()->Unit, retry:()->Unit
){
    if(!signedIn){
        Row(Modifier.fillMaxWidth().padding(top=4.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(uiLabel("Your progress"),Modifier.semantics{heading()},fontFamily=bold,fontSize=30.sp,
                    lineHeight=34.sp,letterSpacing=(-1).sp)
                Text(uiLabel("Earn XP and build a streak you can take to any phone."),
                    Modifier.padding(top=7.dp),fontSize=17.sp,lineHeight=23.sp,color=muted)
            }
            Box(Modifier.size(102.dp),contentAlignment=Alignment.Center){
                Box(Modifier.fillMaxSize(.84f).background(gold.copy(alpha=if(night).15f else .24f),CircleShape))
                Sticker("trophy",Modifier.fillMaxSize(.78f).arrive(vertical=8,duration=360,startScale=.82f))
                Mark(false,Modifier.align(Alignment.TopEnd).padding(end=5.dp).size(26.dp))
                Mark(true,Modifier.align(Alignment.BottomStart).size(31.dp))
            }
        }
        Button(onClick=login,modifier=Modifier.fillMaxWidth().padding(top=14.dp,bottom=12.dp).heightIn(min=54.dp),
            shape=RoundedCornerShape(18.dp),colors=ButtonDefaults.buttonColors(containerColor=gold,contentColor=charcoal)){
            Text(uiLabel("Sign in"),fontFamily=bold,fontSize=18.sp)
            Glyph("Go",Modifier.padding(start=9.dp).size(20.dp),charcoal)
        }
        return
    }
    Text(uiLabel("Your progress"),Modifier.padding(top=6.dp,bottom=6.dp).semantics{heading()},fontFamily=bold,
        fontSize=32.sp,lineHeight=36.sp,letterSpacing=(-1).sp)
    if(stats!=null){
        val view=LocalView.current
        val warm=if(night) Color(0xff442922) else Color(0xffffdfb8)
        Column(Modifier.fillMaxWidth().padding(top=10.dp,bottom=6.dp).clip(RoundedCornerShape(25.dp))
            .background(Brush.linearGradient(listOf(warm,if(night)panelInk else wash)))
            .clickable(role=Role.Button,onClickLabel=uiLabel("View streak details")){view.navHaptic(false);open()}
            .padding(horizontal=17.dp,vertical=16.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Flame(Modifier.size(58.dp))
                Column(Modifier.weight(1f).padding(start=10.dp,end=4.dp)){
                    Text(streakTitle(stats.streak),
                        fontFamily=bold,fontSize=23.sp,lineHeight=27.sp,letterSpacing=(-.6).sp)
                    Text(when{
                        stats.activeToday->uiLabel("Today counts!")
                        stats.streak>0->uiLabel("Keep it going today")
                        else->uiLabel("One drill or answer a day")
                    },Modifier.padding(top=2.dp),fontSize=16.sp,lineHeight=20.sp,color=muted)
                }
                Glyph("Go",Modifier.size(20.dp))
            }
            GoalMeter(stats)
            Row(Modifier.fillMaxWidth().padding(top=11.dp),verticalAlignment=Alignment.CenterVertically){
                Text(tr("${stats.totalXp} XP in total","कुल ${stats.totalXp} XP","एकूण ${stats.totalXp} XP","மொத்தம் ${stats.totalXp} XP"),Modifier.weight(1f),color=muted,fontSize=16.sp)
                Text(uiLabel("View details"),fontFamily=bold,color=if(night)gold else ink,fontSize=16.sp)
            }
        }
    }
    if(error!=null){
        Row(Modifier.fillMaxWidth().padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
            Text(uiLabel(error),Modifier.weight(1f).semantics{liveRegion=LiveRegionMode.Polite},
                fontSize=16.sp,lineHeight=21.sp,color=muted)
            TextButton(onClick=retry){Text(uiLabel("Retry"),fontFamily=bold,fontSize=17.sp)}
        }
    }else if(stats==null){
        Row(Modifier.fillMaxWidth().padding(vertical=24.dp),verticalAlignment=Alignment.CenterVertically){
            CircularProgressIndicator(Modifier.size(24.dp),strokeWidth=3.dp,color=if(night)gold else ink)
            Text(uiLabel("Loading your progress…"),Modifier.padding(start=14.dp),fontSize=17.sp,color=muted)
        }
    }
}

internal fun dayCount(days:Int)=tr(if(days==1)"1 day" else "$days days","$days दिन","$days दिवस","$days நாட்கள்")
private fun streakTitle(n:Int)=if(n>0)tr("$n day streak","लगातार $n दिन","सलग $n दिवस","தொடர்ந்து $n நாட்கள்") else uiLabel("Start a streak")

@Composable private fun Flame(modifier:Modifier){
    Box(modifier.arrive(vertical=7,duration=390,startScale=.68f),contentAlignment=Alignment.Center){
        Canvas(Modifier.fillMaxSize()){
            drawCircle(orange.copy(alpha=.15f))
            fun glint(x:Float,y:Float,r:Float){
                val c=Offset(size.width*x,size.height*y)
                val d=Offset(r.dp.toPx(),0f)
                val h=Offset(0f,r.dp.toPx()*1.3f)
                drawPath(Path().apply{
                    moveTo(c.x,c.y-h.y)
                    for(point in listOf(c+d,c+h,c-d,c-h))quadraticTo(c.x,c.y,point.x,point.y)
                },if(night)gold else Color(0xffbd5200))
            }
            glint(.13f,.33f,5f)
            glint(.83f,.17f,4f)
        }
        Mark(true,Modifier.fillMaxSize(.82f))
    }
}

@Composable private fun GoalMeter(stats:RewardStats,award:Int=0){
    Row(Modifier.fillMaxWidth().padding(top=15.dp),verticalAlignment=Alignment.CenterVertically){
        Text(if(stats.goalReached)uiLabel("Goal met") else uiLabel("Daily goal"),Modifier.weight(1f),fontFamily=bold,fontSize=17.sp)
        Text("${stats.todayXp} / ${stats.dailyGoal} XP",fontFamily=bold,fontSize=17.sp)
    }
    var revealed by remember(award){mutableStateOf(false)}
    LaunchedEffect(award){revealed=true}
    val shown=if(revealed)stats.todayXp else if(award>0)(stats.todayXp-award).coerceAtLeast(0) else 0
    val progress by animateFloatAsState((shown.toFloat()/stats.dailyGoal).coerceIn(0f,1f),
        tween(460),label="Daily experience")
    val fill=if(stats.goalReached)Color(0xff45cfa3) else gold
    Row(Modifier.fillMaxWidth().padding(top=10.dp).height(10.dp).progressSemantics(progress),
        horizontalArrangement=Arrangement.spacedBy(4.dp)){
        repeat(4){index->
            Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(ink.copy(alpha=.16f))){
                Box(Modifier.fillMaxHeight().fillMaxWidth((progress*4-index).coerceIn(0f,1f)).clip(CircleShape).background(fill))
            }
        }
    }
}

@Composable private fun StreakWeek(stats:RewardStats){
    val format=java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM",appLocale)
    Text(uiLabel("Last 7 days"),Modifier.padding(top=19.dp,bottom=12.dp),fontSize=19.sp,fontFamily=bold)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        repeat(7){index->
            val date=stats.today.minusDays((6-index).toLong())
            val hit=date.toString() in stats.days
            val today=index==6
            Column(Modifier.weight(1f).clearAndSetSemantics{
                contentDescription=date.format(format)+(if(today)", today" else "")+if(hit)", complete" else ", no activity"
            },horizontalAlignment=Alignment.CenterHorizontally){
                Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW,appLocale),color=muted,fontSize=16.sp)
                Box(Modifier.padding(top=6.dp).aspectRatio(1f).clip(CircleShape)
                    .background(if(hit)gold else wash)
                    .then(if(today)Modifier.border(2.dp,if(night && !hit)gold else ink,CircleShape) else Modifier),
                    contentAlignment=Alignment.Center){
                    Text(date.dayOfMonth.toString(),color=if(hit)charcoal else ink,fontFamily=bold,fontSize=16.sp)
                }
                Box(Modifier.height(21.dp),contentAlignment=Alignment.Center){
                    if(hit)Glyph("Check",Modifier.size(18.dp),if(night)leaf else ink)
                    else if(today)Box(Modifier.size(5.dp).background(ink,CircleShape))
                }
            }
        }
    }
}

@Composable internal fun StreakDialog(stats:RewardStats,earned:Int=0,practice:(()->Unit)?=null,close:()->Unit){
    val offer=practice!=null && earned==0 && !stats.activeToday
    var rules by remember{mutableStateOf(false)}
    Sheet(if(earned>0)uiLabel("Practice complete") else uiLabel("Your streak"),close,footer={
        Box(Modifier.padding(bottom=12.dp)){
            DialogAction(when{earned>0->uiLabel("Continue");offer->uiLabel("Go to practice");else->uiLabel("Done")}){
                if(offer)practice?.invoke() else close()
            }
        }
    }){
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp))
            .background(Brush.linearGradient(listOf(if(night)Color(0xff492a22) else Color(0xffffdfb8),wash)))
            .padding(horizontal=13.dp,vertical=15.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f).padding(start=3.dp)){
                if(earned>0)Text("+$earned XP",Modifier.arrive(earned).semantics{liveRegion=LiveRegionMode.Polite},
                    fontFamily=bold,fontSize=30.sp,color=if(night)gold else ink)
                Text(streakTitle(stats.streak),
                    fontFamily=bold,fontSize=24.sp,lineHeight=28.sp,letterSpacing=(-.7).sp)
                Text(when{
                    stats.goalReached->uiLabel("Daily goal reached!")
                    stats.activeToday->uiLabel("Today counts. Come back tomorrow to add a day.")
                    stats.streak>0->uiLabel("Finish one drill or answer before midnight IST.")
                    else->uiLabel("Finish a drill or record an answer to earn your first day.")
                },Modifier.padding(top=5.dp),fontSize=16.sp,lineHeight=21.sp)
            }
            Box(Modifier.size(102.dp)){
                Penguin(Modifier.fillMaxSize(),mode=2,interactive=true,celebration=earned,look=PipLook.Winner)
                Mark(true,Modifier.size(31.dp).align(Alignment.BottomStart).arrive(startScale=.6f))
            }
        }
        StreakWeek(stats)
        HorizontalDivider(color=ink.copy(alpha=.12f))
        GoalMeter(stats,earned)
        Row(Modifier.fillMaxWidth().padding(top=17.dp),verticalAlignment=Alignment.CenterVertically){
            Mark(true,Modifier.size(25.dp))
            Text(tr("Best: ","रिकॉर्ड: ","विक्रम: ","சிறந்தது: ")+dayCount(stats.bestStreak),Modifier.weight(1f).padding(start=4.dp),fontSize=16.sp,fontFamily=bold)
            Mark(false,Modifier.size(23.dp))
            Text("${stats.totalXp} XP",Modifier.padding(start=6.dp),fontSize=16.sp,fontFamily=bold)
        }
        if(earned==0){
            Row(Modifier.padding(top=10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .clickable(role=Role.Button){rules=!rules}
                .semantics{stateDescription=if(rules)"Expanded" else "Collapsed"}
                .heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
                Text(uiLabel("How to earn XP"),Modifier.weight(1f),fontFamily=bold,fontSize=17.sp,color=if(night)gold else ink)
                Text(if(rules)"−" else "+",fontSize=23.sp)
            }
            AnimatedVisibility(rules){
                Column(verticalArrangement=Arrangement.spacedBy(9.dp)){
                    Text(uiLabel("10 XP · Speak for at least 10 seconds with 5 recognised words."),fontSize=16.sp,lineHeight=21.sp)
                    Text(uiLabel("5 XP · Complete a solo drill. Each drill counts once a day."),fontSize=16.sp,lineHeight=21.sp)
                    Text(tr("One qualifying activity keeps your streak going. Earn up to ${stats.dailyCap} XP a day. The day resets at midnight IST.",
                        "रोज़ एक अभ्यास से स्ट्रीक जारी रहती है। हर दिन अधिकतम ${stats.dailyCap} XP। नया दिन रात 12 बजे (IST) शुरू होता है।",
                        "रोज एका सरावाने स्ट्रीक सुरू राहते. दिवसाला जास्तीत जास्त ${stats.dailyCap} XP. नवीन दिवस मध्यरात्री (IST) सुरू होतो.",
                        "தினமும் ஒரு பயிற்சி செய்தால் தொடர் நீடிக்கும். ஒரு நாளுக்கு அதிகபட்சம் ${stats.dailyCap} XP. நள்ளிரவில் (IST) அடுத்த நாள் தொடங்கும்."),fontSize=16.sp,lineHeight=21.sp,color=muted)
                }
            }
        }
    }
}
