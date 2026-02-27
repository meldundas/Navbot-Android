package com.hyun.robot.utils

import com.hyun.robot.ui.showToast
import okhttp3.*
import java.util.concurrent.TimeUnit

class WebSocketManager(private val url: String) {
    private var webSocket: WebSocket? = null
    private val client = OkHttpClient()
    private var isConnect = false

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            super.onOpen(webSocket, response)
            isConnect = true
            showToast("Connect successful")
            println("WebSocket Connected: ${response.message}")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            super.onMessage(webSocket, text)
            isConnect = true
            println("Received message: $text")
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            super.onFailure(webSocket, t, response)
            isConnect = false
            showToast("Connect failed:${t.message}")
            println("Error: ${t.message},${url}")
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            super.onClosed(webSocket, code, reason)
            isConnect = false

            println("WebSocket Closed: $reason")
        }
    }

    fun isConnect():Boolean{
      return isConnect
    }

    fun connect() {
        if (webSocket == null) {
            val request = Request.Builder()
                .url(url)
                .build()

            webSocket = client.newWebSocket(request, listener)
            client.dispatcher.executorService.shutdown()
        }
    }

    fun sendMessage(message: String) {
        webSocket?.send(message)
    }

    fun disconnect() {
        webSocket?.close(1000, "Goodbye!")
        isConnect = false
        webSocket = null
    }

    fun reconnect() {
        disconnect()
        connect()
    }
}
