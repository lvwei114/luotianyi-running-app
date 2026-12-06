package com.luotianyi.running.nativeapp.data

import android.content.Context
import java.time.LocalDate
import org.json.JSONObject
import org.json.JSONArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DailyPlan(val kind:String,val value:Double) {
    init {require((kind=="time" && value in 5.0..60.0 && value%1.0==0.0) || (kind=="distance" && value.isFinite() && value in .1..100.0))}
    val label get()=if(kind=="time")"${value.toInt()} 分钟" else "${java.lang.String.format(java.util.Locale.ROOT,"%.1f",value)} km"
}
data class HomeLine(val id:String,val text:String)
object DailyLines {
    fun choose(lines:List<HomeLine>,history:List<Pair<String,String>>,date:String,random:kotlin.random.Random=kotlin.random.Random.Default):HomeLine {
        history.firstOrNull {it.first==date}?.second?.let {id->lines.find {it.id==id}?.let {return it}}
        val recent=history.takeLast(2).map {it.second}.toSet()
        return lines.filter {it.id !in recent}.random(random)
    }
}
/** Kept apart from training settings so updating a plan cannot alter an active session. */
class CompanionRepository(context:Context) {
    private val prefs=context.getSharedPreferences("companion.v1",Context.MODE_PRIVATE)
    private val lines by lazy {val a=JSONObject(context.assets.open("home_encouragement.json").bufferedReader().use {it.readText()}).getJSONArray("entries");List(a.length()) {i->val j=a.getJSONObject(i);HomeLine(j.getString("id"),j.getString("text"))}}
    @Synchronized fun plans():Map<LocalDate,DailyPlan> {
        val j=runCatching {JSONObject(prefs.getString("plans","{}")!!)}.getOrDefault(JSONObject())
        return j.keys().asSequence().mapNotNull {key->runCatching {val p=j.getJSONObject(key);LocalDate.parse(key) to DailyPlan(p.getString("kind"),p.getDouble("value"))}.getOrNull()}.toMap()
    }
    @Synchronized fun savePlan(date:LocalDate,plan:DailyPlan?) {
        val all=plans().toMutableMap();if(plan==null)all.remove(date) else all[date]=plan
        val json=JSONObject();all.forEach {(d,p)->json.put(d.toString(),JSONObject().put("kind",p.kind).put("value",p.value))}
        check(prefs.edit().putString("plans",json.toString()).commit()) {"计划保存失败，请重试"}
    }
    @Synchronized fun exportPlans():JSONObject {
        val json=JSONObject();plans().forEach {(d,p)->json.put(d.toString(),JSONObject().put("kind",p.kind).put("value",p.value))};return json
    }
    @Synchronized fun restorePlans(json:JSONObject) {
        require(json.length()<=10000) {"计划条数过多"}
        val incoming=json.keys().asSequence().associate {key->
            val date=LocalDate.parse(key);val p=json.getJSONObject(key);date to DailyPlan(p.getString("kind"),p.getDouble("value"))
        }
        val merged=plans()+incoming;val result=JSONObject()
        merged.forEach {(d,p)->result.put(d.toString(),JSONObject().put("kind",p.kind).put("value",p.value))}
        check(prefs.edit().putString("plans",result.toString()).commit()) {"计划恢复失败"}
    }
    @Synchronized fun daily(date:LocalDate):String {
        val raw=runCatching {JSONArray(prefs.getString("daily","[]"))}.getOrDefault(JSONArray())
        val history=(0 until raw.length()).mapNotNull {i->runCatching {val j=raw.getJSONObject(i);j.getString("date") to j.getString("id")}.getOrNull()}
        val line=DailyLines.choose(lines,history,date.toString())
        if(history.none {it.first==date.toString()}) {
            val updated=(history+(date.toString() to line.id)).takeLast(90)
            val array=JSONArray();updated.forEach {(d,id)->array.put(JSONObject().put("date",d).put("id",id))}
            check(prefs.edit().putString("daily",array.toString()).commit()) {"每日鼓励语保存失败"}
        }
        return line.text
    }
}

/** Only explicit main-segment data counts toward a daily goal. No estimates for older records. */
fun planProgress(plan:DailyPlan,records:List<WorkoutEntity>):Double = records.sumOf {w->
    val segment=w.segments()
    if(plan.kind=="time") (segment?.mainMs ?: 0L)/60000.0 else (segment?.mainMeters ?: 0.0)/1000.0
}.coerceAtLeast(0.0)
