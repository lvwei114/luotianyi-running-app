package com.luotianyi.running.nativeapp.data

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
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
@Config(sdk=[28],application=Application::class)
class GoalPersistenceTest {
    private fun record()=WorkoutEntity("split",1000,391000,"TIMED",5,390000,950.0,1000,900.0,950,
        JSONObject().put("version",1).put("targetMeters",0.0).put("section","COOLDOWN")
            .put("warmupMs",60000).put("mainMs",300000).put("cooldownMs",30000)
            .put("warmupMeters",100.0).put("mainMeters",800.0).put("cooldownMeters",50.0).put("completed",true).toString())

    @Test fun splitSurvivesCheckpointAndDatabaseAndCannotClaimIncompleteGoal()=runBlocking {
        val context=RuntimeEnvironment.getApplication();val w=record();val checkpoint=SessionCheckpoint(context)
        checkpoint.write(w,emptyList());assertEquals(w,checkpoint.read()!!.first);checkpoint.clear()
        val db=Room.inMemoryDatabaseBuilder(context,AppDatabase::class.java).build()
        try {
            val repository=WorkoutRepository(db);repository.save(w,emptyList())
            val saved=repository.workouts.first().single()
            assertEquals(300000L,saved.segments()!!.mainMs);assertEquals(800.0,saved.segments()!!.mainMeters,0.0)
            val invalid=JSONObject(w.segmentsJson!!).put("mainMs",290000).put("cooldownMs",40000).toString()
            var rejected=false
            try {repository.save(w.copy(id="bad",segmentsJson=invalid),emptyList())}catch(_:IllegalArgumentException){rejected=true}
            assertTrue(rejected)
        } finally {db.close()}
    }

    @Test fun versionOneDatabaseMigratesWithoutLosingOrInventingOldSegments()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        for(version in 1..2) {
        val name="migration-goal-$version.db";context.deleteDatabase(name)
        val schemaFile=File("schemas/com.luotianyi.running.nativeapp.data.AppDatabase/$version.json")
        val schema=JSONObject(schemaFile.readText()).getJSONObject("database")
        val file=context.getDatabasePath(name);file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file,null).use {db->
            val entities=schema.getJSONArray("entities")
            for(i in 0 until entities.length()) {
                val e=entities.getJSONObject(i);val table=e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}",table))
                val indices=e.optJSONArray("indices") ?: org.json.JSONArray()
                for(j in 0 until indices.length())db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}",table))
            }
            val setup=schema.getJSONArray("setupQueries")
            for(i in 0 until setup.length())db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO workouts (id,startedAt,endedAt,mode,timedMinutes,elapsedMillis,gpsMeters,totalSteps,gpsStepMeters,gpsSteps) VALUES ('old',1000,61000,'TIMED',5,60000,100.0,100,100.0,100)")
            db.version=version
        }
        val db=Room.databaseBuilder(context,AppDatabase::class.java,name).addMigrations(AppDatabase.MIGRATION_1_2,AppDatabase.MIGRATION_2_3).build()
        try {val old=db.workouts().observeAll().first().single();assertEquals("old",old.id);assertNull(old.segmentsJson);assertNull(old.cadenceJson);assertEquals(100.0,old.gpsMeters,0.0)}
        finally {db.close();context.deleteDatabase(name)}
        }
    }
}
