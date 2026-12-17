package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class CameraStabilityTest {
    private val model = CameraStability()
    private fun frame(tick:Int, y:Float?=90f, wrist:Landmark?=null) =
        model.frame(tick*100L, y?.let { Landmark(100f,it) }, null,null,
            Landmark(20f,180f), Landmark(180f,180f), wrist,null)

    @Test fun cameraAloneStillDetectsSustainedChange(){
        repeat(15){assertNull(frame(it))}
        repeat(18){assertNull(frame(it+15,130f))}
        assertEquals("Check your posture",frame(33,130f)?.label)
        assertNull(frame(34,130f))
    }

    @Test fun tiltBetweenFramesRequiresNewBaseline(){
        repeat(20){frame(it)}
        model.acceleration(1900,0f,9.8f,0f)
        model.acceleration(1950,0f,8f,5.6f)
        assertNull(frame(20,130f))
        assertEquals("Steady the phone",model.status)
        repeat(8){assertNull(frame(21+it,130f))}
        frame(29,130f)
        assertEquals("Calibrating · 1/15",model.status)
        repeat(50){assertNull(frame(it+30,130f))}
        assertEquals("Posture on",model.status)
    }

    @Test fun yawResetsHeldGestureAndRestartsSettleTimer(){
        val wrist=Landmark(20f,75f)
        repeat(60){assertNull(frame(it,wrist=wrist))}
        model.rotation(6000,0f,.6f,0f)
        model.rotation(6800,0f,.5f,0f)
        assertNull(frame(76,wrist=wrist))
        assertEquals("Steady the phone",model.status)
        assertNull(frame(77,wrist=wrist))
        assertEquals("Calibrating · 1/15",model.status)
    }

    @Test fun unstableInitialPositionAndMissingLandmarksRestartCalibration(){
        repeat(12){frame(it)}
        frame(12,130f)
        assertEquals("Calibrating · 1/15",model.status)
        frame(13,null)
        frame(14)
        assertEquals("Calibrating · 1/15",model.status)
        repeat(20){frame(it+15)}
        frame(50)
        assertEquals("Calibrating · 1/15",model.status)
    }

    @Test fun lightAccelerometerNoiseDoesNotBlockFeedback(){
        repeat(20){
            model.acceleration(it*100L,if(it%2==0).1f else -.1f,9.8f,.02f)
            model.rotation(it*100L,.03f,0f,0f)
            assertNull(frame(it))
        }
        assertEquals("Posture on",model.status)
    }
}
