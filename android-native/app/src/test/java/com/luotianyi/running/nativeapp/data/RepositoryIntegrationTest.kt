package com.luotianyi.running.nativeapp.data
import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],application=Application::class)
class RepositoryIntegrationTest {
    @Test fun boostedSettingsPersistTheBaseWithoutReapplyingFivePercent()=runBlocking {
        val repository=SettingsRepository(RuntimeEnvironment.getApplication())
        repository.update {it.copy(maxBpm=170,tempoMode="auto",autoBaseBpm=160.0,autoHistoryKey="same-samples",cadenceBoost=true)}
        val raw=repository.exportJson();repository.restoreJson(raw)
        val restored=repository.settings.first()
        assertEquals(170,restored.maxBpm);assertEquals(160.0,restored.autoBaseBpm!!,0.0)
        assertEquals("auto",restored.tempoMode);assertEquals("same-samples",restored.autoHistoryKey)
        assertTrue(restored.cadenceBoost);assertEquals(168,restored.trainingMaxBpm)
        repository.restoreJson("{}");assertEquals("manual",repository.settings.first().tempoMode);assertFalse(repository.settings.first().cadenceBoost)
    }
    @Test fun mainCadenceSurvivesCheckpointAndDatabaseAndCanBeExcluded()=runBlocking {
        val context=RuntimeEnvironment.getApplication();val db=Room.inMemoryDatabaseBuilder(context,AppDatabase::class.java).build()
        val sample=CadenceRecord(1700,600_000,20)
        val w=WorkoutEntity("cadence",1000,601000,"FOLLOW",null,600_000,0.0,1700,0.0,0,cadenceJson=sample.json())
        val checkpoint=SessionCheckpoint(context)
        try {
            checkpoint.write(w,emptyList());assertEquals(w,checkpoint.read()!!.first);checkpoint.clear()
            val repository=WorkoutRepository(db);repository.save(w,emptyList())
            assertEquals(sample,repository.workouts.first().single().cadenceRecord())
            db.workouts().updateCadence(w.id,sample.copy(excluded=true).json())
            assertTrue(repository.workouts.first().single().cadenceRecord()!!.excluded)
            assertThrows(IllegalArgumentException::class.java) {runBlocking {repository.save(w.copy(id="invalid",cadenceJson=sample.copy(steps=9999).json()),emptyList())}}
            Unit
        } finally {db.close()}
    }
    @Test fun maximumTempoPersistsAndBackupsRemainCompatible()=runBlocking {
        val context=RuntimeEnvironment.getApplication();val repository=SettingsRepository(context)
        repository.restoreJson("""{"customBpm":185}""")
        assertEquals(170,repository.settings.first().maxBpm)
        repository.update {it.copy(maxBpm=180)}
        val exported=repository.exportJson()
        assertEquals(180,SettingsRepository(context).settings.first().maxBpm)
        repository.restoreJson("""{"maxBpm":999}""")
        assertEquals(220,repository.settings.first().maxBpm)
        repository.restoreJson("""{"maxBpm":10}""")
        assertEquals(60,repository.settings.first().maxBpm)
        repository.restoreJson(exported)
        val restored=repository.settings.first()
        assertEquals(180,restored.maxBpm);assertEquals(170,restored.warmupBpm)
        assertEquals(185,restored.customBpm)
    }
    @Test fun workoutRetryAndCascadeDeletionAreTransactional()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),AppDatabase::class.java).build()
        try {
            val repository=WorkoutRepository(db);val w=WorkoutEntity("session",1000,61000,"CUSTOM",null,60000,200.0,100,200.0,100)
            repository.save(w,listOf(HeartRateSampleEntity(w.id,1000,120),HeartRateSampleEntity(w.id,1000,150),HeartRateSampleEntity(w.id,90000,140)))
            repository.save(w,listOf(HeartRateSampleEntity(w.id,2000,180)))
            assertEquals(1,repository.workouts.first().size);assertEquals(1,db.workouts().heartRates(w.id).size)
            assertEquals(120,db.workouts().heartRates(w.id).single().bpm)
            db.workouts().delete(w.id);assertTrue(repository.workouts.first().isEmpty());assertTrue(db.workouts().heartRates(w.id).isEmpty())
        } finally {db.close()}
    }
    @Test fun settingsPersistTimedChoiceWithoutChangingLegacyMode()=runBlocking {
        val context=RuntimeEnvironment.getApplication();val repository=SettingsRepository(context)
        repository.setLegacyMode(com.luotianyi.running.nativeapp.domain.RunMode.CUSTOM);repository.setTimedMinutes(60)
        repository.update {it.copy(customBpm=185,restingHr=60)}
        val restored=SettingsRepository(context).settings.first()
        assertEquals(60,restored.timedMinutes);assertEquals(185,restored.customBpm);assertEquals(com.luotianyi.running.nativeapp.domain.RunMode.CUSTOM,restored.legacyMode)
        assertTrue(restored.hrPercent(140)>0)
    }
    @Test fun checkpointRoundTripDoesNotAddLostTime() {
        val checkpoint=SessionCheckpoint(RuntimeEnvironment.getApplication());val w=WorkoutEntity("crash",1000,61000,"FOLLOW",null,20000,50.0,40,45.0,30)
        checkpoint.write(w,listOf(HeartRateSampleEntity(w.id,5000,130)));val recovered=checkpoint.read()!!
        assertEquals(20000L,recovered.first.elapsedMillis);assertEquals(50.0,recovered.first.gpsMeters,0.0);assertEquals(130,recovered.second.single().bpm)
        checkpoint.clear();assertNull(checkpoint.read())
    }
    @Test fun playlistSongUpsertDoesNotDestroyAssociations()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),AppDatabase::class.java).build()
        try {
            val song=SongEntity("song","歌曲","歌手","local",100000,170)
            db.music().upsertSong(song);db.music().insertPlaylist(PlaylistEntity("p","歌单",1000));db.music().insertLinks(listOf(PlaylistSongEntity("p",song.id,0)))
            db.music().upsertSong(song.copy(liked=true));assertEquals(1,db.music().playlistSongs("p").size);assertTrue(db.music().playlistSongs("p").single().liked)
            db.music().deletePlaylist("p");assertEquals(1,db.music().songs().size)
        } finally {db.close()}
    }
}
