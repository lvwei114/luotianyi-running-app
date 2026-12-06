package com.luotianyi.running.nativeapp.domain
import com.luotianyi.running.nativeapp.data.AppSettings
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class WorkoutMachineTest {
    @Test fun boostedMaximumFreezesAcrossSettingsChangesAndKeepsTheOriginalCurve() {
        for(mode in listOf(RunMode.TIMED,RunMode.DISTANCE,RunMode.FOLLOW,RunMode.GUIDE)) {
            val s=AppSettings(maxBpm=170,cadenceBoost=true,warmupMinutes=1,ratios=listOf(1.0,1.0,1.0,1.0))
            val m=WorkoutMachine();m.prepare(mode,s,240_000);m.start(1000)
            assertEquals(169,m.state.bpm)
            m.updateSettings(s.copy(cadenceBoost=false,maxBpm=150))
            for(t in 250L..90_000L step 250)m.tick(1000+t,null)
            assertEquals(179,m.state.bpm);assertEquals(179,m.state.targetBpm)
        }
    }
    @Test fun customMaximumTranslatesExistingCurveForEveryVisibleMode() {
        for(mode in listOf(RunMode.GUIDE,RunMode.FOLLOW,RunMode.TIMED,RunMode.DISTANCE))for(maximum in listOf(60,155,180,220)) {
            val baseline=WorkoutMachine();val custom=WorkoutMachine()
            val defaults=AppSettings(ratios=listOf(1.0,1.0,1.0,1.0),warmupMinutes=1,cooldownMinutes=1,timedMinutes=5)
            baseline.prepare(mode,defaults,240_000);custom.prepare(mode,defaults.copy(maxBpm=maximum),240_000)
            assertEquals(maximum-10,custom.state.bpm)
            baseline.start(1000);custom.start(1000)
            for(elapsed in 500L..120_000L step 500L) {
                val expected=baseline.tick(1000+elapsed,null);val actual=custom.tick(1000+elapsed,null)
                assertEquals("$mode max=$maximum at $elapsed",expected.bpm+maximum-170,actual.bpm)
                assertEquals(expected.targetBpm+maximum-170,actual.targetBpm)
                assertEquals(expected.stageIndex,actual.stageIndex)
                assertEquals(expected.beatGain,actual.beatGain,0f)
            }
            assertEquals(maximum,custom.state.bpm)
        }
    }
    @Test fun newMaximumIsFrozenUntilNextWorkoutIncludingPauseAndSkip() {
        val m=WorkoutMachine();val original=AppSettings(maxBpm=185)
        m.prepare(RunMode.TIMED,original,0);m.start(1000);m.pause(1000)
        m.updateSettings(original.copy(maxBpm=200));m.skipWarmup(1000)
        assertEquals(175,m.state.bpm);assertEquals(185,m.state.targetBpm)
        m.resume(900000)
        for(elapsed in 250L..12_000L step 250L)m.tick(900000+elapsed,null)
        assertEquals(185,m.state.bpm);assertEquals(1f,m.state.beatGain,0f)
        m.finish(912000);m.prepare(RunMode.TIMED,original.copy(maxBpm=200),0)
        assertEquals(190,m.state.bpm)
    }
    @Test fun customMaximumStartsDirectlyWithoutWarmupAndCooldownOnlyFades() {
        for(mode in listOf(RunMode.GUIDE,RunMode.FOLLOW,RunMode.TIMED,RunMode.DISTANCE)) {
            val m=WorkoutMachine()
            m.prepare(mode,AppSettings(maxBpm=185,warmupMinutes=0,cooldownMinutes=1,timedMinutes=5,distanceKm=1.0,ratios=listOf(0.0,1.0,1.0,1.0)),180_000)
            m.start(1000);assertEquals(185,m.state.bpm)
            when(mode) {
                RunMode.GUIDE->m.tick(121000,null)
                RunMode.FOLLOW->m.beginCooldown(1000)
                RunMode.TIMED->m.tick(301000,null)
                RunMode.DISTANCE->{m.gps(1000.0,true);m.tick(301000,null)}
                else->error("Unexpected mode")
            }
            val entry=m.state.elapsedMs
            m.tick(1000+entry+30_000,null)
            assertEquals(185,m.state.bpm);assertEquals(3,m.state.stageIndex)
            assertEquals(.5f,m.state.beatGain,.001f)
        }
    }
    @Test fun trainingMaximumDoesNotOverrideLegacyManualTempo() {
        val m=WorkoutMachine();m.prepare(RunMode.CUSTOM,AppSettings(customBpm=200,maxBpm=155),0);m.start(1000)
        assertEquals(200,m.state.bpm)
        m.updateSettings(AppSettings(customBpm=190,maxBpm=180));m.tick(2000,null)
        assertEquals(190,m.state.bpm)
    }
    @Test fun guideWarmupIsSmoothAndMainNeverAccelerates() {
        val m=WorkoutMachine();m.prepare(RunMode.GUIDE,AppSettings(ratios=listOf(1.0,1.0,1.0,1.0)),240_000);m.start(1000)
        assertEquals(160,m.state.bpm)
        var previous=m.state.bpm
        for(elapsed in 250L..239_750L step 250L) {
            val s=m.tick(1000+elapsed,null)
            assertTrue(abs(s.bpm-previous)<=1);assertTrue(s.bpm in 160..170)
            if(elapsed==30_000L)assertEquals(165,s.bpm)
            if(elapsed in 60_000L until 180_000L) {assertEquals(170,s.bpm);assertEquals(1,s.stageIndex);assertEquals("稳定跑",s.stageName)}
            previous=s.bpm
        }
        assertEquals(3,m.state.stageIndex);assertEquals(0f,m.state.beatGain,.001f)
        m.tick(241000,null);assertEquals(RunPhase.FINISHED,m.state.phase);assertEquals(240000L,m.state.elapsedMs)
    }
    @Test fun guideDurationAndRatiosAreLockedWhileRunning() {
        val m=WorkoutMachine();m.prepare(RunMode.GUIDE,AppSettings(ratios=listOf(1.0,1.0,1.0,1.0)),240000);m.start(1000)
        m.updateSettings(AppSettings(ratios=listOf(97.0,1.0,1.0,1.0)));m.updatePlaylistDuration(900000)
        m.tick(61000,null);assertEquals(1,m.state.stageIndex);assertEquals(240000L,m.state.totalMs)
        m.changeMode(RunMode.FOLLOW);m.tick(62000,180);m.changeMode(RunMode.GUIDE);assertEquals(240000L,m.state.totalMs)
    }
    @Test fun goalStartsAt170WithoutWarmupAndNeverAcceleratesInLateMain() {
        for(mode in listOf(RunMode.TIMED,RunMode.DISTANCE)) {
            val m=WorkoutMachine();m.prepare(mode,AppSettings(timedMinutes=5,distanceKm=1.0,warmupMinutes=0,cooldownMinutes=1),0);m.start(1000)
            assertEquals(170,m.state.bpm)
            m.gps(800.0,true);m.tick(241000,190)
            assertEquals(2,m.state.stageIndex);assertEquals(170,m.state.bpm);assertEquals(170,m.state.targetBpm)
        }
    }
    @Test fun defaultFiveMinuteWarmupUsesNewCurve() {
        val m=WorkoutMachine();m.prepare(RunMode.TIMED,AppSettings(),0);m.start(1000)
        val points=mapOf(60_000L to 161,120_000L to 164,180_000L to 166,240_000L to 169,300_000L to 170)
        for(t in 250L..300_000L step 250L) {m.tick(1000+t,null);points[t]?.let {assertEquals(it,m.state.bpm)}}
        assertEquals(WorkoutSection.MAIN,m.state.goal!!.section);assertEquals(0L,m.state.goal!!.mainMs)
    }
    @Test fun timedDeadlineIgnoresPausePlaylistAndLaterSettings() {
        val m=WorkoutMachine();m.prepare(RunMode.TIMED,AppSettings(timedMinutes=5,warmupMinutes=0,cooldownMinutes=0),999999);m.start(1000)
        m.pause(11000);m.tick(800000,null);assertEquals(10000L,m.state.elapsedMs)
        m.updateSettings(AppSettings(timedMinutes=60));m.updatePlaylistDuration(1);m.changeMode(RunMode.CUSTOM)
        m.resume(900000);m.tick(1195000,null)
        assertEquals(RunMode.TIMED,m.state.mode);assertEquals(RunPhase.FINISHED,m.state.phase);assertEquals(300000L,m.state.elapsedMs)
        assertEquals(0f,m.state.beatGain,0f)
    }
    @Test fun cooldownFadesOnlyBeatAndPauseFreezesItsEnvelope() {
        val m=WorkoutMachine();m.prepare(RunMode.TIMED,AppSettings(timedMinutes=5,warmupMinutes=0,cooldownMinutes=1),0);m.start(1000)
        m.tick(301000,null);assertEquals(WorkoutSection.COOLDOWN,m.state.goal!!.section);assertEquals(1f,m.state.beatGain,.001f)
        m.tick(331000,null);assertEquals(.5f,m.state.beatGain,.001f);assertEquals(170,m.state.bpm)
        m.pause(331000);m.tick(900000,null);assertEquals(.5f,m.state.beatGain,.001f)
        m.resume(900000);assertEquals(0f,m.state.beatGain,0f)
        m.tick(900500,null);assertTrue(m.state.beatGain in .23f.. .26f)
        m.tick(901000,null);assertTrue(m.state.beatGain in .47f.. .5f)
        m.tick(930000,null);assertEquals(RunPhase.FINISHED,m.state.phase);assertEquals(300000L,m.state.goal!!.mainMs)
    }
    @Test fun longCooldownIsSilentAfterOneMinuteButKeepsRecording() {
        val m=WorkoutMachine();m.prepare(RunMode.TIMED,AppSettings(timedMinutes=5,warmupMinutes=0,cooldownMinutes=5),0);m.start(1000)
        m.tick(301000,null);m.tick(361000,null)
        assertEquals(0f,m.state.beatGain,0f);assertEquals(RunPhase.RUNNING,m.state.phase)
        m.tick(601000,null);assertEquals(RunPhase.FINISHED,m.state.phase)
    }
    @Test fun skippingWarmupAndModeSwitchesGlideAtOneBpmPerSecond() {
        val m=WorkoutMachine();m.prepare(RunMode.TIMED,AppSettings(),0);m.start(1000)
        m.skipWarmup(1000);assertEquals(160,m.state.bpm);assertEquals(170,m.state.targetBpm)
        m.tick(1250,null);assertEquals(160,m.state.bpm)
        m.tick(2250,null);assertEquals(161,m.state.bpm)
        for(t in 1500L..11000L step 250L)m.tick(1000+t,null)
        assertEquals(170,m.state.bpm)
        val legacy=WorkoutMachine();legacy.prepare(RunMode.CUSTOM,AppSettings(customBpm=200,warmupMinutes=0),0);legacy.start(1000)
        legacy.changeMode(RunMode.FOLLOW);legacy.tick(1250,190);assertEquals(200,legacy.state.bpm)
        legacy.tick(2250,190);assertEquals(199,legacy.state.bpm)
        legacy.tick(3000,190,false);assertEquals(199,legacy.state.bpm)
    }
    @Test fun followNeverCyclesOrAcceleratesWithHeartRateAndCooldownIsExplicit() {
        val m=WorkoutMachine();m.prepare(RunMode.FOLLOW,AppSettings(warmupMinutes=0,cooldownMinutes=1),0);m.start(1000)
        for(t in listOf(30000L,600000L,1200000L,3600000L))for(hr in listOf(null,100,180)) {
            m.tick(1000+t,hr);assertEquals(170,m.state.bpm);assertEquals(1,m.state.stageIndex)
        }
        m.beginCooldown(3601000);assertEquals(3,m.state.stageIndex)
        m.tick(3631000,null);assertEquals(.5f,m.state.beatGain,.001f)
        m.tick(3661000,null);assertEquals(RunPhase.FINISHED,m.state.phase)
    }
    @Test fun pausedResumeDoesNotSpendPauseTimeOnTempoGlide() {
        val m=WorkoutMachine();m.prepare(RunMode.CUSTOM,AppSettings(customBpm=200,warmupMinutes=0),0);m.start(1000);m.pause(2000)
        m.changeMode(RunMode.FOLLOW);m.resume(500000);m.tick(500250,180)
        assertEquals(1250L,m.state.elapsedMs);assertEquals(200,m.state.bpm);assertTrue(m.state.beatGain<1)
        m.tick(501000,null);assertEquals(199,m.state.bpm);assertEquals(1f,m.state.beatGain,0f)
    }
    @Test fun distanceGpsOutageNeverAdvancesMainDistanceOrChangesTempo() {
        val m=WorkoutMachine();m.prepare(RunMode.DISTANCE,AppSettings(distanceKm=1.0,warmupMinutes=0),0);m.start(1000)
        m.gps(400.0,true);m.tick(121000,null);m.gps(400.0,false);m.tick(721000,null)
        assertEquals(400.0,m.state.goal!!.mainMeters,0.0);assertEquals(170,m.state.bpm);assertEquals(WorkoutSection.MAIN,m.state.goal!!.section)
    }
}
