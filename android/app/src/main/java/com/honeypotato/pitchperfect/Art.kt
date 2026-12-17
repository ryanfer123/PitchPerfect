package com.honeypotato.pitchperfect

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal var night by mutableStateOf(false)
internal val cream=Color(0xfffffcf5)
internal val charcoal=Color(0xff191915)
internal val panelInk get()=if(night)Color(0xff282932) else charcoal
internal val ink get()=if(night)cream else charcoal
internal val paper get()=if(night)Color(0xff13141A) else cream
internal val gold=Color(0xffffd027)
internal val muted get()=if(night)Color(0xffc2c1ca) else Color(0xff635f56)
internal val wash get()=if(night)Color(0xff30323D) else Color(0xfff2efe6)
internal val leaf=Color(0xffb7e6bd)
internal val orange=Color(0xffff9658)

// Reactions play once per trigger. The idle clock is read inside Canvas so a
// blink or a breath never causes the parent screen to recompose.
@Composable internal fun Penguin(
    modifier:Modifier, mode:Int=0, interactive:Boolean=false,
    talking:Boolean=false, eyesClosed:Boolean=false, actionLabel:String="Ask Pip",
    celebration:Int=0, look:PipLook=if(celebration>0)PipLook.Winner else PipLook.Classic, ask:(()->Unit)?=null
){
    val enabled=ValueAnimator.areAnimatorsEnabled()
    var taps by remember{mutableIntStateOf(0)}
    val idle=if(enabled) rememberInfiniteTransition(label="Pip").animateFloat(
        0f,1f,infiniteRepeatable(tween(9200,easing=LinearEasing)),label="Pip breathing"
    ) else null
    val cover=animateFloatAsState(if(eyesClosed)1f else 0f,if(enabled)tween(165) else snap(),label="Pip looks away")
    val lean=animateFloatAsState(when(mode){1->4f;2->-7f;else->-3f},if(enabled)spring(.65f,290f) else snap(),label="tilt")
    val gaze=animateFloatAsState(when(mode){1->2.5f;2->0f;else->-3.4f},if(enabled)tween(185) else snap(),label="look")
    val reward=celebration>0
    val headphones=look==PipLook.Classic || look==PipLook.Voice || look==PipLook.Listening
    val reaction=remember(mode,taps,celebration,enabled,talking,eyesClosed){Animatable(0f)}
    LaunchedEffect(reaction){
        if(!enabled || eyesClosed || !(interactive || reward || talking || mode!=0)) return@LaunchedEffect
        reaction.animateTo(1f,tween(if(reward)1150 else 930,easing=LinearEasing))
    }
    val panel=if(interactive) modifier.clickable(
        interactionSource=remember{MutableInteractionSource()},indication=null,
        onClickLabel=if(ask==null)"Wave" else actionLabel,role=Role.Button){taps++;ask?.invoke()}.semantics{contentDescription="Penguin coach"} else modifier
    Canvas(panel){
        val small=size.minDimension<72.dp.toPx()
        // Reserve a little headroom on the reward stage for the jump.
        val headroom=if(reward)14f else 0f
        val unit=min(size.width/192f,size.height/(168f+headroom))
        val dark=Color(0xff17233B)
        val blue=Color(0xff283B59)
        val shade=Color(0xff0D162F)
        val honey=Color(0xffFFB315)
        val sun=Color(0xffFFDA31)
        val amber=Color(0xffEB7412)
        val snow=Color(0xffFFFDF5)
        val cycle=idle?.value ?: 0f
        val phase=cycle*4f*PI.toFloat()
        val motion=reaction.value
        fun pulse(time:Float,centre:Float,half:Float)=(1f-abs(time-centre)/half).coerceIn(0f,1f)
        val salute=sin(motion*PI.toFloat()).coerceAtLeast(0f)
        val thinking=!reward && (talking || mode==1)
        val jumping=reward || (!talking && mode==2)
        val wave=if(!thinking && !jumping)salute else 0f
        val tilt=if(thinking)salute*salute else 0f
        // Anticipate, leave the floor on a parabolic arc, then absorb the landing.
        val flight=if(jumping)((motion-.17f)/.46f).coerceIn(0f,1f) else 0f
        val air=4f*flight*(1f-flight)
        val rise=air*(if(reward)17f else 7f)
        val squat=if(jumping) pulse(motion,.115f,.11f)+.75f*pulse(motion,.69f,.1f) else 0f
        val breathe=sin(phase)*(1f-air)
        val bounce=1.4f*breathe-2.6f*wave+1.6f*tilt-rise
        val blink=maxOf(pulse(cycle,.28f,.011f),pulse(cycle,.727f,.011f),pulse(cycle,.758f,.009f))
        val wink=if(!thinking && !jumping)pulse(motion,.38f,.135f) else 0f
        val joy=if(jumping)pulse(motion,.4f,.29f).times(1.8f).coerceAtMost(1f) else 0f
        val glance=when(look){
            PipLook.Reader->0f
            PipLook.Thinking->4.4f
            PipLook.Listening->-4f
            else->gaze.value-tilt*3f
        }
        val wing=when{
            jumping -> (when(mode){1 -> -51f;2 -> 10f;else -> -8f})*air + squat*6f
            thinking -> 15f*tilt
            else -> wave*(sin(motion*16f)*21f-13f)
        }
        fun shape(c:Color,b:Path.()->Unit)=drawPath(Path().apply(b),c)
        fun oval(c:Color,x:Float,y:Float,w:Float,h:Float)=drawOval(c,Offset(x-w/2,y-h/2),Size(w,h))
        fun round(c:Color,x:Float,y:Float,w:Float,h:Float,r:Float)=drawRoundRect(c,Offset(x,y),Size(w,h),CornerRadius(r))
        fun sparkle(x:Float,y:Float,r:Float){
            shape(honey){
                moveTo(x,y-r)
                quadraticTo(x+r*.15f,y-r*.13f,x+r*.86f,y)
                quadraticTo(x+r*.15f,y+r*.13f,x,y+r)
                quadraticTo(x-r*.15f,y+r*.13f,x-r*.86f,y)
                quadraticTo(x-r*.15f,y-r*.13f,x,y-r)
                close()
            }
        }
        withTransform({
            translate((size.width-192f*unit)/2f,(size.height-(168f-headroom)*unit)/2f)
            scale(unit,unit,Offset.Zero)
        }){
            oval(Color(0x1c372C1A),94f,156f,116f-30f*air,12f-3f*air)
            // Feet, with soft overlapping orange soles.
            for(i in listOf(-1,1)){
                val x=92f+i*(29f+4f*air)
                rotate(i*(10f+12f*air),Offset(x,149f-rise)){
                    oval(amber,x,150f-rise,36f,16f)
                    oval(honey,x,147.5f-rise,36f,16f)
                }
            }
            withTransform({
                translate(0f,bounce)
                scale(1f+.042f*squat,1f-.064f*squat-.022f*air,Offset(92f,148f))
            }){
                rotate(lean.value+2.1f*wave+7f*tilt+3.8f*air,Offset(92f,124f)){
                    // Swept primary feathers on the raised flipper.
                    if(look!=PipLook.Reader)rotate(when(look){
                        PipLook.Greeting,PipLook.Winner->-28f+sin(phase*2f)*10f
                        PipLook.Interview->49f
                        PipLook.Coach->-12f
                        else->when(mode){1->43f;2->-18f;else->0f}
                    }+wing+3f*breathe,Offset(137f,112f)){
                        shape(shade){
                            moveTo(124f,105f);cubicTo(144f,102f,158f,92f,166f,81f)
                            cubicTo(174f,71f,182f,78f,179f,91f)
                            cubicTo(175f,114f,160f,132f,135f,132f);close()
                        }
                        shape(blue){
                            moveTo(128f,106f);cubicTo(144f,99f,156f,90f,166f,79f)
                            cubicTo(172f,71f,181f,76f,179f,86f)
                            cubicTo(174f,105f,158f,119f,134f,123f);close()
                        }
                    }
                    // Headphones arch behind the crown.
                    if(headphones){
                    drawArc(honey,180f,180f,false,Offset(30f,11f),Size(124f,127f),style=Stroke(12f,cap=StrokeCap.Round))
                    drawArc(sun,190f,157f,false,Offset(30f,9f),Size(124f,126f),style=Stroke(7f,cap=StrokeCap.Round))
                    rotate(-7f,Offset(34f,79f)){
                        round(amber,18f,58f,30f,47f,14f)
                        round(sun,17f,56f,29f,44f,14f)
                    }
                    }
                    shape(dark){
                        moveTo(92f,19f)
                        cubicTo(55f,19f,36f,42f,36f,77f)
                        cubicTo(36f,96f,28f,108f,36f,125f)
                        cubicTo(46f,147f,68f,152f,93f,152f)
                        cubicTo(129f,152f,156f,138f,151f,105f)
                        cubicTo(149f,94f,148f,88f,148f,73f)
                        cubicTo(148f,40f,127f,19f,92f,19f);close()
                    }
                    shape(dark){
                        moveTo(76f,28f);cubicTo(65f,16f,66f,6f,74f,10f)
                        quadraticTo(81f,13f,87f,21f)
                        cubicTo(84f,6f,92f,4f,96f,13f)
                        lineTo(101f,25f);close()
                    }
                    // One uninterrupted white mask and bib.
                    shape(Color(0xffDFE7F3)){
                        moveTo(85f,55f);cubicTo(52f,26f,31f,80f,48f,105f)
                        cubicTo(36f,130f,61f,147f,90f,147f)
                        cubicTo(122f,147f,140f,131f,128f,103f)
                        cubicTo(150f,67f,115f,24f,85f,55f);close()
                    }
                    shape(snow){
                        moveTo(86f,54f)
                        cubicTo(69f,32f,43f,47f,43f,79f)
                        cubicTo(43f,97f,54f,99f,49f,110f)
                        cubicTo(40f,132f,65f,142f,88f,142f)
                        cubicTo(115f,142f,135f,130f,126f,108f)
                        cubicTo(121f,97f,134f,94f,134f,76f)
                        cubicTo(134f,47f,107f,33f,91f,54f)
                        quadraticTo(89f,58f,86f,54f);close()
                    }
                    for(side in listOf(-1,1)){
                        val x=88f+side*21f
                        val y=73f+breathe*.7f-tilt*3.2f+when(look){PipLook.Thinking->-5f;PipLook.Reader->2f;else->0f}
                        val shut=when{
                            look==PipLook.Winner || (look==PipLook.Greeting && side>0)->1f
                            else->maxOf(cover.value,joy,if(side>0) max(blink,wink) else blink)
                        }
                        if(shut<.72f){
                            scale(1f,1f-.94f*shut,Offset(x,y)){
                                oval(shade,x+glance,y,23f,31f)
                                oval(Color.White,x+glance-4f,y-6f,7.5f,8.5f)
                                if(!small) oval(Color(0xff6A7591),x+glance+4f,y+8f,4.5f,4f)
                            }
                        }else{
                            drawArc(dark,196f,148f,false,Offset(x-9f,y-3f),Size(17f,14f),style=Stroke(4.5f,cap=StrokeCap.Round))
                        }
                        if(!small) oval(Color(0xffffB492),88f+side*29f,92f,13f,7f)
                    }
                    // A smiling, hinged bill.
                    val gap=4f*wave+6f*air+if(talking) 3f+3f*sin(phase*9f) else if(mode==2)3f+2f*sin(phase*3f) else 0f
                    shape(Color(0xff9D3B23)){
                        moveTo(73f,91f);lineTo(104f,91f)
                        cubicTo(102f,107f+gap,79f,109f+gap,73f,91f);close()
                    }
                    oval(Color(0xffFF7553),88f,101f+gap*.65f,15f,6f+gap*.3f)
                    shape(amber){
                        moveTo(72f,90f);quadraticTo(88f,76f,105f,90f)
                        cubicTo(109f,99f,72f,101f,72f,90f);close()
                    }
                    shape(honey){
                        moveTo(72f,90f);cubicTo(73f,85f,83f,81f,89f,81f)
                        cubicTo(95f,81f,104f,86f,105f,90f)
                        cubicTo(106f,95f,71f,96f,72f,90f);close()
                    }
                    if(mode==1 && look==PipLook.Classic){
                        round(dark,73f,116f,17f,14f,5f)
                        round(dark,89f,116f,17f,14f,5f)
                        round(honey,85f,118f,9f,10f,3f)
                    }
                    if(headphones)rotate(5f,Offset(147f,81f)){
                        round(shade,130f,54f,29f,54f,14f)
                        round(amber,135f,54f,29f,51f,13f)
                        round(sun,136f,53f,29f,47f,13f)
                        for(i in -1..1){
                            val h=if(i==0)19f else 10f
                            round(dark,149f+i*6,77f-h/2,3.5f,h,2f)
                        }
                    }
                    // Curved near flipper resting across the bib.
                    pipDetail(look,breathe)
                    val pose=when(look){
                        PipLook.Winner->145f
                        PipLook.Presenter->-9f
                        PipLook.Thinking->-51f
                        PipLook.Listening->143f
                        else->wave*9f+air*95f-tilt*31f
                    }
                    if(look!=PipLook.Reader)rotate(3f*breathe+pose,Offset(41f,105f)){
                        shape(blue){
                            moveTo(35f,99f);cubicTo(17f,108f,25f,135f,52f,137f)
                            cubicTo(75f,138f,72f,126f,61f,119f)
                            quadraticTo(48f,109f,43f,101f);quadraticTo(40f,97f,35f,99f);close()
                        }
                        shape(dark){
                            moveTo(26f,115f);cubicTo(27f,139f,63f,145f,67f,130f)
                            cubicTo(50f,135f,34f,125f,26f,115f);close()
                        }
                    }
                }
            }
            if(!small){
                sparkle(168f,39f,9f+sin(phase)*2f+salute*2f)
                sparkle(180f,54f,4.5f-sin(phase)*1f)
                if(reward && (salute>0f || !enabled)){
                    val lift=if(enabled)motion else .5f
                    val glow=if(enabled)salute else 1f
                    sparkle(23f-10f*lift,55f-41f*lift,10f*glow)
                    sparkle(40f-15f*lift,31f-27f*lift,5f*glow)
                    sparkle(181f,85f-61f*lift,7f*glow)
                }else if(taps>0 && salute>0f){
                    val lift=1f-(1f-motion)*(1f-motion)
                    translate(25f-9f*lift,60f-43f*lift){
                        scale(salute*1.15f,salute*1.15f,Offset.Zero){
                            shape(Color(0xffff795e)){
                                moveTo(0f,11f)
                                cubicTo(-5f,6f,-16f,-1f,-10f,-8f)
                                cubicTo(-7f,-11f,-2f,-10f,0f,-6f)
                                cubicTo(2f,-10f,7f,-11f,10f,-8f)
                                cubicTo(16f,-1f,5f,6f,0f,11f)
                                close()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun Glyph(name:String,modifier:Modifier,color:Color=ink){
    Canvas(modifier){
        val f=size.minDimension/24
        scale(f,f,Offset.Zero){
            fun line(vararg p:Int){
                for(i in 0 until p.size-2 step 2)
                    drawLine(color,Offset(p[i].toFloat(),p[i+1].toFloat()),Offset(p[i+2].toFloat(),p[i+3].toFloat()),1.85f,StrokeCap.Round)
            }
            when(name){
                "Account"->{drawCircle(color,4f,Offset(12f,7f),style=Stroke(2f));drawArc(color,180f,180f,false,Offset(4f,14f),Size(16f,14f),style=Stroke(2f))}
                "Progress"->{line(4,20,4,14);line(11,20,11,9);line(18,20,18,4)}
                "NavMic"->{
                    drawRoundRect(color,Offset(8.2f,1.6f),Size(7.6f,13f),CornerRadius(4f),style=Stroke(2f))
                    drawArc(color,0f,180f,false,Offset(4.5f,3.5f),Size(15f,15f),style=Stroke(2f,cap=StrokeCap.Round))
                    line(12,19,12,22);line(9,22,15,22)
                    line(13,6,15,6);line(13,9,15,9)
                }
                "NavBook"->{
                    val book=Path().apply{
                        moveTo(12f,6f);quadraticTo(8f,3f,2f,4f);lineTo(2f,19f)
                        quadraticTo(8f,18f,12f,21f);quadraticTo(16f,18f,22f,19f)
                        lineTo(22f,4f);quadraticTo(16f,3f,12f,6f);close()
                    }
                    drawPath(book,color,style=Stroke(1.9f,join=StrokeJoin.Round))
                    line(12,6,12,20);line(5,9,8,10);line(5,13,8,14)
                }
                "NavGraph"->{
                    line(3,12,9,6,14,10,21,3);line(16,3,21,3,21,8)
                    for((x,h) in listOf(4 to 6,10 to 10,16 to 7,22 to 11)){
                        drawLine(color,Offset(x-1f,21f),Offset(x-1f,23f-h),3.1f,StrokeCap.Round)
                    }
                }
                "NavUser"->{
                    drawCircle(color,4.5f,Offset(12f,7f),style=Stroke(2f))
                    val shoulder=Path().apply{
                        moveTo(3f,20f);cubicTo(4f,12.3f,20f,12.3f,21f,20f)
                        quadraticTo(21f,22f,19f,22f);lineTo(5f,22f);quadraticTo(3f,22f,3f,20f)
                    }
                    drawPath(shoulder,color,style=Stroke(2f))
                }
                "Training"->{line(3,4,8,4,12,6,16,4,21,4,21,18,16,18,12,20,8,18,3,18,3,4);line(12,6,12,20)}
                "Practice"->{line(3,10,3,14);line(8,6,8,18);line(13,2,13,22);line(18,8,18,16);line(22,10,22,14)}
                "Tune"->{line(2,7,7,7);line(13,7,22,7);line(2,17,12,17);line(18,17,22,17);drawCircle(color,3f,Offset(10f,7f),style=Stroke(2f));drawCircle(color,3f,Offset(15f,17f),style=Stroke(2f))}
                "Viva"->{line(2,9,12,4,22,9,12,14,2,9);line(6,12,6,17,12,20,18,17,18,12);line(22,9,22,16)}
                "Interview"->{drawRoundRect(color,Offset(2f,7f),Size(20f,14f),CornerRadius(3f),style=Stroke(2f));line(8,7,8,4,16,4,16,7);line(2,12,12,14,22,12);line(12,13,12,16)}
                "Pitch"->{drawCircle(color,7f,Offset(12f,9.5f),style=Stroke(2f));line(9,17,15,17);line(10,21,14,21);line(10,10,12,12,14,10);line(12,12,12,16)}
                "History"->{drawArc(color,215f,310f,false,Offset(3f,3f),Size(18f,18f),style=Stroke(2f));line(2,4,2,9,7,9);line(12,7,12,12,16,14)}
                "Camera"->{drawRoundRect(color,Offset(2f,6f),Size(14f,12f),CornerRadius(3f),style=Stroke(2f));line(16,10,22,7,22,17,16,14)}
                "Mic"->{drawRoundRect(color,Offset(9f,2f),Size(6f,13f),CornerRadius(3f),style=Stroke(2f));drawArc(color,0f,180f,false,Offset(5f,5f),Size(14f,14f),style=Stroke(2f));line(12,19,12,22)}
                "Stop"->drawRoundRect(color,Offset(5f,5f),Size(14f,14f),CornerRadius(3f))
                "Down"->line(5,9,12,16,19,9)
                "Back"->line(19,12,4,12,11,5,4,12,11,19)
                "Check"->line(4,12,10,18,20,6)
                "Play"->drawPath(Path().apply{moveTo(6f,4f);lineTo(20f,12f);lineTo(6f,20f);close()},color)
                else->line(5,12,20,12,13,5,20,12,13,19)
            }
        }
    }
}
