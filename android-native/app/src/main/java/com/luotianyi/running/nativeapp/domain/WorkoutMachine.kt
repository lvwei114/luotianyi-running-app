package com.luotianyi.running.nativeapp.domain

import com.luotianyi.running.nativeapp.data.AppSettings
import kotlin.math.roundToInt

enum class RunPhase { IDLE, PREPARING, RUNNING, PAUSED, FINISHED }

data class TrainingState(val phase:RunPhase=RunPhase.IDLE,val mode:RunMode=RunMode.GUIDE,val elapsedMs:Long=0,val totalMs:Long=0,val stageIndex:Int=0,val stageName:String="准备",val bpm:Int=160,val targetBpm:Int=160,val stageRemainingMs:Long=0,val goal:GoalProgress?=null,val targetMeters:Double=0.0,val beatGain:Float=1f)

/** Workout stages own progress; tempo never changes a time/distance target. */
class WorkoutMachine {
    var state=TrainingState(); private set
    private var settings=AppSettings()
    private var accumulated=0L; private var segment=0L; private var previous=0L
    private var bpmFloat=160.0; private var guideTotal=690_000L
    private var modeTransition=false; private var modeStart=0L
    private var resumeAt:Long?=null
    private var cooldownStart:Long?=null; private var cooldownBpm=170
    private var cooldownEntryGain=1f
    private var goalTimeline:GoalTimeline?=null
    private var measuredMeters=0.0; private var gpsFresh=false

    fun prepare(mode:RunMode,settings:AppSettings,playlistMs:Long) {
        check(state.phase !in listOf(RunPhase.RUNNING,RunPhase.PAUSED,RunPhase.PREPARING))
        // Freeze stage lengths and curve parameters for this workout.
        this.settings=settings.copy(ratios=settings.ratios.toList())
        accumulated=0;previous=0;modeStart=0;modeTransition=false;resumeAt=null;cooldownStart=null
        measuredMeters=0.0;gpsFresh=false
        goalTimeline=if(mode.hasGoal)GoalTimeline(if(mode==RunMode.TIMED)settings.timedMinutes*60_000L else 0L,if(mode==RunMode.DISTANCE)settings.distanceKm*1000 else 0.0,settings.warmupMinutes*60_000L,settings.cooldownMinutes*60_000L) else null
        guideTotal=playlistMs.takeIf {it>0} ?: 690_000L
        val total=when(mode) {RunMode.TIMED->settings.timedMinutes*60_000L;RunMode.GUIDE->guideTotal;else->0L}
        val warmup=when(mode) {RunMode.CUSTOM->false;RunMode.GUIDE->this.settings.ratios.first()>0;else->settings.warmupMinutes>0}
        val initial=if(mode==RunMode.CUSTOM)settings.customBpm else if(warmup)this.settings.warmupBpm else this.settings.trainingMaxBpm
        bpmFloat=initial.toDouble()
        state=TrainingState(RunPhase.PREPARING,mode,totalMs=total,bpm=initial,targetBpm=initial,goal=goalTimeline?.progress,targetMeters=if(mode==RunMode.DISTANCE)settings.distanceKm*1000 else 0.0)
    }
    fun start(now:Long) {if(state.phase!=RunPhase.PREPARING)return;segment=now;state=state.copy(phase=RunPhase.RUNNING);tick(now,null)}
    fun pause(now:Long) {
        if(state.phase!=RunPhase.RUNNING)return
        tick(now,null,false);if(state.phase==RunPhase.FINISHED)return
        accumulated=state.elapsedMs;goalTimeline?.resetEta();state=state.copy(phase=RunPhase.PAUSED)
    }
    fun resume(now:Long) {if(state.phase!=RunPhase.PAUSED)return;segment=now;previous=state.elapsedMs;resumeAt=state.elapsedMs;state=state.copy(phase=RunPhase.RUNNING,beatGain=0f)}
    fun finish(now:Long) {if(state.phase in listOf(RunPhase.FINISHED,RunPhase.IDLE))return;if(state.phase==RunPhase.RUNNING)tick(now,null,false);state=state.copy(phase=RunPhase.FINISHED,beatGain=0f)}
    fun gps(meters:Double,fresh:Boolean) {measuredMeters=meters;gpsFresh=fresh}
    /** Read exact stage boundaries even when a sensor callback advances time without audio updates. */
    fun isMainSection():Boolean {
        if(state.phase!=RunPhase.RUNNING)return false
        state.goal?.let {return it.section==WorkoutSection.MAIN}
        return when(state.mode) {
            RunMode.GUIDE->{val sum=settings.ratios.sum();val warm=(state.totalMs*settings.ratios[0]/sum).toLong();val cool=(state.totalMs*settings.ratios[3]/sum).toLong();state.elapsedMs>=warm && state.elapsedMs<state.totalMs-cool}
            RunMode.FOLLOW->cooldownStart==null && state.elapsedMs-modeStart>=settings.warmupMinutes*60_000L
            else->false
        }
    }
    fun skipWarmup(now:Long) {
        if(state.phase !in listOf(RunPhase.RUNNING,RunPhase.PAUSED) || goalTimeline==null)return
        if(state.phase==RunPhase.RUNNING)tick(now,null,false)
        goalTimeline?.skipWarmup();updateGoal(state.elapsedMs,false)
    }
    /** Explicit opt-in for the open-ended FOLLOW workout; FINISH still ends immediately. */
    fun beginCooldown(now:Long) {
        if(state.mode!=RunMode.FOLLOW || state.phase!=RunPhase.RUNNING || cooldownStart!=null)return
        tick(now,null,false)
        if(settings.cooldownMinutes==0) {finish(now);return}
        cooldownStart=state.elapsedMs;cooldownBpm=state.bpm;cooldownEntryGain=state.beatGain
        tick(now,null)
    }
    private fun smooth(x:Double):Double {val p=x.coerceIn(0.0,1.0);return p*p*(3-2*p)}
    private fun warmupTarget(elapsed:Long,total:Long)=if(total<=0)settings.trainingMaxBpm else (settings.warmupBpm+10*smooth(elapsed.toDouble()/total)).roundToInt()
    private fun applyTempo(target:Int,elapsed:Long,cooldownElapsed:Long?=null,cooldownDuration:Long=0) {
        if(cooldownElapsed!=null && cooldownStart==null) {
            cooldownStart=(elapsed-cooldownElapsed).coerceAtLeast(0);cooldownBpm=state.bpm;cooldownEntryGain=state.beatGain
        }
        val beat=if(cooldownElapsed!=null)cooldownBpm else glideTo(target,elapsed)
        val fade=if(cooldownElapsed==null)1f else {
            val duration=minOf(60_000L,cooldownDuration)
            if(duration<=0)0f else cooldownEntryGain*(1-smooth(cooldownElapsed.toDouble()/duration)).toFloat()
        }
        val resumed=resumeAt?.let {(smooth((elapsed-it)/1000.0)).toFloat()} ?: 1f
        state=state.copy(bpm=beat,targetBpm=if(cooldownElapsed!=null)cooldownBpm else target,beatGain=(fade*resumed).coerceIn(0f,1f))
        previous=elapsed
    }
    private fun updateGoal(elapsed:Long,tempo:Boolean):TrainingState {
        val timeline=goalTimeline ?: return state
        val goal=timeline.advance(elapsed,measuredMeters,gpsFresh);val index=timeline.stageIndex()
        val name=when(goal.section) {WorkoutSection.WARMUP->"热身";WorkoutSection.MAIN->if(index==1)"稳定跑" else "后程跑";WorkoutSection.COOLDOWN->"放松";else->"已结束"}
        val target=if(goal.section==WorkoutSection.WARMUP)warmupTarget(goal.warmupMs,settings.warmupMinutes*60_000L) else settings.trainingMaxBpm
        state=state.copy(elapsedMs=goal.elapsedMs,goal=goal,stageIndex=index,stageName=name,stageRemainingMs=goal.sectionRemainingMs,targetBpm=target,phase=if(goal.section==WorkoutSection.DONE)RunPhase.FINISHED else state.phase)
        if(tempo)applyTempo(target,goal.elapsedMs,goal.cooldownMs.takeIf {goal.section==WorkoutSection.COOLDOWN},settings.cooldownMinutes*60_000L)
        if(state.phase==RunPhase.FINISHED)state=state.copy(beatGain=0f)
        return state
    }
    // Only the hidden legacy fixed-tempo mode retains live manual tempo changes.
    fun updateSettings(s:AppSettings) {settings=settings.copy(customBpm=s.customBpm)}
    fun updatePlaylistDuration(playlistMs:Long) {
        if(state.phase !in listOf(RunPhase.IDLE,RunPhase.PREPARING))return
        guideTotal=playlistMs.takeIf {it>0} ?: 690_000L
        if(state.mode==RunMode.GUIDE)state=state.copy(totalMs=guideTotal)
    }
    fun changeMode(mode:RunMode) {
        if(state.mode==mode || state.mode.hasGoal || mode.hasGoal || state.phase !in listOf(RunPhase.RUNNING,RunPhase.PAUSED))return
        bpmFloat=state.bpm.toDouble();previous=state.elapsedMs;modeTransition=true;modeStart=state.elapsedMs;cooldownStart=null
        state=state.copy(mode=mode,totalMs=if(mode==RunMode.GUIDE)guideTotal else 0,beatGain=1f)
    }
    @Suppress("UNUSED_PARAMETER")
    fun tick(now:Long,hr:Int?,updateStage:Boolean=true):TrainingState {
        if(state.phase!=RunPhase.RUNNING)return state
        val elapsed=accumulated+(now-segment).coerceAtLeast(0)
        if(goalTimeline!=null)return updateGoal(elapsed,updateStage)
        val total=if(state.mode==RunMode.GUIDE)state.totalMs else 0L
        state=state.copy(elapsedMs=if(total>0)elapsed.coerceAtMost(total) else elapsed)
        if(total>0 && elapsed>=total) {state=state.copy(phase=RunPhase.FINISHED,beatGain=0f);return state}
        if(!updateStage)return state
        when(state.mode) {
            RunMode.CUSTOM -> {
                val bpm=if(modeTransition)glideTo(settings.customBpm,elapsed) else {bpmFloat=settings.customBpm.toDouble();settings.customBpm}
                state=state.copy(stageIndex=0,stageName="自定义",bpm=bpm,targetBpm=settings.customBpm,stageRemainingMs=0,beatGain=resumeAt?.let {smooth((elapsed-it)/1000.0).toFloat()} ?: 1f)
                previous=elapsed
            }
            RunMode.DISTANCE,RunMode.TIMED -> error("目标训练未初始化")
            RunMode.GUIDE -> {
                val weights=settings.ratios;val sum=weights.sum()
                val warm=(total*weights[0]/sum).toLong();val cool=(total*weights[3]/sum).toLong();val coolAt=total-cool
                val index=when {elapsed<warm->0;elapsed<coolAt->1;else->3}
                state=state.copy(stageIndex=index,stageName=when(index){0->"热身";1->"稳定跑";else->"放松"},stageRemainingMs=(when(index){0->warm;1->coolAt;else->total}-elapsed).coerceAtLeast(0))
                applyTempo(if(index==0)warmupTarget(elapsed,warm) else settings.trainingMaxBpm,elapsed,(elapsed-coolAt).takeIf {index==3},cool)
            }
            RunMode.FOLLOW -> {
                val cooling=cooldownStart
                val warm=settings.warmupMinutes*60_000L;val modeElapsed=elapsed-modeStart
                val index=when {cooling!=null->3;modeElapsed<warm->0;else->1}
                if(cooling!=null && elapsed-cooling>=settings.cooldownMinutes*60_000L) {state=state.copy(phase=RunPhase.FINISHED,beatGain=0f);return state}
                state=state.copy(stageIndex=index,stageName=when(index){0->"热身";1->"稳定跑";else->"放松"},stageRemainingMs=when(index){0->warm-modeElapsed;3->settings.cooldownMinutes*60_000L-(elapsed-cooling!!);else->0})
                applyTempo(if(index==0)warmupTarget(modeElapsed,warm) else settings.trainingMaxBpm,elapsed,cooling?.let {elapsed-it},settings.cooldownMinutes*60_000L)
            }
        }
        return state
    }
    private fun glideTo(target:Int,elapsed:Long):Int {
        val maxDelta=(elapsed-previous).coerceIn(0,2000)/1000.0
        bpmFloat+=(target-bpmFloat).coerceIn(-maxDelta,maxDelta)
        if(bpmFloat==target.toDouble())modeTransition=false
        return bpmFloat.roundToInt()
    }
}
