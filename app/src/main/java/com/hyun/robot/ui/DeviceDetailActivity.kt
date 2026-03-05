package com.hyun.robot.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.hyun.robot.utils.BleManagerDevice

class DeviceDetailActivity : BaseActivity() {
    private lateinit var context: Context
    var deviceAddress = ""
    var deviceName = ""
    lateinit var device: BleManagerDevice.BluetoothManagerDevice

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        context = this
        
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView)?.let { controller ->
            controller.hide(WindowInsetsCompat.Type.statusBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        
        actionBar?.hide()
        deviceAddress = intent.getStringExtra("DEVICE_ADDRESS") ?: ""
        deviceName = intent.getStringExtra("DEVICE_NAME") ?: ""

        onBackPressedDispatcher.addCallback(this) {
            val intent = Intent(this@DeviceDetailActivity, MainActivity::class.java)
            startActivity(intent)
            finish()
        }

        // Initialize device
        device = BleManagerDevice.BluetoothManagerDevice().apply {
            this.address = deviceAddress
            this.robotName = deviceName
            this.name = deviceName
            this.connState = 1
        }

        setContent {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                var hasPermissions by remember { mutableStateOf(false) }

                XXPermissions.with(this)
                    .permission(PermissionLists.getBluetoothScanPermission())
                    .permission(PermissionLists.getBluetoothConnectPermission())
                    .permission(PermissionLists.getAccessFineLocationPermission())
                    .permission(PermissionLists.getBluetoothAdvertisePermission())
                    .request { grantedList, deniedList ->
                        if (grantedList.isNotEmpty()) {
                            hasPermissions = true
                        } else if (deniedList.isNotEmpty()) {
                            hasPermissions = false
                            showToast(this@DeviceDetailActivity, "Bluetooth permissions are required for this feature")
                            XXPermissions.startPermissionActivity(this@DeviceDetailActivity, deniedList)
                        }
                    }
                
                // Use ShowDetailScreen for Tank Mode
                ShowDetailScreen(this)
            }
        }
    }
}
