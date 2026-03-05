package com.hyun.robot

import android.annotation.SuppressLint
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresApi
import com.ficat.easyble.BleDevice
import com.hyun.robot.service.BluetoothService
import com.hyun.robot.ui.DeviceData
import com.hyun.robot.ui.NetWorkChangedData
import com.hyun.robot.utils.BleManagerDevice
import com.hyun.robot.utils.CrashHandler
import com.hyun.robot.utils.RobotBleManager
import com.hyun.robot.utils.WifiAutoConnector

class MyApplication: Application() {

    interface BleInfoCallback {
        fun onSuccess()
        fun onError(device: BleDevice?)
    }

    interface ConnectStatusCallback {
        fun onSuccess()
        fun onRetry()
        fun onError(msg:String)
    }

    interface NotifyCallback {
        fun onSuccess(data: ByteArray?)
        fun onError(data: String?)
    }

    companion object {
        var bluetoothService: BluetoothService? = null
        @SuppressLint("StaticFieldLeak")
        lateinit var bleManager: RobotBleManager
        @SuppressLint("StaticFieldLeak")
        lateinit var wifiAutoConnector: WifiAutoConnector
        lateinit var application: Application
        var deviceInfo: DeviceData? = null
        var currentDevice: BleDevice? = null
        var emojiList: List<String> = emptyList()
        var netWorkChangedData: NetWorkChangedData? = null
        var hasPermissions = false
    }

    @RequiresApi(Build.VERSION_CODES.P)
    override fun onCreate() {
        super.onCreate()
        application = this
        CrashHandler.getInstance().init(this)
        bleManager = RobotBleManager.getInstance(applicationContext)
        wifiAutoConnector = WifiAutoConnector(applicationContext)
        
        // Add demo Tank Robot for testing if not already present
        val demoRobot = BleManagerDevice.BluetoothManagerDevice().apply {
            robotName = "Tank Test Robot"
            name = "Tank Test Robot"
            address = "00:11:22:33:44:55"
            connState = 1
        }
        if (bleManager.pairedDevices.none { it.address == demoRobot.address }) {
            bleManager.pairedDevices.add(demoRobot)
        }

        val serviceIntent = Intent(this, BluetoothService::class.java)
        try {
            bindService(serviceIntent, object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                    val binder = service as BluetoothService.BluetoothServiceBinder
                    bluetoothService = binder.getService()
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    bluetoothService = null
                }
            }, Context.BIND_AUTO_CREATE)
        }catch (e:Exception){
            e.printStackTrace()
        }
    }
}
