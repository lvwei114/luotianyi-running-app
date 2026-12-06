package com.luotianyi.running.nativeapp.domain

import com.luotianyi.running.nativeapp.data.AppSettings
import org.junit.Assert.*
import org.junit.Test

class GoalTimelineTest {
    @Test fun thirtyMinutesMeansThirtyMinutesOfMainPlusPreparation() {
        val m=WorkoutMachine();m.prepare(RunMode.TIMED,AppSettings(timedMinutes=30),0);m.start(1000)
        m.gps(500.0,true);m.tick(301000,null)
        assertEquals(WorkoutSection.MAIN,m.state.goal!!.section);assertEquals(0L,m.state.goal!!.mainMs)
        m.gps(5500.0,true);m.tick(2101000,null)
        assertEquals(WorkoutSection.COOLDOWN,m.state.goal!!.section)
        assertEquals(1800000L,m.state.goal!!.mainMs);assertTrue(m.state.goal!!.completed)
        m.gps(5800.0,true);m.tick(2401000,null)
        assertEquals(RunPhase.FINISHED,m.state.phase);assertEquals(2400000L,m.state.elapsedMs)
        assertEquals(5000.0,m.state.goal!!.mainMeters,.0001)
        assertEquals(300.0,m.state.goal!!.cooldownMeters,.0001)
    }
    @Test fun distanceDoesNotCountWarmupAndNeverEndsBasedOnEta() {
        val g=GoalTimeline(0,1000.0,60000,60000)
        g.advance(60000,500.0,true)
        assertEquals(0.0,g.progress.mainMeters,0.0)
        for(i in 1..9)g.advance(60000+i*10000L,500+i*100.0,true)
        assertNotNull(g.progress.etaMs);assertEquals(WorkoutSection.MAIN,g.progress.section)
        g.advance(160000,1500.0,true)
        assertEquals(WorkoutSection.COOLDOWN,g.progress.section);assertTrue(g.progress.completed)
        assertEquals(1000.0,g.progress.mainMeters,0.0)
        g.advance(220000,1600.0,true)
        assertEquals(WorkoutSection.DONE,g.progress.section)
        assertEquals(100.0,g.progress.cooldownMeters,0.0)
    }
    @Test fun pausedTimeIsExcludedFromEverySection() {
        val m=WorkoutMachine();m.prepare(RunMode.TIMED,AppSettings(timedMinutes=5,warmupMinutes=1,cooldownMinutes=1),0);m.start(1000)
        m.pause(31000);m.tick(900000,null);assertEquals(30000L,m.state.elapsedMs)
        m.resume(900000);m.tick(930000,null);assertEquals(WorkoutSection.MAIN,m.state.goal!!.section)
        m.pause(940000);m.resume(2000000);m.tick(2290000,null)
        assertEquals(WorkoutSection.COOLDOWN,m.state.goal!!.section);assertEquals(300000L,m.state.goal!!.mainMs)
        m.pause(2300000);m.resume(3000000);m.tick(3050000,null)
        assertEquals(RunPhase.FINISHED,m.state.phase);assertEquals(420000L,m.state.elapsedMs)
    }
    @Test fun skipWarmupWhilePausedPreservesMainTargetAndRecordsActualWarmup() {
        val m=WorkoutMachine();m.prepare(RunMode.DISTANCE,AppSettings(distanceKm=1.0),0);m.start(1000)
        m.gps(100.0,true);m.pause(61000);m.skipWarmup(500000)
        assertEquals(RunPhase.PAUSED,m.state.phase);assertEquals(WorkoutSection.MAIN,m.state.goal!!.section)
        assertEquals(60000L,m.state.goal!!.warmupMs);assertEquals(0.0,m.state.goal!!.mainMeters,0.0)
        m.resume(500000);m.gps(1099.0,true);m.tick(600000,null)
        assertFalse(m.state.goal!!.completed)
        m.gps(1100.0,true);m.tick(601000,null);assertTrue(m.state.goal!!.completed)
    }
    @Test fun zeroPreparationAndLargeTimeJumpAreHandledAndGoalIsLocked() {
        val m=WorkoutMachine();m.prepare(RunMode.TIMED,AppSettings(timedMinutes=5,warmupMinutes=0,cooldownMinutes=0),0);m.start(1000)
        m.updateSettings(AppSettings(timedMinutes=60));m.changeMode(RunMode.DISTANCE)
        m.tick(900000,null)
        assertEquals(RunPhase.FINISHED,m.state.phase);assertEquals(300000L,m.state.elapsedMs)
        assertEquals(300000L,m.state.goal!!.mainMs);assertEquals(RunMode.TIMED,m.state.mode)
    }
    @Test fun missingGpsClearsEtaAndNeverAddsDistanceAndEarlyFinishIsNotSuccess() {
        val m=WorkoutMachine();m.prepare(RunMode.DISTANCE,AppSettings(distanceKm=1.0,warmupMinutes=0),0);m.start(1000)
        for(i in 1..10){m.gps(i*20.0,true);m.tick(1000+i*10000L,null)}
        assertNotNull(m.state.goal!!.etaMs)
        m.gps(200.0,false);m.tick(200000,null)
        assertNull(m.state.goal!!.etaMs);assertEquals(200.0,m.state.goal!!.mainMeters,0.0)
        m.finish(201000);assertFalse(m.state.goal!!.completed);assertEquals(RunPhase.FINISHED,m.state.phase)
    }
    @Test fun goalStagesNeverRequestSprintTempo() {
        val m=WorkoutMachine();m.prepare(RunMode.TIMED,AppSettings(timedMinutes=5,warmupMinutes=0,cooldownMinutes=0),0);m.start(1000)
        m.tick(250000,null);assertEquals("后程跑",m.state.stageName);assertEquals(170,m.state.targetBpm)
    }
}
