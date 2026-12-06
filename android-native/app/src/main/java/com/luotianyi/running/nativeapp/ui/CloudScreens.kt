package com.luotianyi.running.nativeapp.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luotianyi.running.nativeapp.R
import com.luotianyi.running.nativeapp.data.*
import com.luotianyi.running.nativeapp.domain.*
import java.time.*
import java.util.Locale
import androidx.lifecycle.repeatOnLifecycle

@Composable fun Tianyi(modifier:Modifier=Modifier) {Image(painterResource(R.drawable.companion_tianyi),"天依陪着你",modifier,contentScale=ContentScale.Fit)}
private fun greeting(hour:Int)=when(hour){in 5..10->"早上好";in 11..13->"中午好";in 14..17->"下午好";in 18..22->"晚上好";else->"夜深了"}

@Composable fun CloudHome(state:AppUiState,vm:AppViewModel,start:(RunMode)->Unit,returnToRun:()->Unit,settings:()->Unit) {
    val s=state.settings
    val owner=androidx.lifecycle.compose.LocalLifecycleOwner.current
    val now by produceState(LocalDateTime.now(),owner) {
        owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while(true) {value=LocalDateTime.now();vm.refreshCompanion();kotlinx.coroutines.delay(30_000)}
        }
    }
    var modeName by rememberSaveable {mutableStateOf(s.legacyMode.takeUnless {it==RunMode.CUSTOM}?.name ?: RunMode.GUIDE.name)}
    val mode=RunMode.fromStored(modeName)
    var target by rememberSaveable {mutableStateOf(false)};var preparation by rememberSaveable {mutableStateOf(false)}
    var plan by rememberSaveable {mutableStateOf(false)};var discard by rememberSaveable {mutableStateOf(false)}
    val todayPlan=state.plans[state.today]
    val streak=remember(state.workouts,state.today){RunStreaks.calculate(state.workouts,state.today)}
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact=maxHeight<620.dp
        val density=LocalDensity.current
        var targetHeight by remember {mutableStateOf(if(mode.hasGoal)330.dp else 280.dp)}
        // Reserve the measured target card height so its bottom is never clipped above navigation.
        val heroHeight=(maxHeight-targetHeight-96.dp).coerceAtLeast(if(compact)150.dp else 220.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Text("洛天依陪跑",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
                IconButton(onClick=settings) {Icon(Icons.Outlined.Settings,"设置")}
            }
            if(state.busy)ActiveWorkoutCard(state,returnToRun)
            if(state.run.recoveryError.isNotEmpty())Panel("恢复上次记录") {Text(state.run.recoveryError);Row {TextButton(onClick=vm::retryRecovery){Text("重试恢复")};TextButton(onClick={discard=true}){Text("放弃上次记录")}}}
            Row(Modifier.fillMaxWidth().heightIn(min=heroHeight),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Surface(shape=RoundedCornerShape(50.dp),color=androidx.compose.ui.graphics.Color.White.copy(alpha=.75f)) {Text(streak.label,color=androidx.compose.ui.graphics.Color(0xFF297493),fontSize=11.sp,modifier=Modifier.padding(horizontal=10.dp,vertical=4.dp))}
                    Text("${greeting(now.hour)}，${s.nickname}",fontSize=25.sp,lineHeight=31.sp,fontWeight=FontWeight.Bold)
                    Text(state.dailyLine.ifEmpty {"天依在这里等你，准备好了就随时朝前出发。"},fontSize=12.sp,lineHeight=20.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.testTag("daily-home-line"))
                }
                val companion=when(streak.iconIndex) {
                    1->R.drawable.companion_streak1;2->R.drawable.companion_streak2
                    3->R.drawable.companion_streak3;4->R.drawable.companion_streak4
                    else->R.drawable.companion_streak0
                }
                Image(painterResource(companion),"连续跑步状态 · ${streak.label}",Modifier.width(if(compact)124.dp else 142.dp).height(if(compact)148.dp else 172.dp).testTag("home-streak-companion"),contentScale=ContentScale.Fit)
            }
            GlassPanel(Modifier.onSizeChanged {targetHeight=with(density){it.height.toDp()}}) {
                Column(Modifier,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Text(todayPlan?.let {"今日计划 · ${it.label}"} ?: "给今天定个小目标",modifier=Modifier.weight(1f),style=MaterialTheme.typography.labelLarge)
                        if(todayPlan!=null)TextButton(onClick={vm.applyPlan(todayPlan){modeName=it.name}},enabled=!state.busy) {Text("按计划跑",fontSize=12.sp)}
                        TextButton(onClick={plan=true}) {Text("调整",fontSize=12.sp)}
                    }
                    HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.3f))
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        listOf(RunMode.GUIDE,RunMode.FOLLOW,RunMode.DISTANCE,RunMode.TIMED).forEach {m->
                            FilledTonalButton(onClick={modeName=m.name;if(m!=RunMode.TIMED)vm.setLegacyMode(m)},enabled=state.settingsLoaded && !state.busy,shape=RoundedCornerShape(11.dp),colors=ButtonDefaults.filledTonalButtonColors(containerColor=if(mode==m)LuoBlue.copy(alpha=.35f) else MaterialTheme.colorScheme.surface.copy(alpha=.3f)),contentPadding=PaddingValues(horizontal=2.dp,vertical=10.dp),modifier=Modifier.weight(1f)) {Text(m.label,fontSize=11.sp,maxLines=1)}
                        }
                    }
                    if(mode.hasGoal)Row(Modifier.fillMaxWidth().clickable(enabled=!state.busy){target=true}.padding(vertical=8.dp).testTag("home-goal"),verticalAlignment=Alignment.CenterVertically) {
                        Text(if(mode==RunMode.TIMED)"主体时长" else "目标距离",modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                        Text(if(mode==RunMode.TIMED)"${s.timedMinutes} 分钟" else String.format(Locale.ROOT,"%.1f km",s.distanceKm),fontSize=32.sp,fontWeight=FontWeight.Bold)
                        Icon(Icons.Outlined.Edit,"修改目标",Modifier.padding(start=6.dp).size(16.dp))
                    }
                    // GUIDE/FOLLOW intentionally have no training-method row.
                    if(mode.hasGoal || mode==RunMode.FOLLOW)TextButton(onClick={preparation=true},enabled=!state.busy,modifier=Modifier.align(Alignment.CenterHorizontally)) {Text("热身 ${s.warmupMinutes} 分钟 · 放松 ${s.cooldownMinutes} 分钟 ›",fontSize=12.sp)}
                    if(mode==RunMode.GUIDE)StageRatios(s,vm)
                    Button(onClick={start(mode)},enabled=state.settingsLoaded && !state.busy && !state.backupRunning && !state.recovering && state.run.saveError.isEmpty() && state.run.recoveryError.isEmpty(),modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {Text("开始跑步",fontSize=17.sp,fontWeight=FontWeight.SemiBold)}
                }
            }
            if(state.run.saveError.isNotEmpty())Panel("记录保存失败") {Text(state.run.saveError);Button(onClick=vm::retrySave){Text("重试保存记录")}}
        }
    }
    if(target)GoalTargetDialog(mode,s,vm){target=false}
    if(preparation)AlertDialog(onDismissRequest={preparation=false},title={Text("热身与放松")},text={Column {
        IntegerSlider("热身分钟（0 为跳过）",s.warmupMinutes,0..15){v->vm.settings{it.copy(warmupMinutes=v)}}
        IntegerSlider("放松分钟（0 为跳过）",s.cooldownMinutes,0..15){v->vm.settings{it.copy(cooldownMinutes=v)}}
        Text(if(mode==RunMode.FOLLOW)"结束时可选择先进入放松" else "热身和放松不计入主体目标",style=MaterialTheme.typography.bodySmall)
    }},confirmButton={TextButton(onClick={preparation=false}){Text("完成")}})
    if(plan)PlanDialog(state,vm,state.today){plan=false}
    if(discard)AlertDialog(onDismissRequest={discard=false},title={Text("放弃上次未恢复的记录？")},text={Text("已保存的历史不受影响；放弃后无法恢复这条中断记录。")},confirmButton={TextButton(onClick={discard=false;vm.discardRecovery()}){Text("确认放弃")}},dismissButton={TextButton(onClick={discard=false}){Text("取消")}})
}

@Composable fun GoalTargetDialog(mode:RunMode,s:AppSettings,vm:AppViewModel,close:()->Unit) {
    var value by rememberSaveable {mutableStateOf(if(mode==RunMode.TIMED)s.timedMinutes.toString() else s.distanceKm.toString())}
    val number=value.toDoubleOrNull();val valid=number!=null && number.isFinite() && if(mode==RunMode.TIMED)number in 5.0..60.0 && number%1==0.0 else number in .1..100.0
    FullDialog(if(mode==RunMode.TIMED)"主体时长" else "目标距离",close,compact=true) {
        OutlinedTextField(value,{value=it},label={Text(if(mode==RunMode.TIMED)"分钟（5–60）" else "距离（0.1–100 km）")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,isError=!valid,modifier=Modifier.fillMaxWidth())
        Text("目标只计算主体跑步",style=MaterialTheme.typography.bodySmall)
        Button(enabled=valid,onClick={if(mode==RunMode.TIMED)vm.setTimedMinutes(number!!.toInt()) else vm.settings{it.copy(distanceKm=number!!)};close()},modifier=Modifier.fillMaxWidth()){Text("保存")}
    }

}

@Composable fun PlanDialog(state:AppUiState,vm:AppViewModel,initial:LocalDate,close:()->Unit) {
    var date by remember {mutableStateOf(initial)};var kind by remember {mutableStateOf(state.plans[initial]?.kind ?: "time")}
    var value by remember {mutableStateOf(state.plans[initial]?.value?.let{if(kind=="time")it.toInt().toString() else it.toString()} ?: "30")}
    var allWeek by remember {mutableStateOf(false)}
    LaunchedEffect(date) {val p=state.plans[date];kind=p?.kind ?: "time";value=p?.value?.let{if(kind=="time")it.toInt().toString() else it.toString()} ?: "30"}

    val v=value.toDoubleOrNull();val valid=v!=null && v.isFinite() && if(kind=="time")v in 5.0..60.0 && v%1==0.0 else v in .1..100.0
    FullDialog("制定每日计划",close) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            IconButton(onClick={date=date.minusDays(7)}){Icon(Icons.Outlined.ChevronLeft,"上一周")}
            Text("${date.year} 年 ${date.monthValue} 月")
            IconButton(onClick={date=date.plusDays(7)}){Icon(Icons.Outlined.ChevronRight,"下一周")}
        }
        val monday=date.minusDays((date.dayOfWeek.value-1).toLong())
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {(0..6).forEach {i->val d=monday.plusDays(i.toLong());TextButton(onClick={date=d;val p=state.plans[d];kind=p?.kind ?: "time";value=p?.value?.let {if(kind=="time")it.toInt().toString() else it.toString()} ?: "30"},contentPadding=PaddingValues(2.dp),modifier=Modifier.weight(1f)) {Column(horizontalAlignment=Alignment.CenterHorizontally){Text(listOf("一","二","三","四","五","六","日")[i],fontSize=11.sp);Text(d.dayOfMonth.toString(),fontWeight=if(d==date)FontWeight.Bold else FontWeight.Normal,color=if(d==date)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)}}}}
        Text("${date.monthValue}月${date.dayOfMonth}日 · ${state.plans[date]?.label ?: "未设计划"}",style=MaterialTheme.typography.titleMedium)
        Row {FilterChip(kind=="time",{kind="time";value="30"},label={Text("定时间")});Spacer(Modifier.width(8.dp));FilterChip(kind=="distance",{kind="distance";value="5"},label={Text("定距离")})}
        OutlinedTextField(value,{value=it},label={Text(if(kind=="time")"主体分钟（5–60）" else "主体距离（0.1–100 km）")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),isError=!valid,singleLine=true,textStyle=LocalTextStyle.current.copy(fontSize=32.sp,fontWeight=FontWeight.Bold,textAlign=androidx.compose.ui.text.style.TextAlign.Center),modifier=Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            (if(kind=="time")listOf(15,20,30,45) else listOf(1,3,5,10)).forEach {quick->
                OutlinedButton(onClick={value=quick.toString()},modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=2.dp)) {Text("$quick ${if(kind=="time")"分" else "km"}",fontSize=11.sp)}
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically){Checkbox(allWeek,{allWeek=it});Text("应用到本周每天")}
        Button(onClick={val p=DailyPlan(kind,v!!);if(allWeek)(0..6).forEach {vm.savePlan(monday.plusDays(it.toLong()),p)} else vm.savePlan(date,p);close()},enabled=valid,modifier=Modifier.fillMaxWidth()){Text("保存计划")}
        TextButton(onClick={vm.savePlan(date,null);close()}){Text("设为休息日")}
    }
}

@Composable fun CheckinScreen(state:AppUiState,vm:AppViewModel) {
    var month by remember {mutableStateOf(state.today.withDayOfMonth(1))};var chosen by remember {mutableStateOf(state.today)};var plan by remember {mutableStateOf(false)}
    val zone=ZoneId.systemDefault();val grouped=remember(state.workouts,zone){state.workouts.groupBy{Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate()}}
    val streak=RunStreaks.calculate(state.workouts,state.today)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Header("和天依，把坚持记下来")
        GlassPanel {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {Text(streak.days.toString().padStart(2,'0'),fontSize=34.sp,fontWeight=FontWeight.Bold);Text("连续运动 / 天",fontSize=10.sp)}
                Image(painterResource(R.drawable.companion_checkin),"打卡天依",Modifier.size(110.dp),contentScale=ContentScale.Fit)
                val monday=state.today.minusDays((state.today.dayOfWeek.value-1).toLong())
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {Text(grouped.keys.count{it>=monday && it<=state.today}.toString(),fontSize=30.sp,fontWeight=FontWeight.Bold);Text("本周运动 / 天",fontSize=10.sp)}
            }
        }
        GlassPanel(spacing=2.dp) {
            Text("陪伴日历",style=MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                IconButton(onClick={month=month.minusMonths(1)}){Icon(Icons.Outlined.ChevronLeft,"上个月")};Text("${month.year}年${month.monthValue}月");IconButton(onClick={month=month.plusMonths(1)}){Icon(Icons.Outlined.ChevronRight,"下个月")}
            }
            Row {listOf("一","二","三","四","五","六","日").forEach {Text(it,Modifier.weight(1f),fontSize=12.sp,textAlign=androidx.compose.ui.text.style.TextAlign.Center)}}
            val offset=month.dayOfWeek.value-1;val count=month.lengthOfMonth()
            for(row in 0 until (offset+count+6)/7)Row(Modifier.fillMaxWidth()) {
                for(col in 0..6){val day=row*7+col-offset+1
                    Box(Modifier.weight(1f).height(36.dp),contentAlignment=Alignment.Center) {if(day in 1..count){val d=month.withDayOfMonth(day);val done=grouped[d].orEmpty().isNotEmpty()
                        Column(Modifier.size(34.dp).clip(CircleShape).background(if(d==chosen)LuoBlue.copy(alpha=.3f) else androidx.compose.ui.graphics.Color.Transparent).clickable {chosen=d},horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                            Text(day.toString(),fontSize=12.sp,fontWeight=if(done)FontWeight.Bold else FontWeight.Normal)
                            if(done)Box(Modifier.size(3.dp).background(RunOrange,CircleShape))
                        }
                    }}
                }
            }
            Row(Modifier.fillMaxWidth().padding(top=6.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                Text("● 已完成运动",fontSize=10.sp,color=RunOrange)
                Text("本月 ${grouped.keys.count{it.year==month.year && it.month==month.month}} 天",fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val records=grouped[chosen].orEmpty();val daily=state.plans[chosen]
        Panel("${chosen.monthValue}月${chosen.dayOfMonth}日 · ${if(chosen>state.today)"尚未到来" else if(records.isEmpty())"待完成" else "已运动"}") {
            if(records.isNotEmpty())Text("${distance(records.sumOf{it.gpsMeters})} · ${duration(records.sumOf{it.elapsedMillis})}")
            if(daily!=null){val progress=planProgress(daily,records);Text("计划 ${daily.label} · ${if(progress>=daily.value)"已达成" else "${(progress/daily.value*100).toInt()}%"}");LinearProgressIndicator(progress={(progress/daily.value).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())}
            Row {TextButton(onClick={plan=true}){Text("制定计划")};records.firstOrNull()?.let {r->TextButton(onClick={vm.detail(r)}){Text("查看记录")}}}
        }
        Spacer(Modifier.height(18.dp))
    }
    if(plan)PlanDialog(state,vm,chosen){plan=false}
}

@Composable fun CloudRun(state:AppUiState,vm:AppViewModel,minimize:()->Unit) {
    val r=state.run;val t=r.training;val g=t.goal;var more by rememberSaveable{mutableStateOf(false)};var end by rememberSaveable{mutableStateOf(false)}
    val paused=t.phase==RunPhase.PAUSED
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=minimize){Icon(Icons.Outlined.ChevronLeft,"收起跑步界面")}
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                Text(if(r.calculatingTempo)"正在计算自动节拍" else if(t.phase==RunPhase.PREPARING)"GPS 预热" else if(paused)"已暂停" else t.stageName,fontWeight=FontWeight.SemiBold)
                Text(if(r.calculatingTempo)"准备完成后进入 GPS 预热" else if(t.mode==RunMode.TIMED)"主体目标 · ${t.totalMs/60000} 分钟" else if(t.mode==RunMode.DISTANCE)"主体目标 · ${distance(t.targetMeters)}" else t.mode.label,fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick={more=true}){Icon(Icons.Outlined.MoreHoriz,"更多数据")}
        }
        if(t.totalMs>0 || t.targetMeters>0) {
            val ratio=if(t.targetMeters>0)(g?.mainMeters ?: 0.0)/t.targetMeters else (g?.mainMs ?: t.elapsedMs).toDouble()/t.totalMs.coerceAtLeast(1)
            LinearProgressIndicator(progress={ratio.toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
            val remain=when {g!=null && g.section!=WorkoutSection.MAIN->"${g.section.label}剩余 ${duration(g.sectionRemainingMs)}";t.targetMeters>0->"主体剩余 ${distance((t.targetMeters-(g?.mainMeters ?: 0.0)).coerceAtLeast(0.0))}";else->"剩余 ${duration((t.totalMs-(g?.mainMs ?: t.elapsedMs)).coerceAtLeast(0))}"}
            Text(remain,fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.align(Alignment.End))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().testTag("run-hero")) {
            val small=maxHeight<340.dp;val availableWidth=maxWidth.value
            Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceEvenly) {
                Text(if(state.subtitle.isNotBlank())"天依：${state.subtitle}" else run {if(paused)"歇一歇也没关系，天依等你。" else "按自己的节奏来，天依陪着你。"},fontSize=12.sp,lineHeight=18.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=3,overflow=TextOverflow.Ellipsis)
                Image(painterResource(R.drawable.companion_running),"天依向右跑步",Modifier.height(if(small)94.dp else 180.dp).fillMaxWidth().testTag("running-companion"),contentScale=ContentScale.Fit)
                val d=String.format(Locale.ROOT,"%.2f",r.gpsMeters/1000)
                val p=pace(r.pace.takeIf{t.phase==RunPhase.RUNNING && r.gpsFresh})
                val scale=LocalDensity.current.fontScale
                val size=minOf(46f,(availableWidth-20)/2/(maxOf(d.length,p.length)*.64f*scale)).coerceAtLeast(16f)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).testTag("run-distance"),horizontalAlignment=Alignment.CenterHorizontally) {Text(d,fontSize=size.sp,fontWeight=FontWeight.Bold,maxLines=1);Text("总距离 / km",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                    VerticalDivider(Modifier.height(40.dp),color=MaterialTheme.colorScheme.outline.copy(alpha=.3f))
                    Column(Modifier.weight(1f).testTag("run-live-pace"),horizontalAlignment=Alignment.CenterHorizontally) {Text(p,fontSize=size.sp,fontWeight=FontWeight.Bold,maxLines=1);Text("实时配速 / min/km",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    Text("${if(g!=null)"主体时间" else "运动时间"} ${duration(g?.mainMs ?: t.elapsedMs)}",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                    Text("心率 ${r.heartRate ?: "--"} · 步频 ${if(t.elapsedMs>0)(r.steps*60000.0/t.elapsedMs).toInt() else "--"}",fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Icon(Icons.Outlined.MusicNote,null,Modifier.size(18.dp));Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)){Text(state.music.queue.getOrNull(state.music.index)?.title ?: "还没有音乐",fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis);Text(state.music.error.ifEmpty{"本地音乐"},fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)}
            IconButton(onClick=vm::toggleMusic,enabled=state.music.queue.isNotEmpty()){Icon(if(state.music.playing)Icons.Outlined.Pause else Icons.Outlined.PlayArrow,if(state.music.playing)"暂停音乐" else "播放音乐")}
            IconButton(onClick=vm::next,enabled=state.music.queue.isNotEmpty()){Icon(Icons.Outlined.SkipNext,"下一首")}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
            Button(onClick={vm.runCommand(if(t.phase==RunPhase.PREPARING)"SKIP" else if(paused)"RESUME" else "PAUSE")},enabled=!r.calculatingTempo && t.phase in listOf(RunPhase.PREPARING,RunPhase.RUNNING,RunPhase.PAUSED),modifier=Modifier.weight(1f).heightIn(min=56.dp)) {Icon(if(paused || t.phase==RunPhase.PREPARING)Icons.Outlined.PlayArrow else Icons.Outlined.Pause,null);Spacer(Modifier.width(8.dp));Text(if(r.calculatingTempo)"正在准备训练…" else if(t.phase==RunPhase.PREPARING)"跳过等待，开始训练" else if(paused)"继续跑步" else "暂停跑步",fontSize=16.sp)}
            OutlinedButton(onClick={end=true;vm.runCommand("END_HINT")},modifier=Modifier.heightIn(min=56.dp),contentPadding=PaddingValues(14.dp)){Text(if(t.phase==RunPhase.PREPARING)"取消" else "结束")}
        }
        TextButton(onClick={more=true},modifier=Modifier.align(Alignment.End).height(32.dp)){Text("更多数据",fontSize=11.sp)}
    }
    if(more)FullDialog("本次活动 · 更多数据",{more=false}) {
        Metrics(duration(t.elapsedMs),"总活动时间",distance(r.gpsMeters),"总活动距离")
        Metrics(r.steps.toString(),"总步数",cadence(if(t.elapsedMs>0)r.steps*60000.0/t.elapsedMs else null),"平均步频")
        Metrics(stride(if(r.gpsSteps>0)r.gpsStepMeters/r.gpsSteps else null),"平均步幅","${t.bpm}","节拍 BPM")
        if(state.settings.withWearable)HeartRateView(r.heartRate,state.settings,t.phase==RunPhase.RUNNING)
        g?.let {Panel("分段记录") {Text("热身 ${duration(it.warmupMs)} · ${distance(it.warmupMeters)}\n主体 ${duration(it.mainMs)} · ${distance(it.mainMeters)}\n放松 ${duration(it.cooldownMs)} · ${distance(it.cooldownMeters)}")
            if(it.section==WorkoutSection.WARMUP)TextButton(onClick={vm.runCommand("SKIP_WARMUP");more=false}){Text("跳过热身，进入主体")}
            if(t.mode==RunMode.DISTANCE && it.section==WorkoutSection.MAIN)Text(it.etaMs?.let{eta->"预计主体剩余 ${duration(eta)}"} ?: "等待有效 GPS 数据")
        }}
        Text(r.status);r.accuracy?.let{Text("GPS 精度约 ${it.toInt()} 米")}
        if(r.saveError.isNotEmpty()){Text(r.saveError);Button(onClick=vm::retrySave){Text("重试保存记录")}}
    }
    if(end)AlertDialog(onDismissRequest={end=false},title={Text(if(t.phase==RunPhase.PREPARING)"取消本次准备？" else "结束本次训练？")},text={Text(if(g!=null && !g.completed)"主体目标尚未完成，将保存实际完成量及分段明细。" else "结束后保存本次活动记录。")},confirmButton={TextButton(onClick={end=false;vm.runCommand("FINISH")}){Text(if(t.phase==RunPhase.PREPARING)"确认取消" else "结束并保存")}},dismissButton={Column {if(t.mode==RunMode.FOLLOW && t.phase==RunPhase.RUNNING && t.stageIndex!=3)TextButton(onClick={end=false;vm.runCommand("COOLDOWN")}){Text("先进入放松")};TextButton(onClick={end=false}){Text("继续训练")}}})
}
