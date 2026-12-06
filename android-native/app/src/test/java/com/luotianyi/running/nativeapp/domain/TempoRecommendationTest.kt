package com.luotianyi.running.nativeapp.domain

import android.app.Application
import com.luotianyi.running.nativeapp.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],application=Application::class)
class TempoRecommendationTest {
    private fun run(id:Int,rate:Int=170,minutes:Int=10,boosted:Boolean=false,excluded:Boolean=false):WorkoutEntity {
        val ms=minutes*60_000L;val steps=minutes*rate.toLong()
        return WorkoutEntity("run-$id",id*1_000_000L,id*1_000_000L+ms,"FOLLOW",null,ms,0.0,steps,0.0,0,
            cadenceJson=CadenceRecord(steps,ms,minutes*2,boosted,excluded).json())
    }
    @Test fun newestFiveValidRunsAreSelectedAcrossCalendarWeeks() {
        val records=(1..7).map {run(it,if(it<=2)210 else 170)}+run(8,200,boosted=true)+run(9,200,excluded=true)+run(10).copy(cadenceJson=null)
        val r=TempoRecommendations.calculate(AppSettings(),records.shuffled())
        assertTrue(r.ready);assertEquals(5,r.runs);assertEquals(170.0,r.observedBpm!!,0.0);assertEquals(170.0,r.baseBpm,0.0)
        assertEquals(50*60_000L,r.millis)
    }
    @Test fun averagesAreWeightedByMeasuredTimeNotByWorkoutCount() {
        val r=TempoRecommendations.calculate(AppSettings(),listOf(run(1,160,10),run(2,180,30)))
        assertEquals(175.0,r.baseBpm,0.0)
    }
    @Test fun sameHistoryNeverRepeatedlySmoothsOrCompounds() {
        val s=AppSettings(tempoMode="auto",autoBaseBpm=170.0,cadenceBoost=true)
        val records=listOf(run(1,150),run(2,150))
        val r=TempoRecommendations.calculate(s,records)
        assertEquals(167.0,r.baseBpm,0.0)
        val committed=s.copy(autoBaseBpm=r.baseBpm,autoHistoryKey=r.key)
        repeat(10) {
            val again=TempoRecommendations.calculate(committed,records)
            assertEquals(167.0,again.baseBpm,0.0);assertEquals(175,committed.trainingMaxBpm)
        }
    }
    @Test fun insufficientAndLegacyDataFallBackWithoutInventingMainSteps() {
        val s=AppSettings(maxBpm=180,autoBaseBpm=165.0)
        for(records in listOf(emptyList(),listOf(run(1,170,30)),listOf(run(1,170,5),run(2,170,5)),listOf(run(1).copy(cadenceJson=null)))) {
            val r=TempoRecommendations.calculate(s,records)
            assertFalse(r.ready);assertEquals(165.0,r.baseBpm,0.0)
        }
        assertEquals(180.0,TempoRecommendations.calculate(s.copy(autoBaseBpm=null),emptyList()).baseBpm,0.0)
    }
    @Test fun boostWorksInBothModesAndIsClampedAfterOneMultiplication() {
        assertEquals(179,AppSettings(maxBpm=170,cadenceBoost=true).trainingMaxBpm)
        assertEquals(168,AppSettings(tempoMode="auto",autoBaseBpm=160.0,maxBpm=200,cadenceBoost=true).trainingMaxBpm)
        assertEquals(220,AppSettings(maxBpm=220,cadenceBoost=true).trainingMaxBpm)
        assertEquals(170,AppSettings(maxBpm=170,cadenceBoost=false).trainingMaxBpm)
    }
}
