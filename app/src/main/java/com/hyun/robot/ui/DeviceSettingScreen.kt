@file:Suppress("DEPRECATION", "PreviewAnnotationInFunctionWithParameters")

package com.hyun.robot.ui

import android.annotation.SuppressLint
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.request.ImageRequest
import com.ficat.easyble.BleDevice
import com.ficat.easyble.gatt.callback.BleConnectCallback
import com.hyun.robot.MyApplication
import com.hyun.robot.R
import com.hyun.robot.utils.BleCommand
import com.hyun.robot.utils.BleManagerDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
private const val timeoutMillis: Long = 10000
private val handler = Handler(Looper.getMainLooper())

@RequiresApi(Build.VERSION_CODES.Q)
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter", "InvalidColorHexValue")
@Composable

fun DeviceSettingScreen(
    activity: DeviceSettingActivity = DeviceSettingActivity(),
    deviceSettingInfo: BleManagerDevice.BluetoothManagerDevice? = null
) {
    // State variables for UI control
    var showCalibrateDialog by remember { mutableStateOf(false) }
    var showStartCalibrateDialog by remember { mutableStateOf(false) }
    var showSuccessStartCalibrateDialog by remember { mutableStateOf(false) }
    var showSplash by remember { mutableStateOf(true) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var isConnectDevice by remember { mutableStateOf(false) }
    val loadingText by remember { mutableStateOf("Loading") }
    var isClient by remember { mutableStateOf(false) }
    var isShowWifiDialog by remember { mutableStateOf(false) }
    var deviceInfo by remember { mutableStateOf(DeviceInfoData()) }
    var showOpenAiTokenTip by remember { mutableStateOf(false) }
    var showCloudTokenTip by remember { mutableStateOf(false) }
    var showCalibrationTip by remember { mutableStateOf(false) }
    var showLoading by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showCloudToken by remember { mutableStateOf(false) }
    var showOpenAIToken by remember { mutableStateOf(false) }
    var level by remember { mutableStateOf(0) }
    var deviceName by remember {  mutableStateOf(deviceSettingInfo?.robotName?.takeIf { it.isNotBlank() } ?: deviceSettingInfo?.name ?: "")}
    var showProgressBar by remember { mutableStateOf(false) }
    var showProgressBarVal by remember { mutableStateOf(0f) }
    var changeWifName by remember { mutableStateOf("") }
    var isDeviceSettingScreenVisible by remember { mutableStateOf(false) }
    val image = painterResource(R.drawable.bg_robot_list)
    var isConnected by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val deviceViewModel: DeviceViewModel = viewModel()
    val disconnectEvent by deviceViewModel.disconnectEvent.collectAsState()
    // BLE Connection callback
    val connectCallback = rememberUpdatedState(object : BleConnectCallback {
        override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
            showLoading = false
            MyApplication.bleManager.mCurrentDevice = null
            isConnected = false
        }

        override fun onStart(startSuccess: Boolean, info: String?, device: BleDevice?) {
            // Loading text update can be handled here
        }

        override fun onConnected(bledevice: BleDevice?) {
            bledevice?.let {
                isConnectDevice = true
                MyApplication.bleManager.connectingDevice = it.bluetoothDevice
                MyApplication.bleManager.mCurrentDevice = it
                MyApplication.bleManager.connectedDevices.apply {
                    remove(it)
                    add(it)
                }
//                getDeviceInfoWithTimeout()
//                level = device.battery_level.toInt()
                deviceInfo.deviceID.value = MyApplication.bleManager.mCurrentDevice?.address ?: ""
                showSplash = false
                showLoading = false
            }
        }

        fun getDeviceInfoWithTimeout() {
            showSplash = true
            showLoading = true
            var isTimeout = true
            val timeoutRunnable = Runnable {
                if (isTimeout) {
                    isTimeout = true
                    isConnected = false
                    Log.d("Timeout", "Request timed out, setting isConnected = true")
                }
            }

            handler.postDelayed(timeoutRunnable, timeoutMillis)
            getDeviceInfo(onResponse = {
                isTimeout = false
                handler.removeCallbacks(timeoutRunnable)
                MyApplication.deviceInfo?.let { device ->
                    deviceInfo.apply {
                        deviceID.value = device.mac
                        cloudToken.value = device.cloud_token
                        openAIToken.value = device.openAI_token
                        name.value = device.name ?: deviceSettingInfo?.robotName ?: ""
                        deviceAddress.value = device.IP
                    }
                    level = device.battery_level.toInt()
                    showSplash = false
                    showLoading = false
                }
            })
        }

        override fun onDisconnected(info: String?, status: Int, device: BleDevice?) {
            isConnected = false
            isConnectDevice = false
            deviceSettingInfo?.address?.takeIf { it.isNotEmpty() }?.let {
                MyApplication.bluetoothService?.toConnectDeviceForAddress(it, this)
            }
        }
    })

    if(!disconnectEvent.isNullOrEmpty()){
        deviceViewModel.clearDisconnectEvent()
        showLoading = false
        MyApplication.bleManager.mCurrentDevice = null
        isConnected = false
    }
    //get device info for 10s
    fun getDeviceInfoWithTimeout() {
        showSplash = true
        showLoading = true
        var isTimeout = true
        val timeoutRunnable = Runnable {
            if (isTimeout) {
                isTimeout = true
                isConnected = false
                Log.d("Timeout", "Request timed out, setting isConnected = true")
            }
        }

        handler.postDelayed(timeoutRunnable, timeoutMillis)
        getDeviceInfo(onResponse = {
            isTimeout = false
            handler.removeCallbacks(timeoutRunnable)
            MyApplication.deviceInfo?.let { device ->
                deviceInfo.apply {
                    deviceID.value = device.mac
                    cloudToken.value = device.cloud_token ?: ""
                    openAIToken.value = device.openAI_token ?: ""
                    name.value = device.name ?: deviceSettingInfo?.robotName ?: ""
                    deviceInfo.deviceAddress.value = device.IP
                }
                level = device.battery_level?.toInt() ?: 0
                showSplash = false
                showLoading = false
            }
        })
    }

    // Device address and Wi-Fi info setup
    val currentAddress = deviceSettingInfo?.address

    LaunchedEffect(currentAddress) {
        if (currentAddress.isNullOrEmpty()) return@LaunchedEffect
        if (!MyApplication.bleManager.bleManager.isConnected(currentAddress)) {
            showSplash = true
            showLoading = true
            MyApplication.bluetoothService?.toConnectDeviceForAddress(
                currentAddress,
                connectCallback.value
            )
        } else {
            isConnectDevice = true
//            getDeviceInfoWithTimeout()
            showSplash = false
            showLoading = false
        }
    }

    // Wi-Fi info fetching and initialization
//    LaunchedEffect(Unit) {
//        val deviceWifiInfo = MyApplication.bleManager.getDeviceWifiInfo(deviceInfo.deviceID.value)
//        if (deviceWifiInfo != null) {
//            val (_, wifiName, password) = deviceWifiInfo
//            deviceInfo.wifiName.value = wifiName
//            deviceInfo.password.value = password
//        } else {
//            activity.getConnectedWifiSsid(activity)?.let {
//                deviceInfo.wifiName.value = it
//            }
//        }
//        changeWifName = deviceInfo.wifiName.value
//        deviceInfo.cloudToken.value = MyApplication.bleManager.getToken(deviceInfo.deviceID.value,BleCommand.getCloudToken())?:""
//        deviceInfo.openAIToken.value = MyApplication.bleManager.getToken(deviceInfo.deviceID.value,BleCommand.getOpenAIToken())?:""
//    }

    // Device info display
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Device: $deviceName")
        Text("Battery Level: $level%")
        // Add more UI elements like buttons, dialogs, etc. as needed.
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .fillMaxHeight()
            .fillMaxWidth()
    ) {
        Image(
            painter = image,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Color.Transparent, topBar = {
            TopAppBar(colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent
            ), navigationIcon = {
                IconButton(
                    modifier = Modifier.size(40.dp),
                    onClick = {
                        isDeviceSettingScreenVisible = true
                    },
                ) {
                    Icon(
                        modifier = Modifier.size(40.dp),
                        imageVector = Icons.Default.KeyboardArrowLeft,
                        contentDescription = "BACK"
                    )
                }
            }, title = {
                Text(
                    "Settings", fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Left,
                    fontSize = 24.sp,
                )
            }, actions = {

            })
        }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.4f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_robot_item),
                                contentDescription = "Device Image",
                                modifier = Modifier.size(165.dp),
                                contentScale = ContentScale.Fit,
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset(y = 24.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = deviceName,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 17.sp
                                )
                                IconButton(onClick = {
                                    showRenameDialog = true
                                }, modifier = Modifier.size(22.dp)) {
                                    Icon(
                                        modifier = Modifier.size(14.dp),
                                        painter = painterResource(id = R.drawable.ic_edit),
                                        contentDescription = "",
                                        tint = Color.LightGray
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Device ID:",
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = Color(0xFF949799)
                            )
                            Text(
                                text = deviceInfo.deviceID.value,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = Color(0xFF949799)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.54f)
                            .wrapContentHeight()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.White)
                            .padding(start = 24.dp, top = 24.dp, end = 24.dp)
                            .wrapContentHeight(Alignment.Bottom)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White),
                                verticalArrangement = Arrangement.Top,
                                horizontalAlignment = Alignment.Start
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        modifier = Modifier.offset(y = 18.dp),
                                        text = "Automatic Servo Calibration",
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 17.sp
                                    )

                                    IconButton(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .padding(top = 18.dp, start = 8.dp),
                                        onClick = {
                                            showCalibrationTip = true
                                        },
                                    ) {
                                        Image(
                                            alignment = Alignment.CenterStart,
                                            painter = painterResource(R.drawable.ic_help),
                                            contentDescription = "",
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .size(20.dp),
                                        )
                                    }

                                    if (showCalibrationTip) {
                                        LaunchedEffect(showCalibrationTip) {
                                            if (showCalibrationTip) {
                                                delay(1000)
                                                showCalibrationTip = false
                                            }
                                        }
                                        Popup(
                                            alignment = Alignment.TopCenter,
                                            onDismissRequest = { showCalibrationTip = false },
                                            offset = IntOffset(0, y = -28)
                                        ) {
                                            Box(
                                                Modifier
                                                    .background(
                                                        Color.Black, RoundedCornerShape(8.dp)
                                                    )
                                                    .padding(8.dp)
                                            ) {
                                                Text(
                                                    "Click to automatically calibrate the servo motors for proper alignment and movement.",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    textAlign = TextAlign.Center,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.End,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Button(
                                            onClick = {
                                                showCalibrateDialog = true
                                            },
                                            border = BorderStroke(1.dp, Color(0xF000000)),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFFFFFFFF)
                                            )
                                        ) {
                                            Text(
                                                text = "Calibrate",
                                                color = Color.Black,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }

//                                Row {
//                                    Text(
//                                        modifier = Modifier
//                                            .offset(y = 18.dp)
//                                            .weight(0.5f),
//                                        text = "Wifi Mode",
//                                        fontWeight = FontWeight.Medium,
//                                        fontSize = 17.sp
//                                    )
//
//                                    Card(
//                                        shape = RoundedCornerShape(24.dp),
//                                        modifier = Modifier
//                                            .background(Color.White)
//                                            .padding(top = 8.dp),
//                                        colors = CardDefaults.cardColors(
//                                            containerColor = Color(0xF000000)
//                                        )
//                                    ) {
//                                        Row(
//                                            modifier = Modifier
//                                                .wrapContentSize()
//                                                .padding(start = 4.dp, end = 4.dp),
//                                            horizontalArrangement = Arrangement.SpaceEvenly
//                                        ) {
//                                            Button(
//                                                contentPadding = PaddingValues(4.dp),
//                                                onClick = { isClient = false },
//                                                modifier = Modifier
//                                                    .height(38.dp)
//                                                    .padding(top = 4.dp, bottom = 4.dp),
//                                                colors = ButtonDefaults.buttonColors(
//                                                    containerColor = if (!isClient)  Color(0xff34c759) else Color.Transparent,
//                                                )
//                                            ) {
//                                                Text(
//                                                    text = "Server",
//                                                    fontSize = 14.sp,
//                                                    color = if (!isClient) Color.White else Color(
//                                                        0xff949799
//                                                    ),
//                                                    fontWeight = FontWeight.Medium,
//                                                    modifier = Modifier
//                                                        .height(16.dp)
//                                                        .width(54.dp)
//                                                        .offset(x = 8.dp)
//                                                )
//                                            }
//                                            Button(
//                                                contentPadding = PaddingValues(4.dp),
//                                                onClick = { isClient = true },
//                                                modifier = Modifier
//                                                    .height(38.dp)
//                                                    .padding(top = 4.dp, bottom = 4.dp),
//                                                colors = ButtonDefaults.buttonColors(
//                                                    containerColor = if (isClient) Color(0xff34c759) else Color.Transparent,
//                                                )
//                                            ) {
//                                                Text(
//                                                    text = "Client",
//                                                    fontSize = 14.sp,
//                                                    color = if (isClient) Color.White else Color(
//                                                        0xff949799
//                                                    ),
//                                                    fontWeight = FontWeight.Medium,
//                                                    modifier = Modifier
//                                                        .height(16.dp)
//                                                        .width(54.dp)
//                                                        .offset(x = 8.dp)
//                                                )
//                                            }
//                                        }
//                                    }
//                                }
                            if (!isClient) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        textStyle = TextStyle(
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 17.sp
                                        ),
                                        value = deviceInfo.deviceAddress,
                                        readOnly = true,
                                        onValueChange = { deviceInfo.deviceAddress = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .offset(y = 30.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color(0x34A1A3A8),
                                            unfocusedBorderColor = Color(0x34A1A3A8),
                                        )
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth()
                                        .background(Color.White)
                                        .offset(y = 30.dp)
                                        .wrapContentHeight(Alignment.Top)
                                        .border(
                                            width = 1.dp,
                                            color = Color(0x34A1A3A8),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 8.dp, start = 14.dp, end = 14.dp)
                                                .clickable {
                                                    isShowWifiDialog = true
                                                }
                                        ) {
                                            Text(
                                                modifier = Modifier.weight(0.3f),
                                                text = "Wifi Name",
                                                fontSize = 15.sp,
                                                color = Color(0xFF000000)
                                            )
                                            Row(
                                                modifier = Modifier.weight(0.7f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                Text(
                                                    text = wifiName,
                                                    fontSize = 14.sp,
                                                    color = Color(0xFF000000),
                                                    modifier = Modifier.padding(end = 8.dp)
                                                )
                                                Image(
                                                    painter = painterResource(id = R.drawable.ic_next),
                                                    contentDescription = "next",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
>>>>>>> tank

//                            Spacer(modifier = Modifier.height(10.dp))
//                            Column(
//                                modifier = Modifier
//                                    .fillMaxWidth()
//                                    .height(200.dp)
//                                    .verticalScroll(scrollState)
//                                    .background(Color.White),
//                                verticalArrangement = Arrangement.Top,
//                                horizontalAlignment = Alignment.Start
//                            ) {
//
//                                if (!isClient) {
//                                    Spacer(modifier = Modifier.height(20.dp))
//
//                                    Row(modifier = Modifier.fillMaxWidth()) {
//                                        OutlinedTextField(
//                                            textStyle = TextStyle(
//                                                fontWeight = FontWeight.Medium, fontSize = 17.sp
//                                            ),
//                                            value = deviceInfo.deviceAddress.value,
//                                            readOnly = true,
//                                            onValueChange = { deviceInfo.deviceAddress.value = it },
//                                            modifier = Modifier
//                                                .fillMaxWidth()
//                                                .height(50.dp),
//                                            shape = RoundedCornerShape(12.dp),
//                                            colors = TextFieldDefaults.outlinedTextFieldColors(
//                                                focusedBorderColor = Color(0x34A1A3A8),
//                                                unfocusedBorderColor = Color(0x34A1A3A8),
//                                            )
//                                        )
//                                    }
//                                    Spacer(modifier = Modifier.height(20.dp))
//
//                                    Row(
//                                        horizontalArrangement = Arrangement.Center,
//                                        modifier = Modifier
//                                            .fillMaxWidth()
//                                            .padding(
//                                                top = 16.dp,
//                                                start = 16.dp,
//                                                end = 16.dp,
//                                                bottom = 16.dp
//                                            )
//                                    ) {
//                                        Button(
//                                            shape = RoundedCornerShape(12.dp),
//                                            onClick = {
//                                                setWifiDeviceInfo(
//                                                    deviceInfo.wifiName.value,
//                                                    deviceInfo.password.value,
//                                                    deviceInfo.cloudToken.value,
//                                                    deviceInfo.openAIToken.value,
//                                                    "server"
//                                                )
//                                            },
//                                            modifier = Modifier
//                                                .width(240.dp)
//                                                .height(40.dp),
//                                            colors = ButtonDefaults.buttonColors(
//                                                containerColor = Color(0xFF007AFF)
//                                            )
//                                        ) {
//                                            Text(
//                                                "OK", fontSize = 14.sp, color = Color.White
//                                            )
//                                        }
//                                    }
//                                } else {
//                                    Box(
//                                        modifier = Modifier
//                                            .fillMaxHeight()
//                                            .fillMaxWidth()
//                                            .background(Color.White)
//                                            .wrapContentHeight(Alignment.Top)
//                                            .border(
//                                                width = 1.dp,
//                                                color = Color(0x34A1A3A8),
//                                                shape = RoundedCornerShape(16.dp)
//                                            )
//                                    ) {
//                                        Column(
//                                            modifier = Modifier.fillMaxWidth()
//                                        ) {
//                                            Spacer(modifier = Modifier.height(10.dp))
//
//                                            Row(modifier = Modifier
//                                                .fillMaxWidth()
//                                                .padding(top = 8.dp, start = 14.dp, end = 14.dp)
//                                                .clickable {
//                                                    isShowWifiDialog = true
//                                                }) {
//                                                Text(
//                                                    modifier = Modifier.weight(0.3f),
//                                                    text = "Wifi Name",
//                                                    fontSize = 15.sp,
//                                                    color = Color(0xFF000000)
//                                                )
//                                                Row(
//                                                    modifier = Modifier.weight(0.7f),
//                                                    verticalAlignment = Alignment.CenterVertically,
//                                                    horizontalArrangement = Arrangement.End
//                                                ) {
//                                                    Text(
//                                                        textAlign = TextAlign.End,
//                                                        text = deviceInfo.wifiName.value,
//                                                        fontSize = 14.sp,
//                                                        color = Color(0xFF000000),
//                                                        modifier = Modifier
//                                                            .padding(end = 8.dp)
//                                                            .weight(1f),
//                                                        maxLines = 1,
//                                                        overflow = TextOverflow.Ellipsis,
//                                                    )
//                                                    Image(
//                                                        painter = painterResource(id = R.drawable.ic_next),
//                                                        contentDescription = "next",
//                                                        modifier = Modifier.size(16.dp)
//                                                    )
//                                                }
//                                            }
//
//                                            Row(modifier = Modifier
//                                                .fillMaxWidth()
//                                                .clickable {
//                                                    showPassword = true
//                                                }
//                                                .padding(
//                                                    top = 14.dp, start = 14.dp, end = 14.dp
//                                                )) {
//                                                Text(
//                                                    modifier = Modifier.weight(0.3f),
//                                                    maxLines = 1,
//                                                    overflow = TextOverflow.Ellipsis,
//                                                    text = "Password",
//                                                    fontSize = 15.sp,
//                                                    color = Color(0xFF000000)
//                                                )
//                                                Row(
//                                                    modifier = Modifier.weight(0.7f),
//                                                    verticalAlignment = Alignment.CenterVertically,
//                                                    horizontalArrangement = Arrangement.End
//                                                ) {
//                                                    Text(
//                                                        text = "*".repeat(deviceInfo.password.value.length),
//                                                        textAlign = TextAlign.End,
//                                                        fontSize = 14.sp,
//                                                        color = Color(0xFF000000),
//                                                        modifier = Modifier
//                                                            .padding(end = 8.dp)
//                                                            .weight(1f)
//                                                    )
//                                                    Image(
//                                                        painter = painterResource(id = R.drawable.ic_next),
//                                                        contentDescription = "next",
//                                                        modifier = Modifier.size(16.dp)
//                                                    )
//                                                }
//                                            }
//
//                                            Row(modifier = Modifier
//                                                .fillMaxWidth()
//                                                .clickable {
//                                                    showCloudToken = true
//                                                }
//                                                .padding(
//                                                    top = 14.dp, start = 14.dp, end = 14.dp
//                                                )) {
//                                                Text(
//                                                    modifier = Modifier.weight(0.3f),
//                                                    text = "Cloud Token",
//                                                    fontSize = 15.sp,
//                                                    color = Color(0xFF000000)
//                                                )
//                                                IconButton(
//                                                    modifier = Modifier.size(20.dp),
//                                                    onClick = {
//                                                        showCloudTokenTip = true
//                                                    },
//                                                ) {
//                                                    Image(
//                                                        alignment = Alignment.CenterStart,
//                                                        painter = painterResource(R.drawable.ic_help),
//                                                        contentDescription = "",
//                                                        modifier = Modifier
//                                                            .fillMaxSize()
//                                                            .size(20.dp),
//                                                    )
//
//                                                }
//                                                if (showCloudTokenTip) {
//                                                    LaunchedEffect(showCloudTokenTip) {
//                                                        if (showCloudTokenTip) {
//                                                            delay(1000)
//                                                            showCloudTokenTip = false
//                                                        }
//                                                    }
//                                                    Popup(
//                                                        alignment = Alignment.TopCenter,
//                                                        onDismissRequest = {
//                                                            showCloudTokenTip = false
//                                                        },
//                                                        offset = IntOffset(0, y = -28)
//                                                    ) {
//                                                        Box(
//                                                            Modifier
//                                                                .background(
//                                                                    Color.Black,
//                                                                    RoundedCornerShape(8.dp)
//                                                                )
//                                                                .padding(8.dp)
//                                                        ) {
//                                                            Text(
//                                                                "This token is used to authenticate and communicate securely with the cloud service.",
//                                                                fontSize = 14.sp,
//                                                                fontWeight = FontWeight.Medium,
//                                                                textAlign = TextAlign.Center,
//                                                                color = Color.White
//                                                            )
//                                                        }
//                                                    }
//                                                }
//                                                Row(
//                                                    modifier = Modifier.weight(0.7f),
//                                                    verticalAlignment = Alignment.CenterVertically,
//                                                    horizontalArrangement = Arrangement.End
//                                                ) {
//                                                    Text(
//                                                        text = deviceInfo.cloudToken.value,
//                                                        fontSize = 14.sp,
//                                                        textAlign = TextAlign.End,
//                                                        color = Color(0xFF000000),
//                                                        modifier = Modifier
//                                                            .padding(
//                                                                end = 8.dp, start = 20.dp
//                                                            )
//                                                            .weight(1f)
//                                                    )
//                                                    Image(
//                                                        painter = painterResource(id = R.drawable.ic_next),
//                                                        contentDescription = "next",
//                                                        modifier = Modifier.size(16.dp)
//                                                    )
//                                                }
//                                            }
//
//                                            Row(modifier = Modifier
//                                                .fillMaxWidth()
//                                                .clickable {
//                                                    showOpenAIToken = true
//                                                }
//                                                .padding(
//                                                    top = 14.dp,
//                                                    start = 14.dp,
//                                                    end = 14.dp,
//                                                    bottom = 14.dp
//                                                )) {
//                                                Text(
//                                                    modifier = Modifier.weight(0.34f),
//                                                    text = "OpenAI Token",
//                                                    fontSize = 15.sp,
//                                                    color = Color(0xFF000000),
//                                                    maxLines = 1,
//                                                    overflow = TextOverflow.Ellipsis
//                                                )
//
//                                                IconButton(
//                                                    modifier = Modifier.size(20.dp),
//                                                    onClick = {
//                                                        showOpenAiTokenTip = true
//                                                    },
//                                                ) {
//                                                    Image(
//                                                        alignment = Alignment.CenterStart,
//                                                        painter = painterResource(R.drawable.ic_help),
//                                                        contentDescription = "",
//                                                        modifier = Modifier
//                                                            .fillMaxSize()
//                                                            .size(20.dp),
//                                                    )
//
//                                                }
//                                                if (showOpenAiTokenTip) {
//                                                    LaunchedEffect(showOpenAiTokenTip) {
//                                                        if (showOpenAiTokenTip) {
//                                                            delay(1000)
//                                                            showOpenAiTokenTip = false
//                                                        }
//                                                    }
//                                                    Popup(
//                                                        alignment = Alignment.TopCenter,
//                                                        onDismissRequest = {
//                                                            showOpenAiTokenTip = false
//                                                        },
//                                                        offset = IntOffset(0, y = -28)
//                                                    ) {
//                                                        Box(
//                                                            Modifier
//                                                                .background(
//                                                                    Color.Black,
//                                                                    RoundedCornerShape(8.dp)
//                                                                )
//                                                                .padding(8.dp)
//                                                        ) {
//                                                            Text(
//                                                                "This token allows communication with OpenAI services for voice control and AI features.",
//                                                                fontSize = 14.sp,
//                                                                fontWeight = FontWeight.Medium,
//                                                                textAlign = TextAlign.Center,
//                                                                color = Color.White
//                                                            )
//                                                        }
//                                                    }
//                                                }
//                                                Row(
//                                                    modifier = Modifier.weight(0.66f),
//                                                    verticalAlignment = Alignment.CenterVertically,
//                                                    horizontalArrangement = Arrangement.End
//                                                ) {
//                                                    Text(
//                                                        textAlign = TextAlign.End,
//                                                        text = deviceInfo.openAIToken.value,
//                                                        fontSize = 14.sp,
//                                                        color = Color(0xFF000000),
//                                                        modifier = Modifier
//                                                            .padding(
//                                                                end = 8.dp, start = 20.dp
//                                                            )
//                                                            .weight(1f),
//                                                        maxLines = 1,
//                                                        overflow = TextOverflow.Ellipsis
//                                                    )
//                                                    Image(
//                                                        painter = painterResource(id = R.drawable.ic_next),
//                                                        contentDescription = "next",
//                                                        modifier = Modifier.size(16.dp)
//                                                    )
//                                                }
//                                            }
//                                            Row(
//                                                horizontalArrangement = Arrangement.Center,
//                                                modifier = Modifier
//                                                    .fillMaxWidth()
//                                                    .padding(
//                                                        top = 16.dp,
//                                                        start = 16.dp,
//                                                        end = 16.dp,
//                                                        bottom = 16.dp
//                                                    )
//                                            ) {
//                                                Button(
//                                                    shape = RoundedCornerShape(12.dp),
//                                                    onClick = {
//                                                        setWifiDeviceInfo(
//                                                            deviceInfo.wifiName.value,
//                                                            deviceInfo.password.value,
//                                                            deviceInfo.cloudToken.value,
//                                                            deviceInfo.openAIToken.value,
//                                                            "client"
//                                                        )
//                                                    },
//                                                    modifier = Modifier
//                                                        .width(240.dp)
//                                                        .height(40.dp),
//                                                    colors = ButtonDefaults.buttonColors(
//                                                        containerColor = Color(0xFF007AFF)
//                                                    )
//                                                ) {
//                                                    Text(
//                                                        "OK", fontSize = 14.sp, color = Color.White
//                                                    )
//                                                }
//                                            }
//
//                                            Spacer(modifier = Modifier.height(20.dp))
//                                        }
//                                    }
//                                    Spacer(modifier = Modifier.height(60.dp))
//                                }
//                            }
                        }
                    }
                }
            }
        }
    }

    if (showCalibrateDialog) {
        ShowCalibrateModal(onDismiss = {
            showCalibrateDialog = false
            showStartCalibrateDialog = it
        }, onShowLoading = {
            showProgressBar = true
        })
    }

    if (showStartCalibrateDialog) {
        ModelVideoDialog(showDialog = true, onDismiss = {
            showStartCalibrateDialog = false
            showSuccessStartCalibrateDialog = it
        }, onShowLoading = {
            showProgressBar = true
        })
    }

    if (showProgressBar) {
        ProgressDialog(showDialog = true, progress = showProgressBarVal, onDismiss = {
            showProgressBarVal = 0f
            showProgressBar = false
        })

        LaunchedEffect(showProgressBar) {
            showProgressBarVal = 0f
            while (showProgressBar && showProgressBarVal < 1f) {
                delay(500)
                showProgressBarVal = (showProgressBarVal + 0.25f).coerceAtMost(1f)
            }
        }
    }

    if (showSuccessStartCalibrateDialog) {
        ProgressSuccessDialog(
            showDialog = true,
            onDismiss = { showSuccessStartCalibrateDialog = false })
    }

    //show wifi dialog
    if (isShowWifiDialog) {
        activity.WifiListDialog(onDismiss = { isShowWifiDialog = false }, onConnect = { res ->
            var wifiInfo = WifiInfo()
            wifiInfo.SSID = res.SSID
            deviceInfo.wifiName.value = res.SSID
            isShowWifiDialog = false
            changeWifName = res.SSID
        })
    }

    if (isDeviceSettingScreenVisible) {
        activity.BackToHome()
    }

    if (showPassword) {
        ShowPasswordModal(deviceInfo.deviceID.value,
            deviceInfo.wifiName.value,
            deviceInfo.password.value,
            onDismiss = {
                deviceInfo.password.value = it
                showPassword = false
            })
    }

    if (showCloudToken) {
        ShowEditTextModal(deviceInfo.deviceID.value,context.getString(R.string.cloud_token),BleCommand.getCloudToken(), deviceInfo.cloudToken.value, onDismiss = {
            deviceInfo.cloudToken.value = it
            showCloudToken = false
        })
    }

    if (showOpenAIToken) {
        ShowEditTextModal(deviceInfo.deviceID.value,context.getString(R.string.openai_token),BleCommand.getOpenAIToken(), deviceInfo.openAIToken.value, onDismiss = {
            deviceInfo.openAIToken.value = it
            showOpenAIToken = false
        })
    }

    if (showRenameDialog) {
        deviceSettingInfo?.let {
            ShowRenameModal(device = it, deviceName, onDismiss = { newName ->
                showLoading = true
                getDeviceInfo(onResponse = {
                    if (MyApplication.deviceInfo != null) {
                        deviceInfo.name.value = newName
                        level = MyApplication.deviceInfo?.battery_level?.toInt() ?: 0
                        showLoading = false
                    }
                })
                deviceName = newName
                showRenameDialog = false
            })
        }
    }

    if (showLoading) {
        if (MyApplication.currentDevice?.isConnected == true) {
//            getDeviceInfoWithTimeout()
            deviceInfo.deviceID.value = MyApplication.bleManager.mCurrentDevice?.address ?: ""
            showSplash = false
            showLoading = false
        } else {
            activity.LoadingAlertConnectingDialog(isConnecting = showLoading,
                loadingText = loadingText,
                background = Color(0x34FFFBFB),
                color = Color(0xFF070707),
                onTimeout = { showLoading = false })
        }
    }

    // Update Wi-Fi name from external change once user changed network
    if (changeWifName.isNotEmpty()) {
        deviceInfo.wifiName.value = changeWifName
    }

    if (!isConnected) {
        ShowReTryModal(onDismiss = {
            if (it) {
                showLoading = true
                if (!MyApplication.bleManager.bleManager.isConnected(currentAddress)) {
                    showSplash = true
                    if (currentAddress != null) {
                        MyApplication.bluetoothService?.toConnectDeviceForAddress(
                            currentAddress,
                            connectCallback.value
                        )
                    }
                } else {
                    getDeviceInfo(onResponse = {
                        MyApplication.deviceInfo?.let { device ->
                            if(device.battery_level > 0) {
                                deviceInfo.apply {
                                    deviceID.value = device.mac
                                    cloudToken.value = device.cloud_token ?: ""
                                    openAIToken.value = device.openAI_token ?: ""
                                    name.value = device.name ?: deviceSettingInfo?.robotName ?: ""
                                }
                                level = device.battery_level?.toInt() ?: 0
                                showSplash = false
                                showLoading = false
                                isConnectDevice = true
                            }else{
                                showSplash = true
                                showLoading = true
                                isConnectDevice = false
                            }
                        }
                    })
                }
            }
        })
}
}

//calibrate modal
@Composable
fun ShowCalibrateModal(onDismiss: (Boolean) -> Unit,onShowLoading: () -> Unit) {
    var showDialog by remember { mutableStateOf(true) }
    val context = LocalContext.current
    if (showDialog) {
        Dialog(
            onDismissRequest = {
                showDialog = false
                onDismiss(false)
            }, properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Card(
                modifier = Modifier
                    .wrapContentSize()
                    .width(400.dp)
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(
                        top = 24.dp, bottom = 24.dp, start = 20.dp, end = 20.dp
                    )
                ) {
                    Text(
                        textAlign = TextAlign.Center,
                        text = context.getString(R.string.during_the_automatic_calibration),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .height(30.dp)
                            .fillMaxWidth()
                    )

                    Text(
                        textAlign = TextAlign.Left,
                        text = context.getString(R.string.during_the_automatic_calibration),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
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
                                containerColor = Color.White, contentColor = Color.Black
                            ),
                            border = BorderStroke(1.dp, Color(0x80949799)),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 0.dp, pressedElevation = 1.dp
                            )
                        ) {
                            Text(
                                text = context.getString(R.string.cancel),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Button(
                            onClick = {
                                showDialog = false
                                scope.launch {
                                    onShowLoading()
                                    calibrateServo()
                                    delay(2000)
                                    onDismiss(true)
                                }
//                                onDismiss(true)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .padding(start = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF007AFF), contentColor = Color.White
                            ),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 0.dp, pressedElevation = 2.dp
                            )
                        ) {
                            Text(
                                text = context.getString(R.string.start_calibration),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

//calibrate video modal
@Composable
fun ModelVideoDialog(
    showDialog: Boolean, onDismiss: (Boolean) -> Unit, onShowLoading: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var dialogStatus = showDialog
    val context = LocalContext.current
//    val gifTexts = remember {
//        mutableStateListOf(
//            context.getString(R.string.servo_has_been_auto),
//            context.getString(R.string.please_place_the_robot),
//        )
//    }
//    val buttonText = remember { mutableStateListOf("Next", "Next") }
    val gifTexts = remember {
        mutableStateListOf(
//            context.getString(R.string.servo_has_been_auto),
            context.getString(R.string.please_place_the_robot),
        )
    }
    val buttonText = remember { mutableStateListOf("Next") }
    val imageLoader = ImageLoader.Builder(context).components { add(GifDecoder.Factory()) }.build()
    if (dialogStatus) {
        Dialog(
            onDismissRequest = { onDismiss(false) }, properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.White.copy(alpha = 0.9f))
                        .blur(8.dp)
                )

                Box(
                    modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            modifier = Modifier.padding(start = 40.dp, end = 40.dp),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            text = gifTexts[step],
                            color = Color.Black
                        )

                        if (step > 0) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(R.drawable.ic_sit_down)
                                    .crossfade(true).build(),
                                imageLoader = imageLoader,
                                contentDescription = "Loading...",
                                modifier = Modifier
                                    .width(240.dp)
                                    .height(120.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 16.dp)  // Add bottom padding for 16dp space
                    ) {
                        Spacer(modifier = Modifier.weight(1f))  // Takes remaining space to push the buttons down

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Button(
                                onClick = {
                                    dialogStatus = false
                                    onServo()
                                    onDismiss(false)
                                    if (step > 0) {
                                        step -= 1
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .padding(end = 8.dp, start = 16.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White, contentColor = Color.Black
                                ),
                                border = BorderStroke(1.dp, Color(0x80949799)),
                                elevation = ButtonDefaults.buttonElevation(
                                    defaultElevation = 0.dp, pressedElevation = 1.dp
                                )
                            ) {
                                Text(
                                    "Cancel",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Button(
                                onClick = {
                                    onShowLoading()
                                    dialogStatus = false
//                                    if (step > 0) {
//                                        scope.launch {
//                                            calibrateServo()
//                                            delay(2400)
//                                            onDismiss(true)
//                                        }
//                                    } else {
                                        scope.launch {
                                            delay(2000)
                                            offServo()
                                        }
//                                    }
//                                    if (step < 1) {
//                                        step += 1
//                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .padding(start = 8.dp, end = 16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF007AFF), contentColor = Color.White
                                ),
                                elevation = ButtonDefaults.buttonElevation(
                                    defaultElevation = 0.dp, pressedElevation = 2.dp
                                )
                            ) {
                                Text(
                                    text = buttonText[step],
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

//progress modal
@Composable
fun ProgressDialog(
    showDialog: Boolean, progress: Float, // 0.0-1.0
    onDismiss: () -> Unit
) {
    var progressBarVal by remember { mutableStateOf(progress) }

    if (showDialog) {
        Dialog(
            onDismissRequest = onDismiss, properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.White.copy(alpha = 0.9f))
                        .blur(8.dp)
                )

                Box(
                    modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            text = "${(progressBarVal * 100).toInt()}%",
                            color = Color.Black
                        )

                        LinearProgressIndicator(
                            progress = progressBarVal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .fillMaxWidth(0.4f)
                                .height(8.dp),
                            color = Color(0xFF007AFF),
                            trackColor = Color(0x1E000000),
                        )

                        Text(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            text = "Device is calibrating. Please wait.",
                            color = Color.Black
                        )
                    }
                }
            }
        }
    }

    progressBarVal = progress
    if (progressBarVal >= 1f) {
        onDismiss()
    }
}

//calibrate success modal
@Composable
fun ProgressSuccessDialog(
    showDialog: Boolean, onDismiss: () -> Unit
) {
    var showSuccessDialog by remember { mutableStateOf(true) }
    showSuccessDialog = showDialog
    LaunchedEffect(showSuccessDialog) {
        if (showSuccessDialog) {
            delay(1000)
            showSuccessDialog = false
            onDismiss()
        }
    }
    if (showSuccessDialog) {
        Dialog(
            onDismissRequest = onDismiss, properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.White.copy(alpha = 0.9f))
                        .blur(8.dp)
                )

                Box(
                    modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_success),
                            contentDescription = null,
                            modifier = Modifier.size(60.dp),
                            contentScale = ContentScale.Crop
                        )

                        Text(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            text = "Calibration Successful",
                            color = Color.Black
                        )
                    }
                }
            }
        }
    }
}

//retry modal
@Composable
fun ShowReTryModal(onDismiss:  (Boolean) -> Unit) {
    var showDialog by remember { mutableStateOf(true) }

    if (showDialog) {
        Dialog(
            onDismissRequest = {
                showDialog = false
                onDismiss(false)
            }, properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Card(
                modifier = Modifier
                    .wrapContentSize()
                    .width(400.dp)
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(
                        top = 24.dp, bottom = 24.dp, start = 20.dp, end = 20.dp
                    )
                ) {
                    Text(
                        textAlign = TextAlign.Center,
                        text = "Message",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        modifier = Modifier
                            .height(30.dp)
                            .fillMaxWidth()
                    )

                    Text(
                        textAlign = TextAlign.Left,
                        text = "Connection failed, do you want to try reconnecting?",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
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
                                containerColor = Color.White, contentColor = Color.Black
                            ),
                            border = BorderStroke(1.dp, Color(0x80949799)),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 0.dp, pressedElevation = 1.dp
                            )
                        ) {
                            Text(
                                "Cancel",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Button(
                            onClick = {
                                showDialog = false
                                onDismiss(true)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .padding(start = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF007AFF), contentColor = Color.White
                            ),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 0.dp, pressedElevation = 2.dp
                            )
                        ) {
                            Text(
                                "Yes",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

//send off servo command
fun offServo() {
    GlobalScope.launch {
        delay(500)
        var byteArrayList = BleCommand.offServoCommand()
        MyApplication.bleManager.sendCommand(byteArrayList)
    }
}

//send on servo command
fun onServo() {
    GlobalScope.launch {
        delay(500)
        var byteArrayList = BleCommand.onServoCommand()
        MyApplication.bleManager.sendCommand(byteArrayList)
    }
}

//send calibrate servo command
fun calibrateServo() {
    GlobalScope.launch {
        delay(500)
        var byteArrayList = BleCommand.calibrateServoCommand()
        MyApplication.bleManager.sendCommand(byteArrayList)
    }
}

//send get device info modal and callback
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

//set device name
fun setNameDeviceInfo(name: String) {
    GlobalScope.launch {
        delay(500)
        var byteArrayList = BleCommand.setNameCommand(name)
        MyApplication.bleManager.sendCommand(byteArrayList)
    }
}

fun setWifiDeviceInfo(ssid: String, password: String, type: String,cloudToken:String,openAIToken:String ) {
    GlobalScope.launch {
        delay(500)
        var status = type
        if (ssid == "<unknown ssid>" && type != "server") {
            status = "close"
        }
        var byteArrayList = BleCommand.sysWifiCommand(ssid, password, status)
        MyApplication.bleManager.sendCommand(byteArrayList)
        if(type == "server") {
            delay(500)
            var cloudTokenArrayList = BleCommand.setCloudToken(cloudToken)
            MyApplication.bleManager.sendCommand(cloudTokenArrayList)
            delay(500)
            var openAITokenArrayList = BleCommand.setOpenaiToken(openAIToken)
            MyApplication.bleManager.sendCommand(openAITokenArrayList)
        }
        delay(500)
        showToast("Save successful")
    }
}



