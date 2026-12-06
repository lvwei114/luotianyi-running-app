package com.luotianyi.running.nativeapp.domain
import org.junit.Assert.*
import org.junit.Test
class BeatSafetyGateTest {
    @Test fun missingDataCannotClearWarningAndRecoveryNeedsContinuousFreshReadings() {
        val g=BeatSafetyGate()
        assertEquals(1f,g.gain(0,true,null),0f)
        assertEquals(0f,g.gain(1000,true,95.0),0f)
        assertEquals(0f,g.gain(20000,true,null),0f)
        assertEquals(0f,g.gain(21000,true,80.0),0f)
        assertEquals(0f,g.gain(35000,true,80.0),0f)
        assertEquals(0f,g.gain(36000,true,null),0f)
        assertEquals(0f,g.gain(37000,true,80.0),0f)
        assertEquals(0f,g.gain(52000,true,80.0),0f)
        assertEquals(.5f,g.gain(52500,true,80.0),.001f)
        assertEquals(1f,g.gain(53000,true,80.0),0f)
        assertEquals(0f,g.gain(54000,true,95.0),0f)
        assertEquals(1f,g.gain(55000,false,null),0f)
    }
}
