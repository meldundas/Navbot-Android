@file:Suppress("DEPRECATION", "PreviewAnnotationInFunctionWithParameters")

package com.hyun.robot.ui

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val scope = rememberCoroutineScope()
    var showCalibrateDialog by remember { mutableStateOf(false) }
    var showStartCalibrateDialog by remember { mutableStateOf(false) }
    var showSuccessStartCalibrateDialog by remember { mutableStateOf(false) }
    var showSplash by remember { mutableStateOf(true) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var isConnectDevice by remember { mutableStateOf(false) }
    var deviceInfoState by remember { mutableStateOf(DeviceInfoData()) }
    var showCalibrationTip by remember { mutableStateOf(false) }
    var showLoading by remember { mutableStateOf(false) }
    var level by remember { mutableIntStateOf(0) }
    var deviceName by remember { mutableStateOf(deviceSettingInfo?.robotName?.takeIf { it.isNotBlank() } ?: deviceSettingInfo?.name ?: "") }
    var showProgressBar by remember { mutableStateOf(false) }
    var showProgressBarVal by remember { mutableFloatStateOf(0f) }
    var isDeviceSettingScreenVisible by remember { mutableStateOf(false) }
    val image = painterResource(R.drawable.bg_robot_list)
    var isConnected by remember { mutableStateOf(true) }
    val deviceViewModel: DeviceViewModel = viewModel()
    val disconnectEvent by deviceViewModel.disconnectEvent.collectAsState()

    val connectCallback = rememberUpdatedState(object : BleConnectCallback {
        override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
            showLoading = false
            MyApplication.bleManager.mCurrentDevice = null
            isConnected = false
        }

        override fun onStart(startSuccess: Boolean, info: String?, device: BleDevice?) {}

        override fun onConnected(bledevice: BleDevice?) {
            bledevice?.let {
                isConnectDevice = true
                MyApplication.bleManager.connectingDevice = it.bluetoothDevice
                MyApplication.bleManager.mCurrentDevice = it
                MyApplication.bleManager.connectedDevices.apply {
                    remove(it)
                    add(it)
                }
                deviceInfoState.deviceID.value = MyApplication.bleManager.mCurrentDevice?.address ?: ""
                showSplash = false
                showLoading = false
            }
        }

        override fun onDisconnected(info: String?, status: Int, device: BleDevice?) {
            isConnected = false
            isConnectDevice = false
        }
    })

    if (!disconnectEvent.isNullOrEmpty()) {
        deviceViewModel.clearDisconnectEvent()
        showLoading = false
        MyApplication.bleManager.mCurrentDevice = null
        isConnected = false
    }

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
            showSplash = false
            showLoading = false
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
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    ),
                    navigationIcon = {
                        IconButton(
                            modifier = Modifier.size(40.dp),
                            onClick = { isDeviceSettingScreenVisible = true },
                        ) {
                            Icon(
                                modifier = Modifier.size(40.dp),
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "BACK"
                            )
                        }
                    },
                    title = {
                        Text(
                            "Settings", fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Left,
                            fontSize = 24.sp,
                        )
                    }
                )
            }
        ) { padding ->
            Column(modifier = Modifier.padding(padding).padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Column(modifier = Modifier.weight(0.4f).fillMaxHeight()) {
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

                            Row(modifier = Modifier.fillMaxWidth().offset(y = 24.dp), horizontalArrangement = Arrangement.Center) {
                                Text(text = deviceName, fontWeight = FontWeight.Medium, fontSize = 17.sp)
                                IconButton(onClick = { showRenameDialog = true }, modifier = Modifier.size(22.dp)) {
                                    Icon(
                                        modifier = Modifier.size(14.dp),
                                        painter = painterResource(id = R.drawable.ic_edit),
                                        contentDescription = "",
                                        tint = Color.LightGray
                                    )
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            Text(text = "Device ID:", fontWeight = FontWeight.Medium, fontSize = 14.sp, color = Color(0xFF949799))
                            Text(text = deviceInfoState.deviceID.value, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = Color(0xFF949799))
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.54f)
                            .wrapContentHeight()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.White)
                            .padding(24.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "Automatic Servo Calibration", fontWeight = FontWeight.Medium, fontSize = 17.sp)
                                IconButton(onClick = { showCalibrationTip = true }, modifier = Modifier.size(40.dp).padding(start = 8.dp)) {
                                    Icon(painter = painterResource(R.drawable.ic_help), contentDescription = "", modifier = Modifier.size(20.dp))
                                }
                                if (showCalibrationTip) {
                                    LaunchedEffect(showCalibrationTip) { delay(1000); showCalibrationTip = false }
                                    Popup(alignment = Alignment.TopCenter, onDismissRequest = { showCalibrationTip = false }, offset = IntOffset(0, -28)) {
                                        Box(Modifier.background(Color.Black, RoundedCornerShape(8.dp)).padding(8.dp)) {
                                            Text("Calibrate servo motors for proper alignment.", fontSize = 14.sp, color = Color.White)
                                        }
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Button(
                                    onClick = { showCalibrateDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, Color.Black)
                                ) {
                                    Text(text = "Calibrate", color = Color.Black, fontSize = 12.sp)
                                }
                            }
                            
                            Spacer(Modifier.height(30.dp))
                            
                            OutlinedTextField(
                                textStyle = TextStyle(fontWeight = FontWeight.Medium, fontSize = 17.sp),
                                value = deviceInfoState.deviceAddress.value,
                                readOnly = true,
                                onValueChange = { },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0x34A1A3A8),
                                    unfocusedBorderColor = Color(0x34A1A3A8),
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCalibrateDialog) {
        ShowCalibrateModal(onDismiss = { showCalibrateDialog = false; showStartCalibrateDialog = it }, onShowLoading = { showProgressBar = true })
    }

    if (showStartCalibrateDialog) {
        ModelVideoDialog(showDialog = true, onDismiss = { showStartCalibrateDialog = false; showSuccessStartCalibrateDialog = it }, onShowLoading = { showProgressBar = true })
    }

    if (showProgressBar) {
        ProgressDialog(showDialog = true, progress = showProgressBarVal, onDismiss = { showProgressBarVal = 0f; showProgressBar = false })
        LaunchedEffect(showProgressBar) {
            showProgressBarVal = 0f
            while (showProgressBar && showProgressBarVal < 1f) {
                delay(500)
                showProgressBarVal = (showProgressBarVal + 0.25f).coerceAtMost(1f)
            }
        }
    }

    if (showSuccessStartCalibrateDialog) {
        ProgressSuccessDialog(showDialog = true, onDismiss = { showSuccessStartCalibrateDialog = false })
    }

    if (isDeviceSettingScreenVisible) {
        activity.BackToHome()
    }

    if (showRenameDialog) {
        deviceSettingInfo?.let {
            ShowRenameModal(device = it, onDismiss = { showRenameDialog = false })
        }
    }

    if (showLoading) {
        activity.LoadingAlertConnectingDialog(isConnecting = showLoading, loadingText = "Connecting", onTimeout = { showLoading = false })
    }

    if (!isConnected) {
        ShowReTryModal(onDismiss = { confirmed ->
            if (confirmed) {
                showLoading = true
                currentAddress?.let { MyApplication.bluetoothService?.toConnectDeviceForAddress(it, connectCallback.value) }
            }
            isConnected = true
        })
    }
}

@Composable
fun ShowCalibrateModal(onDismiss: (Boolean) -> Unit, onShowLoading: () -> Unit) {
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = { onDismiss(false) }) {
        Card(modifier = Modifier.wrapContentSize().width(400.dp).padding(16.dp), shape = RoundedCornerShape(24.dp)) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text("Calibration", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.height(30.dp).fillMaxWidth(), textAlign = TextAlign.Center)
                Text("Start automatic calibration?", fontSize = 11.sp)
                Row(modifier = Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Button(onClick = { onDismiss(false) }, modifier = Modifier.weight(1f).height(48.dp).padding(end = 8.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black), border = BorderStroke(1.dp, Color.Gray)) {
                        Text("Cancel")
                    }
                    Button(onClick = { 
                        onShowLoading()
                        scope.launch {
                            calibrateServo()
                            delay(2000)
                            onDismiss(true)
                        }
                    }, modifier = Modifier.weight(1f).height(48.dp).padding(start = 8.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF))) {
                        Text("Start", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun ModelVideoDialog(showDialog: Boolean, onDismiss: (Boolean) -> Unit, onShowLoading: () -> Unit) {
    val scope = rememberCoroutineScope()
    if (showDialog) {
        Dialog(onDismissRequest = { onDismiss(false) }) {
            Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.9f))) {
                Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Prepare for calibration", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Button(onClick = { onDismiss(false) }) { Text("Cancel") }
                        Button(onClick = { 
                            onShowLoading()
                            scope.launch {
                                delay(2000)
                                offServo()
                                onDismiss(true)
                            }
                        }) { Text("Next") }
                    }
                }
            }
        }
    }
}

@Composable
fun ProgressDialog(showDialog: Boolean, progress: Float, onDismiss: () -> Unit) {
    if (showDialog) {
        Dialog(onDismissRequest = onDismiss) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.background(Color.White).padding(24.dp)) {
                Text("${(progress * 100).toInt()}%")
                LinearProgressIndicator(progress = { progress })
                Text("Calibrating...")
            }
        }
    }
}

@Composable
fun ProgressSuccessDialog(showDialog: Boolean, onDismiss: () -> Unit) {
    if (showDialog) {
        LaunchedEffect(Unit) { delay(1000); onDismiss() }
        Dialog(onDismissRequest = onDismiss) {
            Text("Success!", modifier = Modifier.background(Color.White).padding(24.dp))
        }
    }
}

fun getDeviceInfo(onResponse: () -> Unit) {
    CoroutineScope(Dispatchers.Main + SupervisorJob()).launch {
        withContext(Dispatchers.IO) {
            MyApplication.bluetoothService?.getDeviceInfoByCallBack(object : MyApplication.BleInfoCallback {
                override fun onError(device: BleDevice?) { onResponse() }
                override fun onSuccess() { onResponse() }
            })
        }
    }
}

fun offServo() {
    CoroutineScope(Dispatchers.IO).launch {
        delay(500)
        MyApplication.bleManager.sendCommand(BleCommand.offServoCommand())
    }
}

fun onServo() {
    CoroutineScope(Dispatchers.IO).launch {
        delay(500)
        MyApplication.bleManager.sendCommand(BleCommand.onServoCommand())
    }
}

fun calibrateServo() {
    CoroutineScope(Dispatchers.IO).launch {
        delay(500)
        MyApplication.bleManager.sendCommand(BleCommand.calibrateServoCommand())
    }
}
