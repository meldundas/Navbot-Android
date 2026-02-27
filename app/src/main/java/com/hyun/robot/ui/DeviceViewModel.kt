package com.hyun.robot.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.lifecycle.AndroidViewModel
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class DeviceViewModel(application: Application) : AndroidViewModel(application) {

    private val _disconnectEvent = MutableStateFlow<String?>(null)
    val disconnectEvent: StateFlow<String?> = _disconnectEvent

    private val _emojilistEvent = MutableStateFlow<String?>(null)
    val emojiListEvent: StateFlow<String?> = _emojilistEvent

    private val _infoEvent = MutableStateFlow<String?>(null)
    val infoEvent: StateFlow<String?> = _infoEvent

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "DEVICE_DISCONNECT_EVENT" -> {
                    _disconnectEvent.value = intent.getStringExtra("deviceId")
                }
                "DEVICE_DEVICE_EMOJI_LIST_EVENT" -> {
                    _emojilistEvent.value = intent.getStringExtra("deviceId")
                }
                "DEVICE_INFO_EVENT" -> {
                    _infoEvent.value = intent.getStringExtra("info")
                }
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction("DEVICE_DISCONNECT_EVENT")
            addAction("DEVICE_CONNECT_EVENT")
            addAction("DEVICE_INFO_EVENT")
        }
        LocalBroadcastManager.getInstance(application).registerReceiver(receiver, filter)
    }

    override fun onCleared() {
        super.onCleared()
        LocalBroadcastManager.getInstance(getApplication()).unregisterReceiver(receiver)
    }

    fun clearDisconnectEvent() { _disconnectEvent.value = null }
    fun clearEmojiListEvent() { _emojilistEvent.value = null }
    fun clearInfoEvent() { _infoEvent.value = null }
}

