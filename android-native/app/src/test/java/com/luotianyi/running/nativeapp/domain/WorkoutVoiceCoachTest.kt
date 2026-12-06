package com.luotianyi.running.nativeapp.domain

import com.luotianyi.running.nativeapp.data.AppSettings
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class WorkoutVoiceCoachTest {
    private val running = TrainingState(RunPhase.RUNNING, RunMode.CUSTOM, stageName = "自定义")
    private val quiet = AppSettings(chatFrequency = "off", hydrationMinutes = 0)

    @Test fun realGoalStagesNeverEmitFatBurnOrSprintVoices() {
        val settings=quiet.copy(chatFrequency="dense")
        for(mode in listOf(RunMode.TIMED,RunMode.DISTANCE))for(stage in 0..3)repeat(10) {seed->
            val coach=WorkoutVoiceCoach(Random(seed))
            val section=when(stage){0->WorkoutSection.WARMUP;3->WorkoutSection.COOLDOWN;else->WorkoutSection.MAIN}
            val s=running.copy(mode=mode,stageIndex=stage,goal=GoalProgress(section=section),stageName=section.label)
            coach.reset(s,settings)
            val first=coach.next(s,settings,null,false)!!.line
            assertFalse(first.category in listOf(VoiceCategory.BURN,VoiceCategory.SPRINT))
            val next=coach.next(s.copy(elapsedMs=60000),settings,null,false)!!.line
            assertFalse(next.id in listOf("chongya","chongci","ranzhi"))
        }
    }
    @Test fun existingFrequencyRangesAndOffArePreserved() {
        for ((frequency, range) in listOf("dense" to 18..30, "standard" to 35..55, "sparse" to 90..140)) {
            repeat(10) {seed->
                val coach = WorkoutVoiceCoach(Random(seed)); val settings = quiet.copy(chatFrequency = frequency)
                coach.reset(running, settings); coach.next(running, settings, null, false)
                val second = (1..150).first {coach.next(running.copy(elapsedMs = it * 1000L), settings, null, false) != null}
                assertTrue("$frequency emitted at $second", second in range)
            }
        }
        val coach = WorkoutVoiceCoach(Random(1)); coach.reset(running, quiet); coach.next(running, quiet, null, false)
        for (second in 1..600) assertNull(coach.next(running.copy(elapsedMs = second * 1000L), quiet, null, false))
    }
    @Test fun busySpeechDelaysRandomSpeechAndPauseDoesNotProduceReminders() {
        val settings = quiet.copy(chatFrequency = "dense")
        val coach = WorkoutVoiceCoach(Random(2)); coach.reset(running, settings); coach.next(running, settings, null, false)
        assertNull(coach.next(running.copy(elapsedMs = 30_000), settings, null, true))
        assertNull(coach.next(running.copy(elapsedMs = 41_000), settings, null, false))
        assertNotNull(coach.next(running.copy(elapsedMs = 42_000), settings, null, false))
        assertNull(coach.next(running.copy(phase = RunPhase.PAUSED, elapsedMs = 3_600_000), settings, null, false))
    }
    @Test fun earlySpeechIsOpeningChatAndEndSpeechEncouragesWithoutCasualChat() {
        val settings = quiet.copy(chatFrequency = "dense")
        val coach = WorkoutVoiceCoach(Random(3))
        val timed = running.copy(mode = RunMode.TIMED, totalMs = 600_000, stageName = "热身")
        coach.reset(timed, settings); coach.next(timed, settings, null, false)
        assertEquals(VoiceCategory.CHAT_START, coach.next(timed.copy(elapsedMs = 60_000), settings, null, false)!!.line.category)
        val end = coach.next(timed.copy(elapsedMs = 500_000), settings, null, false)!!
        assertTrue(end.line.id in listOf("jiayou", "henbang", "maikaibu", "huxi", "songjian") || end.line.id.startsWith("q_cheer_"))
        assertEquals(VoicePriority.COMPANION, end.priority)
    }

    @Test fun importedControlAndEncouragementVoicesAreReachableAutomatically() {
        val ids=mutableSetOf<String>()
        repeat(80) {seed ->
            val coach=WorkoutVoiceCoach(Random(seed));val settings=quiet.copy(chatFrequency="dense")
            coach.reset(running,settings)
            ids.add(coach.opening().line.id);ids.add(coach.paused().line.id)
            ids.add(coach.resumed(0).line.id);ids.add(coach.finish(quiet).first().line.id)
            coach.next(running,settings,null,false)
            for (second in 30..1800 step 30) {
                coach.next(running.copy(elapsedMs=second*1000L),settings,null,false)?.let {ids.add(it.line.id)}
            }
        }
        assertTrue(ids.containsAll(listOf("q_opening_01","q_opening_02","q_pause_01","q_resume_01","q_finish_01")))
        assertTrue(ids.containsAll((1..9).map {"q_cheer_%02d".format(it)}))
        assertEquals("q_saved_01",WorkoutVoiceCoach().saved().line.id)
    }

    @Test fun goalProgressUsesMainGpsDistanceOrMainTimeAndOnlyAnnouncesOnce() {
        val settings=quiet.copy(chatFrequency="sparse")
        for(mode in listOf(RunMode.DISTANCE,RunMode.TIMED)) {
            val coach=WorkoutVoiceCoach(Random(1))
            val state=running.copy(mode=mode,totalMs=600_000,targetMeters=1000.0,stageIndex=1,
                goal=GoalProgress(section=WorkoutSection.MAIN,mainMs=299_000,mainMeters=499.0))
            coach.reset(state,settings)
            assertEquals("q_main_01",coach.next(state,settings,null,false)!!.line.id)
            assertNull(coach.next(state.copy(elapsedMs=12_000),settings,null,false))
            val half=state.copy(elapsedMs=13_000,goal=state.goal!!.copy(mainMs=300_000,mainMeters=500.0))
            assertEquals("q_halfway_01",coach.next(half,settings,null,false)!!.line.id)
            assertNull(coach.next(half.copy(elapsedMs=26_000),settings,null,false))
            val near=half.copy(elapsedMs=27_000,goal=half.goal!!.copy(mainMs=540_000,mainMeters=900.0))
            assertNull(coach.next(near,settings,null,true))
            assertEquals("q_near_goal_01",coach.next(near.copy(elapsedMs=39_000),settings,null,false)!!.line.id)
            assertNull(coach.next(near.copy(elapsedMs=52_000),settings,null,false))
        }
    }

    @Test fun progressNeverPlaysDuringWarmupCooldownPauseOrWithoutGoalOrWhenDisabled() {
        val settings=quiet.copy(chatFrequency="sparse")
        val main=running.copy(mode=RunMode.DISTANCE,targetMeters=1000.0,stageIndex=1,
            goal=GoalProgress(section=WorkoutSection.MAIN,mainMeters=950.0))
        for(state in listOf(main.copy(goal=main.goal!!.copy(section=WorkoutSection.WARMUP)),
            main.copy(goal=main.goal!!.copy(section=WorkoutSection.COOLDOWN)),main.copy(phase=RunPhase.PAUSED),
            main.copy(goal=null,mode=RunMode.FOLLOW))) {
            val coach=WorkoutVoiceCoach();coach.reset(state,settings);coach.next(state,settings,null,false)
            val line=coach.next(state.copy(elapsedMs=15_000),settings,null,false)?.line
            assertFalse(line?.category in listOf(VoiceCategory.HALFWAY,VoiceCategory.NEAR_GOAL))
        }
        val coach=WorkoutVoiceCoach();coach.reset(main,quiet);coach.next(main,quiet,null,false)
        assertNull(coach.next(main.copy(elapsedMs=15_000),quiet,null,false))
        assertEquals("q_near_goal_01",coach.next(main.copy(elapsedMs=16_000),settings,null,false)!!.line.id)
        // Jumping directly to 90% must not enqueue an obsolete halfway announcement.
        assertNull(coach.next(main.copy(elapsedMs=29_000),settings,null,false))
    }
    @Test fun longRunTimeNoticesAreOnceAndDoNotInventElapsedTime() {
        val coach = WorkoutVoiceCoach(Random(4)); coach.reset(running, quiet); coach.next(running, quiet, null, false)
        fun at(minutes: Int) = coach.next(running.copy(elapsedMs = minutes * 60_000L), quiet, null, false)
        assertEquals(VoiceCategory.TIME_60, at(60)!!.line.category)
        assertNull(at(61))
        assertEquals(VoiceCategory.TIME_90, at(90)!!.line.category)
        assertEquals(VoiceCategory.TIME_LONG, at(120)!!.line.category)
        assertEquals("time_long_a", at(150)!!.line.id)
        val late = WorkoutVoiceCoach(Random(1)); late.reset(running, quiet); late.next(running, quiet, null, false)
        assertNull(late.next(running.copy(elapsedMs = 65 * 60_000L), quiet, null, false))
    }
    @Test fun stableMainAndCooldownNeverEmitOldSprintOrFatBurnPrompts() {
        val settings=quiet.copy(chatFrequency="dense")
        for(mode in listOf(RunMode.GUIDE,RunMode.FOLLOW,RunMode.TIMED,RunMode.DISTANCE)) {
            val coach=WorkoutVoiceCoach(Random(1))
            val main=running.copy(mode=mode,stageIndex=1,stageName="稳定跑")
            coach.reset(main,settings)
            assertEquals(VoiceCategory.MAIN,coach.next(main,settings,null,false)!!.line.category)
            val cool=main.copy(stageIndex=3,stageName="放松",elapsedMs=60000)
            assertEquals(VoiceCategory.COOLDOWN,coach.next(cool,settings,null,false)!!.line.category)
            assertTrue(coach.next(cool.copy(elapsedMs=120000),settings,null,false)!!.line.id in listOf("huxi","songjian","henbang","chat_end_a"))
        }
    }
    @Test fun hydrationRespectsExistingIntervalAndHighTemperature() {
        val settings = quiet.copy(hydrationMinutes = 20, highTemp = true)
        val coach = WorkoutVoiceCoach(Random(5)); coach.reset(running, settings); coach.next(running, settings, null, false)
        assertNull(coach.next(running.copy(elapsedMs = 899_000), settings, null, false))
        assertEquals(VoiceCategory.WATER_DURING, coach.next(running.copy(elapsedMs = 900_000), settings, null, false)!!.line.category)
        val changed = settings.copy(hydrationMinutes = 15, highTemp = false)
        assertNull(coach.next(running.copy(elapsedMs = 901_000), changed, null, false))
        assertEquals(VoiceCategory.WATER_DURING, coach.next(running.copy(elapsedMs = 1_801_000), changed, null, false)!!.line.category)
    }
    @Test fun heartVoicesMatchWarningActualPauseAndVerifiedRecovery() {
        val settings = quiet
        val coach = WorkoutVoiceCoach(Random(6)); coach.reset(running, settings)
        assertEquals(VoiceCategory.HR_LOW, coach.next(running, settings, 95.0, false, 10_000)!!.line.category)
        assertNull(coach.next(running.copy(elapsedMs = 1000), settings, 95.0, false, 11_000))
        assertEquals(VoiceCategory.HR_MEDIUM, coach.safetyStop(105.0, 20_000).line.category)
        assertEquals(VoiceCategory.HR_HIGH, coach.safetyStop(115.0, 30_000).line.category)
        assertNull(coach.recovery(40_000, settings, 80.0, false))
        assertNull(coach.recovery(54_000, settings, 80.0, false))
        assertNull(coach.recovery(55_000, settings, null, false))
        assertNull(coach.recovery(56_000, settings, 80.0, false))
        assertEquals(VoiceCategory.HR_RECOVERED, coach.recovery(71_000, settings, 80.0, false)!!.line.category)
        assertNull(coach.recovery(90_000, settings, 80.0, false))
    }
    @Test fun noHeartDataAndDisabledSafetyCannotGenerateHeartWarnings() {
        val coach = WorkoutVoiceCoach(Random(7)); coach.reset(running, quiet)
        coach.next(running, quiet, null, false)
        assertNull(coach.next(running.copy(elapsedMs = 1000), quiet, null, false))
        assertNull(coach.next(running.copy(elapsedMs = 2000), quiet.copy(safetyEnabled = false), 120.0, false))
        assertNull(coach.next(running.copy(elapsedMs = 3000), quiet.copy(withWearable = false), 120.0, false))
    }
    @Test fun frequencyChangesTakeEffectWithoutOverdueBurstAndEndingHonorsSwitches() {
        val coach = WorkoutVoiceCoach(Random(8)); coach.reset(running, quiet); coach.next(running, quiet, null, false)
        val dense = quiet.copy(chatFrequency = "dense")
        assertNull(coach.next(running.copy(elapsedMs = 300_000), dense, null, false))
        assertNull(coach.next(running.copy(elapsedMs = 317_000), dense, null, false))
        assertNotNull(coach.next(running.copy(elapsedMs = 330_000), dense, null, false))
        assertEquals(listOf(VoiceCategory.FINISH), coach.finish(quiet).map {it.line.category})
        assertEquals(listOf(VoiceCategory.FINISH, VoiceCategory.WATER_AFTER, VoiceCategory.CHAT_END), coach.finish(AppSettings()).map {it.line.category})
        assertTrue(coach.endHint().line.category in listOf(VoiceCategory.SKIP_COOLDOWN,VoiceCategory.CHAT_END))
    }
}
