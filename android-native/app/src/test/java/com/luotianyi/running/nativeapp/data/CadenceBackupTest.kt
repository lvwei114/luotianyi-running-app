package com.luotianyi.running.nativeapp.data

import android.net.Uri
import com.luotianyi.running.nativeapp.RunningApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class CadenceBackupTest {
    @Test fun nativeBackupRestoresCadenceExclusionAndUnboostedSettings()=runBlocking {
        val app=RuntimeEnvironment.getApplication() as RunningApplication
        val sample=CadenceRecord(1700,600_000,20,excluded=true)
        val w=WorkoutEntity("backup-cadence",1000,601000,"FOLLOW",null,600_000,0.0,1700,0.0,0,cadenceJson=sample.json())
        val file=File(app.cacheDir,"cadence-backup.json");val transfer=DataTransfer(app)
        app.workoutRepository.save(w,emptyList())
        app.settingsRepository.update {it.copy(tempoMode="auto",maxBpm=170,autoBaseBpm=160.0,cadenceBoost=true)}
        transfer.export(Uri.fromFile(file));app.database.workouts().delete(w.id)
        app.settingsRepository.update {it.copy(cadenceBoost=false,autoBaseBpm=null)}
        assertEquals(1,transfer.import(Uri.fromFile(file)))
        assertEquals(w,app.workoutRepository.workouts.first().single())
        val restored=app.settingsRepository.settings.first()
        assertEquals(170,restored.maxBpm);assertEquals(160.0,restored.autoBaseBpm!!,0.0)
        assertTrue(restored.cadenceBoost);assertEquals(168,restored.trainingMaxBpm)
    }
}
