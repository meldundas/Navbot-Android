package com.hyun.robot.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat.startActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ficat.easyble.BleDevice
import com.ficat.easyble.gatt.callback.BleConnectCallback
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.hyun.robot.MyApplication
import com.hyun.robot.MyApplication.Companion.bleManager
import com.hyun.robot.R
import com.hyun.robot.ui.theme.RobotTheme
import com.hyun.robot.utils.BaseBlueManager
import com.hyun.robot.utils.BleManagerDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
private const val timeoutMillis: Long = 10000
private val handler = Handler(Looper.getMainLooper())
class MainActivity : BaseActivity() {
    private lateinit var context: Context

    companion object {
        private val showLoading = mutableStateOf(false)
        fun updateShowLoading(status: Boolean) {
            showLoading.value = status

        }

        private const val REQUEST_CODE: Int = 0x01
    }

    private fun requestBLEPermission() {
        ActivityCompat.requestPermissions(
            this, arrayOf(
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ), REQUEST_CODE
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Fix: Replace deprecated systemUiVisibility with WindowInsetsControllerCompat
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.statusBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        
        actionBar?.hide()
        context = this
        showLoading.value = false
        if(!MyApplication.hasPermissions) {
            checkPermission()
        }
        setContent {
            var showSplash by remember { mutableStateOf(true) }
            if (showSplash) {
                LoadingScreen(onTimeout = { showSplash = false })
            } else {
<<<<<<< HEAD
                MainScreen()
=======
                MainScreen()
>>>>>>> tank
            }
            if (showLoading.value) {
                LoadingScreenPage(onTimeout = { showLoading.value = false })
            }
        }

        requestBLEPermission()
    }

    override fun onDestroy() {
        super.onDestroy()
        bleManager.stopDiscovery()
    }
}

@Composable
fun LoadingScreenPage(onTimeout: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .paint(
                painter = painterResource(id = R.drawable.ic_loading),
                contentScale = ContentScale.FillBounds
            ),
        contentAlignment = Alignment.Center
    ) {
    }
}

@Composable
fun AddDevice() {
    val context = LocalContext.current
    val intent = Intent(context, AddDeviceActivity::class.java)
    LaunchedEffect(Unit) {
        // Fix: Use context.startActivity(intent) instead of deprecated static startActivity
        context.startActivity(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
<<<<<<< HEAD
fun MainScreen(activity: BaseActivity = MainActivity()) {
=======
fun MainScreen(activity: BaseActivity = MainActivity()) {>>>>>>> tank
    val image = painterResource(R.drawable.bg_robot_list)
    var isAddDeviceScreenVisible by remember { mutableStateOf(false) }
    val bluetoothManager = activity.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    when (val bluetoothAdapter = bluetoothManager.adapter) {
        null -> {}
        else -> {
            val isEnabled = bluetoothAdapter.isEnabled
            if (!isEnabled) {
                val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                if (ActivityCompat.checkSelfPermission(
                        activity,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    return
                }
                activity.startActivityForResult(
                    enableBtIntent,
                    BaseBlueManager.REQUEST_ENABLE_BT
                )
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = image,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color.Transparent
                    ),
                    title = {
                        Text(
                            "My Robot", fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Left,
                            fontSize = 24.sp,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                )
            },
            floatingActionButton = {
                IconButton(
                    onClick = { isAddDeviceScreenVisible = true },
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_add),
                        contentDescription = "Add",
                        modifier = Modifier.size(60.dp)
                    )
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize()
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(bleManager.pairedDevices) { device ->
                        GridItem(
                            activity = activity,
                            device = device,
                            modifier = Modifier
                                .aspectRatio(1f)
                                .padding(4.dp)
                        )
                    }
                }
            }

            if (isAddDeviceScreenVisible) {
                AddDevice()
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
<<<<<<< HEAD
fun ShowDetail(device: BleManagerDevice.BluetoothManagerDevice, deviceName: String) {
    val context = LocalContext.current
    val intent = Intent(context, DeviceDetailActivity::class.java).apply {
        putExtra("DEVICE_ADDRESS", device.address)
        putExtra("DEVICE_NAME", deviceName)
    }
=======
fun ShowDetail(device: BleManagerDevice.BluetoothManagerDevice, deviceName: String) {
    val context = LocalContext.current
    val intent = Intent(context, DeviceDetailActivity::class.java).apply {
        putExtra("DEVICE_ADDRESS", device.address)
        putExtra("DEVICE_NAME", deviceName)
    }
>>>>>>> tank
    LaunchedEffect(Unit) {
        // Fix: Use context.startActivity(intent) instead of deprecated static startActivity
        context.startActivity(intent)
    }
}

@Composable
private fun GridItem(
    activity: BaseActivity,
    device: BleManagerDevice.BluetoothManagerDevice,
    modifier: Modifier = Modifier
) {

    val deviceViewModel: DeviceViewModel = viewModel()
    val disconnectEvent by deviceViewModel.disconnectEvent.collectAsState()
    val infoEvent by deviceViewModel.infoEvent.collectAsState()

    var isShowDetail by remember { mutableStateOf(false) }
    var deviceName by remember {
        mutableStateOf(device.robotName?.takeIf { it.isNotBlank() } ?: device.name ?: "")
    }
    var showRetry by remember { mutableStateOf(false) }
    var isConnectDevice by remember { mutableStateOf(false) }
    var showLoading by remember { mutableStateOf(false) }

    var batteryLevel = remember {
        val mac = device.address
        val macString = mac?.replace(":", "")
        if (MyApplication.deviceInfo?.mac == macString) {
            MyApplication.deviceInfo?.battery_level?.toInt() ?: 0
        } else 0
    }
    val statusCallBack = object: MyApplication.ConnectStatusCallback{
        override fun onSuccess() {
            showRetry = false
            showLoading = false
        }

        override fun onRetry() {
            showRetry = true
            showLoading = false
        }

        override fun onError(msg:String) {
            showToast(msg)
            isShowDetail = false
            showLoading = false
            isConnectDevice = false
            showRetry = true
        }
    }

    isConnectDevice = bleManager.bleManager.isConnected(device.address)

    //get device info for 10s
    fun getDeviceInfoWithTimeout(callback:MyApplication.ConnectStatusCallback) {
        var isTimeout = true
        val timeoutRunnable = Runnable {
            if (isTimeout) {
                isTimeout = true
                Log.d("Timeout", "Request timed out, setting isConnected = true")
            }
        }

        handler.postDelayed(timeoutRunnable, timeoutMillis)
        getDeviceInfoForMain(onResponse = {
            isTimeout = false
            handler.removeCallbacks(timeoutRunnable)
            if(MyApplication.deviceInfo != null) {
                MyApplication.deviceInfo?.let { dev ->
                    batteryLevel = MyApplication.deviceInfo?.battery_level?.toInt() ?: 0
                    var battery_voltage = MyApplication.deviceInfo?.battery_voltage?.toInt() ?: 0

                    if (battery_voltage > 0) {
                        device.robotName = dev.name
                        deviceName = device.robotName?.takeIf { it.isNotBlank() } ?: device.name ?: ""
                        callback.onSuccess()
                        isConnectDevice = true
                        showToast("Connect Successful")
                    } else {
                        callback.onError("Connect failed")
                        isConnectDevice = false
                    }
                }
            }else{
                callback.onError("Connect failed")
                isConnectDevice = false
            }
        })
    }

    fun tryToConnectGetDeviceInfo(device: BleManagerDevice.BluetoothManagerDevice, callback:MyApplication.ConnectStatusCallback){
        showLoading = true
        device.address?.let {
            scope.launch {
                MyApplication.bluetoothService?.toConnectDeviceForAddress(
                    it,
                    object : BleConnectCallback {
                        override fun onFailure(
                            failureCode: Int,
                            info: String?,
                            device: BleDevice?
                        ) {
                            callback.onError(info?:"Connect Failed")
                        }

                        override fun onStart(
                            startSuccess: Boolean,
                            info: String?,
                            device: BleDevice?
                        ) {

                        }

                        override fun onConnected(device: BleDevice?) {
                            showRetry = false
                            getDeviceInfoWithTimeout(
                                callback = callback
                            )
                        }

                        override fun onDisconnected(
                            info: String?,
                            status: Int,
                            device: BleDevice?
                        ) {

                        }
                    }
                )
            }
        }
    }
    device.robotName = deviceName
    val backgroundColor = Color.White
<<<<<<< HEAD
=======
    
    // Fix: Properly handle nullable values to avoid the redundant Elvis operator warning 
    // and prevent literal "null" strings in the UI.
    // Fix: Properly handle nullable values to avoid the redundant Elvis operator warning
    // and prevent literal "null" strings in the UI.
    val deviceName = when {
        !device.robotName.isNullOrEmpty() -> device.robotName!!
        !device.name.isNullOrEmpty() || !device.address.isNullOrEmpty() -> {
            val name = device.name ?: ""
            val suffix = device.address?.let { getFirst8CharsOfMac(it) } ?: ""
            name + suffix
        }
        else -> "Unknown"
    }
>>>>>>> tank

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .clickable { isShowDetail = true },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            RobotItemTopView(
                initialText = deviceName,
                device = device,
                onChange = { deviceName = it },
                onShowLoading = {showLoading = it}
            )

            Spacer(Modifier.height(16.dp))

            Box(
                modifier = modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(backgroundColor)
                    .border(Dp(1f), Color(0xC8CBD0D6), RoundedCornerShape(Dp(16f))),
                contentAlignment = Alignment.TopStart
            ) {
                BatteryIndicator(
                    level = batteryLevel,
                    modifier = Modifier
                        .size(30.dp)
                        .offset(x = 10.dp, y = 4.dp)
                )

                Image(
                    painter = painterResource(R.drawable.ic_robot_item),
                    contentDescription = "Device Image",
                    modifier = Modifier
                        .size(120.dp)
                        .align(Alignment.Center)
                        .clickable { isShowDetail = true },
                    contentScale = ContentScale.Fit
                )
            }
            if (isShowDetail) {
                ShowDetail(device, deviceName)
            }
        }
    }

    if(!disconnectEvent.isNullOrEmpty()){
        deviceViewModel.clearDisconnectEvent()
        isShowDetail = false
        showLoading = false
        isConnectDevice = false
        showRetry = true
    }

<<<<<<< HEAD
    if(!infoEvent.isNullOrEmpty()){
        deviceViewModel.clearInfoEvent()
        if(MyApplication.deviceInfo != null) {
            MyApplication.deviceInfo?.let { dev ->
                batteryLevel = MyApplication.deviceInfo?.battery_level?.toInt() ?: 0
                var battery_voltage = MyApplication.deviceInfo?.battery_voltage?.toInt() ?: 0
                if (battery_voltage > 0) {
                    device.robotName = dev.name
                    deviceName = device.robotName?.takeIf { it.isNotBlank() } ?: device.name ?: ""
                    isConnectDevice = true
                    showRetry = false
                    showLoading = false
                } else {
                    isConnectDevice = false
                    isShowDetail = false
                    showLoading = false
                    isConnectDevice = false
                    showRetry = true
                }
            }
        }else{
            isConnectDevice = false
            isShowDetail = false
            showLoading = false
            isConnectDevice = false
            showRetry = true
=======
@Composable
fun BatteryIndicator(
    level: Int, // 0-100
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        val canvasColor = when {
            level < 20 -> Color.Red
            level < 50 -> Color.Yellow
            else -> Color.Green
>>>>>>> tank
        }
    }

    if(showRetry){
        ShowReTryModal(onDismiss = {
            if (it) {
                showLoading = true
                if (!bleManager.bleManager.isConnected(device.address)) {
                    tryToConnectGetDeviceInfo(device, callback = statusCallBack)
                }else {
                    getDeviceInfoWithTimeout(callback = statusCallBack)
                }
            }
        })
    }

    if (isShowDetail) {
        if(!isConnectDevice || MyApplication.deviceInfo!!.battery_voltage.toInt() == 0){
            tryToConnectGetDeviceInfo(device,statusCallBack)
        }else {
            ShowDetail(device)
        }
    }

    if(showLoading){
        activity.LoadingAlertConnectingDialog(
            isConnecting = showLoading,
            loadingText = "Connecting",
            onTimeout = { showLoading = false })
    }
}

@SuppressLint("InvalidColorHexValue")
@Composable
fun ShowRobotSettingModal(
<<<<<<< HEAD
    onDismiss: () -> Unit,
    onShowDialog: (Boolean) -> Unit,
    onShowSettingDialog: (Boolean) -> Unit,
    onShowRemoveDialog: (Boolean) -> Unit
) {
    var showDialog by remember { mutableStateOf(true) }

    if (showDialog) {
        Dialog(
            onDismissRequest = {
                showDialog = false
                onDismiss() },
            properties = DialogProperties(
                dismissOnClickOutside = true,
                dismissOnBackPress = true,
                usePlatformDefaultWidth = false
            )) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
//                    .wrapContentSize()
                    .clickable(onClick = {
                        showDialog = false
                        onDismiss()
                    }),
                contentAlignment = Alignment.BottomCenter
               ) {
                Card(
                    modifier = Modifier
                        .wrapContentSize()
//                        .height(360.dp)
                        .background(Color.White, shape = RoundedCornerShape(12.dp))
                        .wrapContentHeight(Alignment.Bottom),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFFFFFFF)
                    )
                ) {
                    Row(modifier = Modifier.padding(8.dp)) {
                        IconButton(modifier = Modifier.size(70.dp), onClick = {
                            showDialog = false
                            onDismiss()
                            onShowDialog(true)
                        }) {
                            Icon(
                                tint = Color.Black,
                                painter = painterResource(R.drawable.ic_item_rename),
                                contentDescription = "Rename",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                            )
                        }

                        IconButton(modifier = Modifier.size(70.dp), onClick = {
                            showDialog = false
                            onShowSettingDialog(true)
                            onDismiss()
                        }) {
                            Icon(
                                tint = Color.Black,
                                painter = painterResource(R.drawable.ic_item_settings),
                                contentDescription = "Settings",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                            )
                        }

                        IconButton(modifier = Modifier.size(70.dp), onClick = {
                            showDialog = false
                            onShowRemoveDialog(true)
                            onDismiss()
                        }) {
                            Icon(
                                tint = Color.Red,
                                painter = painterResource(R.drawable.ic_item_remove),
                                contentDescription = "Remove",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RemoveModal(device: BleManagerDevice.BluetoothManagerDevice, onDismiss: (Boolean) -> Unit) {
    var showDialog by remember { mutableStateOf(true) }
    if (showDialog) {
        Dialog(onDismissRequest = { showDialog = false; onDismiss(false) }) {
            Card(
                modifier = Modifier
                    .wrapContentSize()
                    .width(400.dp)
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        textAlign = TextAlign.Center,
                        text = "Are you sure you want to remove this device?",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        modifier = Modifier
                            .height(50.dp)
                            .fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Button(
                            onClick = {
                                showDialog = false
                                onDismiss(false)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .padding(end = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black
                            ),
                            border = BorderStroke(1.dp, Color(0x80949799))
                        ) {
                            Text(
                                "No",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        }

                        Button(
                            onClick = {
                                bleManager.removePersistedDevicesDevice(device)
                                bleManager.removePairedDevicesDevice(device)
                                device.address?.let { bleManager.disconnectDevice(it) }
                                showDialog = false
                                onDismiss(true)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .padding(start = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF007AFF),
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                "Yes",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShowRenameModal(
    device: BleManagerDevice.BluetoothManagerDevice,
    defaultName: String,
    onDismiss: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(true) }
    val editText = remember { mutableStateOf(defaultName) }
    if (showDialog) {
        Dialog(
            onDismissRequest = {
                onDismiss(editText.value)
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnClickOutside = false,
            )
        ) {

        Card(
                modifier = Modifier
                    .wrapContentSize()
                    .width(330.dp)
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
=======
    device: BleManagerDevice.BluetoothManagerDevice,
    onDismiss: () -> Unit,
    onShowDialog: (Boolean) -> Unit,
    onShowSettingDialog: (Boolean) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .wrapContentSize()
                .height(360.dp)
                .wrapContentHeight(Alignment.Bottom),
            shape = RoundedCornerShape(24.dp),
        ) {
            Row(
                modifier = Modifier.padding(8.dp)
            ) {
                IconButton(modifier = Modifier.size(70.dp), onClick = {
                    onDismiss()
                    onShowDialog(true)
                }) {
                    Icon(
                        tint = Color.Black,
                        painter = painterResource(R.drawable.ic_item_rename),
                        contentDescription = "Rename",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                }

                IconButton(modifier = Modifier.size(70.dp), onClick = {
                    onShowSettingDialog(true)
                    onDismiss()
                }) {
                    Icon(
                        tint = Color.Black,
                        painter = painterResource(R.drawable.ic_item_settings),
                        contentDescription = "Rename",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                }

                IconButton(modifier = Modifier.size(70.dp), onClick = {
                    bleManager.removePersistedDevicesDevice(device)
                    bleManager.removePairedDevicesDevice(device)
                    onDismiss()
                }) {
                    Icon(
                        tint = Color.Red,
                        painter = painterResource(R.drawable.ic_item_remove),
                        contentDescription = "Rename",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShowRenameModal(
    device: BleManagerDevice.BluetoothManagerDevice,
    onDismiss: () -> Unit
) {
    val editText = remember { mutableStateOf(device.robotName.toString()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .wrapContentSize()
                .width(330.dp)
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
        ) {
            @Suppress("DEPRECATION")
            Column(
                modifier = Modifier.padding(
                    top = 24.dp,
                    bottom = 24.dp,
                    start = 40.dp,
                    end = 40.dp
                )
>>>>>>> tank
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Rename",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        modifier = Modifier.height(30.dp)
                    )
                    IconButton(
                        modifier = Modifier.size(18.dp),
                        onClick = onDismiss,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                TextField(
                    value = editText.value,
                    onValueChange = { editText.value = it },
                    singleLine = true,
                    modifier = Modifier
                        .width(240.dp)
                        .height(70.dp)
                        .padding(top = 20.dp)
                    ,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0x4FC4BEBE),
                        unfocusedContainerColor = Color(0x4FC4BEBE),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    )
                )
                Button(
                    onClick = {
                        bleManager.updateDeviceName(device, editText.value)
                        onDismiss()
                    },
                    modifier = Modifier
                        .width(240.dp)
                        .height(70.dp)
                        .padding(top = 30.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF007AFF)
                    )
                ) {
<<<<<<< HEAD
                    // Dialog Header with Close Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Rename",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            modifier = Modifier.height(30.dp)
                        )
                        IconButton(
                            modifier = Modifier.size(18.dp),
                            
                            onClick = {
                                showDialog = false
                                onDismiss(editText.value)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Text(
                        text = "Rename enter a maximum of 20 characters",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        modifier = Modifier.height(30.dp)
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // TextField for editing the name
                    TextField(
                        value = editText.value,
                        onValueChange = { newText ->
                            if (newText.length <= 20) {
                                editText.value = newText
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .width(240.dp)
                            .height(70.dp),
                        colors = TextFieldDefaults.textFieldColors(
                            containerColor = Color(0x4FC4BEBE),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )

                    // Save Button
                    Button(
                        onClick = {
                            if(editText.value.isEmpty()){
                                showToast("please enter name first!")
                            }else if(editText.value.length > 20){
                                showToast("Rename enter a maximum of 20 characters!")
                            }else {
                                bleManager.updateDeviceName(device, editText.value)
                                setNameDeviceInfo(editText.value)
                                showDialog = false
                                onDismiss(editText.value)
                            }
                        },
                        modifier = Modifier
                            .width(240.dp)
                            .height(70.dp)
                            .padding(top = 30.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF))
                    ) {
                        Text("OK", fontSize = 14.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShowPasswordModal(
    address: String,
    wifiName: String,
    password: String,
    onDismiss: (String) -> Unit
) {
//    var context = LocalContext.current
    var showDialog by remember { mutableStateOf(true) }
    val editText = remember { mutableStateOf(password) }

    if (showDialog) {
//        val callback = object : ConnectivityManager.NetworkCallback() {
//            override fun onAvailable(network: Network) {
//                super.onAvailable(network)
//                scope.launch {
//                    withContext(Dispatchers.IO) {
//                        showDialog = false
//                        onDismiss(editText.value)
//                        showToast("Successfully connected to $wifiName")
//                    }
//                }
//                Log.d("WiFiTest", "Connected to Wi-Fi")
//            }
//
//            override fun onUnavailable() {
//                super.onUnavailable()
//                scope.launch {
//                    withContext(Dispatchers.IO) {
//                        showDialog = false
//                        onDismiss(editText.value)
//                        showToast("Failed to connect to $wifiName")
//                    }
//                }
//                Log.e("WiFiTest", "Failed to connect")
//            }
//        }

        Dialog(
            onDismissRequest = {
                showDialog = false
                onDismiss(editText.value)
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Card(
                modifier = Modifier
                    .wrapContentSize()
                    .width(330.dp)
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(
                        top = 24.dp,
                        bottom = 24.dp,
                        start = 40.dp,
                        end = 40.dp
                    )
                ) {
                    // Dialog Header with Close Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Password",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            modifier = Modifier.height(30.dp)
                        )
                        IconButton(
                            modifier = Modifier.size(18.dp),
                            onClick = {
                                showDialog = false
                                onDismiss(password)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))

                    // Password TextField
                    TextField(
                        value = editText.value,
                        onValueChange = { editText.value = it },
                        singleLine = true,
                        modifier = Modifier
                            .width(240.dp)
                            .height(60.dp),
                        colors = TextFieldDefaults.textFieldColors(
                            containerColor = Color(0x4FC4BEBE),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )

                    // Connect Button
                    Button(
                        onClick = {
                            bleManager.updateDeviceWifiInfo(address, wifiName, editText.value)
                          //  bleManager.testConnectWifi(context, wifiName, password, callback)
                            showDialog = false
                            onDismiss(editText.value)
                        },
                        modifier = Modifier
                            .width(240.dp)
                            .height(70.dp)
                            .padding(top = 30.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF))
                    ) {
                        Text("OK", fontSize = 14.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShowEditTextModal(
    address: String,
    title:String,
    keyString:String,
    value: String,
    onDismiss: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(true) }
    val editText = remember { mutableStateOf(value) }

    if (showDialog) {
        Dialog(
            onDismissRequest = {
                showDialog = false
                onDismiss(editText.value)
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Card(
                modifier = Modifier
                    .wrapContentSize()
                    .width(330.dp)
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(
                        top = 24.dp,
                        bottom = 24.dp,
                        start = 40.dp,
                        end = 40.dp
                    )
                ) {
                    // Dialog Header with Close Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            modifier = Modifier.height(30.dp)
                        )
                        IconButton(
                            modifier = Modifier.size(18.dp),
                            onClick = {
                                showDialog = false
                                onDismiss(value)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))

                    // Password TextField
                    TextField(
                        value = editText.value,
                        onValueChange = { editText.value = it },
                        singleLine = true,
                        modifier = Modifier
                            .width(240.dp)
                            .height(60.dp),
                        colors = TextFieldDefaults.textFieldColors(
                            containerColor = Color(0x4FC4BEBE),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )

                    // Connect Button
                    Button(
                        onClick = {
                            showDialog = false
                            bleManager.updateToken(address, keyString,editText.value)
                            onDismiss(editText.value)
                        },
                        modifier = Modifier
                            .width(240.dp)
                            .height(70.dp)
                            .padding(top = 30.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF))
                    ) {
                        Text("OK", fontSize = 14.sp, color = Color.White)
                    }
=======
                    Text("OK", fontSize = 14.sp, color = Color.White)
                    // Dialog Header with Close Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Rename",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            modifier = Modifier.height(30.dp)
                        )
                        IconButton(
                            modifier = Modifier.size(18.dp),
                            onClick = {
                                showDialog = false
                                onDismiss(editText.value)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Text(
                        text = "Rename enter a maximum of 20 characters",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        modifier = Modifier.height(30.dp)
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // TextField for editing the name
                    TextField(
                        value = editText.value,
                        onValueChange = { newText ->
                            if (newText.length <= 20) {
                                editText.value = newText
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .width(240.dp)
                            .height(70.dp),
                        colors = TextFieldDefaults.textFieldColors(
                            containerColor = Color(0x4FC4BEBE),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )

                    // Save Button
                    Button(
                        onClick = {
                            if(editText.value.isEmpty()){
                                showToast("please enter name first!")
                            }else if(editText.value.length > 20){
                                showToast("Rename enter a maximum of 20 characters!")
                            }else {
                                bleManager.updateDeviceName(device, editText.value)
                                setNameDeviceInfo(editText.value)
                                showDialog = false
                                onDismiss(editText.value)
                            }
                        },
                        modifier = Modifier
                            .width(240.dp)
                            .height(70.dp)
                            .padding(top = 30.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF))
                    ) {
                        Text("OK", fontSize = 14.sp, color = Color.White)
                    }

@Composable
fun ShowDeviceSettingPage(device: BleManagerDevice.BluetoothManagerDevice) {
<<<<<<< HEAD
    val devInfo = BluetoothManagerDeviceInfo(
        name = device.name ?: "",
        address = device.address ?: "",
        robotName = device.robotName ?: "",
        connState = device.connState ?: 1
    )
    val intent = Intent(LocalContext.current, DeviceSettingActivity::class.java).apply {
=======
    val context = LocalContext.current
    val intent = Intent(context, DeviceSettingActivity::class.java).apply {
>>>>>>> tank
        putExtra("DEVICE_ADDRESS", device.address)
        putExtra("DEVICE_NAME", device.robotName)
        putExtra("DEVICE", devInfo)
    }
<<<<<<< HEAD
    val bundle = Bundle()
    val context = LocalContext.current
=======
>>>>>>> tank
    LaunchedEffect(Unit) {
        // Fix: Use context.startActivity(intent) instead of deprecated static startActivity
        context.startActivity(intent)
    }
}

fun getDeviceInfoForMain(onResponse: () -> Unit) {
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

@SuppressLint("AutoboxingStateCreation")
@Composable
fun RobotItemTopView(
    initialText: String,
    device: BleManagerDevice.BluetoothManagerDevice,
    onChange: (String) -> Unit,
    onShowLoading: (Boolean) ->Unit
) {
    var isEditing by remember { mutableStateOf(false) }
    var nameText by remember { mutableStateOf(initialText) }

    val statusCallBack = object: MyApplication.ConnectStatusCallback{
        override fun onSuccess() {
            showRetry = false
            onShowLoading(false)
        }

        override fun onRetry() {
            showRetry = true
            onShowLoading(false)
        }

        override fun onError(msg:String) {
            showToast(msg)
            isConnectDevice = false
            showRetry = true
            onShowLoading(false)
        }
    }

    isConnectDevice = bleManager.bleManager.isConnected(device.address)

    //get device info for 10s
    fun getDeviceInfoWithTimeout(callback:MyApplication.ConnectStatusCallback) {
        var isTimeout = true
        val timeoutRunnable = Runnable {
            if (isTimeout) {
                isTimeout = true
                Log.d("Timeout", "Request timed out, setting isConnected = true")
                callback.onError("Connect Timeout")
                isConnectDevice = false
                batteryLevel = 0
            }
        }

        handler.postDelayed(timeoutRunnable, timeoutMillis)
        getDeviceInfoForMain(onResponse = {
            isTimeout = false
            handler.removeCallbacks(timeoutRunnable)
            if(MyApplication.deviceInfo!= null) {
                MyApplication.deviceInfo?.let { dev ->
                    val battery_voltage = dev.battery_voltage.toInt() ?: 0
                    val level = dev.battery_level.toInt() ?: 0
                    if (battery_voltage > 0) {
                        device.robotName = dev.name
                        callback.onSuccess()
                        isConnectDevice = true
                        showToast("Connect Successful")
                        batteryLevel = level
                    } else {
                        callback.onError("Connect Failed")
                        isConnectDevice = false
                        batteryLevel = 0
                    }
                }
            }else{
                callback.onError("Connect Failed")
                isConnectDevice = false
                batteryLevel = 0
            }
        })
    }

    fun tryToConnectGetDeviceInfo(device: BleManagerDevice.BluetoothManagerDevice,callback:MyApplication.ConnectStatusCallback){
        device.address?.let {
            scope.launch {
                MyApplication.bluetoothService?.toConnectDeviceForAddress(
                    it,
                    object : BleConnectCallback {
                        override fun onFailure(
                            failureCode: Int,
                            info: String?,
                            device: BleDevice?
                        ) {
                            onShowLoading(false)
                            callback.onError(info?:"Connect Failed")
                        }

                        override fun onStart(
                            startSuccess: Boolean,
                            info: String?,
                            device: BleDevice?
                        ) {

                        }

                        override fun onConnected(device: BleDevice?) {
                            showRetry = false
                            getDeviceInfoWithTimeout(
                                callback = callback
                            )
                        }

                        override fun onDisconnected(
                            info: String?,
                            status: Int,
                            device: BleDevice?
                        ) {

                        }
                    }
                )
            }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
        ) {
            Text(
                modifier = Modifier
                    .padding(start = 16.dp)
                    .clickable { isEditing = true },
                text = initialText,
        }

        IconButton(
            onClick = {
                isEditing = !isEditing
            },
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_settings),
                contentDescription = "Setting",
                tint = Color.Unspecified,
                modifier = Modifier.size(20.dp)
            )
        }

        if (isEditing) {
            ShowRobotSettingModal(
                device = device,
                onDismiss = { isEditing = false },
                onShowDialog = { showRenameDialog = it },
                onShowSettingDialog = { showSplash = it },
                onShowRemoveDialog = { showRemove = it }
            )}

        if (showRemove) {
            RemoveModal(device, onDismiss = { showRemove = false })
        }

        if (showRenameDialog) {
            if(!isConnectDevice || MyApplication.deviceInfo!!.battery_voltage.toInt() == 0){
                tryToConnectGetDeviceInfo(device,statusCallBack)
            }else {
                device.robotName?.let {
                    ShowRenameModal(
                        device = device,
                        device.robotName!!,
                        onDismiss = {
                            device.robotName = it
                            onChange(it)
                            showRenameDialog = false
                        })
                }
            }
        }

        if (showSplash) {
            onShowLoading(true)
            if(!isConnectDevice || MyApplication.deviceInfo!!.battery_voltage.toInt() == 0){
                tryToConnectGetDeviceInfo(device,statusCallBack)
            }else {
                ShowDeviceSettingPage(device)
            }
        }

        if(showRetry){
            ShowReTryModal(onDismiss = {
                if (it) {
                    onShowLoading(false)
                    if (!bleManager.bleManager.isConnected(device.address)) {
                        tryToConnectGetDeviceInfo(device, callback = statusCallBack)
                    }else {
                        getDeviceInfoWithTimeout(callback = statusCallBack)
                    }
                }
            })
        }
    }
    nameText = initialText
}


@Preview(showBackground = true)
@Composable
fun DefaultPreview() {
    RobotTheme {
        MainScreen()
    }
}
