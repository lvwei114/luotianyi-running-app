package com.luotianyi.running.nativeapp.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Looper
import android.content.Intent
import android.media.MediaMetadataRetriever
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.test.hasAnySibling
import com.luotianyi.running.nativeapp.MainActivity
import com.luotianyi.running.nativeapp.RunningApplication
import com.luotianyi.running.nativeapp.data.HeartRateSampleEntity
import com.luotianyi.running.nativeapp.domain.*
import com.luotianyi.running.nativeapp.service.RunState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.annotation.Implements
import org.robolectric.annotation.Implementation
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class ReportedUiBugsTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private val app get()=compose.activity.application as RunningApplication
    private val vm get()=ViewModelProvider(compose.activity)[AppViewModel::class.java]
    private fun start() {
        compose.waitUntil(15000) {app.latestSettings.disclaimerAccepted || compose.onAllNodesWithText("我已了解").fetchSemanticsNodes().isNotEmpty()}
        if(compose.onAllNodesWithText("我已了解").fetchSemanticsNodes().isNotEmpty())compose.onNodeWithText("我已了解").performClick()
        compose.runOnUiThread {app.runState.value=RunState()}
        compose.waitUntil(15000) {shadowOf(Looper.getMainLooper()).idle();!app.recovering.value && vm.state.value.run.training.phase==RunPhase.IDLE}
        compose.waitForIdle()
    }
    @Test fun allFailedAudioImportsNeverClaimPlaylistSaved() {
        start()
        val uri=Uri.fromFile(File(app.cacheDir,"definitely-missing.wav"))
        compose.runOnUiThread {vm.importMusic(listOf(uri),"导入测试",null)}
        compose.waitUntil(15000) {shadowOf(Looper.getMainLooper()).idle();vm.state.value.importProgress.done==1 && !vm.state.value.importProgress.running}
        val result=vm.state.value.importProgress
        assertEquals(0,result.successful);assertEquals(1,result.failures.size)
        assertFalse(result.message,result.message.contains("已保存"))
        assertTrue(result.message,result.message.contains("全部失败"))
    }
    @Test fun backupActionsAreReachableInSettings() {
        start();compose.onNode(hasText("设置") and hasClickAction()).performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("备份与恢复"))
        compose.onNodeWithText("备份与恢复").performClick()
        compose.onNodeWithText("导出备份").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("恢复备份").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("导出备份").performClick()
        assertEquals(Intent.ACTION_CREATE_DOCUMENT,shadowOf(compose.activity).nextStartedActivityForResult.intent.action)
        compose.onNodeWithText("恢复备份").performClick()
        assertEquals(Intent.ACTION_OPEN_DOCUMENT,shadowOf(compose.activity).nextStartedActivityForResult.intent.action)
        compose.runOnUiThread {app.runState.value=RunState(training=TrainingState(phase=RunPhase.PAUSED))}
        compose.onNodeWithContentDescription("收起跑步界面").performClick()
        compose.onNodeWithText("导出备份").assertIsNotEnabled()
        compose.onNodeWithText("恢复备份").assertIsNotEnabled()
    }
    @Test fun allFailedZipImportsNeverClaimSuccessOrAddPlaylistSongs() {
        start()
        val target=com.luotianyi.running.nativeapp.data.PlaylistEntity("broken-zip","损坏音频",1000)
        runBlocking {app.database.music().insertPlaylist(target)}
        val file=File(app.cacheDir,"broken-audio.zip")
        java.util.zip.ZipOutputStream(file.outputStream()).use {zip->zip.putNextEntry(java.util.zip.ZipEntry("broken.wav"));zip.write(byteArrayOf(1,2,3));zip.closeEntry()}
        compose.runOnUiThread {vm.importZip(Uri.fromFile(file),target)}
        compose.waitUntil(15000) {shadowOf(Looper.getMainLooper()).idle();vm.state.value.importProgress.done==1 && !vm.state.value.importProgress.running}
        assertTrue(vm.state.value.importProgress.message.contains("全部失败"))
        runBlocking {assertTrue(app.database.music().playlistSongs(target.id).isEmpty())}
    }
    @Test fun autoPreparationOpensWorkoutDisablesStartAndKeepsCancelAccessible() {
        start()
        compose.runOnUiThread {app.runState.value=RunState(sessionId="pending",calculatingTempo=true,training=TrainingState(phase=RunPhase.PREPARING))}
        compose.waitUntil(15000) {compose.onAllNodesWithText("正在计算自动节拍").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("正在准备训练…").assertIsNotEnabled()
        compose.onNodeWithText("准备完成后进入 GPS 预热").assertIsDisplayed()
        compose.onNodeWithText("主体目标 · 0 分钟").assertDoesNotExist()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("确认取消").assertIsEnabled()
        compose.onNodeWithText("继续训练").performClick()
        compose.onNodeWithContentDescription("收起跑步界面").performClick()
        compose.onNodeWithText("开始跑步").performScrollTo().assertIsNotEnabled()
    }
    @Test @Config(shadows=[ImportMetadata::class])
    fun partialAudioImportReportsBothCountsAndSavesOnlySuccessfulSongs() {
        start()
        val valid=File(app.cacheDir,"valid-song.wav").apply {writeText("test audio metadata")}
        val missing=File(app.cacheDir,"missing-song.wav")
        compose.runOnUiThread {vm.importMusic(listOf(Uri.fromFile(valid),Uri.fromFile(missing)),"部分成功测试",null)}
        compose.waitUntil(15000) {shadowOf(Looper.getMainLooper()).idle();vm.state.value.importProgress.done==2 && !vm.state.value.importProgress.running}
        val result=vm.state.value.importProgress
        assertEquals(1,result.successful);assertEquals(1,result.failures.size)
        assertTrue(result.message,result.message.contains("部分导入成功"));assertTrue(result.message,result.message.contains("歌单已保存"))
        runBlocking {val p=app.database.music().playlists().single {it.name=="部分成功测试"};assertEquals(1,app.database.music().playlistSongs(p.id).size)}
    }
    @Test fun singleHeartRatePointUsesItsTimeForItsHorizontalPosition() {
        for(time in listOf(0L,30_000L)) {
            compose.activity.setContent {LuotianyiTheme {Column {HeartRateChart(listOf(HeartRateSampleEntity("single",time,140)))}}}
            compose.waitForIdle()
            var left=0;var right=0
            compose.runOnUiThread {
                val view=compose.activity.window.decorView
                val bmp=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bmp))
                for(y in 0 until bmp.height)for(x in 0 until bmp.width) {
                    val p=bmp.getPixel(x,y)
                    if(android.graphics.Color.red(p) in 80..120 && android.graphics.Color.green(p) in 180..220 && android.graphics.Color.blue(p)>235) {
                        if(x<bmp.width/2)left++ else right++
                    }
                }
                bmp.recycle()
            }
            if(time==0L)assertTrue("0ms left=$left right=$right",left>right)
            else assertTrue("30000ms left=$left right=$right",right>left)
        }
    }
}

/** Only decoding is stubbed; file copying, progress, Room and ViewModel use production paths. */
@Implements(MediaMetadataRetriever::class)
class ImportMetadata {
    @Implementation fun setDataSource(path:String) {require(File(path).isFile)}
    @Implementation fun extractMetadata(key:Int):String?=when(key) {
        MediaMetadataRetriever.METADATA_KEY_DURATION->"10000"
        MediaMetadataRetriever.METADATA_KEY_TITLE->"导入测试音频"
        else->null
    }
    @Implementation fun release() {}
}
