@file:Suppress("DEPRECATION", "PreviewAnnotationInFunctionWithParameters")

package com.hyun.robot.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ficat.easyble.BleDevice
import com.ficat.easyble.gatt.callback.BleConnectCallback
import com.ficat.easyble.scan.BleScanCallback
import com.hyun.robot.MyApplication
import com.hyun.robot.MyApplication.Companion.bleManager
import com.hyun.robot.R
import com.hyun.robot.utils.BaseBlueManager
import com.hyun.robot.utils.BleManagerDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
@Preview(showBackground = true, showSystemUi = true, device = "spec:parent=pixel_5,orientation=landscape")
fun AddDeviceScreen(activity: AddDeviceActivity) {
    val deviceViewModel: DeviceViewModel = viewModel()
    val disconnectEvent by deviceViewModel.disconnectEvent.collectAsState()
    var isScanning by remember { mutableStateOf(false) }
    var hasPermissions by remember { mutableStateOf(MyApplication.hasPermissions) }
    var isAddDeviceScreenVisible by remember { mutableStateOf(false) }
    var isConnecting by remember { mutableStateOf(false) }
    var isFirst by remember { mutableStateOf(true) }
    var showLoading by remember { mutableStateOf(false) }
    var showRetry by remember { mutableStateOf(false) }
    var isPair by remember { mutableStateOf(false) }
    var currentDevice by remember { mutableStateOf<BleManagerDevice.BluetoothManagerDevice?>(null) }
    
    val scope = rememberCoroutineScope()

    if (!disconnectEvent.isNullOrEmpty()) {
        deviceViewModel.clearDisconnectEvent()
        showRetry = true
    }

    fun showToast(message: String) {
        scope.launch {
            withContext(Dispatchers.Main) {
                Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    // Move Bluetooth check to LaunchedEffect
    LaunchedEffect(Unit) {
        val bluetoothManager = activity.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val bluetoothAdapter = bluetoothManager.adapter
        if (bluetoothAdapter != null && !bluetoothAdapter.isEnabled) {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            activity.startActivityForResult(
                enableBtIntent,
                BaseBlueManager.REQUEST_ENABLE_BT
            )
        }
    }

    fun getDeviceInfo(onResponse: () -> Unit) {
        scope.launch {
            withContext(Dispatchers.IO) {
                MyApplication.bluetoothService?.getDeviceInfoByCallBack(object :
                    MyApplication.BleInfoCallback {
                    override fun onError(device: BleDevice?) {
                        onResponse()
                    }

                    override fun onSuccess() {
                        onResponse()
                    }
                })
            }
        }
    }

    fun scanBtnBleAction() {
        if (MyApplication.hasPermissions) {
            if (!isScanning) {
                isScanning = true
                bleManager.startDiscovery(object : BleScanCallback {
                    override fun onLeScan(bleDevice: BleDevice?, rssi: Int, scanRecord: ByteArray?) {
                        val deviceFilterName = activity.getStringResource(activity, R.string.deice_filter_name)
                        if (bleDevice != null && bleDevice.name != null && bleDevice.name.contains(deviceFilterName)) {
                            val bmDevice = BleManagerDevice.BluetoothManagerDevice().apply {
                                name = bleDevice.name
                                address = bleDevice.bluetoothDevice.address
                                connState = bleDevice.connectionState
                            }

                            val isAlreadyFound = bleManager.foundDevices.any { it.address == bmDevice.address }
                            val isPaired = bleManager.pairedDevices.any { it.address == bmDevice.address }
                            val isPersisted = bleManager.persistedDevices.any { it.address == bmDevice.address }

                            if (!isAlreadyFound && !isPaired && !isPersisted) {
                                bleManager.foundDevices.add(bmDevice)
                            }
                        }
                    }

                    override fun onStart(startScanSuccess: Boolean, info: String?) {
                        bleManager.foundDevices.clear()
                    }

                    override fun onFinish() {
                        isScanning = false
                    }
                })
            } else {
                isScanning = false
                bleManager.stopDiscovery()
            }
        }
    }

    fun connectToDevice(device: BleManagerDevice.BluetoothManagerDevice) {
        Handler(Looper.getMainLooper()).postDelayed({
            device.address?.let { address ->
                MyApplication.bluetoothService?.toConnectDeviceForAddress(
                    address,
                    object : BleConnectCallback {
                        override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
                            showRetry = true
                            showLoading = false
                            info?.let { showToast(it) }
                        }

                        override fun onStart(startSuccess: Boolean, info: String?, device: BleDevice?) {}

                        override fun onConnected(device: BleDevice?) {
                            bleManager.mCurrentDevice = device
                            getDeviceInfo(onResponse = {
                                if (device != null) {
                                    bleManager.updateDeviceName(device.address, MyApplication.deviceInfo?.name ?: "")
                                }
                                showLoading = false
                                isAddDeviceScreenVisible = true
                                showToast("Connect Successful")
                            })
                        }

                        override fun onDisconnected(info: String?, status: Int, device: BleDevice?) {
                            showLoading = false
                        }
                    })
            }
        }, 300)
    }

    fun pairDevice(device: BluetoothDevice?) {
        device?.let {
            if (it.bondState == BluetoothDevice.BOND_NONE) {
                try {
                    val method = it.javaClass.getMethod("createBond")
                    method.invoke(it)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    val context = LocalContext.current
    val bondReceiver = remember {
        object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == BluetoothDevice.ACTION_BOND_STATE_CHANGED) {
                    val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)

                    when (bondState) {
                        BluetoothDevice.BOND_BONDED -> {
                            showRetry = false
                            isPair = true
                            isConnecting = true
                            isScanning = false
                            currentDevice?.let { connectToDevice(it) }
                        }
                        BluetoothDevice.BOND_NONE -> {
                            isPair = false
                            isConnecting = false
                            showRetry = true
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(context) {
        val filter = IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        context.registerReceiver(bondReceiver, filter)
        onDispose {
            context.unregisterReceiver(bondReceiver)
        }
    }

    fun connectDevice(device: BleManagerDevice.BluetoothManagerDevice) {
        showLoading = true
        if (!isConnecting) {
            val bluetoothManager = activity.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val bDevice = bluetoothManager.adapter?.getRemoteDevice(device.address)
            if (bDevice?.bondState != BluetoothDevice.BOND_BONDED) {
                isPair = false
                pairDevice(bDevice)
            } else {
                isPair = true
                isConnecting = true
                isScanning = false
                connectToDevice(device)
            }
        }
    }

    // Move permission check and initial scan to LaunchedEffect
    LaunchedEffect(MyApplication.hasPermissions) {
        if (!MyApplication.hasPermissions) {
            activity.checkPermission()
        } else {
            if (isFirst) {
                isFirst = false
                scanBtnBleAction()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Text("Scanning Robot", fontWeight = FontWeight.SemiBold, fontSize = 24.sp)
            }, actions = {
                IconButton(onClick = { isAddDeviceScreenVisible = true }) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            })
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            Row(modifier = Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Devices (${bleManager.foundDevices.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 18.dp))
                Spacer(Modifier.weight(1f))
                Button(onClick = { scanBtnBleAction() }) {
                    Text(if (isScanning) "Stop Scanning" else "Start Scanning")
                }
            }
            LazyColumn {
                items(bleManager.foundDevices) { device ->
                    DeviceItem(device = device, isLoading = false, haveClose = false) {
                        currentDevice = device
                        connectDevice(device)
                    }
                }
            }
            if (isScanning) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    CircularProgressIndicator(color = Color.Black, modifier = Modifier.align(Alignment.Center))
                }
            }
        }
        
        if (showLoading) {
            activity.LoadingAlertConnectingDialog(
                isConnecting = showLoading,
                loadingText = "Connecting",
                background = Color(0x34FFFBFB),
                color = Color(0xFF070707),
                onTimeout = {
                    showLoading = false
                    showRetry = true
                }
            )
        }
        
        if (showRetry) {
            ShowReTryModal(onDismiss = { confirmed ->
                if (confirmed) {
                    currentDevice?.let { connectDevice(it) }
                }
                showRetry = false
            })
        }
        
        if (isAddDeviceScreenVisible) {
            activity.BackToHome()
        }
    }
}

@Composable
fun DeviceItem(device: BleManagerDevice.BluetoothManagerDevice, isLoading: Boolean = false, haveClose: Boolean = false, onClickEvent: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(enabled = !isLoading, onClick = onClickEvent).padding(vertical = 4.dp), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            DeviceInfo(device)
            if (haveClose) BluetoothDeleteIcon(device)
            if (isLoading) CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun BluetoothDeleteIcon(device: BleManagerDevice.BluetoothManagerDevice) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        IconButton(onClick = {
            bleManager.removePersistedDevicesDevice(device)
            bleManager.removePairedDevicesDevice(device)
        }, modifier = Modifier.size(32.dp)) {
            Icon(imageVector = Icons.Default.Close, contentDescription = "Delete", modifier = Modifier.size(32.dp), tint = Color.Red)
        }
        Spacer(Modifier.width(24.dp))
    }
}

@Composable
private fun DeviceInfo(device: BleManagerDevice.BluetoothManagerDevice) {
    Column {
        Text(text = device.name ?: "Unnamed Device", style = MaterialTheme.typography.bodyLarge)
        device.address?.let { Text(text = it, style = MaterialTheme.typography.bodySmall) }
    }
}
