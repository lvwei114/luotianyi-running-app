package com.luotianyi.running.nativeapp.ui
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.luotianyi.running.nativeapp.data.*
import com.luotianyi.running.nativeapp.domain.*
import java.time.*
import java.time.format.DateTimeFormatter
fun dateTime(timestamp:Long):String=Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
@Composable fun HistoryScreen(state:AppUiState,vm:AppViewModel,returnToRun:()->Unit) {
    var totals by rememberSaveable {mutableStateOf(false)}
    val week=HistoryStats.week(state.workouts,state.today)
    val total=HistoryStats.summary(state.workouts)
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(14.dp),contentPadding=PaddingValues(bottom=20.dp)) {
        item {Header("跑步记录")}
        if(state.run.training.phase in listOf(RunPhase.PREPARING,RunPhase.RUNNING,RunPhase.PAUSED))item {ActiveWorkoutCard(state,returnToRun)}
        item {Panel("本周分析 · 连续 ${week.streak} 天") {
            Row(verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(String.format(java.util.Locale.ROOT,"%.1f",week.meters/1000),fontSize=42.sp,fontWeight=FontWeight.Bold)
                Text("km",modifier=Modifier.padding(bottom=8.dp));Text("${week.runs} 次训练",fontSize=11.sp,modifier=Modifier.padding(bottom=8.dp))
            }
            Text("每日运动时间（分钟）",style=MaterialTheme.typography.labelSmall)
            Row(Modifier.fillMaxWidth().height(116.dp),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.Bottom) {
                val max=week.daily.maxOrNull()?.coerceAtLeast(1) ?: 1L
                week.daily.forEachIndexed {index,ms->Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text((ms/60000).toString(),style=MaterialTheme.typography.labelSmall)
                    Box(Modifier.width(20.dp).height((4+ms.toFloat()/max*64).dp).background(if(ms>0)LuoBlue else MaterialTheme.colorScheme.outline,RoundedCornerShape(4.dp)))
                    Text(listOf("一","二","三","四","五","六","日")[index],style=MaterialTheme.typography.labelSmall)
                }}
            }
        }}
        item {Row(Modifier.fillMaxWidth().clickable {totals=true}.padding(vertical=8.dp),horizontalArrangement=Arrangement.SpaceBetween) {
            Text("累计 ${distance(total.meters)}",fontSize=12.sp);Text("已陪跑 ${total.runs} 次 ›",fontSize=12.sp)
        }}
        item {Text("训练记录",style=MaterialTheme.typography.titleMedium)}
        if(!state.workoutsLoaded)item {Text("正在加载记录…")}
        else if(state.workouts.isEmpty())item {Text("还没有跑步记录，完成训练后会自动保存。")}
        items(state.workouts,key={it.id}) {w->GlassPanel(Modifier.clickable {vm.detail(w)}) {
            val day=Instant.ofEpochMilli(w.startedAt).atZone(ZoneId.systemDefault())
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Surface(shape=RoundedCornerShape(13.dp),color=LuoBlue.copy(alpha=.15f)) {Column(Modifier.width(48.dp).padding(vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(day.dayOfMonth.toString().padStart(2,'0'),fontSize=21.sp,fontWeight=FontWeight.Bold);Text("${day.monthValue}月",fontSize=10.sp)
                }}
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Text("${RunMode.fromStored(w.mode).label} · ${distance(w.gpsMeters)}",style=MaterialTheme.typography.titleMedium)
                    val m=w.metrics();Text("${duration(w.elapsedMillis)} · 配速 ${pace(m.averagePaceSecondsPerKm)}",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight,null,Modifier.size(18.dp))
            }
        }}
    }
    if(totals)FullDialog("累计统计",{totals=false},compact=true) {
        Metrics(distance(total.meters),"距离",duration(total.elapsedMs),"运动时间")
        Metrics(pace(total.pace),"平均配速 /km",total.runs.toString(),"训练次数")
        Metrics(cadence(total.cadence),"平均步频",stride(total.stride),"平均步幅")
        Text("本周平均配速 ${pace(week.pace)} /km · ${cadence(week.cadence)} · ${stride(week.stride)}",style=MaterialTheme.typography.bodySmall)
    }
}
@Composable fun WorkoutDetailDialog(detail:WorkoutDetail,vm:AppViewModel,close:()->Unit,deletable:Boolean,saving:Boolean=false,saveError:String="") {
    val w=detail.record;val m=w.metrics();val hr=detail.samples
    var confirmDelete by rememberSaveable {mutableStateOf(false)}
    val appState by vm.state.collectAsState()
    FullDialog(if(deletable)"训练详情" else "本次训练完成",close,canClose=!saving) {
        Text("${dateTime(w.startedAt)} · ${RunMode.fromStored(w.mode).label}",style=MaterialTheme.typography.bodySmall);if(w.timedMinutes!=null)Text("${if(w.segmentsJson!=null)"主体" else ""}定时目标 ${w.timedMinutes} 分钟")
        Metrics(distance(w.gpsMeters),if(w.segmentsJson!=null)"总活动距离" else "距离",duration(w.elapsedMillis),if(w.segmentsJson!=null)"总活动时间" else "运动时间")
        Metrics(pace(m.averagePaceSecondsPerKm),"平均配速 /km",w.totalSteps.toString(),"总步数")
        Metrics(cadence(m.averageCadence),"平均步频",stride(m.averageStrideMeters),"平均步幅")
        w.cadenceRecord()?.takeIf {it.millis>0}?.let {measured->
            Text("有效主体步频 ${cadence(measured.average)} · ${measured.millis/60_000} 分钟样本",style=MaterialTheme.typography.bodySmall)
            if(measured.boosted)Text("提高步频训练 · 不参与自动基准",style=MaterialTheme.typography.bodySmall)
            else if(deletable)ToggleRow("参与自动步频计算",!measured.excluded) {include->vm.excludeCadence(w,!include)}
        }
        Metrics(if(hr.isEmpty())"--" else "${hr.map {it.bpm}.average().toInt()} bpm","平均心率",hr.maxOfOrNull {it.bpm}?.let {"$it bpm"} ?: "--","最高心率")
        w.segments()?.let {g->Panel("分段记录 · ${if(g.completed)"主体已达标" else "主体未达标"}") {
            if(g.targetMeters>0)Text("主体距离目标 ${distance(g.targetMeters)}")
            Text("热身 ${duration(g.warmupMs)} · ${distance(g.warmupMeters)}")
            Text("主体 ${duration(g.mainMs)} · ${distance(g.mainMeters)}",color=LuoBlue)
            Text("放松 ${duration(g.cooldownMs)} · ${distance(g.cooldownMeters)}")
            Text("平均配速、步频、步幅和心率为本次总活动统计",style=MaterialTheme.typography.bodySmall)
        }}
        Panel("心率变化") {HeartRateChart(hr)}
        Panel("恢复建议") {Text(if(w.elapsedMillis>=45*60_000 || (hr.map {it.bpm}.average().takeIf {it.isFinite()} ?: 0.0)>160)"逐渐降低强度，慢走调整呼吸，及时补水。今天训练强度较高，留出充分恢复时间。" else "慢走调整呼吸，做轻柔拉伸，补充水分。",style=MaterialTheme.typography.bodyMedium)}
        if(!deletable) {
            Text(if(saving)"正在保存记录…" else if(saveError.isNotEmpty())saveError else "已保存至跑步历史",color=if(saveError.isEmpty())LuoBlue else MaterialTheme.colorScheme.error)
            if(saveError.isNotEmpty())Button(onClick=vm::retrySave) {Text("重试保存记录")}
            OutlinedButton(onClick={vm.savePlayed(LocalDate.now().toString())},enabled=!appState.run.playedPlaylistSaved) {Text(if(appState.run.playedPlaylistSaved)"本次歌单已保存" else "保存本次播放歌单")}
        } else Button(
            onClick={confirmDelete=true},
            modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
            colors=ButtonDefaults.buttonColors(containerColor=Color(0x22E9A69B),contentColor=Color(0xFFA1463E)),
        ) {Text("删除这条记录")}
    }
    if(confirmDelete)AlertDialog(onDismissRequest={confirmDelete=false},title={Text("删除这条记录？")},text={Text("删除后无法恢复，周统计会同步更新。")},confirmButton={TextButton(onClick={confirmDelete=false;vm.deleteRecord(w.id)}) {Text("确认删除")}},dismissButton={TextButton(onClick={confirmDelete=false}) {Text("取消")}})
}
@Composable fun HeartRateChart(samples:List<HeartRateSampleEntity>) {
    if(samples.isEmpty()) {Text("这次没有记录到心率，连接心率设备后可查看曲线。");return}
    val low=(samples.minOf {it.bpm}-10).coerceAtLeast(30);val high=(samples.maxOf {it.bpm}+10).coerceAtLeast(low+20);val end=samples.maxOf {it.elapsedMillis}.coerceAtLeast(1)
    Text("${samples.size} 个采样点 · $low–$high bpm",style=MaterialTheme.typography.bodySmall)
    Canvas(Modifier.fillMaxWidth().height(150.dp).semantics {contentDescription="心率变化，最低 ${samples.minOf {it.bpm}}，最高 ${samples.maxOf {it.bpm}}，时长 ${duration(end)}"}) {
        repeat(3) {i->val y=size.height*i/2;drawLine(Color.Gray.copy(alpha=.25f),androidx.compose.ui.geometry.Offset(0f,y),androidx.compose.ui.geometry.Offset(size.width,y))}
        val points=samples.map {p->androidx.compose.ui.geometry.Offset(p.elapsedMillis.toFloat()/end*size.width,size.height-(p.bpm-low).toFloat()/(high-low)*size.height)}
        val path=Path();points.forEachIndexed {i,p->if(i==0)path.moveTo(p.x,p.y) else path.lineTo(p.x,p.y)}
        drawPath(path,LuoBlue,style=Stroke(2.dp.toPx()));if(points.size==1)drawCircle(LuoBlue,3.dp.toPx(),points.single())
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {Text("0:00");Text(duration(end))}
}
