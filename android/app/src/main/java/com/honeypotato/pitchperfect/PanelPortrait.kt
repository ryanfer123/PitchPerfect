package com.honeypotato.pitchperfect

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*

/** Five illustrated panel members, in the same navy and warm palette as Pip. */
@Composable
internal fun PanelPortrait(panel: Panel, active: Boolean, modifier: Modifier, speaking: Boolean=false) {
    val lift by animateFloatAsState(if (active) 1f else .88f, spring(.58f, 490f), label = "Panel lift")
    val mouth=if(speaking && android.animation.ValueAnimator.areAnimatorsEnabled())
        rememberInfiniteTransition(label="Interviewer").animateFloat(0f,1f,infiniteRepeatable(
            tween(155,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="Speech") else null
    Canvas(modifier) {
        val deep = Color(0xff18233d)
        val hair = when (panel) {
            Panel.Examiner -> Color(0xff506080)
            Panel.Client -> Color(0xff452d42)
            else -> deep
        }
        val skin = listOf(0xffda9059, 0xffb96540, 0xffeea971, 0xffc67b52, 0xffed9769)[panel.ordinal].let { Color(it) }
        val coat = listOf(0xff5585da, 0xffad8aff, 0xff4acfb5, 0xffff805e, 0xff75bcff)[panel.ordinal].let { Color(it) }
        val white = Color(0xfffff6de)
        fun disc(x: Int, y: Int, r: Int, color: Color) = drawCircle(color, r.toFloat(), Offset(x.toFloat(), y.toFloat()))
        fun block(x: Int, y: Int, w: Int, h: Int, radius: Int, color: Color) =
            drawRoundRect(color, Offset(x.toFloat(), y.toFloat()), Size(w.toFloat(), h.toFloat()), CornerRadius(radius.toFloat()))
        fun line(x: Int, y: Int, u: Int, v: Int, color: Color, weight: Float = 3f) =
            drawLine(color, Offset(x.toFloat(), y.toFloat()), Offset(u.toFloat(), v.toFloat()), weight, StrokeCap.Round)
        translate(center.x, center.y) {
            scale(size.minDimension / 100f * lift, pivot = Offset.Zero) {
                translate(-50f, -50f) {
                    if (panel == Panel.Recruiter) disc(64, 19, 16, hair)
                    if (panel == Panel.Client) block(15, 15, 70, 71, 28, hair)
                    block(12, 72, 76, 27, 14, coat)
                    block(40, 60, 20, 21, 8, skin)
                    if (panel == Panel.Examiner || panel == Panel.Recruiter) {
                        line(34, 75, 50, 88, white, 8f)
                        line(66, 75, 50, 88, white, 8f)
                        line(50, 86, 50, 98, deep, 6f)
                    } else if (panel == Panel.Judge) {
                        line(37, 82, 34, 94, white)
                        line(63, 82, 66, 94, white)
                    } else if (panel == Panel.Client) line(23, 77, 65, 96, gold, 7f)
                    else line(18, 90, 82, 90, white, 6f)
                    block(19, 9, 62, 56, 26, hair)
                    disc(22, 51, 7, skin)
                    disc(78, 51, 7, skin)
                    block(24, 23, 52, 52, 23, skin)
                    when (panel) {
                        Panel.Examiner -> {
                            block(20, 12, 24, 23, 12, hair)
                            block(28, 8, 44, 15, 8, Color(0xffbecad7))
                            block(38, 59, 24, 7, 4, deep)
                        }
                        Panel.Recruiter, Panel.Client -> {
                            rotate(-26f, Offset(36f, 24f)) { block(16, 14, 44, 20, 10, hair) }
                            rotate(34f, Offset(64f, 24f)) { block(49, 14, 35, 20, 10, hair) }
                            disc(21, 58, 4, gold)
                            disc(79, 58, 4, gold)
                            if (panel == Panel.Client) disc(50, 40, 3, Color(0xffb32740))
                        }
                        Panel.Judge -> {
                            block(17, 7, 64, 26, 14, coat)
                            block(12, 23, 70, 12, 6, deep)
                            block(18, 24, 60, 5, 3, Color(0xffacf8da))
                            disc(50, 16, 5, white)
                        }
                        Panel.Debater -> {
                            for ((x, y) in listOf(24 to 24, 36 to 16, 51 to 19, 65 to 15, 76 to 27)) disc(x,y,12,hair)
                            block(14, 34, 10, 24, 5, coat)
                            block(76, 34, 10, 24, 5, coat)
                            line(80, 54, 68, 68, deep)
                            block(60, 64, 12, 7, 4, deep)
                        }
                    }
                    for (x in listOf(38, 62)) {
                        if (panel == Panel.Examiner || panel == Panel.Recruiter) {
                            disc(x, 49, 12, deep)
                            disc(x, 49, 9, white)
                        }
                        block(x-3, 45, 6, 9, 3, deep)
                    }
                    if(mouth!=null){
                        drawOval(deep,Offset(43f,57f),Size(14f,3f+mouth.value*6))
                    } else if (panel != Panel.Examiner) drawArc(deep, 16f, 148f, false,
                        Offset(42f, 55f), Size(16f, 10f), style = Stroke(3f, cap = StrokeCap.Round))
                }
            }
        }
    }
}
