@file:Suppress("DEPRECATION", "PreviewAnnotationInFunctionWithParameters")

package com.hyun.robot.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ficat.easyble.BleDevice
import com.ficat.easyble.gatt.callback.BleConnectCallback
import com.ficat.easyble.scan.BleScanCallback
import com.hjq.permissions.OnPermissionCallback
import com.hjq.permissions.XXPermissions
import com.hyun.robot.MyApplication
import com.hyun.robot.MyApplication.Companion.bleManager
import com.hyun.robot.MyApplication.Companion.deviceInfo
import com.hyun.robot.R
import com.hyun.robot.utils.BaseBlueManager
import com.hyun.robot.utils.BleManagerDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.SocketTimeoutException
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
@Preview(showBackground = true, showSystemUi = true, device = "spec:parent=pixel_5,orientation=landscape")
fun AddDeviceScreen(activity: AddDeviceActivity) {
    val deviceViewModel: DeviceViewModel = viewModel()
    val disconnectEvent by deviceViewModel.disconnectEvent.collectAsState()
    var isScanning by remember { mutableStateOf(false) }
    var showEnableBtDialog by remember { mutableStateOf(false) }
    var hasPermissions by remember { mutableStateOf(MyApplication.hasPermissions) }
    var isAddDeviceScreenVisible by remember { mutableStateOf(false) }
    var isConnecting by remember { mutableStateOf(false) }
    var isFirst  by remember { mutableStateOf(true) }
    var showLoading by remember { mutableStateOf(false) }
    var showRetry by remember { mutableStateOf(false) }
    var isPair by remember { mutableStateOf(false) }
    var currentDevice by remember {  mutableStateOf<BleManagerDevice.BluetoothManagerDevice?>(null) }
    if(!disconnectEvent.isNullOrEmpty()){
        deviceViewModel.clearDisconnectEvent()
        showRetry = true
    }

    fun showToast(message: String) {
        CoroutineScope(Dispatchers.IO).launch {
            withContext(Dispatchers.Main) {
                Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
            }
        }
    }
    val bluetoothManager = activity.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    when (val bluetoothAdapter = bluetoothManager.adapter) {
        null -> {}
        else -> {
            val isEnabled = bluetoothAdapter.isEnabled
            if (!isEnabled) {
                val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                activity.startActivityForResult(
                    enableBtIntent,
                    BaseBlueManager.REQUEST_ENABLE_BT
                )
            }
        }
    }
    fun scanBtnBleAction() {
        if (hasPermissions) {
            if (isScanning == false) {
                isScanning = true
                bleManager.startDiscovery(object :
                    BleScanCallback {
                    override fun onLeScan(
                        bleDevice: BleDevice?,
                        rssi: Int,
                        scanRecord: ByteArray?
                    ) {
                        var deiceFilterName = activity.getStringResource(
                            activity,
                            R.string.deice_filter_name
                        )
                        if (bleDevice != null && bleDevice.name.indexOf(
                                deiceFilterName
                            ) != -1
                        ) {
                            val bmDevice =
                                BleManagerDevice.BluetoothManagerDevice()
                            bmDevice.name = bleDevice.name
                            bmDevice.address = bleDevice.bluetoothDevice.address
                            bmDevice.connState = bleDevice.connectionState

                            if (bleManager.foundDevices.size == 0) {
                                var haveDevice = false
                                for (bluetoothManagerDevice in bleManager.persistedDevices) {
                                    if (bmDevice.address.toString() == bluetoothManagerDevice.address.toString()) {
                                        haveDevice = true
                                    }
                                }
                                if (!haveDevice && bleDevice.name.indexOf(
                                        deiceFilterName
                                    ) != -1
                                ) {
                                    bleManager.foundDevices.add(bmDevice)
                                }
                            } else {
                                var haveDevice = false
                                for (bluetoothManagerDevice in bleManager.foundDevices) {
                                    if (bmDevice.address.toString() == bluetoothManagerDevice.address.toString()) {
                                        haveDevice = true
                                    }
                                }

                                for (bluetoothManagerDevice in bleManager.pairedDevices) {
                                    if (bmDevice.address.toString() == bluetoothManagerDevice.address.toString()) {
                                        haveDevice = true
                                    }
                                }

                                for (bluetoothManagerDevice in bleManager.persistedDevices) {
                                    if (bmDevice.address.toString() == bluetoothManagerDevice.address.toString()) {
                                        haveDevice = true
                                    }
                                }

                                if (!haveDevice && bleDevice.name.indexOf(
                                        deiceFilterName
                                    ) != -1
                                ) {
                                    bleManager.foundDevices.add(bmDevice)
                                }
                            }
                        }
                    }

                    override fun onStart(
                        startScanSuccess: Boolean,
                        info: String?
                    ) {
                        bleManager.foundDevices.clear()
                    }

                    override fun onFinish() {
                        isScanning = false
                    }
                })
            }else {
                isScanning = false
                bleManager.stopDiscovery()
            }
        } else {
            showEnableBtDialog = true
        }
    }

    fun connectToDevice(device:BleManagerDevice.BluetoothManagerDevice){
        Handler(Looper.getMainLooper()).postDelayed({
            device.address?.let {
                MyApplication.bluetoothService?.toConnectDeviceForAddress(
                    it,
                    object : BleConnectCallback {
                        override fun onFailure(
                            failureCode: Int,
                            info: String?,
                            device: BleDevice?
                        ) {
                            info?.let { it1 ->
                                {
                                    showRetry = true
                                    showLoading = false
                                    showToast(it1)
                                }
                            }
                        }

                        override fun onStart(
                            startSuccess: Boolean,
                            info: String?,
                            device: BleDevice?
                        ) {
                        }

                        override fun onConnected(device: BleDevice?) {
                            bleManager.mCurrentDevice = device
                            getDeviceInfo(onResponse = {
                                if (device != null) {
                                    bleManager.updateDeviceName(
                                        device.address,
                                        MyApplication.deviceInfo!!.name
                                    )
                                }
                                MyApplication
                                showLoading = false
                                isAddDeviceScreenVisible = true
                                showToast("Connect Successful")

                            })
                        }

                        override fun onDisconnected(
                            info: String?,
                            status: Int,
                            device: BleDevice?
                        ) {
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
                    val device =
                        intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    val bondState =
                        intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)

                    when (bondState) {
                        BluetoothDevice.BOND_BONDING -> {Log.d("BLE", "pair...: ${device?.address}")}
                        BluetoothDevice.BOND_BONDED -> {
                            showRetry = false
                            isPair = true
                            isConnecting = true
                            isScanning = false
                            connectToDevice(currentDevice!!)
                            Log.d("BLE", "pair success: ${device?.address}")}
                        BluetoothDevice.BOND_NONE ->{
                            isPair = false
                            isConnecting = false
                            showRetry = true
                            Log.d("BLE", "pair failed: ${device?.address}")}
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

    fun isPaired(device: BluetoothDevice?): Boolean {
        return device?.bondState == BluetoothDevice.BOND_BONDED
    }

    fun connectDevice(device:BleManagerDevice.BluetoothManagerDevice){
        showLoading = true
        if(!isConnecting) {
            val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
            val bDevice: BluetoothDevice? = bluetoothAdapter?.getRemoteDevice(device.address)
            if (!isPaired(bDevice)) {
                isPair = false
                pairDevice(bDevice)
            } else {
                isPair = true
                isConnecting = true
                isScanning = false
                if (bluetoothManager.adapter.isEnabled) {
                    connectToDevice(device)
                }
            }
        }
    }

    if(!MyApplication.hasPermissions) {
        activity.checkPermission()
    }else {
        if(isFirst) {
            isFirst = false
            scanBtnBleAction()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Text(
                    "Scanning Robot", fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Left,
                    fontSize = 24.sp,
                )
            }, actions = {
                IconButton(onClick = {
                    isAddDeviceScreenVisible = true
                }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                    )
                }
            })
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Devices (${bleManager.foundDevices.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 18.dp)
                )
                Spacer(Modifier.weight(1f))

                Button(
                    onClick = {
                        scanBtnBleAction()
                    },
                  //  enabled = isButtonEnabled
                ) {
                    Text(if (isScanning) "Stop Scanning" else "Start Scanning")
                }
            }
            LazyColumn {
                items(bleManager.foundDevices) { device ->
                    DeviceItem(
                        device = device,
                        isLoading = false,
                        haveClose = false
                    ) {
                        currentDevice = device
                        connectDevice(device)
                    }
                }
            }
            if (isScanning) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    CircularProgressIndicator(
                        color = Color.Black,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
        if(showLoading){
            activity.LoadingAlertConnectingDialog(isConnecting = showLoading,
                loadingText = "Connecting",
                background = Color(0x34FFFBFB),
                color = Color(0xFF070707),
                onTimeout = {
                    showLoading = false
                    showRetry = true
                })
        }
        if(showRetry){
            ShowReTryModal(onDismiss = {
                if (it) {
                    if(currentDevice!=null){
                        currentDevice?.let { it1 -> connectDevice(it1) }
                    }
                }
            })
        }
        if (isAddDeviceScreenVisible) {
            activity.BackToHome()
        }


    }
}


@Composable
fun DeviceItem(
    device: BleManagerDevice.BluetoothManagerDevice,
    isLoading: Boolean = false,
    haveClose: Boolean = false,
    onClickEvent: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = !isLoading,
                onClick = onClickEvent
            )
            .padding(vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
//            BluetoothIcon()
            DeviceInfo(device)
            if (haveClose) {
                BluetoothDeleteIcon(device)
            }
            ConnectionIndicator(isLoading)
        }
    }
}

@Composable
private fun BluetoothDeleteIcon(device: BleManagerDevice.BluetoothManagerDevice) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Box(
            modifier = Modifier
                .width(32.dp)
                .height(32.dp),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                onClick = {
                    bleManager.removePersistedDevicesDevice(device)
                    bleManager.removePairedDevicesDevice(device)
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Delete",
                    modifier = Modifier.size(32.dp),
                    tint = Color.Red
                )
            }
        }
        Spacer(Modifier.width(24.dp))
    }
}

@Composable
private fun BluetoothIcon() {
    Icon(
        painter = painterResource(R.drawable.ic_robot),
        contentDescription = null,
        modifier = Modifier.size(24.dp)
    )
    Spacer(Modifier.width(16.dp))
}

@SuppressLint("MissingPermission")
@Composable
private fun DeviceInfo(device: BleManagerDevice.BluetoothManagerDevice) {
    Column(modifier = Modifier) {
        Text(
            text = device.name ?: "Unnamed Device",
            style = MaterialTheme.typography.bodyLarge
        )
        device.address?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun ConnectionIndicator(isLoading: Boolean) {
    if (isLoading) {
        CircularProgressIndicator(
            color = Color.Black,
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp
        )
    }
}


