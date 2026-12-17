package com.honeypotato.pitchperfect

import android.animation.ValueAnimator
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.*
import kotlin.math.*

internal enum class PipMood { Ready, Listening, Talking, Thinking }

@Composable internal fun PipStage(
    mode:Int,modifier:Modifier,mood:PipMood=PipMood.Ready,level:Float=0f,wide:Boolean=false,ask:(()->Unit)?=null
){
    val tint by animateColorAsState(when {
        mood==PipMood.Listening -> leaf
        mood==PipMood.Thinking -> Color(0xffb39afb)
        mood==PipMood.Talking -> gold
        mode==1 -> orange
        mode==2 -> Color(0xff51cba7)
        else -> gold
    },tween(150),label="Pip mood")
    val motion=ValueAnimator.areAnimatorsEnabled()
    val clock=if(motion && mood!=PipMood.Ready)rememberInfiniteTransition(label="Pip voice").animateFloat(
        0f,6.283185f,infiniteRepeatable(tween(1550,easing=LinearEasing)),label="Sound marks"
    ) else null
    val amplitude=animateFloatAsState(level.coerceIn(0f,1f),tween(110),label="Mic level")
    Box(modifier,contentAlignment=Alignment.Center){
        Canvas(Modifier.fillMaxSize()){
            val d=size.minDimension
            val c=center
            val radius=d*.414f
            drawCircle(tint.copy(alpha=if(night).14f else .24f),radius)
            drawCircle(tint.copy(alpha=.22f),radius+d*.034f,style=Stroke(1.25.dp.toPx()))
            fun spark(x:Float,y:Float,r:Float){
                val f=Offset(x,y)
                val h=Offset(0f,r*1.22f)
                val w=Offset(r,0f)
                drawPath(Path().apply{
                    moveTo(x,y-h.y)
                    for(pt in listOf(f+w,f+h,f-w,f-h))quadraticTo(x,y,pt.x,pt.y)
                },if(night)tint else Color(0xffcf8700))
            }
            spark(c.x-d*.366f,c.y-d*.265f,d*.055f)
            spark(c.x+d*.315f,c.y-d*.36f,d*.042f)
            drawCircle(tint,d*.02f,Offset(c.x+d*.411f,c.y+d*.23f))
            if(wide){
                val t=clock?.value ?: 0f
                val count=((size.width*.5f-d*.54f)/8.dp.toPx()).toInt().coerceIn(0,13)
                for(side in listOf(-1,1))for(i in 0 until count){
                    val x=c.x+side*(d*.54f+i*8.dp.toPx())
                    val falloff=1f-i.toFloat()/count
                    val pulse=when(mood){
                        PipMood.Ready->.1f
                        PipMood.Talking->.8f
                        PipMood.Thinking->.34f
                        PipMood.Listening->amplitude.value
                    }
                    val height=(.5f+.5f*cos(i*1.7f+t*2))*(4f+13f*pulse)
                    val half=(2f+height*falloff).dp.toPx()
                    drawLine(if(night)tint.copy(alpha=.24f+.72f*falloff) else charcoal.copy(alpha=.23f+.53f*falloff),
                        Offset(x,c.y-half),Offset(x,c.y+half),4.dp.toPx(),StrokeCap.Round)
                }
            }
        }
        Penguin(Modifier.fillMaxHeight(.95f).aspectRatio(1.08f).arrive(mode,vertical=5,duration=280,startScale=.94f),
            look=if(!wide)practiceLook(mode) else when(mood){
                PipMood.Listening->PipLook.Listening
                PipMood.Thinking->PipLook.Thinking
                else->PipLook.Voice
            },mode=mode,interactive=ask!=null,ask=ask,talking=mood==PipMood.Talking)
    }
}
