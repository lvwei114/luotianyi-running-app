package com.luotianyi.running.nativeapp.domain

import com.luotianyi.running.nativeapp.data.CadenceRecord
import kotlin.math.abs

/** Small, non-overlapping windows use only actual accepted step events and the workout clock. */
class CadenceCollector {
    private data class Window(val steps:Long,val millis:Long) {val cadence get()=steps*60_000.0/millis}
    private val windows=mutableListOf<Window>()
    private var active=false;private var lastTime=0L;private var lastSteps=0L
    private var from=0L;private var fromSteps=0L;private var lastStepAt=0L;private var valid=true
    fun reset() {windows.clear();active=false}
    fun observe(elapsed:Long,steps:Long,main:Boolean,available:Boolean) {
        if(!main || !available) {active=false;return}
        if(!active || elapsed<lastTime || steps<lastSteps || elapsed-lastTime>2000) {
            active=true;lastTime=elapsed;lastSteps=steps;from=elapsed;fromSteps=steps;lastStepAt=elapsed;valid=true;return
        }
        if(steps>lastSteps) {
            if(elapsed-lastStepAt>2000)valid=false
            lastStepAt=elapsed
        }
        if(elapsed-lastStepAt>2000)valid=false
        lastTime=elapsed;lastSteps=steps
        val dt=elapsed-from
        if(dt>=30_000) {
            val w=Window(steps-fromSteps,dt)
            if(valid && w.cadence in 60.0..220.0)windows.add(w)
            from=elapsed;fromSteps=steps;valid=true
        }
    }
    fun record(boosted:Boolean):CadenceRecord {
        fun median(values:List<Double>):Double {val sorted=values.sorted();return (sorted[(sorted.size-1)/2]+sorted[sorted.size/2])/2}
        val filtered=if(windows.size<5)windows else {
            val center=median(windows.map {it.cadence});val mad=median(windows.map {abs(it.cadence-center)})
            windows.filter {abs(it.cadence-center)<=maxOf(15.0,3*mad)}
        }
        return CadenceRecord(filtered.sumOf {it.steps},filtered.sumOf {it.millis},filtered.size,boosted)
    }
}
