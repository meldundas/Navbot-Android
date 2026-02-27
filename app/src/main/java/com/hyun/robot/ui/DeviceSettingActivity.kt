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
    lateinit var device: BleManagerDevice.BluetoothManagerDevice
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN
        actionBar?.hide()
        deviceAddress = intent.getStringExtra("DEVICE_ADDRESS").toString()
        deviceName = intent.getStringExtra("DEVICE_NAME").toString()

        val deviceInfo = intent.getParcelableExtra<Parcelable>("DEVICE") as? BluetoothManagerDeviceInfo
        deviceInfo?.let {
            device = BleManagerDevice.BluetoothManagerDevice()
            device.name = deviceInfo.name
            device.robotName = deviceInfo.robotName
            device.address = deviceInfo.address
            device.connState = device.connState
        }
        setContent {
            RobotTheme {
                // A surface container using the 'background' color from the theme
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {

                    var showSplash by remember { mutableStateOf(true) }
                    if (showSplash) {
                        LoadingScreen(onTimeout = { showSplash = false })
                    } else {
                        DeviceSettingScreen(this,device)
                        showSplash = false
                    }
                }
            }
        }
    }

    @Deprecated("This method has been deprecated in favor of using the\n      {@link OnBackPressedDispatcher} via {@link #getOnBackPressedDispatcher()}.\n      The OnBackPressedDispatcher controls how back button events are dispatched\n      to one or more {@link OnBackPressedCallback} objects.")
    override fun onBackPressed() {
        val intent = Intent(this, MainActivity::class.java)
        val bundle = Bundle()
        ContextCompat.startActivity(this, intent, bundle)
        super.onBackPressed()
    }

}


