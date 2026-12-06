package com.luotianyi.running.nativeapp.ui
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.luotianyi.running.nativeapp.data.*
import com.luotianyi.running.nativeapp.BuildConfig
import com.luotianyi.running.nativeapp.domain.TempoRecommendations
import kotlin.math.roundToInt

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
@Composable fun SettingsScreen(state:AppUiState,vm:AppViewModel,scan:()->Unit,bluetoothSettings:()->Unit) {
    val s=state.settings
    val tempo=remember(s,state.workouts) {TempoRecommendations.calculate(s,state.workouts)}
    val nextTempo=if(s.tempoMode=="auto")s.copy(autoBaseBpm=tempo.baseBpm).trainingMaxBpm else s.trainingMaxBpm
    var profile by rememberSaveable {mutableStateOf(false)}
    var backgroundDialog by rememberSaveable {mutableStateOf(false)}
    var section by rememberSaveable {mutableStateOf("")}
    val avatarPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri->if(uri!=null)vm.avatar(uri)}
    val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {uris->vm.addBackgrounds(uris)}
    val backupWriter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {uri->if(uri!=null)vm.export(uri)}
    val backupReader=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri->if(uri!=null)vm.importBackup(uri)}
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=22.dp),verticalArrangement=Arrangement.spacedBy(13.dp),contentPadding=PaddingValues(bottom=22.dp)) {
        item {Header("我的陪跑设置","个性化与设备")}
        item {GlassPanel(Modifier.clickable {profile=true}) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                val image=localPicture(s.avatar)
                if(image!=null)Image(image,"头像",Modifier.size(54.dp).clip(CircleShape),contentScale=ContentScale.Crop) else Tianyi(Modifier.size(54.dp))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Text(s.nickname,fontWeight=FontWeight.SemiBold)
                    Text("今天也一起迈出每一步。",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight,"编辑资料",Modifier.size(18.dp))
            }
        }}
        item {SettingGroup("外观与背景") {
            SettingLink("导入背景与毛玻璃",Icons.Outlined.Image,"可调模糊 / 透光") {backgroundDialog=true}
            HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.25f))
            SettingLink("每日计划",Icons.Outlined.CalendarMonth,"定时间 / 定距离") {section="plan"}
        }}
        item {SettingGroup("设备与训练") {
            SettingLink("最大节拍 BPM",Icons.Outlined.Speed,"${if(s.tempoMode=="auto")"自动 · " else ""}$nextTempo") {section="tempo"}
            HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.25f))
            SettingLink("蓝牙心率设备",Icons.Outlined.Bluetooth,state.hr.label.take(10)) {section="ble"}
            HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.25f))
            SettingLink("心率与运动提醒",Icons.Outlined.FavoriteBorder) {section="reminders"}
            HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.25f))
            SettingLink("随机鼓励与聊天频率",Icons.Outlined.RecordVoiceOver,when(s.chatFrequency){"off"->"关闭";"sparse"->"稀疏";"dense"->"密集";else->"标准"}) {section="encouragement"}
        }}
        item {SettingGroup("声音") {
            CompactVolume("总音量",s.masterVolume) {v->vm.settings {it.copy(masterVolume=v)}}
            CompactVolume("天依语音",s.voiceVolume) {v->vm.settings {it.copy(voiceVolume=v)}}
            CompactVolume("音乐",s.musicVolume) {v->vm.settings {it.copy(musicVolume=v)}}
            CompactVolume("节拍器",s.beatVolume) {v->vm.settings {it.copy(beatVolume=v)}}
            SettingLink("节拍器音色",Icons.Outlined.GraphicEq,if(s.beatTone=="wood")"木块" else "电子") {section="tone"}
        }}
        item {SettingGroup("更多") {
            SettingLink("备份与恢复",Icons.Outlined.Backup) {section="backup"}
            SettingLink("健康小知识",Icons.Outlined.Info) {section="health"}
            SettingLink("关于洛天依陪跑",Icons.Outlined.FavoriteBorder,BuildConfig.VERSION_NAME) {section="about"}
        }}
        item {Text("原项目作者：Cory · 原生版作者：绿卫",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.fillMaxWidth())}
    }
    if(profile)ProfileDialog(s,vm,{profile=false}, {avatarPicker.launch(arrayOf("image/*"))})
    if(section=="tempo")TrainingTempoDialog(state,{section=""}) {mode,value,boost->vm.settings {it.copy(tempoMode=mode,maxBpm=value,cadenceBoost=boost)}}
    if(section=="plan")PlanDialog(state,vm,state.today){section=""}
    if(section=="backup")FullDialog("备份与恢复",{section=""},canClose=!state.backupRunning,compact=true) {
        val available=!state.busy && !state.recovering && !state.importProgress.running && !state.backupRunning
        Text("备份包含训练记录、歌单关联、设置与每日计划。音频和背景图片需另外保留。",style=MaterialTheme.typography.bodySmall)
        Button(onClick={backupWriter.launch("洛天依陪跑-备份-${java.time.LocalDate.now()}.json")},enabled=available,modifier=Modifier.fillMaxWidth()) {Text("导出备份")}
        OutlinedButton(onClick={backupReader.launch(arrayOf("application/json","text/plain","application/octet-stream"))},enabled=available,modifier=Modifier.fillMaxWidth()) {Text("恢复备份")}
        Text("恢复会合并记录和歌单，并应用备份中的设置与计划；歌曲需先导入本机以匹配歌单。",style=MaterialTheme.typography.bodySmall)
        if(!available && !state.backupRunning)Text("请先结束训练和文件导入，等待记录恢复完成。",style=MaterialTheme.typography.bodySmall)
        if(state.backupRunning)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(state.backupStatus.isNotEmpty())Text(state.backupStatus,style=MaterialTheme.typography.bodySmall)
    }
    if(section=="ble")FullDialog("心率设备",{section=""},compact=false) {
ToggleRow("有心率穿戴设备",s.withWearable,!state.busy) {enabled->vm.settings {it.copy(withWearable=enabled)};if(!enabled)vm.disconnect()}
            Text(state.hr.label)
            if(state.hr.error.isNotEmpty())Text(state.hr.error,color=MaterialTheme.colorScheme.error)
            if(s.withWearable) {
                Row {Button(onClick=scan,enabled=!state.hr.scanning) {Text(if(state.hr.scanning)"正在扫描…" else "扫描心率设备")};TextButton(onClick=vm::disconnect) {Text("断开")}}
                state.hr.devices.forEach {device->OutlinedButton(onClick={vm.connect(device.address)},modifier=Modifier.fillMaxWidth()) {Text("${device.name} · ${device.address}")}}
                TextButton(onClick=bluetoothSettings) {Text("打开系统蓝牙设置")}
                Text("仅支持标准 BLE 心率广播。若连接失败，请在手环开启心率广播并断开其他 App。",style=MaterialTheme.typography.bodySmall)
            }
    }
    if(section=="reminders")FullDialog("心率区间与提醒",{section=""},compact=false) {
listOf("tanaka" to "Tanaka：208 − 0.7 × 年龄","classic" to "经典：220 − 年龄","custom" to "自定义最大心率").forEach {(key,label)->FilterChip(selected=s.hrFormula==key,onClick={vm.settings {it.copy(hrFormula=key)}},label={Text(label)})}
            if(s.hrFormula=="custom")NumberSetting("最大心率",s.customMaxHr,100..230) {value->vm.settings {it.copy(customMaxHr=value)}}
            NumberSetting("静息心率（0 表示不启用）",s.restingHr,0..120) {value->if(value==0 || value>=35)vm.settings {it.copy(restingHr=value)} else vm.message("静息心率需为 35–120，或填 0 关闭")}
            Text("最大心率 ${s.maxHr().roundToInt()}；${if(s.restingHr>0)"已启用心率储备法" else "按最大心率百分比划分区间"}",style=MaterialTheme.typography.bodySmall)
            ToggleRow("启用心率提醒与持续过高自动暂停",s.safetyEnabled) {v->vm.settings {it.copy(safetyEnabled=v)}}
            Text("90% 及以上提示放慢；持续 15 秒达到 100% 时暂停，需手动恢复。只使用最近 10 秒的有效心率，提醒不代替医疗判断。",style=MaterialTheme.typography.bodySmall)
Text("补水提醒")
            ChoiceRow(listOf("0" to "关闭","15" to "15分","20" to "20分","30" to "30分"),s.hydrationMinutes.toString()) {value->vm.settings {it.copy(hydrationMinutes=value.toInt())}}
            ToggleRow("高温模式：补水间隔缩短 25%",s.highTemp) {v->vm.settings {it.copy(highTemp=v)}}
    }
    if(section=="encouragement")FullDialog("随机鼓励与聊天频率",{section=""},compact=true) {
ChoiceRow(listOf("off" to "关闭","sparse" to "稀疏","standard" to "标准","dense" to "密集"),s.chatFrequency) {value->vm.settings {it.copy(chatFrequency=value)}}
            Text("稀疏约 90–140 秒，标准约 35–55 秒，密集约 18–30 秒；提醒后会稍作间隔。关闭后仍保留阶段提示及已启用的运动提醒。",style=MaterialTheme.typography.bodySmall)

    }
    if(section=="health")FullDialog("健康小知识",{section=""},compact=false) {
listOf("最大心率为什么有不同公式" to "最大心率公式是人群估计值，个人可能有较大差异。Tanaka 公式为 208 − 0.7 × 年龄。参考：Tanaka et al., 2001。","训练后怎样安排恢复" to "训练后补充水分和正常饮食，根据疲劳程度安排休息，高强度训练后给身体充分恢复时间。参考：ACSM 运动测试与处方指南。","先热身，再逐步提高强度" to "动态活动关节与渐进热身，避免突然加速。参考：ACSM 运动测试与处方指南。","结束后慢走与拉伸" to "逐渐降低强度，慢走调整呼吸，再进行轻柔静态拉伸。参考：ACSM 运动测试与处方指南。","心率区间怎么看" to "60–70% 燃脂，70–80% 有氧，80–90% 无氧；最大心率计算是估计值，应结合身体感受。","补水与炎热天气" to "根据出汗、气温和个人感受补水；提醒只是辅助，不应等到提醒才处理不适。").forEach {(title,text)->var expanded by rememberSaveable(title) {mutableStateOf(false)};TextButton(onClick={expanded=!expanded}) {Text(title)};if(expanded)Text(text,style=MaterialTheme.typography.bodySmall)}
    }
    if(section=="about")FullDialog("关于洛天依陪跑",{section=""},compact=false) {
Text("原生版作者：绿卫",style=MaterialTheme.typography.bodyMedium)
            Text("版本 ${BuildConfig.VERSION_NAME}",color=RunOrange)
            Text("原项目作者：Cory\n哔哩哔哩：本人内心十分开朗\n代码协议：MIT License\nGPT-SoVITS 模型：只想干饭的麦克斯韦妖\n洛天依声音与形象版权：上海禾念信息科技有限公司",style=MaterialTheme.typography.bodySmall)
            Text("项目：github.com/w8888-hh/luotianyi-running-app\n语音模型：github.com/xdedmmc2/GPT-SoVITS-Luo-Tianyi",style=MaterialTheme.typography.bodySmall)
    }
    if(section=="tone")FullDialog("节拍器音色",{section=""},compact=true) {
        ChoiceRow(listOf("wood" to "木块","click" to "电子"),s.beatTone,vm::previewTone)
        Text("空闲时选择音色会试听两拍；训练中只更换音色。",style=MaterialTheme.typography.bodySmall)
    }
    if(backgroundDialog)FullDialog("背景与毛玻璃",{backgroundDialog=false}) {
        Text("画面效果",style=MaterialTheme.typography.titleSmall)
        DisplayTier.entries.forEach {tier->FilterChip(selected=s.displayTier==tier,onClick={vm.setDisplayTier(tier)},label={Text("${tier.label} · ${tier.description}")})}
        IntegerSlider("模糊程度",s.glassBlur,0..32) {v->vm.settings {it.copy(glassBlur=v)}}
        IntegerSlider("白色覆层 %",s.glassVeil,20..80) {v->vm.settings {it.copy(glassVeil=v)}}
        state.backgrounds.chunked(2).forEach {row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {row.forEach {entry->Card(onClick={vm.settings {it.copy(background=entry.id)}},modifier=Modifier.weight(1f)) {Column(Modifier.padding(8.dp)) {val image=localPicture(entry.path);if(image!=null)Image(image,null,Modifier.fillMaxWidth().height(120.dp),contentScale=ContentScale.Crop) else Box(Modifier.fillMaxWidth().height(120.dp));Text((if(s.background==entry.id)"✓ " else "")+entry.name)}}}}}
        Button(onClick={imagePicker.launch(arrayOf("image/*"))}) {Text("添加自选图片（可多选）")}
        state.backgrounds.find {it.id==s.background && it.id.startsWith("custom:")}?.let {entry->TextButton(onClick={vm.deleteBackground(entry)}) {Text("删除当前自选图",color=MaterialTheme.colorScheme.error)}}
        Text("图片会缩小保存到本机，内置图来自原项目图库。",style=MaterialTheme.typography.bodySmall)
    }
}
@Composable private fun TrainingTempoDialog(state:AppUiState,close:()->Unit,save:(String,Int,Boolean)->Unit) {
    val s=state.settings
    var value by rememberSaveable {mutableStateOf(s.maxBpm.toString())}
    var mode by rememberSaveable {mutableStateOf(s.tempoMode)}
    var boost by rememberSaveable {mutableStateOf(s.cadenceBoost)}
    val bpm=value.toIntOrNull()
    val valid=mode=="auto" || (bpm!=null && bpm in 60..220)
    val draft=s.copy(tempoMode=mode,maxBpm=bpm?.takeIf {it in 60..220} ?: s.maxBpm,cadenceBoost=boost)
    val recommendation=remember(draft,state.workouts) {TempoRecommendations.calculate(draft,state.workouts)}
    val effective=if(mode=="auto")draft.copy(autoBaseBpm=recommendation.baseBpm) else draft
    FullDialog("训练节拍",close,compact=true) {
        ChoiceRow(listOf("manual" to "手动设定","auto" to "前五次跑步"),mode) {mode=it}
        if(mode=="manual")OutlinedTextField(value,{value=it},label={Text("最大节拍 BPM")},singleLine=true,
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),isError=!valid,
            supportingText={Text("60–220 BPM")},modifier=Modifier.fillMaxWidth())
        else {
            Text("最近 ${recommendation.runs}/5 次有效跑步 · 主体样本 ${recommendation.millis/60_000} 分钟",style=MaterialTheme.typography.bodyMedium)
            recommendation.observedBpm?.let {Text("加权平均步频 ${it.roundToInt()} 步/分",style=MaterialTheme.typography.bodySmall)}
            Text(if(recommendation.ready)"按有效主体时间加权并平滑调整。" else "需至少 2 次、累计 20 分钟有效主体样本；暂用${if(s.autoBaseBpm!=null)"上次计算值" else "手动设定值"}。",style=MaterialTheme.typography.bodySmall)
            Text("热身、放松、异常计步、提高步频训练及已排除的记录不参与计算。",style=MaterialTheme.typography.bodySmall)
        }
        ToggleRow("提高步频训练",boost) {boost=it}
        Text("开启后基础 BPM × 1.05，四舍五入，最高 220 BPM。",style=MaterialTheme.typography.bodySmall)
        if(valid) {
            Text("基础上限 ${effective.baseMaxBpm.roundToInt()} BPM · 本次上限 ${effective.trainingMaxBpm} BPM",style=MaterialTheme.typography.bodyMedium)
            Text("热身 ${effective.warmupBpm} → ${effective.trainingMaxBpm} BPM · 主体 ${effective.trainingMaxBpm} BPM",style=MaterialTheme.typography.bodyMedium)
        }
        Text("保留原有热身曲线与阶段安排，下次开跑生效。",style=MaterialTheme.typography.bodySmall)
        Button(onClick={save(mode,draft.maxBpm,boost);close()},enabled=valid,modifier=Modifier.fillMaxWidth()) {Text("保存节拍")}
    }
}
@Composable private fun ProfileDialog(s:AppSettings,vm:AppViewModel,close:()->Unit,avatar:()->Unit) {
    var name by rememberSaveable {mutableStateOf(s.nickname)};var age by rememberSaveable {mutableStateOf(s.age.toString())};var height by rememberSaveable {mutableStateOf(s.height.toString())};var weight by rememberSaveable {mutableStateOf(s.weight.toString())};var gender by rememberSaveable {mutableStateOf(s.gender)}
    FullDialog("个人资料",close) {
        TextButton(onClick=avatar) {Text("更换头像")}
        OutlinedTextField(name,{name=it},label={Text("昵称")},singleLine=true,modifier=Modifier.fillMaxWidth())
        listOf("年龄" to (age to {v:String->age=v}),"身高 cm" to (height to {v:String->height=v}),"体重 kg" to (weight to {v:String->weight=v})).forEach {(label,pair)->OutlinedTextField(pair.first,pair.second,label={Text(label)},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())}
        ChoiceRow(listOf("female" to "女","male" to "男"),gender) {gender=it}
        Button(onClick={val a=age.toIntOrNull();val h=height.toIntOrNull();val w=weight.toIntOrNull();if(name.isBlank() || a==null || a !in 4..100 || h==null || h !in 80..230 || w==null || w !in 20..250)vm.message("请填写有效昵称、年龄 4–100、身高 80–230 和体重 20–250") else {vm.settings {it.copy(nickname=name.trim(),age=a,height=h,weight=w,gender=gender)};close()}},modifier=Modifier.fillMaxWidth()) {Text("保存资料")}
    }
}
@Composable fun ToggleRow(label:String,value:Boolean,enabled:Boolean=true,change:(Boolean)->Unit) {Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {Text(label,modifier=Modifier.weight(1f).padding(top=12.dp));Switch(value,change,enabled=enabled)}}
@Composable fun ChoiceRow(choices:List<Pair<String,String>>,value:String,change:(String)->Unit) {Column {choices.chunked(3).forEach {row->Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {row.forEach {(key,label)->FilterChip(selected=value==key,onClick={change(key)},label={Text(label)})}}}}}
@Composable private fun VolumeSlider(label:String,value:Int,change:(Int)->Unit) {Column {IntegerSlider("$label %",value,0..100,change)}}
@Composable private fun NumberSetting(label:String,value:Int,range:IntRange,change:(Int)->Unit) {var text by remember(value) {mutableStateOf(value.toString())};Row(Modifier.fillMaxWidth()) {OutlinedTextField(text,{text=it},label={Text(label)},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true,modifier=Modifier.weight(1f));TextButton(onClick={text.toIntOrNull()?.takeIf {it in range}?.let(change)}) {Text("应用")}}}
