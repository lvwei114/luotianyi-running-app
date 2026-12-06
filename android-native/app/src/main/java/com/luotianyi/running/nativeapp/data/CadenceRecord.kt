package com.luotianyi.running.nativeapp.data

import org.json.JSONObject

/** Measured, filtered MAIN-section steps; never reconstructed from total workout steps. */
data class CadenceRecord(val steps:Long,val millis:Long,val windows:Int,val boosted:Boolean=false,val excluded:Boolean=false) {
    val average get()=if(millis>0)steps*60_000.0/millis else null
    fun json()=JSONObject().put("version",1).put("steps",steps).put("millis",millis).put("windows",windows)
        .put("boosted",boosted).put("excluded",excluded).toString()
}

fun WorkoutEntity.cadenceRecord():CadenceRecord?=cadenceJson?.let {raw->runCatching {
    val j=JSONObject(raw);require(j.getInt("version")==1)
    CadenceRecord(j.getLong("steps"),j.getLong("millis"),j.getInt("windows"),j.optBoolean("boosted"),j.optBoolean("excluded")).also {
        require(it.steps in 0..totalSteps && it.millis in 0..elapsedMillis && it.windows>=0)
        require((it.millis==0L && it.steps==0L && it.windows==0) || (it.windows>0 && it.millis/it.windows>=30_000 && it.average!! in 60.0..220.0))
    }
}.getOrNull()}
