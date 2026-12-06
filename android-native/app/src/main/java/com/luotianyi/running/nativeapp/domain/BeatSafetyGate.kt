package com.luotianyi.running.nativeapp.domain

/** A missing sensor sample cannot clear an existing warning. Never resumes a paused workout. */
class BeatSafetyGate {
    private var muted=false
    private var recoverySince:Long?=null
    private var fadeSince:Long?=null
    fun reset() {muted=false;recoverySince=null;fadeSince=null}
    fun gain(now:Long, enabled:Boolean, percent:Double?):Float {
        if(!enabled) {reset();return 1f}
        val valid=percent?.takeIf {it.isFinite()}
        if(valid!=null && valid>=90) {muted=true;recoverySince=null;fadeSince=null}
        if(muted) {
            if(valid==null || valid>=85)recoverySince=null
            else {
                if(recoverySince==null)recoverySince=now
                if(now-recoverySince!!>=15_000) {muted=false;recoverySince=null;fadeSince=now}
            }
            if(muted)return 0f
        }
        return fadeSince?.let {((now-it)/1000f).coerceIn(0f,1f)} ?: 1f
    }
}
