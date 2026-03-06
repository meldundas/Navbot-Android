package com.hyun.robot.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowInsets
import android.view.WindowInsetsController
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
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.hyun.robot.MyApplication
import com.hyun.robot.ui.theme.RobotTheme

class AddDeviceActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                    or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        }
        
        actionBar?.hide()

        onBackPressedDispatcher.addCallback(this) {
            val intent = Intent(this@AddDeviceActivity, MainActivity::class.java)
            startActivity(intent)
            finish()
        }
        
        XXPermissions.with(this)
            .permission(PermissionLists.getBluetoothScanPermission())
            .permission(PermissionLists.getBluetoothConnectPermission())
            .permission(PermissionLists.getAccessFineLocationPermission())
            .permission(PermissionLists.getBluetoothAdvertisePermission())
            .request { grantedList, deniedList ->
                if (grantedList.isNotEmpty()) {
                    MyApplication.hasPermissions = true
                } else if (deniedList.isNotEmpty()) {
                    MyApplication.hasPermissions = false
                    XXPermissions.startPermissionActivity(this, deniedList)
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
                    }
                }
            }
        }
    }
}
