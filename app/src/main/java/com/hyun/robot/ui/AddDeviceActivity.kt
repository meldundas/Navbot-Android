package com.hyun.robot.ui

import android.Manifest
import android.content.Intent
import android.os.Bundle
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
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.hyun.robot.MyApplication
import com.hyun.robot.ui.theme.RobotTheme

class AddDeviceActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN
        actionBar?.hide()
        XXPermissions.with(this)
            .permission(PermissionLists.getBluetoothScanPermission())
            .permission(PermissionLists.getBluetoothConnectPermission())
            .permission(PermissionLists.getAccessFineLocationPermission())
            .permission(PermissionLists.getBluetoothAdvertisePermission())

            .request { grantedList, deniedList ->
                run {
                    if (grantedList.size > 0) {
                        MyApplication.hasPermissions = true
                    } else if (deniedList.size > 0) {
                        MyApplication.hasPermissions = false
                        XXPermissions.startPermissionActivity(this, deniedList)
                    }
                }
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
                        AddDeviceScreen(this)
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


