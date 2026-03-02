package com.hyun.robot.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Parcelable
import android.view.View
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
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.hjq.permissions.OnPermissionCallback
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.hyun.robot.MyApplication
import com.hyun.robot.utils.BleManagerDevice

class DeviceDetailActivity : BaseActivity() {
    private lateinit var context: Context
    var deviceAddress = ""
    private var deviceName = ""
    lateinit var device: BleManagerDevice.BluetoothManagerDevice

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        context = this
        
        // Fix: Replace deprecated systemUiVisibility with WindowInsetsControllerCompat
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.statusBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        
        actionBar?.hide()
        deviceAddress = intent.getStringExtra("DEVICE_ADDRESS") ?: ""
        deviceName = intent.getStringExtra("DEVICE_NAME") ?: ""

        // Fix: Replace deprecated onBackPressed() with OnBackPressedDispatcher
        onBackPressedDispatcher.addCallback(this) {
            val intent = Intent(this@DeviceDetailActivity, MainActivity::class.java)
            startActivity(intent)
            finish()
        }

        deviceInfo?.let {
            device = BleManagerDevice.BluetoothManagerDevice()
            device.name = deviceInfo.name
            device.robotName = deviceInfo.robotName
            device.address = deviceInfo.address
            device.connState = device.connState
        }
        setContent {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                var hasPermissions by remember { mutableStateOf(false) }
//                PermissionHandler(
//                    onPermissionsGranted = { hasPermissions = true },
//                    onPermissionsDenied = { }
//                )

                XXPermissions.with(this)
                    .permission(PermissionLists.getBluetoothScanPermission())
                    .permission(PermissionLists.getBluetoothConnectPermission())
                    .permission(PermissionLists.getAccessFineLocationPermission())
                    .permission(PermissionLists.getBluetoothAdvertisePermission())

                    .request { grantedList, deniedList ->
                        run {
                            if (grantedList.size > 0) {
                                hasPermissions = true

                            } else if (deniedList.size > 0) {
                                hasPermissions  =false
                                showToast("Bluetooth permissions are required for this feature")
                                XXPermissions.startPermissionActivity(context, deniedList)
                            }
                        }
                    }
                DeviceDetailScreen(this,device)

            }
        }
    }
<<<<<<< HEAD

=======
>>>>>>> tank
}
