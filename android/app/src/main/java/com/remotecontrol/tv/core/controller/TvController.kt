package com.remotecontrol.tv.core.controller

import com.remotecontrol.tv.core.model.RemoteKey
import com.remotecontrol.tv.core.model.TvDevice
import com.remotecontrol.tv.core.model.TvState
import kotlinx.coroutines.flow.StateFlow

/**
 * TV remote controller contract for LG webOS / webOS Hub.
 */
interface TvController {
    val state: StateFlow<TvState>

    suspend fun connect(device: TvDevice)
    suspend fun wake(device: TvDevice) {}
    suspend fun disconnect()

    suspend fun sendKey(key: RemoteKey)
    suspend fun launchApp(appId: String)
    suspend fun playYouTubeVideo(videoId: String, playlistId: String? = null)
    suspend fun switchInput(inputId: String)
    suspend fun openChannel(channelId: String)

    suspend fun setVolume(volume: Int)
    suspend fun setMute(mute: Boolean)
    suspend fun setSoundOutput(output: String) {}
    suspend fun refreshSoundOutput() {}
    suspend fun setSoundOutputWithFallback(primary: String, fallback: String? = null) {
        setSoundOutput(primary)
    }

    suspend fun sendText(text: String, replace: Boolean = false)
    suspend fun deleteCharacters(count: Int = 1)

    suspend fun movePointer(dx: Int, dy: Int)
    suspend fun clickPointer()
    suspend fun scrollPointer(dx: Int, dy: Int)

    suspend fun refreshCatalog()

    suspend fun showToast(message: String) {}
    suspend fun openUrlInBrowser(url: String) {}
    suspend fun openStoreApp(appId: String) {}
    suspend fun getSystemSettings(category: String, keys: List<String>): Map<String, String>? = null
    suspend fun setSystemSettings(category: String, settings: Map<String, Any>): Boolean = false
    suspend fun turnOffAndConfirm(): Boolean = false
    suspend fun setNativeSleepTimer(minutes: Int?): Boolean = false
}
