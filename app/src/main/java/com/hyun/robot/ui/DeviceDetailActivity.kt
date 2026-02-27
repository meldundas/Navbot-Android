package com.hyun.robot.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Parcelable
import android.view.View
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

    @Deprecated("This method has been deprecated in favor of using the\n      {@link OnBackPressedDispatcher} via {@link #getOnBackPressedDispatcher()}.\n      The OnBackPressedDispatcher controls how back button events are dispatched\n      to one or more {@link OnBackPressedCallback} objects.")
    override fun onBackPressed() {
        val intent = Intent(this, MainActivity::class.java)
        val bundle = Bundle()
        ContextCompat.startActivity(this, intent, bundle)
        super.onBackPressed()
    }
}



