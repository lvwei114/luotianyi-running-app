package com.luotianyi.running.nativeapp.data
import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk=[35],application=Application::class)
class CompanionRepositoryTest {
    private val app=ApplicationProvider.getApplicationContext<Application>()
    @Test fun corpusPersistsSameDayAndExcludesPreviousTwoForWholeYear() {
        val repo=CompanionRepository(app);val previous=mutableListOf<String>()
        repeat(366) {i->val date=LocalDate.of(2026,1,1).plusDays(i.toLong());val line=repo.daily(date)
            assertFalse(previous.takeLast(2).contains(line));assertEquals(line,CompanionRepository(app).daily(date));previous.add(line)
        }
        assertEquals(30,org.json.JSONObject(app.assets.open("home_encouragement.json").bufferedReader().use {it.readText()}).getJSONArray("entries").length())
    }
    @Test fun plansPersistIndependentlyAndCanBeDeleted() {
        val repo=CompanionRepository(app);val date=LocalDate.of(2026,11,9)
        repo.savePlan(date,DailyPlan("distance",3.5));repo.savePlan(date.plusDays(1),DailyPlan("time",25.0))
        assertEquals(DailyPlan("distance",3.5),CompanionRepository(app).plans()[date])
        repo.savePlan(date,null);assertNull(repo.plans()[date]);assertEquals(25.0,repo.plans().getValue(date.plusDays(1)).value,0.0)
        assertThrows(IllegalArgumentException::class.java){DailyPlan("time",5.5)}
    }
    @Test fun legacyRecordsDoNotCountTowardMainGoalAndSegmentsDo() {
        val old=WorkoutEntity("old",0,0,"TIMED",30,1800000,5000.0,2000,4000.0,1800)
        val segmented=old.copy(id="new",segmentsJson="""{"version":1,"warmupMs":300000,"mainMs":600000,"cooldownMs":300000,"warmupMeters":500,"mainMeters":2000,"cooldownMeters":500,"targetMeters":3000,"completed":false}""")
        assertEquals(10.0,planProgress(DailyPlan("time",30.0),listOf(old,segmented)),0.0)
        assertEquals(2.0,planProgress(DailyPlan("distance",5.0),listOf(old,segmented)),0.0)
    }
    @Test fun zipImportsNestedAudioSafelyAndCleansTemporaryFiles()=runBlocking {
        val archive=File(app.cacheDir,"test.zip")
        ZipOutputStream(archive.outputStream()).use {z->listOf("nested/song.mp3","../../escape.wav","cover.jpg").forEach {name->z.putNextEntry(ZipEntry(name));z.write(byteArrayOf(1,2,3));z.closeEntry()}}
        var count=0
        extractMusicZip(app,Uri.fromFile(archive),{uris,_->
            count=uris.size;uris.forEach {assertTrue(File(it.path!!).canonicalPath.startsWith(app.cacheDir.canonicalPath+File.separator+"zip-"))};emptyList()
        },{})
        assertEquals(2,count);assertFalse("escaped file",File(app.cacheDir,"escape.wav").exists());assertFalse("leftover: "+app.cacheDir.listFiles().orEmpty().joinToString {it.name},app.cacheDir.listFiles().orEmpty().any{it.name.startsWith("zip-")})
    }
}
