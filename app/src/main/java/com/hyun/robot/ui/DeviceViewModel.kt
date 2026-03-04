package com.hyun.robot.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.hyun.robot.service.DeviceDisconnectEvent
import com.hyun.robot.service.DeviceEmojiListEvent
import com.hyun.robot.service.DeviceInfoEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class DeviceViewModel(application: Application) : AndroidViewModel(application) {

    private val _disconnectEvent = MutableStateFlow<String?>(null)
    val disconnectEvent: StateFlow<String?> = _disconnectEvent

    private val _emojilistEvent = MutableStateFlow<String?>(null)
    val emojiListEvent: StateFlow<String?> = _emojilistEvent

    private val _infoEvent = MutableStateFlow<String?>(null)
    val infoEvent: StateFlow<String?> = _infoEvent

    init {
        EventBus.getDefault().register(this)
    }

    override fun onCleared() {
        super.onCleared()
        EventBus.getDefault().unregister(this)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onDeviceDisconnectEvent(event: DeviceDisconnectEvent) {
        _disconnectEvent.value = event.deviceId
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onDeviceEmojiListEvent(event: DeviceEmojiListEvent) {
        _emojilistEvent.value = event.type
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onDeviceInfoEvent(event: DeviceInfoEvent) {
        _infoEvent.value = event.deviceId
    }

    fun clearDisconnectEvent() { _disconnectEvent.value = null }
    fun clearEmojiListEvent() { _emojilistEvent.value = null }
    fun clearInfoEvent() { _infoEvent.value = null }
}

