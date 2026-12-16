package com.remotecontrol.tv.driver.webos

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

class WebOsPointerClient(
    private val httpClient: OkHttpClient,
    private val onReadyChanged: (Boolean) -> Unit
) {
    private val lock = Any()

    @Volatile
    private var socket: WebSocket? = null

    @Volatile
    private var isOpen: Boolean = false

    fun connect(socketPath: String) {
        val prev = synchronized(lock) {
            val s = socket
            socket = null
            isOpen = false
            s
        }
        prev?.close(1000, "Closing pointer")
        onReadyChanged(false)

        val request = Request.Builder().url(socketPath).build()
        synchronized(lock) {
            socket = httpClient.newWebSocket(
                request,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        val current = synchronized(lock) {
                            if (socket !== webSocket) return@synchronized false
                            isOpen = true
                            true
                        }
                        if (!current) {
                            webSocket.cancel()
                            return
                        }
                        onReadyChanged(true)
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        val current = synchronized(lock) {
                            if (socket !== webSocket) return@synchronized false
                            socket = null
                            isOpen = false
                            true
                        }
                        if (current) {
                            onReadyChanged(false)
                        }
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        val current = synchronized(lock) {
                            if (socket !== webSocket) return@synchronized false
                            socket = null
                            isOpen = false
                            true
                        }
                        if (current) {
                            onReadyChanged(false)
                        }
                    }
                }
            )
        }
    }

    fun sendButton(name: String): Boolean = sendPayload("type:button\nname:$name\n\n")

    fun move(dx: Int, dy: Int, drag: Boolean = false): Boolean =
        sendPayload("type:move\ndx:$dx\ndy:$dy\ndown:${if (drag) 1 else 0}\n\n")

    fun click(): Boolean = sendPayload("type:click\n\n")

    fun scroll(dx: Int, dy: Int): Boolean = sendPayload("type:scroll\ndx:$dx\ndy:$dy\n\n")

    private fun sendPayload(text: String): Boolean {
        val ws = synchronized(lock) {
            if (!isOpen) return false
            socket
        } ?: return false
        return ws.send(text)
    }

    fun close() {
        val prev = synchronized(lock) {
            val s = socket
            socket = null
            isOpen = false
            s
        }
        prev?.close(1000, "Closing pointer")
        onReadyChanged(false)
    }
}
