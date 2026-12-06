package com.luotianyi.running.nativeapp.audio

import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import com.luotianyi.running.nativeapp.RunningApplication
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class AudioFocusOwnerTest {
    @Test fun speechUsesShortDuckingFocusAndReleasesWhileWorkoutContinues() {
        val app=RuntimeEnvironment.getApplication() as RunningApplication
        shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        val manager=app.getSystemService(AudioManager::class.java)
        val audio=app.audioFocus
        audio.workoutActive=true
        assertTrue(audio.acquireTransient())
        val request=shadowOf(manager).lastAudioFocusRequest.audioFocusRequest
        assertEquals(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,request.focusGain)
        audio.voiceActive=true
        shadowOf(manager).lastAudioFocusRequest.listener!!.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertTrue(audio.workoutActive)
        assertTrue(audio.suppressed.value)
        assertFalse(audio.voiceActive)
        assertTrue(audio.acquireTransient())
        audio.voiceActive=false;audio.releaseIfIdle()
        assertNotNull(shadowOf(manager).lastAbandonedAudioFocusRequest)
    }
    @Test fun ownMusicDucksWithoutPausingAndSpeechDoesNotStealItsFocus() {
        val app=RuntimeEnvironment.getApplication() as RunningApplication
        shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        val manager=app.getSystemService(AudioManager::class.java)
        val audio=app.audioFocus
        app.music.updateSettings(com.luotianyi.running.nativeapp.data.AppSettings(masterVolume=100,musicVolume=100))
        audio.musicActive=true;assertTrue(audio.acquire())
        val request=shadowOf(manager).lastAudioFocusRequest.audioFocusRequest
        assertEquals(AudioManager.AUDIOFOCUS_GAIN,request.focusGain)
        shadowOf(manager).lastAudioFocusRequest.listener!!.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertEquals(.3f,app.music.player.volume,.001f)
        assertFalse(audio.suppressed.value)
        assertTrue(audio.acquireTransient())
        assertSame(request,shadowOf(manager).lastAudioFocusRequest.audioFocusRequest)
        shadowOf(manager).lastAudioFocusRequest.listener!!.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(1f,app.music.player.volume,.001f)
        audio.musicActive=false;audio.releaseIfIdle()
    }
    @Test fun unpluggingKeepsAutomaticVoiceMutedUntilExplicitAudioAction() {
        val app=RuntimeEnvironment.getApplication() as RunningApplication
        shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        val audio=app.audioFocus
        audio.workoutActive=true
        app.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY));shadowOf(Looper.getMainLooper()).idle()
        assertTrue(audio.workoutActive)
        assertTrue(audio.suppressed.value)
        assertFalse(audio.acquireTransient())
        assertTrue(audio.acquire())
        assertFalse(audio.suppressed.value)
        audio.releaseIfIdle()
    }
}
