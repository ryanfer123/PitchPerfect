package com.honeypotato.pitchperfect

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*

// Draw in Pip's 192 x 168 coordinate space, so the props move with the head and wings.
internal enum class PipLook { Classic, Reader, Interview, Presenter, Voice, Listening, Coach, Winner, Greeting, Guide, Thinking }
internal fun practiceLook(mode:Int)=when(mode){1->PipLook.Interview;2->PipLook.Presenter;else->PipLook.Reader}

internal fun DrawScope.pipDetail(look:PipLook,breathe:Float){
    val navy=Color(0xff101b33)
    val coral=Color(0xfffa5947)
    val sun=Color(0xffffd027)
    val sea=Color(0xff31cfab)
    val white=Color(0xfffff9ed)
    fun fill(c:Color,block:Path.()->Unit)=drawPath(Path().apply(block),c)
    fun line(c:Color,x:Float,y:Float,a:Float,b:Float,w:Float)=drawLine(c,Offset(x,y),Offset(a,b),w,StrokeCap.Round)
    fun dot(c:Color,x:Float,y:Float,r:Float)=drawCircle(c,r,Offset(x,y))
    when(look){
        PipLook.Reader,PipLook.Thinking->{
            val rim=Color(0xff38578b)
            line(rim,82f,70f,93f,70f,4f)
            for(x in listOf(65f,110f)){
                drawCircle(rim,19f,Offset(x,72f),style=Stroke(4f))
                drawArc(white,204f,45f,false,Offset(x-16f,56f),Size(32f,32f),style=Stroke(2.5f,cap=StrokeCap.Round))
            }
            if(look==PipLook.Reader){
                translate(0f,1.6f*breathe){
                    fill(Color(0xff14776e)){
                        moveTo(39f,108f);quadraticTo(67f,106f,88f,118f);quadraticTo(111f,105f,138f,108f)
                        lineTo(133f,146f);lineTo(88f,156f);lineTo(45f,146f);close()
                    }
                    fill(Color(0xffffe4a4)){
                        moveTo(43f,103f);quadraticTo(66f,101f,88f,115f);quadraticTo(108f,101f,134f,103f)
                        lineTo(131f,117f);lineTo(88f,125f);lineTo(45f,117f);close()
                    }
                    fill(sea){
                        moveTo(39f,108f);quadraticTo(68f,107f,88f,120f)
                        lineTo(88f,152f);quadraticTo(64f,141f,45f,142f);close()
                    }
                    fill(Color(0xff1cac99)){
                        moveTo(138f,108f);quadraticTo(108f,108f,88f,120f)
                        lineTo(88f,152f);quadraticTo(113f,141f,133f,142f);close()
                    }
                    line(white,60f,121f,76f,125f,3f)
                    line(white,61f,127f,72f,130f,3f)
                    fill(coral){moveTo(114f,106f);lineTo(121f,105f);lineTo(120f,123f);lineTo(116f,120f);lineTo(113f,124f);close()}
                    for(side in listOf(-1,1)){
                        val x=88f+side*47f
                        rotate(side*32f,Offset(x,131f)){drawOval(navy,Offset(x-10f,119f),Size(20f,25f))}
                    }
                }
            }
        }
        PipLook.Interview->{
            fill(Color(0xff3c68b2)){
                moveTo(42f,100f);lineTo(62f,106f);lineTo(88f,145f);lineTo(117f,105f)
                lineTo(143f,96f);quadraticTo(152f,150f,90f,152f);quadraticTo(36f,150f,42f,100f);close()
            }
            fill(coral){moveTo(79f,114f);lineTo(96f,114f);lineTo(92f,122f);lineTo(95f,136f);lineTo(88f,146f);lineTo(81f,136f);lineTo(84f,122f);close()}
            for(side in listOf(-1,1)){
                scale(side.toFloat(),1f,Offset(88f,120f)){
                    fill(Color(0xff779ff5)){
                        moveTo(116f,104f);lineTo(124f,117f);lineTo(114f,119f)
                        lineTo(119f,125f);lineTo(88f,147f);close()
                    }
                }
            }
            dot(sun,128f,127f,4f)
        }
        PipLook.Presenter->rotate(-22f+breathe*2f,Offset(49f,126f)){
            line(navy,49f,97f,49f,151f,15f)
            line(Color(0xff8193bf),49f,103f,49f,146f,9f)
            dot(navy,49f,90f,18f)
            dot(Color(0xff8b9bc3),49f,88f,14f)
            for(row in -1..1)for(col in -1..1)dot(navy,49f+col*6f,88f+row*6f,1.65f)
            line(sun,39f,104f,59f,104f,5f)
        }
        PipLook.Voice,PipLook.Listening->{
            val boom=Path().apply{moveTo(150f,91f);quadraticTo(147f,121f,111f,111f)}
            drawPath(boom,navy,style=Stroke(6f,cap=StrokeCap.Round))
            drawRoundRect(navy,Offset(100f,103f),Size(22f,15f),CornerRadius(8f))
            dot(sea,107f,110f,3f)
            if(look==PipLook.Listening){
                for(i in 0..1)drawArc(sun,-48f,96f,false,Offset(127f-i*8,55f-i*8),Size(48f+i*16,48f+i*16),style=Stroke(4f,cap=StrokeCap.Round))
            }
        }
        PipLook.Coach->{
            fill(coral){
                moveTo(38f,45f);quadraticTo(92f,10f,148f,44f);lineTo(151f,58f)
                quadraticTo(96f,30f,35f,59f);close()
            }
            drawPath(Path().apply{moveTo(39f,52f);quadraticTo(92f,21f,147f,51f)},white,style=Stroke(3f))
            line(navy,64f,107f,88f,131f,3f);line(navy,112f,107f,88f,131f,3f)
            dot(Color(0xffd47c0d),88f,134f,12f);dot(sun,88f,132f,11f);dot(navy,88f,132f,4f)
        }
        PipLook.Winner->{
            fill(sun){moveTo(57f,6f);lineTo(77f,20f);lineTo(92f,0f);lineTo(106f,20f);lineTo(127f,6f);lineTo(119f,37f);lineTo(65f,37f);close()}
            line(Color(0xffff9426),67f,36f,117f,36f,6f);dot(coral,92f,24f,6f)
        }
        PipLook.Guide->{
            fill(sun){moveTo(29f,53f);quadraticTo(53f,-10f,115f,18f);quadraticTo(138f,26f,147f,56f);quadraticTo(91f,33f,29f,53f);close()}
            fill(Color(0xffff9e0d)){moveTo(142f,54f);quadraticTo(57f,29f,11f,57f);quadraticTo(8f,70f,47f,59f);quadraticTo(80f,43f,142f,54f);close()}
            dot(navy,84f,31f,6f)
        }
        else->Unit
    }
}
