package com.honeypotato.pitchperfect

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRouting
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun HeadsetCues(enabled: Boolean, cue: String) {
    // Older APIs cannot rule out simultaneous playback on more than one device.
    if (!enabled || Build.VERSION.SDK_INT < 36) return
    val context = LocalContext.current.applicationContext
    LaunchedEffect(cue) {
        when (cue) {
            "Long pause", "Slow down a little", "Check your posture",
            "Face the camera", "Hand held high" -> Unit
            else -> if (!cue.startsWith("Possible filler · ")) return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            try {
                playHeadsetCue(context)
            } catch (_: IllegalArgumentException) {
                // An unsupported output format leaves the visual cue intact.
            } catch (_: UnsupportedOperationException) {
            } catch (_: SecurityException) {
            } catch (e: IllegalStateException) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            }
        }
    }
}

@RequiresApi(36)
private suspend fun playHeadsetCue(context: Context) {
    val manager = context.getSystemService(AudioManager::class.java) ?: return
    val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE)
        .build()
    val headset = manager.getAudioDevicesForAttributes(attributes).singleOrNull() ?: return
    // Classic A2DP, generic USB and line-out can all be loudspeakers.
    when (headset.type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_BLE_HEADSET -> Unit
        else -> return
    }

    val hz = 48000
    val lead = hz / 5
    val length = hz * 70 / 1000
    // A short silent lead allows Android to establish a real track route before unmuting.
    val samples = ShortArray(lead + length)
    repeat(length) { i ->
        val envelope = sin(PI * i / length)
        samples[lead + i] = (2200 * envelope * envelope * sin(2 * PI * 660 * i / hz)).toInt().toShort()
    }
    val track = AudioTrack.Builder()
        .setAudioAttributes(attributes)
        .setAudioFormat(AudioFormat.Builder().setSampleRate(hz)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(samples.size * 2)
        .build()
    try {
        fun safe() = track.routedDevices.singleOrNull()?.let {
            it.id == headset.id && it.type == headset.type
        } == true
        if (track.write(samples, 0, samples.size) != samples.size) return
        if (track.setVolume(0f) != AudioTrack.SUCCESS || !track.setPreferredDevice(headset)) return
        track.play()
        delay(80)
        if (!safe()) return
        val listener = AudioRouting.OnRoutingChangedListener {
            // Never resume a tone after a route change, even if the headset reconnects.
            if (track.state == AudioTrack.STATE_INITIALIZED) track.setVolume(0f)
        }
        track.addOnRoutingChangedListener(listener, Handler(Looper.getMainLooper()))
        try {
            if (!safe() || manager.getAudioDevicesForAttributes(attributes).singleOrNull()?.id != headset.id) return
            if (track.setVolume(1f) != AudioTrack.SUCCESS) return
            repeat(24) {
                delay(10)
                if (!safe() || track.playbackHeadPosition >= samples.size) return
            }
        } finally {
            track.setVolume(0f)
            track.removeOnRoutingChangedListener(listener)
        }
    } finally {
        track.release()
    }
}
