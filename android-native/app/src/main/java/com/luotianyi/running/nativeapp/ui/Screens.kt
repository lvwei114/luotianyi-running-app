package com.luotianyi.running.nativeapp.ui
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.luotianyi.running.nativeapp.data.*
import com.luotianyi.running.nativeapp.R
import com.luotianyi.running.nativeapp.domain.*
import java.util.Locale
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

fun duration(ms:Long):String="%02d:%02d".format(ms.coerceAtLeast(0)/60000,ms.coerceAtLeast(0)/1000%60)
fun distance(m:Double)=String.format(Locale.ROOT,"%.2f km",m/1000)
fun pace(seconds:Double?):String {if(seconds==null || !seconds.isFinite() || seconds<=0)return "--";val value=seconds.roundToInt();return "%d'%02d\"".format(value/60,value%60)}
fun cadence(value:Double?)=value?.let {"${it.roundToInt()} 步/分"} ?: "--"
fun stride(value:Double?)=value?.let {String.format(Locale.ROOT,"%.2f m/步",it)} ?: "--"
@Composable fun Header(title:String,subtitle:String="") {Column(Modifier.padding(top=22.dp,bottom=4.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {if(subtitle.isNotBlank())Text(subtitle,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(title,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)}}
@Composable fun Panel(title:String,content:@Composable ColumnScope.()->Unit) {GlassPanel {Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold);content()}}
@Composable fun Metrics(first:String,label:String,second:String,other:String) {Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)) {DataCell(first,label,Modifier.weight(1f));DataCell(second,other,Modifier.weight(1f))}}
@Composable internal fun HomeGreetingHeader(nickname:String,hour:Int,streak:RunStreak?) {
    val measurer=rememberTextMeasurer()
    val titleStyle=MaterialTheme.typography.headlineMedium.copy(fontWeight=FontWeight.Bold)
    val greeting=when(hour) {
        in 5..10->"早上好"
        in 11..13->"中午好"
        in 14..17->"下午好"
        in 18..22->"晚上好"
        else->"夜深了"
    }
    Column(Modifier.fillMaxWidth().padding(top=22.dp,bottom=4.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            BoxWithConstraints(Modifier.weight(1f)) {
                val title="$greeting，$nickname"
                val available=with(LocalDensity.current) {maxWidth.roundToPx()}
                val measured=measurer.measure(AnnotatedString(title),style=titleStyle,softWrap=false,maxLines=1)
                Text(if(measured.size.width>available)"$greeting，\n$nickname" else title,style=titleStyle,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically) {
                val icon=when(streak?.iconIndex) {1->R.drawable.streak_icon1;2->R.drawable.streak_icon2;3->R.drawable.streak_icon3;4->R.drawable.streak_icon4;else->R.drawable.streak_icon0}
                Image(painterResource(icon),contentDescription=null,modifier=Modifier.size(42.dp),contentScale=ContentScale.Fit)
                Text(streak?.label ?: "连续 -- 天",color=LuoBlue,style=MaterialTheme.typography.bodyMedium.copy(fontSize=16.sp),fontWeight=FontWeight.Medium,maxLines=1)
            }
        }
        Text("今天也一起迈出每一步",color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable fun StageRatios(s:AppSettings,vm:AppViewModel) {
    var open by rememberSaveable {mutableStateOf(false)}
    TextButton(onClick={open=!open}) {Text("调整三阶段占比")}
    val merged=listOf(s.ratios[0],s.ratios[1]+s.ratios[2],s.ratios[3])
    if(open)for(i in 0..2) {
        var value by remember(s.ratios) {mutableFloatStateOf((merged[i]/merged.sum()*100).toFloat().coerceIn(1f,90f))}
        Text("${listOf("热身","主体","放松")[i]} ${value.roundToInt()}%",style=MaterialTheme.typography.bodySmall)
        Slider(value=value,onValueChange={value=it},onValueChangeFinished={vm.settings {current->
            val raw=listOf(current.ratios[0],current.ratios[1]+current.ratios[2],current.ratios[3])
            val r=raw.map {it/raw.sum()*100}.toMutableList();val otherTotal=100-r[i]
            for(j in 0..2)r[j]=if(j==i)value.toDouble() else if(otherTotal>0)r[j]*(100-value)/otherTotal else (100-value)/2.0
            // Preserve the four-value storage format for existing backups.
            current.copy(ratios=listOf(r[0],r[1]/2,r[1]/2,r[2]))
        }},valueRange=1f..90f)
    }
}
@Composable fun IntegerSlider(label:String,value:Int,range:IntRange,change:(Int)->Unit) {
    var local by remember(value) {mutableFloatStateOf(value.toFloat())}
    Text("$label · ${local.roundToInt()}")
    Slider(value=local,onValueChange={local=it.roundToInt().toFloat()},onValueChangeFinished={change(local.roundToInt())},valueRange=range.first.toFloat()..range.last.toFloat(),steps=(range.last-range.first-1).coerceAtLeast(0))
}
@Composable fun ActiveWorkoutCard(state:AppUiState,open:()->Unit) {
    Panel(if(state.run.calculatingTempo)"正在计算自动节拍" else if(state.run.training.phase==RunPhase.PREPARING)"正在准备训练" else if(state.run.training.phase==RunPhase.PAUSED)"本次训练已暂停" else "本次训练正在进行") {
        Text("${distance(state.run.gpsMeters)} · ${duration(state.run.training.elapsedMs)}",color=LuoBlue)
        Button(onClick=open,modifier=Modifier.fillMaxWidth()) {Text("返回跑步界面")}
    }
}
@Composable fun HeartRateView(hr:Int?,s:AppSettings,running:Boolean) {
    val percent=hr?.let(s::hrPercent);val color=when {percent==null->Color.Gray;percent>=90->Color(0xFFFB7185);percent>=80->RunOrange;percent>=70->LuoBlue;else->Color(0xFF7BE495)}
    val zone=when {percent==null->"等待心率";percent>=90->"极限";percent>=80->"无氧";percent>=70->"有氧";percent>=60->"燃脂";else->"热身"}
    Panel("心率 · $zone") {
        if(s.displayTier!=DisplayTier.LOW) {
            val alpha=pulseAlpha(s.displayTier==DisplayTier.HIGH && running)
            Box(Modifier.fillMaxWidth().height(142.dp),contentAlignment=Alignment.Center) {
                Canvas(Modifier.size(130.dp)) {drawArc(Color.Gray.copy(alpha=.18f),-90f,360f,false,style=Stroke(12.dp.toPx()));drawArc(color.copy(alpha=alpha),-90f,((percent ?: 0.0)/100*360).toFloat().coerceIn(0f,360f),false,style=Stroke(12.dp.toPx()))}
                Column(horizontalAlignment=Alignment.CenterHorizontally) {Text(hr?.toString() ?: "--",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold,color=color);Text("bpm")}
            }
        } else {Text("${hr ?: "--"} bpm",style=MaterialTheme.typography.headlineLarge,color=color);LinearProgressIndicator(progress={((percent ?: 0.0)/100).toFloat().coerceIn(0f,1f)},color=color,modifier=Modifier.fillMaxWidth())}
        Text("${percent?.roundToInt()?.let {"$it%"} ?: "--"} · 最大心率 ${s.maxHr().roundToInt()}${if(s.restingHr>0)" · 心率储备法" else ""}",style=MaterialTheme.typography.bodySmall)
    }
}
@Composable private fun pulseAlpha(enabled:Boolean):Float {
    if(!enabled)return 1f
    val transition=rememberInfiniteTransition(label="hr")
    val alpha by transition.animateFloat(.94f,1f,infiniteRepeatable(tween(1000),RepeatMode.Reverse),label="pulse")
    return alpha
}
