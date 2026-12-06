package com.luotianyi.running.nativeapp.service

import android.content.Intent
import android.os.Looper
import com.luotianyi.running.nativeapp.RunningApplication
import com.luotianyi.running.nativeapp.data.*
import com.luotianyi.running.nativeapp.domain.RunPhase
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class TempoServiceIntegrationTest {
    @Test fun cancellingDuringSettingsWriteCannotStartALateWorkout() {
        val app=RuntimeEnvironment.getApplication() as RunningApplication
        shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        await {!app.recovering.value}
        runBlocking {
            for(i in 1..2)app.workoutRepository.save(WorkoutEntity("cancel-$i",i*1_000_000L,i*1_000_000L+600_000,"FOLLOW",null,600_000,0.0,1600,0.0,0,
                cadenceJson=CadenceRecord(1600,600_000,20).json()),emptyList())
            app.settingsRepository.update {it.copy(tempoMode="auto",autoBaseBpm=null,autoHistoryKey="")}
        }
        await {app.latestSettings.tempoMode=="auto"}
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val blocker=CoroutineScope(Dispatchers.IO).launch {app.settingsRepository.update {entered.countDown();check(release.await(10,TimeUnit.SECONDS));it}}
        val controller=Robolectric.buildService(RunService::class.java,Intent(app,RunService::class.java).setAction("START").putExtra("mode","TIMED")).create()
        try {
            assertTrue(entered.await(5,TimeUnit.SECONDS));controller.startCommand(0,1)
            assertTrue(app.runState.value.calculatingTempo)
            controller.get().onStartCommand(Intent(app,RunService::class.java).setAction("FINISH").putExtra("sessionId",app.runState.value.sessionId),0,2)
            assertEquals(RunPhase.IDLE,app.runState.value.training.phase)
            release.countDown();runBlocking {blocker.join()}
            repeat(20) {shadowOf(Looper.getMainLooper()).idle();Thread.sleep(5)}
            assertEquals(RunPhase.IDLE,app.runState.value.training.phase);assertFalse(app.runState.value.calculatingTempo)
        } finally {release.countDown();blocker.cancel();controller.destroy()}
    }
    @Test fun automaticPreparationPublishesBusyStateBeforeHistoryReadCompletes() {
        val app=RuntimeEnvironment.getApplication() as RunningApplication
        shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        await {!app.recovering.value}
        runBlocking {app.settingsRepository.update {it.copy(tempoMode="auto",autoBaseBpm=null,autoHistoryKey="")}}
        await {app.latestSettings.tempoMode=="auto"}
        val controller=Robolectric.buildService(RunService::class.java,Intent(app,RunService::class.java).setAction("START").putExtra("mode","FOLLOW")).create()
        try {
            controller.startCommand(0,1)
            assertTrue("Auto preparation must be immediately visible",com.luotianyi.running.nativeapp.ui.AppUiState(run=app.runState.value).busy)
            val session=app.runState.value.sessionId
            controller.get().onStartCommand(Intent(app,RunService::class.java).setAction("FINISH").putExtra("sessionId",session),0,2)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(RunPhase.IDLE,app.runState.value.training.phase)
        } finally {controller.destroy()}
    }
    private fun await(condition:()->Boolean) {
        val deadline=System.nanoTime()+10_000_000_000L
        while(System.nanoTime()<deadline) {shadowOf(Looper.getMainLooper()).idle();if(condition())return;Thread.sleep(5)}
        fail("Timed out waiting for workout state")
    }
    @Test fun serviceResolvesHistoryBeforePreparingAndFreezesBoostForTheWorkout() {
        val app=RuntimeEnvironment.getApplication() as RunningApplication
        shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        await {!app.recovering.value}
        runBlocking {
            for(i in 1..2)app.workoutRepository.save(WorkoutEntity("tempo-$i",i*1_000_000L,i*1_000_000L+600_000,"FOLLOW",null,600_000,0.0,1600,0.0,0,
                cadenceJson=CadenceRecord(1600,600_000,20).json()),emptyList())
            app.settingsRepository.update {it.copy(tempoMode="auto",maxBpm=190,cadenceBoost=true,warmupMinutes=5,autoBaseBpm=null,autoHistoryKey="")}
        }
        await {app.latestSettings.tempoMode=="auto" && app.latestSettings.cadenceBoost}
        val controller=Robolectric.buildService(RunService::class.java,Intent(app,RunService::class.java).setAction("START").putExtra("mode","TIMED")).create()
        fun command(action:String)=controller.get().onStartCommand(Intent(app,RunService::class.java).setAction(action).putExtra("sessionId",app.runState.value.sessionId),0,2)
        try {
            controller.startCommand(0,1)
            await {app.runState.value.training.phase==RunPhase.PREPARING && !app.runState.value.calculatingTempo}
            assertEquals(158,app.runState.value.training.bpm)
            await {app.latestSettings.autoBaseBpm==160.0}
            assertEquals(190,app.latestSettings.maxBpm)
            command("SKIP");command("SKIP_WARMUP")
            assertEquals(168,app.runState.value.training.targetBpm)
            runBlocking {app.settingsRepository.update {it.copy(cadenceBoost=false,maxBpm=180)}}
            await {!app.latestSettings.cadenceBoost}
            command("SKIP_WARMUP")
            assertEquals(168,app.runState.value.training.targetBpm)
        } finally {app.voice.cancel();controller.destroy()}
    }
    @Test fun serviceWithNoEligibleHistoryUsesManualFallbackAndAppliesBoostOnce() {
        val app=RuntimeEnvironment.getApplication() as RunningApplication
        shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        await {!app.recovering.value}
        runBlocking {app.settingsRepository.update {it.copy(tempoMode="auto",maxBpm=180,cadenceBoost=true,warmupMinutes=0,autoBaseBpm=null,autoHistoryKey="")}}
        await {app.latestSettings.tempoMode=="auto" && app.latestSettings.maxBpm==180}
        val controller=Robolectric.buildService(RunService::class.java,Intent(app,RunService::class.java).setAction("START").putExtra("mode","FOLLOW")).create()
        try {
            controller.startCommand(0,1);await {app.runState.value.training.phase==RunPhase.PREPARING && !app.runState.value.calculatingTempo}
            assertEquals(189,app.runState.value.training.bpm);assertNull(app.latestSettings.autoBaseBpm)
        } finally {app.voice.cancel();controller.destroy()}
    }
}
