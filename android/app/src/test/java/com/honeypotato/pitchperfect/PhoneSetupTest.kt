package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class PhoneSetupTest {
    @Test fun checksBothAxes(){
        assertTrue(standAngle(0f,9.81f,0f,0)!!.ready)
        assertTrue(standAngle(0f,0f,9.81f,0)!!.flat)
        assertFalse(standAngle(3f,9.3f,0f,0)!!.ready)
        assertFalse(standAngle(0f,9f,4f,0)!!.ready)
        assertFalse(standAngle(0f,-9.81f,0f,0)!!.ready)
        assertNull(standAngle(0f,0f,0f,0))
        assertNull(standAngle(Float.NaN,9f,0f,0))
    }
    @Test fun displayRotationRespected(){
        assertTrue(standAngle(9.81f,0f,0f,1)!!.ready)
        assertTrue(standAngle(0f,-9.81f,0f,2)!!.ready)
        assertTrue(standAngle(-9.81f,0f,0f,3)!!.ready)
    }
}
