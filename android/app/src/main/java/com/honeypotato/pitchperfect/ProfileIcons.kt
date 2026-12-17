package com.honeypotato.pitchperfect

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import org.json.JSONObject

internal enum class Portrait(val label:String,val sky:Color,val fur:Color){
    Pip("Pip",Color(0xffffdf73),charcoal),
    Tiger("Tiger", Color(0xffbee9e3),Color(0xffffa031)),
    Frog("Frog", Color(0xfff9d4eb),Color(0xff70d399)),
    Panda("Panda", Color(0xffb1c6ff),cream),
    Fox("Fox", Color(0xffffe7a1),Color(0xffff7040)),
    Cat("Cat", Color(0xff9edff2),Color(0xff6366aa)),
    Owl("Owl", Color(0xffffc798),Color(0xff8752bc)),
    Bear("Bear", Color(0xffc3ecc1),Color(0xffbf7746))
}

internal data class SpeakerProfile(val name:String="",val icon:Portrait=Portrait.Pip){
    val valid get()=name==name.trim() && name.codePointCount(0,name.length)<=32 &&
        name.none{it.isISOControl() || it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069'}
    fun metadata()=JSONObject().put("pitch_name",name).put("pitch_icon",icon.name)
}

internal fun JSONObject.speakerProfile(field:String="profile"):SpeakerProfile {
    val data=optJSONObject(field) ?: return SpeakerProfile()
    val icon=Portrait.entries.firstOrNull{it.name==data.optString("pitch_icon")} ?: Portrait.Pip
    val name=(data.opt("pitch_name") as? String).orEmpty().trim()
    return SpeakerProfile(name,icon).takeIf{it.valid} ?: SpeakerProfile(icon=icon)
}

// A common 100-unit portrait grid keeps the eyes aligned as the picker changes.
@Composable internal fun ProfileIcon(icon:Portrait,modifier:Modifier) {
    Box(modifier.clip(CircleShape).background(icon.sky),contentAlignment=Alignment.Center) {
        if(icon==Portrait.Pip) {
            Penguin(Modifier.fillMaxSize(.96f),mode=2)
            return@Box
        }
        Canvas(Modifier.fillMaxSize()){
            val navy=Color(0xff19233d)
            val blush=Color(0xffff9580)
            val fur=icon.fur
            fun oval(c:Color,x:Float,y:Float,w:Float,h:Float)=drawOval(c,Offset(x-w,y-h),Size(2*w,2*h))
            fun line(x:Float,y:Float,u:Float,v:Float,r:Float,c:Color=navy)=
                drawLine(c,Offset(x,y),Offset(u,v),r,StrokeCap.Round)
            fun shape(c:Color,path:Path.()->Unit)=drawPath(Path().apply(path),c)
            fun mirrored(body:DrawScope.()->Unit){
                body()
                scale(-1f,1f,Offset(50f,50f)){body()}
            }
            scale(size.width/100f,size.height/100f,Offset.Zero){
                val pointed=icon==Portrait.Cat || icon==Portrait.Fox || icon==Portrait.Owl
                val frog=icon==Portrait.Frog
                val owl=icon==Portrait.Owl
                val panda=icon==Portrait.Panda
                mirrored{
                    when {
                        pointed->{
                            shape(fur){moveTo(14f,51f);quadraticTo(10f,4f,22f,12f);lineTo(49f,34f);close()}
                            shape(blush){moveTo(21f,39f);lineTo(20f,21f);lineTo(35f,33f);close()}
                        }
                        frog->oval(fur,30f,38f,20f,21f)
                        else->{
                            oval(if(panda)navy else fur,24f,31f,15f,15f)
                            oval(if(panda)Color(0xff475174) else blush,24f,31f,8f,8f)
                        }
                    }
                }
                oval(fur,50f,94f,30f,23f)
                oval(cream,50f,103f,20f,20f)
                oval(fur,50f,56f,41f,if(frog)27f else 34f)
                if(icon==Portrait.Tiger){
                    line(50f,24f,50f,34f,6f)
                    mirrored{line(34f,27f,37f,33f,5f);line(12f,55f,19f,57f,5f)}
                }
                if(icon==Portrait.Fox || icon==Portrait.Tiger || icon==Portrait.Bear)
                    oval(cream,50f,73f,if(icon==Portrait.Fox)31f else 20f,15f)
                mirrored{
                    val y=if(frog)39f else 53f
                    if(owl || frog)oval(cream,31f,y,if(owl)19f else 14f,if(owl)20f else 15f)
                    if(panda)rotate(26f,Offset(32f,54f)){oval(navy,32f,54f,12f,15f)}
                    oval(if(panda)cream else navy,32f,y,if(owl)10f else 6f,if(owl)12f else 8f)
                    oval(if(panda)navy else cream,34f,y-3f,2.4f,2.7f)
                    oval(blush,22f,if(frog)58f else 68f,6f,3.5f)
                    if(icon==Portrait.Cat) {
                        line(21f,65f,8f,63f,2f,cream)
                        line(21f,70f,10f,73f,2f,cream)
                    }
                }
                if(frog){
                    drawArc(navy,12f,156f,false,Offset(34f,48f),Size(32f,22f),style=Stroke(3.5f,cap=StrokeCap.Round))
                }else{
                    shape(if(owl)gold else if(icon==Portrait.Cat)blush else navy){
                        moveTo(43f,64f);quadraticTo(50f,60f,57f,64f)
                        quadraticTo(50f,if(owl)84f else 76f,43f,64f)
                    }
                    if(!owl)mirrored{
                        drawArc(navy,0f,160f,false,Offset(39f,64f),Size(11f,11f),style=Stroke(2.5f,cap=StrokeCap.Round))
                    }
                }
            }
        }
    }
}
