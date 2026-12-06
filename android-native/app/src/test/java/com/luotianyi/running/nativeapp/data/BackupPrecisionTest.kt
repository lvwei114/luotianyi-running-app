package com.luotianyi.running.nativeapp.data

import android.net.Uri
import com.luotianyi.running.nativeapp.RunningApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class BackupPrecisionTest {
    @Test fun nonWholeSecondSplitAndHeartRatesRoundTripInNewAndLegacyNativeBackups()=runBlocking {
        val app=RuntimeEnvironment.getApplication() as RunningApplication
        val split=JSONObject().put("version",1).put("targetMeters",0).put("section","DONE")
            .put("warmupMs",60_000).put("mainMs",300_000).put("cooldownMs",152_002)
            .put("warmupMeters",100).put("mainMeters",1000).put("cooldownMeters",200).put("completed",true).toString()
        val w=WorkoutEntity("milliseconds",1000,513002,"TIMED",5,512002,1300.0,1400,1200.0,1300,split)
        val hrs=listOf(HeartRateSampleEntity(w.id,512002,120),HeartRateSampleEntity(w.id,123001,135))
        app.workoutRepository.save(w,hrs)
        val other=WorkoutEntity("other",1000,61000,"FOLLOW",null,60000,10.0,20,0.0,0)
        app.workoutRepository.save(other,emptyList())
        val playlistId=app.musicRepository.savePlaylist("保留歌单",emptyList())
        val file=File(app.cacheDir,"precise-backup.json");val transfer=DataTransfer(app)
        transfer.export(Uri.fromFile(file));val exported=file.readText()
        for(oldFormat in listOf(false,true)) {
            app.database.workouts().delete(w.id);app.database.workouts().delete(other.id);app.database.music().deletePlaylist(playlistId)
            val json=JSONObject(exported)
            if(oldFormat) {
                val records=json.getJSONArray("records")
                for(i in 0 until records.length()) {
                    val r=records.getJSONObject(i);r.remove("elapsedMillis")
                    val points=r.getJSONArray("hrSeries");for(k in 0 until points.length())points.getJSONObject(k).remove("elapsedMillis")
                }
            }
            file.writeText(json.toString())
            assertEquals(2,transfer.import(Uri.fromFile(file)))
            assertEquals(w,app.workoutRepository.workouts.first().first {it.id==w.id})
            assertEquals(hrs.sortedBy {it.elapsedMillis},app.database.workouts().heartRates(w.id))
            assertTrue(app.database.music().playlists().any {it.id==playlistId})
        }
    }
}
