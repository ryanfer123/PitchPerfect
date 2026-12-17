package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class CameraCoachTest {
    @Test fun rejectOffscreenOrUncertainLandmarks(){
        assertNull(visiblePoint(-1f,20f,.99f,360,480))
        assertNull(visiblePoint(15f,480f,.99f,360,480))
        assertNull(visiblePoint(8f,7f,.6f,360,480))
        assertNull(visiblePoint(Float.NaN,7f,.99f,360,480))
        assertEquals(Landmark(20f,379f),visiblePoint(20f,379f,.98f,360,480))
    }

    @Test fun framingProgressReflectsCalibrationAndDropsOnMovement(){
        val camera=CameraStability()
        fun observe(time:Long){
            camera.frame(time,Landmark(90f,90f),null,null,Landmark(20f,180f),
                Landmark(160f,180f),null,null)
        }
        assertNull(frameProgress(camera.status))
        repeat(15){
            observe(it*100L)
            assertEquals((it+1)/15f,frameProgress(camera.status)!!,.0001f)
        }
        observe(1500)
        assertEquals(1f,frameProgress(camera.status)!!,0f)
        camera.rotation(1510,.8f,0f,0f)
        observe(1600)
        assertNull(frameProgress(camera.status))
        assertNull(frameProgress("Pose unavailable"))
    }

    @Test fun reviewUsesCameraCuesOnlyAndRetainsTimestamps(){
        val sample=Report("Interview",200,35,listOf(
            Moment(15,"Long pause",""),
            Moment(80,"Face the camera",""),
            Moment(95,"Check your posture",""),
            Moment(102,"Possible filler · like",""),
            Moment(180,"Hand held high","")
        ),true)
        assertEquals(listOf(80,95,180),sample.cameraMoments().map{it.at})
        assertTrue(sample.copy(events=emptyList()).cameraMoments().isEmpty())
    }
}
