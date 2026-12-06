package com.luotianyi.running.nativeapp.domain

import org.junit.Assert.*
import org.junit.Test

class CadenceCollectorTest {
    @Test fun onlyMainWindowsContributeAndPausesNeverAddTime() {
        val c=CadenceCollector();var time=0L;var steps=0L
        fun run(seconds:Int,main:Boolean,available:Boolean=true) {
            c.observe(time,steps,main,available)
            repeat(seconds*4) {time+=250;steps+=1;c.observe(time,steps,main,available)}
        }
        run(60,false);run(60,true)
        assertEquals(0L,c.record(false).millis) // 240 spm is rejected.
        c.reset();time=0;steps=0
        c.observe(0,0,true,true)
        for(t in 250L..60_000L step 250) {steps=t*180/60_000;c.observe(t,steps,true,true)}
        val before=c.record(false)
        assertEquals(180L,before.steps);assertEquals(60_000L,before.millis)
        c.observe(60_000,steps,false,true) // Pause leaves workout time frozen.
        c.observe(60_000,steps,true,true)
        for(t in 60_250L..90_000L step 250)c.observe(t,t*180/60_000,true,true)
        c.observe(90_000,270,false,true) // Cooldown is excluded.
        c.observe(150_000,400,false,true)
        val measured=c.record(false)
        assertEquals(270L,measured.steps);assertEquals(90_000L,measured.millis)
    }
    @Test fun MissingSensorLongCallbackGapsAndStoppedWindowsAreDiscarded() {
        val c=CadenceCollector()
        for(t in 0L..30_000L step 250)c.observe(t,t*180/60_000,true,false)
        assertEquals(0L,c.record(false).millis)
        c.reset();c.observe(0,0,true,true);c.observe(30_000,90,true,true)
        assertEquals(0L,c.record(false).millis)
        c.reset()
        for(t in 0L..30_000L step 250)c.observe(t,if(t<15_000)t*180/60_000 else 45,true,true)
        assertEquals(0L,c.record(false).millis)
    }
    @Test fun isolatedCadenceOutlierIsRemovedAndBoostFlagIsPreserved() {
        val c=CadenceCollector();var steps=0L;var time=0L
        c.observe(0,0,true,true)
        for(rate in listOf(180,180,180,180,180,100))for(i in 1..120) {
            val next=steps+(i.toLong()*rate/240)
            c.observe(time+i*250,next,true,true)
            if(i==120){steps=next;time+=30_000}
        }
        val r=c.record(true)
        assertEquals(450L,r.steps);assertEquals(150_000L,r.millis);assertTrue(r.boosted)
    }
}
