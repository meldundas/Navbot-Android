package com.hyun.robot.service

import com.hyun.robot.ui.DeviceDisconnectResponse
import com.hyun.robot.ui.DeviceInfoResponse
import com.hyun.robot.ui.DeviceStatusResponse
import com.hyun.robot.ui.EmojiListResponse
import com.hyun.robot.ui.NetWorkChangedResponse
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import com.ficat.easyble.gatt.callback.BleConnectCallback
import com.google.gson.Gson
import com.hyun.robot.MyApplication
import com.hyun.robot.ui.DeviceResponse
import com.hyun.robot.ui.showToast
import com.hyun.robot.utils.BleCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

// Event classes
data class DeviceInfoEvent(val deviceId: String)
data class DeviceEmojiListEvent(val type: String)
data class DeviceDisconnectEvent(val deviceId: String)

class BluetoothService : Service() {
    private var bleInfoConnectCallback: MyApplication.BleInfoCallback? = null
    private var showEmojiConnectCallback: MyApplication.BleInfoCallback? = null
    private var getEmojiListConnectCallback: MyApplication.BleInfoCallback? = null
    private var networkChangedConnectCallback: MyApplication.BleInfoCallback? = null
    private var hasEvent = false
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var deviceDetailBatteryConnectCallback: MyApplication.BleInfoCallback? = null

    @SuppressLint("ServiceCast", "ForegroundServiceType")
    private fun startForegroundService() {
        val notificationChannelId = "bluetooth_channel"
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                notificationChannelId,
                "Bluetooth Service",
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, notificationChannelId)
            .setContentTitle("Bluetooth service is running.")
            .setContentText("Bluetooth connection in progress...")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(1, notification)
        }
    }

    inner class BluetoothServiceBinder : Binder() {
        fun getService(): BluetoothService {
            return this@BluetoothService
        }
    }

    override fun onBind(intent: Intent?): IBinder {
        return BluetoothServiceBinder()
    }

    @RequiresApi(Build.VERSION_CODES.P)
    override fun onCreate() {
        super.onCreate()
        startForegroundService()
        initEvent()
        if (!EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().register(this)
        }
        Log.d("EventBus response init", "registered=${EventBus.getDefault().isRegistered(this)} " +
                "bus=${System.identityHashCode(EventBus.getDefault())} " +
                "proc=${android.os.Process.myPid()}:${android.app.Application.getProcessName()}")
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(batteryCheckRunnable)
        EventBus.getDefault().unregister(this)
    }

    fun setDeviceDetailBatteryCallBack(callback: MyApplication.BleInfoCallback) {
        deviceDetailBatteryConnectCallback = callback
    }

    //connect to device
    fun toConnectDeviceForAddress(
        address: String,
        callback: BleConnectCallback
    ) {
        if (MyApplication.bleManager.bleManager.isConnected(address)) {
            callback.onConnected(MyApplication.currentDevice)
            showToast("Connect successfully")
        } else {
            scope.launch {
                withContext(Dispatchers.IO) {
                    try {
                        MyApplication.bleManager.connectDevice(address, callback)
                        handler.post(batteryCheckRunnable)
                    } catch (_: Exception) {
                        callback.onFailure(-1, "Error occurred", null)
                    }
                }
            }
        }
    }

    //get device info
    fun getDeviceInfoByCallBack(callback: MyApplication.BleInfoCallback) {
        scope.launch {
            delay(500)
            try {
                val byteArrayList = BleCommand.getDeviceInfoCommand()
                MyApplication.bleManager.sendCommand(byteArrayList)
                bleInfoConnectCallback = callback
            } catch (_: Exception) {
                callback.onError(null)
            }
        }
    }

    fun showEmoji(fileName: String, time: Int, callback: MyApplication.BleInfoCallback) {
        scope.launch {
            delay(500)
            try {
                val byteArrayList = BleCommand.showExpression(fileName, time)
                MyApplication.bleManager.sendCommand(byteArrayList)
                showEmojiConnectCallback = callback
            } catch (_: Exception) {
                callback.onError(null)
            }
        }
    }

    fun getEmojiListCallback(callback: MyApplication.BleInfoCallback) {
        scope.launch {
            delay(500)
            try {
                val byteArrayList = BleCommand.getExpression()
                MyApplication.bleManager.sendCommand(byteArrayList)
                getEmojiListConnectCallback = callback
            } catch (_: Exception) {
                callback.onError(null)
            }
        }
    }

    /**
     * initEvent
     */
    private fun initEvent() {
        hasEvent = hasAnnotationFromMethods(Subscribe::class.java)
    }

    /**
     * Check if there is a specified annotation in the method
     */
    private fun hasAnnotationFromMethods(clazz: Class<out Annotation>): Boolean {
        this::class.java.methods.forEach {
            if (it.isAnnotationPresent(clazz)) {
                return true
            }
        }
        return false
    }

    //device info response
    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    fun onDeviceInfoResponse(event: DeviceInfoResponse) {
        MyApplication.deviceInfo = event.deviceInfo

        EventBus.getDefault().post(DeviceInfoEvent(event.deviceInfo.mac))
        bleInfoConnectCallback?.onSuccess()
        deviceDetailBatteryConnectCallback?.onSuccess()
        val gson = Gson()
        Log.d("EventBus", "onDeviceInfoResponse BleDevice Data Response: ${gson.toJson(event.deviceInfo)}")
    }

    //emoji list response
    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    fun onEmojiListResponse(event: EmojiListResponse) {
        MyApplication.emojiList = event.data.expression
        EventBus.getDefault().post(DeviceEmojiListEvent(event.data.type))
        getEmojiListConnectCallback?.onSuccess()
        val gson = Gson()
        Log.d("EventBus", "onEmojiListResponse BleDevice Data Response: ${gson.toJson(event.data)}")
    }

    //device status response
    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    fun onDeviceStatusResponse(event: DeviceResponse) {
        val gson = Gson()
        Log.d("EventBus", "onDeviceStatusResponse BleDevice Data Response: ${gson.toJson(event)}")
    }

    //device status response
    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    fun onNetWorkChangedResponse(event: NetWorkChangedResponse) {
        MyApplication.netWorkChangedData = event.data
        networkChangedConnectCallback?.onSuccess()
        val gson = Gson()
        Log.d("EventBus", "onNetWorkChangedResponse BleDevice Data Response: ${gson.toJson(event.data)}")
    }

    //device status response
    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    fun onDeviceStatusResponse(event: DeviceStatusResponse) {
        val gson = Gson()
        Log.d("EventBus", "onDeviceStatusResponse BleDevice Data Response: ${gson.toJson(event)}")
    }

    private val handler = Handler(Looper.getMainLooper())
    private val interval: Long = 60 * 1000 // 60 seconds in milliseconds

    private val batteryCheckRunnable = object : Runnable {
        override fun run() {
            getDeviceBattery()
            handler.postDelayed(this, interval)
        }
    }

    private fun getDeviceBattery() {
        MyApplication.bleManager.sendCommand(BleCommand.getDeviceInfoCommand())
    }

    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    fun onDeviceDisconnectResponse(event: DeviceDisconnectResponse) {
        EventBus.getDefault().post(DeviceDisconnectEvent(event.data))
    }
}