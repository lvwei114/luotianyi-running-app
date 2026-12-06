package com.luotianyi.running.nativeapp.audio
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.core.content.ContextCompat
import com.luotianyi.running.nativeapp.RunningApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AudioFocusOwner(private val app:RunningApplication) {
    private val manager=app.getSystemService(AudioManager::class.java)
    var workoutActive=false;var musicActive=false;var voiceActive=false;var previewActive=false
    private var owned=false
    private var unplugged=false
    private var activeRequest:AudioFocusRequest?=null
    private val muted=MutableStateFlow(false)
    val suppressed=muted.asStateFlow()
    private val musicRequest=makeRequest(AudioManager.AUDIOFOCUS_GAIN)
    private val speechRequest=makeRequest(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
    private fun makeRequest(gain:Int)=AudioFocusRequest.Builder(gain)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(if(gain==AudioManager.AUDIOFOCUS_GAIN)AudioAttributes.CONTENT_TYPE_MUSIC else AudioAttributes.CONTENT_TYPE_SPEECH).build())
        .setOnAudioFocusChangeListener(::onFocusChange).build()
    // Losing audio focus must never change the workout lifecycle.
    internal fun onFocusChange(change:Int) {
        when(change) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> app.music.duckFocus(true)
            AudioManager.AUDIOFOCUS_GAIN -> {owned=true;muted.value=false;app.music.duckFocus(false)}
            AudioManager.AUDIOFOCUS_LOSS,AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                owned=false;muted.value=true;previewActive=false
                app.music.player.pause();app.voice.cancel();app.music.duckPreview(false);abandon()
            }
        }
    }
    init {ContextCompat.registerReceiver(app,object:BroadcastReceiver() {
        override fun onReceive(context:Context?,intent:Intent?) {
            if(intent?.action!=AudioManager.ACTION_AUDIO_BECOMING_NOISY)return
            unplugged=true;muted.value=true;previewActive=false
            app.music.player.pause();app.voice.cancel();app.music.duckPreview(false);abandon()
        }
    },IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),ContextCompat.RECEIVER_NOT_EXPORTED)}
    fun beginWorkout() {unplugged=false;muted.value=false}
    fun acquire():Boolean {unplugged=false;return acquire(musicRequest)}
    fun acquireTransient():Boolean=if(unplugged)false else if(owned && activeRequest===musicRequest)true else acquire(speechRequest)
    private fun acquire(request:AudioFocusRequest):Boolean {
        if(owned && activeRequest===request)return true
        abandon()
        owned=manager.requestAudioFocus(request)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if(owned) {activeRequest=request;muted.value=false;app.music.duckFocus(false)} else muted.value=true
        return owned
    }
    fun releaseIfIdle() {
        if(activeRequest===musicRequest && musicActive)return
        if(voiceActive || previewActive)return
        abandon()
    }
    private fun abandon() {
        val request=activeRequest;activeRequest=null;owned=false
        if(request!=null)manager.abandonAudioFocusRequest(request)
    }
}
