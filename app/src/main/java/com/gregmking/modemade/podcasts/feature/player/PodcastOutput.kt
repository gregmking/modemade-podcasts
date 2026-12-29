package com.gregmking.modemade.podcasts.feature.player

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRouter2
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.media3.cast.Cast
import androidx.media3.common.DeviceInfo
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.gregmking.modemade.podcasts.R

/** Where audio is going: a device's own [name], or [fallback] for one without. [open] shows Android's output switcher. */
internal data class PodcastOutput(val name: String?, @param:StringRes val fallback: Int, val headphones: Boolean, val casting: Boolean, val open: () -> Unit)

@OptIn(UnstableApi::class)
@Composable
internal fun rememberPodcastOutput(player: Player?): PodcastOutput {
    val context = LocalContext.current
    var output by remember { mutableStateOf(currentOutput(context, player)) }
    DisposableEffect(context, player) {
        val audio = context.getSystemService(AudioManager::class.java)
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) { output = currentOutput(context, player) }
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) { output = currentOutput(context, player) }
        }
        audio.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        val playerListener = object : Player.Listener {
            override fun onDeviceInfoChanged(deviceInfo: DeviceInfo) { output = currentOutput(context, player) }
        }
        player?.addListener(playerListener)
        output = currentOutput(context, player)
        onDispose {
            audio.unregisterAudioDeviceCallback(callback)
            player?.removeListener(playerListener)
        }
    }
    // The switcher is a system dialog; pick up its choice when we come back.
    LifecycleResumeEffect(player) {
        output = currentOutput(context, player)
        onPauseOrDispose { }
    }
    return PodcastOutput(output.productName, output.fallback, output.headphones, output.casting) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            MediaRouter2.getInstance(context).showSystemOutputSwitcher()
        } else {
            // Android 13 has no public output-switcher API; open the system volume panel instead.
            @Suppress("DEPRECATION")
            try { context.startActivity(Intent(Settings.Panel.ACTION_VOLUME)) } catch (_: ActivityNotFoundException) {}
        }
    }
}

/** A device's own name, or [fallback] for one without. */
private data class Output(val productName: String?, @param:StringRes val fallback: Int, val headphones: Boolean, val casting: Boolean = false)

@OptIn(UnstableApi::class)
private fun currentOutput(context: Context, player: Player?): Output {
    if (player?.deviceInfo?.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) {
        val castName = runCatching {
            Cast.getSingletonInstance(context).currentCastSession?.castDevice?.friendlyName
        }.getOrNull()?.takeIf { it.isNotBlank() }
        return Output(castName, R.string.output_casting, headphones = false, casting = true)
    }
    val audio = context.getSystemService(AudioManager::class.java)
    val music = PlatformAudioAttributes.Builder().setUsage(PlatformAudioAttributes.USAGE_MEDIA).build()
    val device = audio.getAudioDevicesForAttributes(music).firstOrNull() ?: return Output(null, R.string.output_this_phone, false)
    return when (device.type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> Output(null, R.string.output_this_phone, false)
        // A headphone jack goes by the phone's own name.
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> Output(null, R.string.output_headphones, true)
        AudioDeviceInfo.TYPE_USB_HEADSET ->
            Output(outputName(device.productName), R.string.output_headphones, true)
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_HEARING_AID ->
            Output(outputName(device.productName), R.string.output_bluetooth, true)
        else -> Output(outputName(device.productName), R.string.output_speaker, false)
    }
}

/**
 * A device's name to show, without the "USB-Audio - " that Android puts before a USB device's
 * own ("USB-Audio - USB-C to 3.5mm Headphone Jack Adapter"). Null for a device without one.
 */
internal fun outputName(productName: CharSequence?): String? =
    productName?.toString()?.removePrefix(USB_PREFIX)?.trim()?.takeIf { it.isNotEmpty() }

private const val USB_PREFIX = "USB-Audio - "
