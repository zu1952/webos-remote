package com.remotecontrol.tv.network

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object TvIconLoader {

    private const val MAX_ICON_BYTES = 2 * 1024 * 1024

    private val lanClient = LocalTlsClient.createHttpClientForLocalTv()
    private val publicClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()
    private val cache = LruCache<String, ImageBitmap>(96)

    suspend fun load(url: String?): ImageBitmap? {
        if (url.isNullOrBlank()) return null
        val httpUrl = url.toHttpUrlOrNull() ?: return null

        synchronized(cache) {
            cache.get(url)?.let { return it }
        }

        val client = if (LocalTlsClient.isPrivateLanIp(httpUrl.host)) {
            lanClient
        } else {
            publicClient
        }

        return withContext(Dispatchers.IO) {
            val req = Request.Builder().url(httpUrl).get().build()
            val call = client.newCall(req)
            val handle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                if (cause is CancellationException) {
                    call.cancel()
                }
            }
            try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext null
                    val body = resp.body ?: return@withContext null
                    val contentLength = body.contentLength()
                    if (contentLength > MAX_ICON_BYTES) return@withContext null
                    val bytes = body.bytes()
                    if (bytes.size > MAX_ICON_BYTES) return@withContext null
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
                    val imageBitmap = bitmap.asImageBitmap()
                    synchronized(cache) {
                        cache.put(url, imageBitmap)
                    }
                    imageBitmap
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            } finally {
                handle?.dispose()
            }
        }
    }
}
