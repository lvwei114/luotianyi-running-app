package com.luotianyi.running.nativeapp.domain

import com.luotianyi.running.nativeapp.data.*
import java.security.MessageDigest

data class TempoRecommendation(val baseBpm:Double,val observedBpm:Double?,val runs:Int,val millis:Long,val ready:Boolean,val key:String)

object TempoRecommendations {
    fun calculate(settings:AppSettings,records:List<WorkoutEntity>):TempoRecommendation {
        val chosen=records.distinctBy {it.id}.sortedWith(compareByDescending<WorkoutEntity> {it.startedAt}.thenBy {it.id})
            .mapNotNull {w->w.cadenceRecord()?.takeIf {!it.boosted && !it.excluded && it.millis>0}?.let {w.id to it}}.take(5)
        val millis=chosen.sumOf {it.second.millis};val steps=chosen.sumOf {it.second.steps}
        val mean=if(millis>0)steps*60_000.0/millis else null
        val previous=settings.autoBaseBpm
        if(chosen.size<2 || millis<20*60_000L)return TempoRecommendation(previous ?: settings.maxBpm.toDouble(),mean,chosen.size,millis,false,settings.autoHistoryKey)
        val identity=chosen.joinToString("|") {"${it.first}:${it.second.steps}:${it.second.millis}"}
        val key=MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8)).joinToString("") {"%02x".format(it)}
        val base=when {
            previous==null->mean!!
            key==settings.autoHistoryKey->previous
            else->(previous*.7+mean!!*.3).coerceIn(previous-3,previous+3)
        }.coerceIn(60.0,220.0)
        return TempoRecommendation(base,mean,chosen.size,millis,true,key)
    }
}
