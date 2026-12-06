package com.luotianyi.running.nativeapp.ui
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import android.graphics.Bitmap
import android.graphics.Canvas
import com.luotianyi.running.nativeapp.MainActivity
import com.luotianyi.running.nativeapp.RunningApplication
import com.luotianyi.running.nativeapp.domain.*
import com.luotianyi.running.nativeapp.data.WorkoutEntity
import com.luotianyi.running.nativeapp.data.HeartRateSampleEntity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.filter
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class NavigationUiTest {
    @Test fun automaticTempoShowsDataQualityAndBoostCanBeSavedWithoutCompounding() {
        dismissIntroduction()
        val app=compose.activity.application as RunningApplication
        resetTempo()
        compose.onNode(hasText("设置") and hasClickAction()).performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("最大节拍 BPM"))
        compose.onNodeWithText("最大节拍 BPM").performClick()
        compose.onNodeWithText("前五次跑步").performClick()
        compose.onNodeWithText("最近 0/5 次有效跑步 · 主体样本 0 分钟").assertIsDisplayed()
        compose.onNodeWithText("需至少 2 次、累计 20 分钟有效主体样本；暂用手动设定值。").assertIsDisplayed()
        compose.onNodeWithContentDescription("关闭窗口").performClick()
        runBlocking {
            for(i in 1..2)app.workoutRepository.save(WorkoutEntity("auto-$i",i*1_000_000L,i*1_000_000L+600_000,"FOLLOW",null,600_000,0.0,1600,0.0,0,
                cadenceJson=com.luotianyi.running.nativeapp.data.CadenceRecord(1600,600_000,20).json()),emptyList())
        }
        val vm=androidx.lifecycle.ViewModelProvider(compose.activity)[AppViewModel::class.java]
        compose.waitUntil(15000) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();vm.state.value.workouts.size==2}
        compose.onNodeWithText("最大节拍 BPM").performClick();compose.onNodeWithText("前五次跑步").performClick()
        compose.onNodeWithText("加权平均步频 160 步/分").assertIsDisplayed()
        compose.onNode(isToggleable() and hasAnySibling(hasText("提高步频训练"))).performClick()
        compose.onNodeWithText("基础上限 160 BPM · 本次上限 168 BPM").assertIsDisplayed()
        compose.onNodeWithText("保存节拍").performScrollTo().performClick()
        compose.waitUntil(15000) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();app.latestSettings.tempoMode=="auto" && app.latestSettings.cadenceBoost}
        compose.onNodeWithText("最大节拍 BPM").performClick()
        compose.onNodeWithText("基础上限 160 BPM · 本次上限 168 BPM").assertIsDisplayed()
        compose.onNodeWithContentDescription("关闭窗口").performClick()
    }
    @Test fun maximumTempoCanBeValidatedSavedAndReopened() {
        dismissIntroduction()
        val app=compose.activity.application as RunningApplication
        resetTempo()
        compose.onNode(hasText("设置") and hasClickAction()).performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("最大节拍 BPM"))
        compose.onNodeWithText("最大节拍 BPM").performClick()
        compose.onNode(hasContentDescription("天依陪着你") and hasAnyAncestor(isDialog())).assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextReplacement("221")
        compose.onNodeWithText("保存节拍").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextReplacement("")
        compose.onNodeWithText("保存节拍").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextReplacement("180")
        compose.onNodeWithText("热身 170 → 180 BPM · 主体 180 BPM").assertIsDisplayed()
        compose.onNodeWithText("保存节拍").performClick()
        compose.waitUntil(15000) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();app.latestSettings.maxBpm==180}
        compose.onNodeWithText("最大节拍 BPM").performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("180")
        compose.onNodeWithContentDescription("关闭窗口").performClick()
    }
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Test fun homeTimedChoiceShowsDurationOnlyWhenSelectedAndKeepsLegacyChoices() {
        dismissIntroduction()
        val app=compose.activity.application as RunningApplication
        compose.waitUntil(15000) {app.latestSettings.disclaimerAccepted && !app.recovering.value}
        compose.onNodeWithText("分钟（5–60）").assertDoesNotExist()
        compose.onNodeWithText("暂停不计时，到点结束。").assertDoesNotExist()
        capture("home-integrated")
        compose.onNode(hasText("定时跑") and hasClickAction()).performClick()
        compose.onNodeWithTag("home-goal").performClick()
        compose.onNodeWithText("分钟（5–60）").assertIsDisplayed()
        capture("target-edit",dialog=true)
        compose.onNodeWithText("保存").performClick()
        compose.onNodeWithText("开始跑步").performScrollTo().assertIsEnabled()
        capture("home-timed-integrated")
        compose.onNode(hasText("定距离跑") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("分钟（5–60）").assertDoesNotExist()
        compose.onNodeWithText("开始定时跑").assertDoesNotExist()
        compose.onNodeWithText("开始跑步").performScrollTo().assertIsEnabled()
    }
    @Test @Config(qualifiers="w360dp-h640dp-mdpi")
    fun acceptedWorkoutOpensSeparateScreenAndCanBeMinimizedWithoutStopping() {
        dismissIntroduction()
        val app=compose.activity.application as RunningApplication
        compose.runOnUiThread {app.runState.value=app.runState.value.copy(sessionId="navigation-session",training=TrainingState(phase=RunPhase.RUNNING,mode=RunMode.TIMED,elapsedMs=60000),gpsMeters=1234.0)}
        compose.waitUntil(15000) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();compose.onAllNodesWithTag("run-hero").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("run-hero").assertIsDisplayed()
        compose.onNodeWithText("总距离 / km").assertIsDisplayed();compose.onNodeWithText("运动时间 01:00").assertIsDisplayed()
        compose.onNodeWithText("实时配速 / min/km").assertIsDisplayed()
        // There is historical distance and time, but no live motion: never display average pace.
        compose.onNodeWithTag("run-live-pace").onChildren().filter(hasText("--")).assertCountEquals(1)
        val distanceBounds=compose.onNodeWithTag("run-distance").fetchSemanticsNode().boundsInRoot
        val paceBounds=compose.onNodeWithTag("run-live-pace").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(paceBounds.left>=distanceBounds.right)
        org.junit.Assert.assertEquals(distanceBounds.top,paceBounds.top,1f)
        compose.runOnUiThread {app.runState.value=app.runState.value.copy(pace=400.0,gpsFresh=true)}
        compose.onNodeWithTag("run-live-pace").onChildren().filter(hasText("6'40\"")).assertCountEquals(1)
        capture("workout-moving-small")
        compose.onNodeWithText("暂停跑步").assertIsDisplayed()
        capture("workout-controls-small")
        compose.onNodeWithTag("run-hero").assertIsDisplayed()
        compose.runOnUiThread {app.runState.value=app.runState.value.copy(gpsFresh=false)}
        compose.onNodeWithTag("run-live-pace").onChildren().filter(hasText("--")).assertCountEquals(1)
        compose.runOnUiThread {app.runState.value=app.runState.value.copy(pace=null)}
        compose.onNodeWithTag("run-live-pace").onChildren().filter(hasText("--")).assertCountEquals(1)
        compose.onNode(hasText("首页") and hasClickAction()).assertDoesNotExist()
        capture("workout-small")
        compose.runOnUiThread {app.voice.speak("jiayou","加油哦，天依相信你！")}
        compose.onNodeWithText("天依：加油哦，天依相信你！").assertIsDisplayed()
        capture("workout-toast-small")
        compose.runOnUiThread {app.voice.cancel()}
        compose.onNodeWithContentDescription("收起跑步界面").performClick()
        compose.onNodeWithText("返回跑步界面").assertIsDisplayed()
        org.junit.Assert.assertEquals(RunPhase.RUNNING,app.runState.value.training.phase)
        compose.runOnUiThread {app.runState.value=app.runState.value.copy(training=app.runState.value.training.copy(phase=RunPhase.PAUSED))}
        compose.onNodeWithText("返回跑步界面").assertIsDisplayed()
        compose.onNodeWithTag("run-hero").assertDoesNotExist()
        compose.onNode(hasText("记录") and hasClickAction()).performClick()
        compose.onNodeWithText("跑步记录").assertIsDisplayed()
        compose.onNodeWithText("返回跑步界面").performClick()
        compose.onNodeWithTag("run-hero").assertIsDisplayed()
        compose.runOnUiThread {app.runState.value=app.runState.value.copy(training=app.runState.value.training.copy(phase=RunPhase.FINISHED))}
        compose.onNodeWithTag("run-hero").assertDoesNotExist()
        compose.onNodeWithText("跑步记录").assertIsDisplayed()
    }
    @Test fun corruptCheckpointCanBeDiscardedOnlyAfterConfirmation() {
        dismissIntroduction()
        val app=compose.activity.application as RunningApplication
        val checkpoint=File(app.filesDir,"active_workout.json")
        compose.waitUntil(15000) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();!app.recovering.value}
        compose.runOnUiThread {checkpoint.writeText("broken-json");org.junit.Assert.assertThrows(org.json.JSONException::class.java) {app.checkpoint.read()};app.retryRecovery()}
        compose.waitUntil(15000) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();app.runState.value.recoveryError.isNotEmpty() && !app.recovering.value}
        compose.onNodeWithText("放弃上次记录").performClick()
        compose.onNodeWithText("取消").performClick();org.junit.Assert.assertTrue(checkpoint.exists())
        compose.onNodeWithText("放弃上次记录").performClick();compose.onNodeWithText("确认放弃").performClick()
        compose.waitUntil(15000) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();!checkpoint.exists() && app.runState.value.recoveryError.isEmpty() && !app.recovering.value}
        compose.onNode(hasText("开始跑步") and hasClickAction()).assertIsEnabled()
    }
    @Test fun identicalMessagesAreBothDelivered() {
        val app=compose.activity.application as RunningApplication
        val received=mutableListOf<String>()
        val job=CoroutineScope(Dispatchers.Unconfined).launch {app.message.filter {it=="重复错误"}.take(2).collect {received.add(it)}}
        try {
            compose.runOnUiThread {app.postMessage("重复错误");app.postMessage("重复错误")}
            org.junit.Assert.assertEquals(listOf("重复错误","重复错误"),received)
        } finally {job.cancel()}
    }
    @Test fun allFourNativePagesKeepNavigationAndRender() {
        dismissIntroduction()
        val app=compose.activity.application as RunningApplication
        val ended=System.currentTimeMillis()
        val sample=WorkoutEntity("ui-preview",ended-1_200_000,ended,RunMode.TIMED.name,20,1_200_000,3000.0,3200,3000.0,3200)
        runBlocking {app.workoutRepository.save(sample,listOf(HeartRateSampleEntity(sample.id,0,110),HeartRateSampleEntity(sample.id,600000,142),HeartRateSampleEntity(sample.id,1200000,130)))}
        capture("home")
        for(tab in listOf("打卡","音乐","记录","设置","首页")) {
            compose.onNode(hasText(tab) and hasClickAction()).performClick()
            compose.waitForIdle()
            for(label in listOf("首页","打卡","记录","音乐","设置"))compose.onNode(hasText(label) and hasClickAction()).assertIsDisplayed()
            capture(when(tab) {"打卡"->"checkin";"音乐"->"music";"记录"->"run";"设置"->"settings";else->"home"})
            if(tab=="记录") {
                compose.onNodeWithText("跑步记录").assertIsDisplayed()
                compose.onNodeWithText("${RunMode.TIMED.label} · 3.00 km").performScrollTo().performClick()
                compose.waitUntil(15000) {compose.onAllNodes(hasText("平均步频") and hasAnyAncestor(isDialog()),useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
                compose.onNodeWithText("平均步频",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
                capture("record-detail-top",dialog=true)
                compose.onNodeWithText("删除这条记录").performScrollTo()
                capture("record-detail",dialog=true)
                compose.onNodeWithContentDescription("关闭窗口").performClick()
            }
            if(tab=="设置") {
                compose.onNodeWithText("个人信息").assertDoesNotExist()
                compose.onNodeWithText("最大心率",substring=true).assertDoesNotExist()
                compose.onNodeWithText("导入背景与毛玻璃").assertIsDisplayed()
                compose.onNodeWithText("心率与运动提醒").performScrollTo().performClick()
                compose.onNodeWithText("静息心率（0 表示不启用）").assertExists()
                capture("settings-reminders",dialog=true)
                compose.onNodeWithContentDescription("关闭窗口").performClick()
                compose.onNode(hasScrollToNodeAction()).performScrollToIndex(4)
                capture("settings-audio")
                compose.onNodeWithText("关于洛天依陪跑").performScrollTo().performClick()
                capture("settings-about",dialog=true)
                compose.onNodeWithContentDescription("关闭窗口").performClick()
            }
        }
    }
    @Test @Config(qualifiers="w360dp-h640dp-mdpi")
    fun smallScreenAndFinishedTimedWorkoutKeepLegacyChoicesAvailable() {
        dismissIntroduction()
        compose.runOnUiThread {
            val app=compose.activity.application as RunningApplication
            app.runState.value=app.runState.value.copy(training=TrainingState(phase=RunPhase.FINISHED,mode=RunMode.TIMED))
        }
        compose.waitForIdle()
        compose.onNode(hasText("跟天依跑") and hasClickAction()).assertIsEnabled()
        compose.onNode(hasText("天依跟你跑") and hasClickAction()).assertIsEnabled()
        compose.onNode(hasText("定距离跑") and hasClickAction()).assertIsEnabled()
        capture("home-small")
        for(tab in listOf("音乐","记录","设置")) {
            compose.onNode(hasText(tab) and hasClickAction()).performClick();compose.waitForIdle()
            for(label in listOf("首页","打卡","记录","音乐","设置"))compose.onNode(hasText(label) and hasClickAction()).assertIsDisplayed()
            capture(when(tab) {"打卡"->"checkin";"音乐"->"music-small";"记录"->"run-small";else->"settings-small"})
        }
    }
    @Test fun cloudHomeKeepsMethodsHiddenAndSavesDailyPlanAndOpensCheckin() {
        dismissIntroduction()
        val app=compose.activity.application as RunningApplication
        compose.waitUntil(15000){!app.recovering.value}
        compose.onNode(hasText("天依跟你跑") and hasClickAction()).performClick()
        compose.onNodeWithTag("home-goal").assertDoesNotExist()
        compose.onNodeWithText("训练方式").assertDoesNotExist()
        compose.onNode(hasText("跟天依跑") and hasClickAction()).performClick()
        compose.onNodeWithTag("home-goal").assertDoesNotExist()
        compose.onNodeWithText("调整").performClick()
        compose.onNodeWithText("制定每日计划").assertIsDisplayed()
        compose.onNodeWithText("每天，一点点").assertDoesNotExist()
        compose.onNode(hasContentDescription("天依陪着你") and hasAnyAncestor(isDialog())).assertDoesNotExist()
        capture("daily-plan",dialog=true)
        compose.onNodeWithText("保存计划").performClick()
        compose.waitUntil(15000){com.luotianyi.running.nativeapp.data.CompanionRepository(app).plans()[java.time.LocalDate.now()]!=null}
        compose.waitUntil(15000){compose.onAllNodesWithText("按计划跑").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("按计划跑").performClick()
        compose.waitUntil(15000){compose.onAllNodesWithText("主体时长").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("30 分钟").assertIsDisplayed()
        compose.onNode(hasText("打卡") and hasClickAction()).performClick()
        compose.onNodeWithText("陪伴日历").assertIsDisplayed()
        compose.onNodeWithContentDescription("打卡天依").assertIsDisplayed()
        compose.onNodeWithText("待点亮").assertDoesNotExist()
        compose.onNodeWithText("5 天").assertDoesNotExist()
        compose.onNodeWithText("今天，去跑步").assertDoesNotExist()
        capture("checkin")
        compose.onNode(hasText("音乐") and hasClickAction()).performClick()
        compose.onNodeWithText("＋ 新建歌单").assertIsDisplayed()
        val vm=androidx.lifecycle.ViewModelProvider(compose.activity)[AppViewModel::class.java]
        compose.runOnUiThread {vm.createPlaylist("晨跑测试")}
        compose.waitUntil(15000){compose.onAllNodesWithText("导入 ZIP").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("导入音频").assertIsDisplayed()
        compose.onNodeWithText("导入 ZIP").assertIsDisplayed()
        compose.onNodeWithText("测 BPM").assertDoesNotExist()
        capture("playlist-import",dialog=true)
    }
    private fun dismissIntroduction() {
        compose.waitUntil(15000) {
            (compose.activity.application as RunningApplication).latestSettings.disclaimerAccepted || compose.onAllNodesWithText("我已了解").fetchSemanticsNodes().isNotEmpty()
        }
        if(compose.onAllNodesWithText("我已了解").fetchSemanticsNodes().isNotEmpty())compose.onNodeWithText("我已了解").performClick()
        compose.waitUntil(15000) {compose.onAllNodesWithText("我已了解").fetchSemanticsNodes().isEmpty()}
        compose.waitForIdle()
    }
    private fun resetTempo() {
        val app=compose.activity.application as RunningApplication
        runBlocking {app.settingsRepository.update {it.copy(tempoMode="manual",maxBpm=170,cadenceBoost=false,autoBaseBpm=null,autoHistoryKey="")}}
        compose.waitUntil(15000) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();app.latestSettings.tempoMode=="manual" && app.latestSettings.maxBpm==170 && !app.latestSettings.cadenceBoost}
    }
    @Test fun voiceAuditionIsRemovedAndAutomaticCaptionsRemainVisibleInDialogs() {
        dismissIntroduction()
        val app=compose.activity.application as RunningApplication
        org.robolectric.shadows.ShadowMediaPlayer.setMediaInfoProvider {org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(5000,0)}
        try {
            compose.runOnUiThread {app.runState.value=app.runState.value.copy(sessionId="voice-library-session",training=TrainingState(phase=RunPhase.RUNNING,mode=RunMode.CUSTOM))}
            compose.waitUntil(15000) {compose.onAllNodesWithContentDescription("收起跑步界面").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithContentDescription("收起跑步界面").performClick()
            compose.onNode(hasText("设置") and hasClickAction()).performClick()
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("随机鼓励与聊天频率"))
            compose.onNodeWithText("随机鼓励与聊天频率").performClick()
            compose.onNodeWithText("密集").assertIsDisplayed()
            capture("settings-encouragement",dialog=true)
            compose.onNodeWithContentDescription("关闭窗口").performClick()
            compose.onAllNodesWithText("试听").assertCountEquals(0)
            compose.onAllNodesWithText("试听语音",substring=true).assertCountEquals(0)
            compose.runOnUiThread {app.runState.value=app.runState.value.copy(training=TrainingState(phase=RunPhase.FINISHED))}
            val ended=System.currentTimeMillis()
            compose.runOnUiThread {
                app.runState.value=app.runState.value.copy(completed=WorkoutEntity("finish-voice",ended-600_000,ended,RunMode.CUSTOM.name,null,600_000,1000.0,1200,1000.0,1200))
                app.voice.speak(VoiceCatalog.get("jieshu"))
            }
            compose.waitUntil(15000) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();app.voice.playingId.value=="jieshu" && compose.onAllNodesWithText("本次训练完成").fetchSemanticsNodes().isNotEmpty()}
            compose.onNode(hasText("天依："+VoiceCatalog.get("jieshu").text) and hasAnyAncestor(isDialog())).assertIsDisplayed()
            capture("workout-finish-voice",dialog=true)
        } finally {compose.runOnUiThread {app.voice.cancel()};org.robolectric.shadows.ShadowMediaPlayer.resetStaticState()}
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi")
    fun goalWorkoutShowsMainSeparatelyFromTotalAndOffersWarmupSkip() {
        dismissIntroduction()
        val app=compose.activity.application as RunningApplication
        val machine=WorkoutMachine();machine.prepare(RunMode.TIMED,com.luotianyi.running.nativeapp.data.AppSettings(timedMinutes=5),0);machine.start(1000)
        machine.gps(100.0,true);machine.tick(31000,null)
        compose.runOnUiThread {app.runState.value=app.runState.value.copy(sessionId="goal-ui",training=machine.state,gpsMeters=100.0)}
        compose.waitUntil(15000) {compose.onAllNodesWithText("主体时间 00:00").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("总距离 / km").assertIsDisplayed()
        compose.onNodeWithTag("run-distance").onChildren().filter(hasText("0.10")).assertCountEquals(1)
        capture("goal-warmup")
        compose.onNodeWithContentDescription("更多数据").performClick()
        compose.onNodeWithText("跳过热身，进入主体").performScrollTo().assertIsEnabled()
        compose.onNodeWithContentDescription("关闭窗口").performClick()
        machine.skipWarmup(31000);machine.gps(300.0,true);machine.tick(91000,null)
        compose.runOnUiThread {app.runState.value=app.runState.value.copy(training=machine.state,gpsMeters=300.0)}
        compose.onNodeWithTag("run-hero").assertIsDisplayed()
        compose.onNodeWithText("主体时间 01:00").assertIsDisplayed()
        compose.onNodeWithTag("run-distance").onChildren().filter(hasText("0.30")).assertCountEquals(1)
        capture("goal-main")
        machine.tick(331000,null)
        compose.runOnUiThread {app.runState.value=app.runState.value.copy(training=machine.state)}
        compose.onNodeWithText("放松").assertIsDisplayed()
        capture("goal-cooldown")
    }
    private fun capture(name:String,dialog:Boolean=false) {
        compose.waitForIdle()
        if(dialog)compose.waitUntil(15000) {android.view.inspector.WindowInspector.getGlobalWindowViews().any {it.width>0 && it!==compose.activity.window.decorView}}
        val file=File("build/qa/native-$name.png");file.parentFile?.mkdirs()
        file.outputStream().use {output ->
            // Robolectric has no compositor for PixelCopy; draw the actual native view tree.
            compose.runOnUiThread {
                val view=if(dialog)android.view.inspector.WindowInspector.getGlobalWindowViews().last {it.width>0 && it!==compose.activity.window.decorView} else compose.activity.window.decorView
                val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                bitmap.compress(Bitmap.CompressFormat.PNG,100,output)
                bitmap.recycle()
            }
        }
    }
}
