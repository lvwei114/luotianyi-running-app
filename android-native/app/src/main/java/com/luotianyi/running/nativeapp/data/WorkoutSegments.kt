package com.luotianyi.running.nativeapp.data

import org.json.JSONObject

data class WorkoutSegments(
    val warmupMs:Long,val mainMs:Long,val cooldownMs:Long,
    val warmupMeters:Double,val mainMeters:Double,val cooldownMeters:Double,
    val targetMeters:Double,val completed:Boolean,
)

fun WorkoutEntity.segments():WorkoutSegments? = segmentsJson?.let {raw->runCatching {
    val j=JSONObject(raw)
    require(j.getInt("version")==1)
    WorkoutSegments(j.getLong("warmupMs"),j.getLong("mainMs"),j.getLong("cooldownMs"),
        j.getDouble("warmupMeters"),j.getDouble("mainMeters"),j.getDouble("cooldownMeters"),
        j.getDouble("targetMeters"),j.getBoolean("completed"))
}.getOrNull()}
