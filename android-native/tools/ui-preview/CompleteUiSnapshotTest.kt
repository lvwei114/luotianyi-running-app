package com.luotianyi.running.nativeapp.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.luotianyi.running.nativeapp.MainActivity
import com.luotianyi.running.nativeapp.RunningApplication
import com.luotianyi.running.nativeapp.data.*
import com.luotianyi.running.nativeapp.domain.*
import com.luotianyi.running.nativeapp.service.RunState
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/** Offline preview capture recipe. Uses an isolated Robolectric app, never the user's database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class CompleteUiSnapshotTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private val app get()=compose.activity.application as RunningApplication
    private val vm get()=ViewModelProvider(compose.activity)[AppViewModel::class.java]
    private val today=LocalDate.now()
    private fun text(value:String)=compose.onNodeWithText(value)
    private fun tab(value:String) {compose.onNode(hasText(value) and hasClickAction()).performClick();compose.waitForIdle()}
    private fun close() {compose.onNodeWithContentDescription("关闭窗口").performClick();compose.waitForIdle()}
    private fun click(value:String) {
        if(compose.onAllNodesWithText(value).fetchSemanticsNodes().isEmpty())
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(value))
        text(value).performScrollTo().performClick();compose.waitForIdle()
    }
    private fun top() {compose.onNode(hasScrollToNodeAction()).performScrollToIndex(0);compose.waitForIdle()}
    private fun start() {
        compose.waitUntil(15000) {app.latestSettings.disclaimerAccepted || compose.onAllNodesWithText("我已了解").fetchSemanticsNodes().isNotEmpty()}
        if(compose.onAllNodesWithText("我已了解").fetchSemanticsNodes().isNotEmpty()) {
            capture("intro",true)
            text("我已了解").performClick()
        }
        runBlocking {app.settingsRepository.update {it.copy(nickname="绿卫")}}
        compose.waitUntil(15000) {!app.recovering.value && app.latestSettings.nickname=="绿卫"}
        val records=(0..2).map {i->
            val at=today.minusDays(i.toLong()).atTime(7,30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            WorkoutEntity("preview-$i",at,at+1_200_000,RunMode.TIMED.name,15,1_200_000,3000.0-i*250,3200,3000.0-i*250,3200,
                """{"version":1,"targetMeters":0,"section":"DONE","warmupMs":180000,"mainMs":900000,"cooldownMs":120000,"warmupMeters":350,"mainMeters":${2400-i*250},"cooldownMeters":250,"completed":true}""",CadenceRecord(2550,900000,30).json())
        }
        runBlocking {records.forEach {w->app.workoutRepository.save(w,listOf(HeartRateSampleEntity(w.id,0,110),HeartRateSampleEntity(w.id,300000,135),HeartRateSampleEntity(w.id,600000,146),HeartRateSampleEntity(w.id,900000,139),HeartRateSampleEntity(w.id,1200000,120)))}}
        compose.runOnUiThread {vm.savePlan(today,DailyPlan("time",30.0))}
        compose.waitUntil(15000) {vm.state.value.workouts.size==3 && vm.state.value.plans[today]!=null}
        compose.waitForIdle()
    }
    @Test fun homeCheckinAndSettings() {
        start()
        capture("home-guide")
        compose.onNode(hasText("天依跟你跑") and hasClickAction()).performClick();capture("home-follow")
        compose.onNode(hasText("定距离跑") and hasClickAction()).performClick();capture("home-distance")
        compose.onNodeWithTag("home-goal").performClick();capture("target-distance",true);close()
        compose.onNode(hasText("定时跑") and hasClickAction()).performClick();capture("home-timed")
        compose.onNodeWithTag("home-goal").performClick();capture("target-time",true);close()
        text("热身 5 分钟 · 放松 5 分钟 ›").performClick();capture("preparation",true)
        text("完成").performClick()
        compose.onNode(hasText("跟天依跑") and hasClickAction()).performClick()
        text("调整三阶段占比").performClick();capture("stage-ratios")
        click("调整");capture("plan-time",true)
        text("定距离").performClick();capture("plan-distance",true);close()
        tab("打卡");capture("checkin")
        text("制定计划").performScrollTo();capture("checkin-bottom")
        tab("设置");capture("settings")
        text("导入背景与毛玻璃").performClick();capture("background",true)
        text("添加自选图片（可多选）").performScrollTo();capture("background-bottom",true);close()
        compose.onNodeWithContentDescription("编辑资料").performClick();capture("profile",true)
        text("保存资料").performScrollTo();capture("profile-bottom",true);close()
        click("最大节拍 BPM");capture("training-tempo",true)
        compose.onNode(isToggleable() and hasAnySibling(hasText("提高步频训练"))).performClick();capture("training-tempo-boost",true)
        text("前五次跑步").performClick();capture("training-tempo-auto-boost",true)
        compose.onNode(isToggleable() and hasAnySibling(hasText("提高步频训练"))).performClick();capture("training-tempo-auto",true);close()
        click("蓝牙心率设备");capture("bluetooth",true);close()
        click("心率与运动提醒");capture("reminders",true)
        text("自定义最大心率").performClick();capture("reminders-custom",true)
        text("高温模式：补水间隔缩短 25%").performScrollTo();capture("reminders-bottom",true);close()
        click("随机鼓励与聊天频率");capture("encouragement",true);close()
        text("节拍器音色").performScrollTo();capture("settings-audio")
        click("节拍器音色");capture("tone",true);close()
        click("备份与恢复");capture("backup",true);close()
        click("健康小知识");text("最大心率为什么有不同公式").performClick();capture("health",true);close()
        click("关于洛天依陪跑");capture("about",true);close()
        text("关于洛天依陪跑").performScrollTo();capture("settings-bottom")
    }
    @Test fun musicAndHistory() {
        start();tab("音乐");capture("music-empty")
        text("＋ 新建歌单").performClick();capture("playlist-create",true);close()
        val songs=(1..3).map {i->
            val f=File(app.filesDir,"preview-$i.wav")
            app.assets.open("voices/jiayou.wav").use {source->f.outputStream().use {source.copyTo(it)}}
            SongEntity("preview-song-$i",listOf("清晨序曲","轻快一步","迎着风走")[i-1],"示例音乐",f.absolutePath,210_000L+i*1000,null)
        }
        runBlocking {
            songs.forEach {app.database.music().upsertSong(it)}
            app.musicRepository.savePlaylist("晨跑随身听",songs)
            app.musicRepository.savePlaylist("慢慢跑",emptyList())
        }
        compose.waitUntil(15000) {vm.state.value.playlists.size==2}
        compose.runOnUiThread {app.music.setQueue(songs)}
        compose.waitUntil(15000) {vm.state.value.music.queue.size==3}
        capture("music")
        text("清晨序曲").performClick();capture("player",true);close()
        text("晨跑随身听").performClick()
        compose.waitUntil(15000) {vm.state.value.playlistDetail!=null}
        capture("playlist",true)
        text("删除歌单").performScrollTo();capture("playlist-bottom",true)
        text("删除歌单").performClick();capture("playlist-delete",true)
        text("取消").performClick();close()
        text("慢慢跑").performClick();compose.waitUntil(15000) {vm.state.value.playlistDetail?.playlist?.name=="慢慢跑"}
        capture("playlist-empty",true);close()
        tab("记录");capture("history")
        text("累计 8.25 km").performClick();capture("history-total",true);close()
        text("定时跑 · 3.00 km").performScrollTo().performClick()
        compose.waitUntil(15000) {vm.state.value.detail!=null}
        capture("detail",true)
        text("心率变化").performScrollTo();capture("detail-segments",true)
        text("删除这条记录").performScrollTo();capture("detail-bottom",true)
        text("删除这条记录").performClick();capture("record-delete",true)
        text("取消").performClick();close()
    }
    @Test fun workoutStatesAndCelebration() {
        start()
        val machine=WorkoutMachine()
        machine.prepare(RunMode.TIMED,AppSettings(timedMinutes=30),0)
        fun publish(state:TrainingState,meters:Double=100.0) {
            val steps=state.elapsedMs*170/60_000
            compose.runOnUiThread {app.runState.value=RunState(sessionId="preview-run",training=state,gpsMeters=meters,steps=steps,gpsStepMeters=if(steps>0)meters else 0.0,gpsSteps=steps,heartRate=138,accuracy=5.0,gpsFresh=true,pace=400.0)}
            compose.waitUntil(15000) {compose.onAllNodesWithTag("run-hero").fetchSemanticsNodes().isNotEmpty()}
        }
        compose.runOnUiThread {app.runState.value=RunState(sessionId="preview-calculating",calculatingTempo=true,training=TrainingState(phase=RunPhase.PREPARING,mode=RunMode.TIMED,stageName="准备训练"))}
        compose.waitForIdle();capture("run-calculating-tempo")
        publish(machine.state);capture("run-preparing")
        machine.start(1000);machine.gps(100.0,true);machine.tick(31000,null)
        publish(machine.state);capture("run-warmup")
        compose.onNodeWithContentDescription("更多数据").performClick();capture("run-more",true)
        text("跳过热身，进入主体").performScrollTo();capture("run-more-bottom",true);close()
        machine.skipWarmup(31000);machine.gps(2600.0,true);machine.tick(631000,null)
        publish(machine.state,2600.0);capture("run-main")
        machine.pause(631000);publish(machine.state,2600.0);capture("run-paused")
        text("结束").performClick();capture("run-end",true);text("继续训练").performClick()
        machine.resume(631000);machine.tick(1_831_000,null);publish(machine.state,5600.0);capture("run-cooldown")
        publish(TrainingState(phase=RunPhase.RUNNING,mode=RunMode.FOLLOW,elapsedMs=600000,stageName="主体跑步",bpm=170),2600.0)
        text("结束").performClick();capture("run-end-follow",true);text("继续训练").performClick()
        val w=vm.state.value.workouts.first()
        compose.runOnUiThread {app.runState.value=RunState(training=TrainingState(phase=RunPhase.FINISHED),completed=w,samples=listOf(HeartRateSampleEntity(w.id,0,110),HeartRateSampleEntity(w.id,600000,146),HeartRateSampleEntity(w.id,1200000,120)))}
        compose.waitUntil(15000) {compose.onAllNodesWithText("本次训练完成").fetchSemanticsNodes().isNotEmpty()}
        capture("run-finish",true)
        text("保存本次播放歌单").performScrollTo();capture("run-finish-bottom",true);close()
        // Render the production milestone component directly, with an isolated example state.
        compose.activity.setContent {LuotianyiTheme {StreakMilestoneDialog(5) {}}}
        capture("streak-celebration",true)
    }
    private fun capture(name:String,dialog:Boolean=false) {
        compose.waitForIdle()
        if(dialog)compose.waitUntil(15000) {android.view.inspector.WindowInspector.getGlobalWindowViews().any {it.width>0 && it!==compose.activity.window.decorView}}
        val file=File("build/qa/full-ui/$name.png");file.parentFile!!.mkdirs()
        file.outputStream().use {out->compose.runOnUiThread {
            val view=if(dialog)android.view.inspector.WindowInspector.getGlobalWindowViews().last {it.width>0 && it!==compose.activity.window.decorView} else compose.activity.window.decorView
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap));bitmap.compress(Bitmap.CompressFormat.PNG,100,out);bitmap.recycle()
        }}
    }
}
