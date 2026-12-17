package com.honeypotato.pitchperfect

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

/** Small illustrations share Pip's navy shadows, warm whites and rounded silhouettes. */
@Composable internal fun Sticker(name:String,modifier:Modifier,active:Boolean=true){
    val pop by animateFloatAsState(if(active)1f else .89f,spring(.49f,380f),label="illustration lift")
    Canvas(modifier){
        val navy=Color(0xff192b49)
        val blue=Color(0xff4775e7)
        val sky=Color(0xff93d9ff)
        val ice=Color(0xffe4f1ff)
        val rust=Color(0xffb94431)
        val coral=Color(0xffff8058)
        val mint=Color(0xff53d6ae)
        val green=Color(0xff178a79)
        val ochre=Color(0xffd2871a)
        val plum=Color(0xff7146c7)
        val lilac=Color(0xffa77bff)
        fun box(c:Color,x:Int,y:Int,w:Int,h:Int,r:Int)=drawRoundRect(c,Offset(x.toFloat(),y.toFloat()),
            Size(w.toFloat(),h.toFloat()),CornerRadius(r.toFloat()))
        fun circle(c:Color,x:Int,y:Int,r:Int)=drawCircle(c,r.toFloat(),Offset(x.toFloat(),y.toFloat()))
        fun poly(c:Color,vararg xy:Int){
            val path=Path().apply{
                moveTo(xy[0].toFloat(),xy[1].toFloat())
                for(i in 2 until xy.size step 2)lineTo(xy[i].toFloat(),xy[i+1].toFloat())
                close()
            }
            drawPath(path,c)
        }
        fun stroke(c:Color,x:Int,y:Int,toX:Int,toY:Int,width:Float)=
            drawLine(c,Offset(x.toFloat(),y.toFloat()),Offset(toX.toFloat(),toY.toFloat()),width,StrokeCap.Round)
        fun star(x:Int,y:Int,r:Int)=poly(gold,x,y-r,x+3,y-3,x+r,y,x+3,y+3,x,y+r,x-3,y+3,x-r,y,x-3,y-3)
        translate(center.x,center.y){
            val scale=size.minDimension/100f*pop
            scale(scale,scale,Offset.Zero){
                translate(-50f,-50f){
                    drawOval(navy.copy(alpha=.14f),Offset(15f,82f),Size(70f,10f))
                    rotate(if(active)-4f else 5f,Offset(50f,50f)){
                        when(name){
                            "Viva" -> {
                                box(blue,22,43,56,35,12)
                                box(navy,22,41,56,25,9)
                                poly(navy,2,36,50,13,98,36,98,44,51,67,2,44)
                                poly(Color(0xff384b81),2,36,50,13,98,36,50,58)
                                poly(blue,2,36,50,13,64,20,18,43)
                                stroke(gold,50,35,84,48,5f)
                                stroke(gold,84,48,84,70,5f)
                                circle(gold,50,35,6)
                                box(ochre,78,67,13,18,5);box(gold,78,64,13,17,5)
                            }
                            "Interview" -> {
                                box(navy,31,11,38,29,9);box(ice,38,18,24,14,5)
                                box(rust,10,30,80,56,12);box(coral,10,27,80,53,11)
                                box(rust,10,34,80,25,9);box(Color(0xffffa56a),10,26,80,26,9)
                                box(cream,43,44,14,19,4);box(ochre,46,51,8,6,2)
                                box(cream,18,31,19,4,2)
                                box(rust,69,3,24,28,5);box(ice,68,1,24,26,5)
                                circle(blue,80,10,5);box(blue,73,16,14,6,3)
                            }
                            "Pitch" -> {
                                circle(ochre,50,40,31);circle(navy,50,37,31)
                                circle(mint,50,36,25)
                                poly(mint,29,49,71,49,61,71,39,71)
                                stroke(cream,38,38,49,51,5f);stroke(cream,61,38,49,51,5f)
                                stroke(cream,49,51,49,69,5f)
                                box(navy,35,65,29,20,6);box(navy,42,78,15,14,5)
                                box(sky,36,70,26,5,2);box(cream,31,22,12,6,3)
                                stroke(ochre,6,26,12,29,6f);stroke(ochre,87,29,94,25,6f)
                                stroke(ochre,7,54,14,51,6f);stroke(ochre,87,52,94,55,6f)
                            }
                            "panel" -> {
                                box(green,33,30,61,47,16);poly(green,65,74,86,91,86,70)
                                box(mint,32,26,61,47,16);poly(mint,65,68,85,84,85,66)
                                box(navy,7,14,66,49,17);poly(navy,15,55,15,78,40,56)
                                box(blue,7,8,66,49,17);poly(blue,15,47,15,70,40,50)
                                for(x in listOf(24,40,56))circle(cream,x,33,5)
                                star(85,13,10)
                            }
                            "prompter" -> {
                                box(navy,43,64,14,20,4);box(navy,26,80,48,7,3)
                                box(plum,6,17,88,56,13);box(lilac,6,12,88,56,13)
                                box(navy,12,18,76,44,8)
                                box(ice,23,27,49,5,2);box(gold,30,38,47,6,3)
                                box(ice,23,50,35,5,2);poly(gold,18,34,26,41,18,48)
                                star(84,15,10)
                            }
                            "words" -> {
                                val path=Path().apply{
                                    moveTo(7f,66f);lineTo(14f,34f)
                                    cubicTo(18f,12f,36f,14f,46f,20f)
                                    lineTo(56f,20f);cubicTo(70f,10f,84f,18f,87f,34f)
                                    lineTo(94f,65f);cubicTo(99f,84f,80f,90f,70f,75f)
                                    lineTo(61f,62f);lineTo(39f,62f);lineTo(30f,75f)
                                    cubicTo(20f,89f,2f,84f,7f,66f);close()
                                }
                                translate(0f,6f){drawPath(path,rust)};drawPath(path,coral)
                                box(navy,18,38,26,8,3);box(navy,27,29,8,26,3)
                                circle(navy,65,45,8);circle(gold,65,43,6)
                                circle(navy,79,36,8);circle(cream,79,34,6)
                                box(rust,45,23,11,5,2)
                            }
                            "review" -> {
                                rotate(10f,Offset(47f,51f)){
                                    box(plum,13,11,66,77,13)
                                    box(lilac,13,7,66,76,13)
                                    box(ice,20,14,52,62,8)
                                    box(navy,33,5,27,15,6)
                                    box(sky,40,9,13,4,2)
                                    for((i,h) in listOf(4,9,14,7,3).withIndex()){
                                        stroke(blue,30+i*8,41-h,30+i*8,41+h,5f)
                                    }
                                    box(navy,28,61,24,5,2)
                                }
                                circle(green,72,70,21);circle(mint,72,66,21)
                                stroke(navy,62,66,69,73,6f);stroke(navy,69,73,82,59,6f)
                                star(88,21,10)
                            }
                            "level" -> {
                                box(navy,21,6,56,85,13);box(blue,21,2,56,84,13)
                                box(navy,27,8,44,72,8);circle(sky,49,16,3)
                                box(green,6,36,86,22,9);box(mint,6,32,86,22,9)
                                circle(cream,49,43,8)
                                for(x in listOf(36,62))stroke(navy,x,37,x,49,3f)
                                box(ice,41,72,16,3,1);star(82,14,10)
                            }
                            "trophy" -> {
                                for(x in listOf(6,58)){
                                    drawRoundRect(ochre,Offset(x.toFloat(),25f),Size(36f,29f),CornerRadius(12f),style=Stroke(7f))
                                }
                                box(ochre,44,53,12,25,3)
                                box(navy,25,75,50,15,5);box(gold,37,79,26,6,2)
                                box(ochre,22,14,56,52,25);box(gold,22,9,56,51,24)
                                box(gold,21,11,58,20,5);box(cream,27,14,40,4,2)
                                poly(ochre,50,22,55,32,66,33,58,41,60,52,50,47,40,52,42,41,34,33,45,32)
                            }
                            else -> {
                                rotate(-14f,Offset(47f,52f)){
                                    box(green,15,14,54,69,10);box(mint,15,10,54,68,10)
                                }
                                rotate(10f,Offset(60f,51f)){
                                    box(ochre,33,17,54,72,10);box(gold,33,12,54,72,10)
                                    stroke(navy,46,64,60,30,7f);stroke(navy,74,64,60,30,7f)
                                    stroke(navy,50,53,69,53,6f)
                                }
                                star(12,18,10)
                            }
                        }
                    }
                }
            }
        }
    }
}
