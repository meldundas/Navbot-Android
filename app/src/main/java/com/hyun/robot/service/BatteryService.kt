package com.hyun.robot.service

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.hyun.robot.MyApplication
import com.hyun.robot.utils.BleCommand

class BatteryService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val interval: Long = 60 * 1000

    private val batteryCheckRunnable = object : Runnable {
        override fun run() {
            getDeviceBattery()
            handler.postDelayed(this, interval)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        handler.post(batteryCheckRunnable)
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(batteryCheckRunnable)
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    private fun getDeviceBattery() {
        MyApplication.bleManager.sendCommand(BleCommand.getDeviceInfoCommand())
    }
}
