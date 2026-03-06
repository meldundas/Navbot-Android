package com.hyun.robot.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.view.View
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.hyun.robot.ui.theme.RobotTheme
import com.hyun.robot.utils.BleManagerDevice

class DeviceSettingActivity : BaseActivity() {
    private var deviceAddress = ""
    private var deviceName = ""
    private var device: BleManagerDevice.BluetoothManagerDevice? = null

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN
        actionBar?.hide()
        deviceAddress = intent.getStringExtra("DEVICE_ADDRESS") ?: ""
        deviceName = intent.getStringExtra("DEVICE_NAME") ?: ""

        val deviceInfo = intent.getParcelableExtra<BluetoothManagerDeviceInfo>("DEVICE", BluetoothManagerDeviceInfo::class.java)
        deviceInfo?.let {
            val d = BleManagerDevice.BluetoothManagerDevice()
            d.name = it.name
            d.robotName = it.robotName
            d.address = it.address
            d.connState = it.connState
            device = d
        } ?: run {
            // Fallback if parcelable fails
            val d = BleManagerDevice.BluetoothManagerDevice()
            d.name = deviceName
            d.address = deviceAddress
            device = d
        }

        setContent {
            RobotTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var showSplash by remember { mutableStateOf(true) }
                    if (showSplash) {
                        LoadingScreen(onTimeout = { showSplash = false })
                    } else {
                        device?.let {
                            DeviceSettingScreen(this, it)
                        }
                    }
                }
            }
        }
    }

    override fun onBackPressed() {
        val intent = Intent(this, MainActivity::class.java)
        startActivity(intent)
        super.onBackPressed()
    }
}
