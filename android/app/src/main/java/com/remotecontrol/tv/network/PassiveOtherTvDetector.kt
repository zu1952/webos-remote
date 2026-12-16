package com.remotecontrol.tv.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Collections

/**
 * Passive read-only mDNS detector for Google TV / Android TV devices on the local network.
 * Helps prevent 1-star reviews when a user installs the webOS app for a Google TV model.
 */
object PassiveOtherTvDetector {

    private const val ANDROID_TV_REMOTE_SERVICE = "_androidtvremote2._tcp."

    suspend fun detectGoogleTvDevices(
        context: Context,
        durationMs: Long = 2800L
    ): List<String> = withContext(Dispatchers.IO) {
        val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
            ?: return@withContext emptyList()

        val foundNames = Collections.synchronizedSet(linkedSetOf<String>())
        val listener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
            override fun onDiscoveryStarted(serviceType: String?) = Unit
            override fun onDiscoveryStopped(serviceType: String?) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo?) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo?) {
                val rawName = serviceInfo?.serviceName?.trim()?.takeIf { it.isNotEmpty() } ?: return
                foundNames.add(rawName)
            }
        }

        val started = runCatching {
            nsd.discoverServices(ANDROID_TV_REMOTE_SERVICE, NsdManager.PROTOCOL_DNS_SD, listener)
            true
        }.getOrDefault(false)

        if (!started) {
            return@withContext emptyList()
        }

        try {
            delay(durationMs)
        } finally {
            runCatching { nsd.stopServiceDiscovery(listener) }
        }

        synchronized(foundNames) { foundNames.toList() }
    }
}
