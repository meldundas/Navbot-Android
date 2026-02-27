package com.hyun.robot.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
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
import com.hyun.robot.utils.WebSocketManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.hypot

private var connectCallback: BleConnectCallback? = null
private var baseHeight: Byte = BleCommand.BASE_HEIGHT
private var roll: Byte = 0.toByte()
private var linearVel: Byte = 100.toByte()
private var angularVel: Byte = 50.toByte()
private var joyX: Byte = BleCommand.EMPTY_BYTE
private var joyY: Byte = BleCommand.EMPTY_BYTE
private var stableStatus: Byte = BleCommand.BYTE_01
private var connectCount = 0
private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
@SuppressLint("StaticFieldLeak")
private lateinit var activity: DeviceDetailActivity
private var detaildevice: BleManagerDevice.BluetoothManagerDevice? = null
private var robotDeviceType = 1
private var isBluetoothDevice = true
private var serviceUrl = "wss://hub.navbot.com/ws/"
private lateinit var webSocketManager: WebSocketManager
private var isReady = false
private const val timeoutMillis: Long = 10000
private val handler = Handler(Looper.getMainLooper())
@SuppressLint("InvalidColorHexValue", "AutoboxingStateCreation")
@OptIn(ExperimentalMaterial3Api::class)
@Composable

fun DeviceDetailScreen(
    content: DeviceDetailActivity = DeviceDetailActivity(),
    devInfo: BleManagerDevice.BluetoothManagerDevice? = null,
) {
    activity = content
    detaildevice = devInfo
    val deviceViewModel: DeviceViewModel = viewModel()
    val disconnectEvent by deviceViewModel.disconnectEvent.collectAsState()
    val emojiListEvent by deviceViewModel.emojiListEvent.collectAsState()

    var isWifi by remember { mutableStateOf(false) }
    var showSetting by remember { mutableStateOf(false) }
    var showSplash by remember { mutableStateOf(true) }
    val image = painterResource(R.drawable.bg_detail)
    var gotoHome by remember { mutableStateOf(false) }
    var deviceName by remember {  mutableStateOf(detaildevice?.robotName?.takeIf { it.isNotBlank() } ?: detaildevice?.name ?: "")}
    var loadingText by remember { mutableStateOf("Connecting") }
    var isConnectDevice by remember { mutableStateOf(false) }
    var showExpressionModal by remember { mutableStateOf(false) }
    var level by remember { mutableIntStateOf(0) }
    var isEditing by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showRemove by remember { mutableStateOf(false) }
    var isConnected by remember { mutableStateOf(true) }
    var emojiList = remember { mutableStateListOf<String>() }
    var isToggleOn by remember { mutableStateOf(false) }
    var showLoading by remember { mutableStateOf(true) }
    var webSocketCloudUrl by remember { mutableStateOf("") }
    var isToggleReady by remember { mutableStateOf(false) }
    var showRetry by remember { mutableStateOf(false) }
    isBluetoothDevice = !isWifi
    val imageLoader = ImageLoader.Builder(content).components { add(GifDecoder.Factory()) }.build()
    var emojiDefaultImg by remember { mutableStateOf(R.drawable.ic_default_emoji) }
    var batteryCallback  = object :MyApplication.BleInfoCallback{
        override fun onSuccess() {
            level = MyApplication.deviceInfo?.battery_level?.toInt() ?:0
        }

        override fun onError(device: BleDevice?) {
        }

    }

    if(!disconnectEvent.isNullOrEmpty()){
        deviceViewModel.clearDisconnectEvent()
        if(isToggleOn){
            isConnectDevice = false
            isToggleOn = false
            showRetry = true
        }
    }

    if(!emojiListEvent.isNullOrEmpty()){
        deviceViewModel.clearEmojiListEvent()
        showSplash = false
        showLoading = false
        isToggleOn = true
        emojiList.clear()
        if (MyApplication.emojiList.isNotEmpty()) { emojiList.addAll(MyApplication.emojiList) }
    }

    //1. en-01  2. es-02  3.
    var robotType by remember { mutableIntStateOf(1) }
    if (detaildevice != null) {
        if (detaildevice!!.name.equals("navbot_en01")) {
            robotType = 1
        } else if (detaildevice!!.name.equals("navbot_es02")) {
            robotType = 2
        }
    }
    robotDeviceType = robotType
    level = MyApplication.deviceInfo?.battery_level?.toInt() ?: 0
    showLoading = true

    connectCallback = object : BleConnectCallback {
        override fun onFailure(
            failureCode: Int,
            info: String?,
            device: BleDevice?
        ) {
            showLoading = false

            MyApplication.bleManager.mCurrentDevice = null
            connectCount++
            showSplash = false
            isConnectDevice = false
            isToggleOn = false
            isConnected = false
        }

        override fun onStart(
            startSuccess: Boolean,
            info: String?,
            device: BleDevice?
        ) {
            loadingText = "Connecting"
            showSplash = true
        }

        override fun onConnected(device: BleDevice?) {
            showLoading = false

            if (device != null) {
                MyApplication.currentDevice = device
                MyApplication.bleManager.connectingDevice = MyApplication.currentDevice?.bluetoothDevice
                MyApplication.bleManager.mCurrentDevice = device
                MyApplication.bleManager.connectedDevices.remove(device)
                MyApplication.bleManager.connectedDevices.add(device)
            }
            connectCount = 0
            joyY = 0x05.toByte()
            isToggleOn = true
            isConnectDevice = true
        }


        override fun onDisconnected(
            info: String?,
            status: Int,
            device: BleDevice?
        ) {
            isConnectDevice = false
            isToggleOn = false
        }
    }
//    webSocketCloudUrl = serviceUrl + (MyApplication.bleManager.getToken(detaildevice!!.address!!,"cloud_token") ?: "c1a51d1241ff4c06aa74fa7ab962ca05")
//    webSocketManager = WebSocketManager(webSocketCloudUrl)

    fun getEmojiList(){
        MyApplication.bluetoothService?.getEmojiListCallback(object:MyApplication.BleInfoCallback{
            override fun onSuccess() {
                showSplash = false
                showLoading = false
                isToggleOn = true
                emojiList.clear()
                if (MyApplication.emojiList.isNotEmpty()) { emojiList.addAll(MyApplication.emojiList) }
            }

            override fun onError(device: BleDevice?) {
                showSplash = false
                showLoading = false
                isToggleOn = true
                emojiList.clear()
            }
        })
    }

    MyApplication.bluetoothService?.setDeviceDetailBatteryCallBack(batteryCallback)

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
                            onClick = {
                                gotoHome = true
                            },
                        ) {
                            Icon(
                                modifier = Modifier.size(40.dp),
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "BACK"
                            )
                        }
                    },
                    title = {
                        Row(
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Text(
                                text = deviceName,
                                color = Color.Black,
                                fontSize = 18.sp,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(top = 8.dp)
                            )

                            BatteryIndicator(
                                level = level,
                                modifier = Modifier
                                    .size(30.dp)
                                    .offset(x = 20.dp, y = 8.dp)
                            )

                            Box(
                                modifier = Modifier
                                    .padding(start = 160.dp, end = 8.dp)
                            ) {
                                Text(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    text = "ROBOT GO",
                                    color = Color.Black,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }

                            Switch(checked = isToggleReady, onCheckedChange = { status ->
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        isToggleReady = status
                                        isReady = status
                                        sendBleSettingData()
                                    }
                                }
                            } , colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor =  Color(0xFF007AFF),
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = Color.Gray,
                            ), thumbContent = {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .background(
                                            color = if (isToggleReady) Color.White
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                            shape = CircleShape
                                        )
                                )
                            }
                                )

                        }
                    },
                    actions = {
                        if(robotType ==1) {
                            Card(
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .background(Color.Transparent)
                                    .padding(top = 1.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xF000000)
                                )
                            ) {
//                                Row(
//                                    modifier = Modifier
//                                        .wrapContentSize()
//                                        .padding(start = 4.dp, end = 4.dp),
//                                    horizontalArrangement = Arrangement.SpaceEvenly
//                                ) {
//                                    Button(
//                                        contentPadding = PaddingValues(4.dp),
//                                        onClick = {
//                                            isWifi = false
//                                            isBluetoothDevice = true
//                                            if(robotDeviceType == 1 ) {
//                                                webSocketManager.disconnect()
//                                                isToggleOn = false
//                                                showLoading = true
//                                            }
//                                        },
//                                        modifier = Modifier
//                                            .height(37.dp)
//                                            .width(40.dp)
//                                            .padding(top = 4.dp, bottom = 4.dp),
//                                        colors = ButtonDefaults.buttonColors(
//                                            containerColor = if (!isWifi) Color.White else Color.Transparent,
//                                        )
//                                    ) {
//
//                                        Image(
//                                            painter = painterResource(R.drawable.ic_bluetooth),
//                                            contentDescription = "",
//                                            modifier = Modifier
//                                                .height(17.dp)
//                                                .width(23.dp),
//                                            contentScale = ContentScale.Fit,
//                                            colorFilter = if (!isWifi) ColorFilter.tint(Color.Black) else ColorFilter.tint(
//                                                Color(0xff949799)
//                                            ),
//                                        )
//                                    }
//                                    Button(
//                                        contentPadding = PaddingValues(4.dp),
//                                        onClick = {
//                                            isWifi = true
//                                            isBluetoothDevice = false
//                                            if(robotDeviceType == 1 ) {
//                                                webSocketManager.connect()
//                                                isToggleOn = true
//                                                showLoading = false
//                                            }
//                                        },
//                                        modifier = Modifier
//                                            .height(37.dp)
//                                            .width(40.dp)
//                                            .padding(top = 4.dp, bottom = 4.dp),
//                                        colors = ButtonDefaults.buttonColors(
//                                            containerColor = if (isWifi) Color.White else Color.Transparent,
//                                        )
//                                    ) {
//
//                                        Image(
//                                            painter = painterResource(R.drawable.ic_wifi),
//                                            contentDescription = "",
//                                            modifier = Modifier
//                                                .height(17.dp)
//                                                .width(23.dp),
//                                            contentScale = ContentScale.Fit,
//                                            colorFilter = if (isWifi) ColorFilter.tint(Color.Black) else ColorFilter.tint(
//                                                Color(0xff949799)
//                                            ),
//                                        )
//                                    }
//                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .size(80.dp)
                                .offset(x = 12.dp, y = 18.dp)
                                .background(Color.Transparent),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(
                                onClick = {
                                    isToggleOn = !isConnectDevice
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            if (isToggleOn) {
                                                isConnectDevice = true
                                                toConnectDevice()
                                            } else {
                                                isConnectDevice = false
                                                if(robotDeviceType == 1 ) {
                                                    if (isBluetoothDevice) {
                                                        MyApplication.bleManager.disconnectDevice(
                                                            activity.deviceAddress
                                                        )
                                                    }else{
                                                        webSocketManager.disconnect()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .padding(end = 50.dp)
                                    .size(40.dp),
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (isConnectDevice) R.drawable.ic_close
                                        else R.drawable.ic_open
                                    ),
                                    contentDescription = "disconnect",
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(40.dp)
                                )
                            }

//                            IconButton(
//                                onClick = {
//                                    showSetting = !showSetting
//                                },
//                                modifier = Modifier
//                                    .size(40.dp)
//                                    .padding(end = 18.dp),
//                            ) {
//                                Icon(
//                                    painter = painterResource(id = R.drawable.ic_settings),
//                                    contentDescription = "Setting",
//                                    tint = Color.Unspecified,
//                                    modifier = Modifier.size(20.dp)
//                                )
//                            }
                        }
                    }
                )
            }
        ) { padding ->
            if (robotType == 1) {
                Column(modifier = Modifier.padding(padding)) {
                    Spacer(modifier = Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, top = 24.dp, bottom = 24.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(7f)
                                .padding(16.dp)
                        ) {
                            Joystick()
                        }
                        Box(
                            modifier = Modifier
                                .weight(3f)
                                .fillMaxHeight()
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                VerticalSliderView("Base Height", "mm", 0.0f, 53, 32, true,isToggleOn)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(3f)
                                .fillMaxHeight()
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                VerticalSliderView("roll", "°", 0.5f, 60, -30, true,isToggleOn)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(3f)
                                .fillMaxHeight()
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                VerticalSliderView("Linear Vel", "mm/s", 0.75f, 400, -200, true,isToggleOn)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(3f)
                                .fillMaxHeight()
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                VerticalSliderView("Angular Vel", "°/s", 0.75f, 200, -100, true,isToggleOn)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {

                            Box(
                                modifier = Modifier
                                    .padding(start = 20.dp, end = 20.dp)
                                    .height(100.dp)
                                    .border(
                                        Dp(1f),
                                        Color(0xC8CBD0D6),
                                        RoundedCornerShape(Dp(16f))
                                    ),
                            ) {
                                IconButton(
                                    onClick = {
                                        var isConnectWifiOrBluetooth = MyApplication.bleManager.bleManager.isConnected(detaildevice?.address)
//                                        var isConnectWifiOrBluetooth =  MyApplication.bleManager.bleManager.isConnected(detaildevice?.address) || webSocketManager.isConnect()
                                        if (isReady && isConnectWifiOrBluetooth
                                        ) {
                                            showExpressionModal = true
                                        } else {
                                            if (isReady && !isConnectWifiOrBluetooth) {
                                                showRetry = true
//                                                toConnectDevice()
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .size(98.dp, 91.dp)
                                        .align(Alignment.CenterEnd)
                                        .clip(RoundedCornerShape(16.dp))
                                        .padding(8.dp)
                                        .background(Color.Transparent)

                                ) {

                                    AsyncImage(
                                        model = ImageRequest.Builder(content).data(emojiDefaultImg)
                                            .crossfade(true).build(),
                                        imageLoader = imageLoader,
                                        contentDescription = "Reset",
                                        modifier = Modifier
                                            .width(240.dp)
                                            .height(120.dp)
                                    )
                                }

                                Text(
                                    "Emoji",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    color = Color(0xFF949799),
                                    modifier = Modifier
                                        .width(98.dp)
                                        .padding(top = 80.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .padding(bottom = 10.dp, end = 24.dp)
                                    .height(100.dp)
                                    .wrapContentWidth(),
                                contentAlignment = Alignment.BottomEnd,
                            ) {
                                IconButton(
                                    onClick = {
                                        var isConnectWifiOrBluetooth = MyApplication.bleManager.bleManager.isConnected(detaildevice?.address)
//                                        var isConnectWifiOrBluetooth = MyApplication.bleManager.bleManager.isConnected(detaildevice?.address) || webSocketManager.isConnect()
//                                        isToggleOn = isConnectDevice
                                        if (!isReady) {
                                            showToast("Please turn on the ‘ROBOT GO’ button first.")
                                        } else if (isReady && isConnectWifiOrBluetooth) {
                                            Handler(Looper.getMainLooper()).postDelayed(
                                                {
                                                    sendBleJumpData()
                                                },
                                                100
                                            )
                                        } else {
                                            if (isReady) {
                                                showRetry = true
//                                                toConnectDevice()
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(Color.Transparent)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_reset),
                                        contentDescription = "Reset",
                                        modifier = Modifier.size(60.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (robotType == 2) {
                Column(modifier = Modifier.padding(padding)) {
                    TabSwitcherLayout()
                }
            }
        }
        if (gotoHome) {
            activity.BackToHome()
        }
    }

    if (showSplash) {
        if (!MyApplication.bleManager.bleManager.isConnected(detaildevice?.address)) {
//            if (!(MyApplication.bleManager.bleManager.isConnected(detaildevice?.address ) || webSocketManager.isConnect())) {
            isConnectDevice = false
            activity.LoadingAlertConnectingDialog(
                isConnecting = showSplash,
                loadingText = loadingText,
                onTimeout = { showSplash = false })
            toConnectDevice()
        } else {
            if(isBluetoothDevice) {
                getEmojiList()
            }else{
                showSplash = false
                showLoading = false
                isToggleOn = true
            }
            isConnectDevice = true
        }
    }

    if (showExpressionModal) {
        if(emojiList.size > 0) {
            EmotionWithImageScreen(content,emojiList, onDismiss = {
                showExpressionModal = false
            })
        }else{
            showExpressionModal = false
            activity.LoadingAlertConnectingDialog(
                isConnecting = showExpressionModal,
                loadingText = "loading",
                onTimeout = { showExpressionModal = false })
            getEmojiList()
        }
    }

    if (showSetting) {
        ShowRobotSettingModal(
            onDismiss = { isEditing = false },
            onShowDialog = { showRenameDialog = it },
            onShowSettingDialog = { showSplash = it },
            onShowRemoveDialog = { showRemove = it }
        )
    }

    if (showRetry && isReady) {
        ShowReTryModal(onDismiss = {
            if (it) {
                if (!MyApplication.bleManager.bleManager.isConnected(detaildevice?.address)) {
//                if (!(MyApplication.bleManager.bleManager.isConnected(detaildevice?.address ) || webSocketManager.isConnect())) {
                    showLoading = true
                    isToggleOn = false
                    isConnectDevice = false
                    toConnectDevice()
                } else {
                    showLoading = false
                    isToggleOn = true
                    isConnectDevice = true
                }
            }
        })
    }

}

@SuppressLint("InvalidColorHexValue")
@Composable
fun TabSwitcherLayout() {
    val tabs = listOf(
        "Default Mode",
        "Self-Balancing Mode",
        "Bending Mode",
        "Calibration Mode",
        "Robustness Mode"
    )
    var selectedTab by remember { mutableIntStateOf(0) }
    var isOff by remember { mutableStateOf(true) }
    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(0.29f)
                .fillMaxHeight()
                .padding(16.dp)
        ) {

            LazyColumn(
                modifier = Modifier
                    .weight(0.4f)
            ) {
                items(tabs) { tabName ->
                    TabItem(
                        tabName = tabName,
                        isSelected = selectedTab == tabs.indexOf(tabName),
                        onClick = { selectedTab = tabs.indexOf(tabName) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(0.6f)
                    .padding(16.dp)
            ) {
                Joystick()
            }
        }

        Box(
            modifier = Modifier
                .weight(0.51f)
                .fillMaxHeight()
                .padding(16.dp)
        ) {
            when (selectedTab) {
                0 -> ImageAndText(R.drawable.ic_es_02, "Default Mode")
                1 -> Text("Content of Self-Balancing Mode")
                2 -> Text("Content of Bending Mode")
                3 -> Text("Content of Calibration Mode")
                4 -> Text("Content of Calibration Mode")
                else -> Text("No Content")
            }
        }

        Column(
            modifier = Modifier
                .weight(0.2f)
                .fillMaxHeight()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .background(Color.Transparent)
                    .padding(top = 1.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xF000000)
                )
            ) {
                Row(
                    modifier = Modifier
                        .wrapContentSize()
                        .padding(start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(
                        contentPadding = PaddingValues(4.dp),
                        onClick = { isOff = false },
                        modifier = Modifier
                            .height(37.dp)
                            .width(40.dp)
                            .padding(top = 4.dp, bottom = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!isOff) Color.White else Color.Transparent,
                        )
                    ) {
                        Text(
                            "OFF",
                            modifier = Modifier
                                .height(20.dp)
                                .fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            fontSize = 14.sp,
                            color = if (!isOff) Color.Black else Color(0xff949799),
                        )
                    }
                    Button(
                        contentPadding = PaddingValues(4.dp),
                        onClick = { isOff = true },
                        modifier = Modifier
                            .height(37.dp)
                            .width(40.dp)
                            .padding(top = 4.dp, bottom = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOff) Color.White else Color.Transparent,
                        )
                    ) {
                        Text(
                            "ON",
                            modifier = Modifier
                                .height(20.dp)
                                .fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            fontSize = 14.sp,
                            color = if (isOff) Color.Black else Color(0xff949799),
                        )
                    }
                }
            }
            Text("Quadruped Mode", fontSize = 14.sp)
            Joystick()
        }
    }
}

@Composable
fun ImageAndText(imageID: Int, textName: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(imageID),
            contentDescription = null,
            modifier = Modifier
                .width(290.dp)
                .height(160.dp),
            contentScale = ContentScale.Crop
        )
        Text(
            text = textName,
            fontSize = 17.sp,
            textAlign = TextAlign.Center,
            color = Color(0xFF949799)
        )
    }
}

@Composable
fun TabItem(tabName: String, isSelected: Boolean, onClick: () -> Unit) {
    val backgroundColor = if (isSelected) Color.White else Color.Transparent
    Text(
        text = tabName,
        modifier = Modifier
            .padding(8.dp)
            .wrapContentWidth()
            .border(1.dp, Color(0xB2B6B4B4), RoundedCornerShape(24.dp))
            .background(backgroundColor, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        color = if (isSelected) Color.Black else Color.Gray,
        fontSize = 15.sp,
    )
}

@Composable
fun EmotionSelector(
    emotions: List<String>,
    selectedIndex: Int,
    onEmotionSelected: (Int) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color.Transparent),
                        startX = 0f,
                        endX = 100f
                    )
                )
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color.Transparent),
                        startX = Float.POSITIVE_INFINITY,
                        endX = Float.POSITIVE_INFINITY - 100f
                    )
                )
        )

        LazyRow(
            state = listState,
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 40.dp)
                .height(60.dp)
        ) {
            itemsIndexed(emotions) { index, emotion ->
                val isSelected = index == selectedIndex
                Text(
                    text = emotion,
                    color = if (isSelected) Color.Black else Color.Gray.copy(alpha = 0.6f),
                    fontSize = if (isSelected) 20.sp else 16.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .clickable {
                            onEmotionSelected(index)
                            // Only scroll if index - 2 is non-negative
                            if (index - 2 >= 0) {
                                scope.launch {
                                    listState.animateScrollToItem(index - 2)
                                }
                            }
                        }
                )
            }
        }
    }
}

/**
 * Remove the suffix from the file name list and convert it to a JSON byte array
 * @param fileNames List<String>A list of file names, such as ["a.bin", "b.bin", "asd. bin"]
 * @return ByteArray A JSON formatted byte array, such as ["a", "b", "asd"]
 */
fun fileNamesToJsonByteArray(fileNames: List<String>): ByteArray {
    val namesWithoutExt = fileNames.map { it.substringBeforeLast('.') }
    val jsonArray = JSONArray(namesWithoutExt)
    val jsonString = jsonArray.toString()
    return jsonString.toByteArray(Charsets.UTF_8)
}

//emoji list
@Composable
fun EmotionWithImageScreen(context: Context,emojiList:List<String>,onDismiss: (Any?) -> Unit) {
//    val emojiList: List<String> = listOf("Advance", "Angry", "Bored")
    var selectedIndex by remember { mutableIntStateOf(0) }
    val emotions = emojiList.map { it.substringBeforeLast('.') }
    val defaultImage = R.drawable.ic_default_emoji
    val assetManager = context.assets
    val imageLoader = ImageLoader.Builder(context).components { add(GifDecoder.Factory()) }.build()
    val emotionImages = emojiList.associate { fileName ->
        val key = fileName.substringBeforeLast('.')
        key to when (key) {
            key -> {
                try {
                    val inputStream = assetManager.open("${key}.gif")
                    Drawable.createFromStream(inputStream, null)
                }catch (_:Exception){
                    defaultImage
                }
            }
            else -> defaultImage
        }
    }

    Dialog(onDismissRequest = { onDismiss(emotionImages[emotions[selectedIndex]]) }
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .padding(top = 20.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFFF0F2F5)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    modifier = Modifier.size(18.dp),
                    onClick = {
                        onDismiss(emotionImages[emotions[selectedIndex]])
                    },
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.4f)
                        .background(Color(0xFFFFFFFF))
                        .padding(4.dp)
                        .clip(RoundedCornerShape(48.dp))
                ) {
                    emotionImages[emotions[selectedIndex]]?.let { imageRes ->
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(imageRes)
                                .crossfade(true).build(),
                            imageLoader = imageLoader,
                            contentDescription = "Loading...",
                            modifier = Modifier
                                .width(240.dp)
                                .height(120.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = {
                            showExpressionData(emojiList[selectedIndex])
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .wrapContentWidth()
                        ,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF007AFF),
                            contentColor = Color.White
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 2.dp
                        )
                    ) {
                        Text(
                            "Send",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .width(61.dp)
                                .padding(start = 12.dp, end = 12.dp)

                        )
                    }
                }

                EmotionSelector(
                    emotions = emotions,
                    selectedIndex = selectedIndex,
                    onEmotionSelected = { selectedIndex = it }
                )
            }
        }
    }
}
fun Byte.HextoString(): String {
    return String.format("%02X", this)
}
fun mapToRange(value: Int, inMin: Int = 0, inMax: Int = 255, outMin: Int = -100, outMax: Int = 100): Int {
    return ((value - inMin) * (outMax - outMin) / (inMax - inMin) + outMin)
}

//send command position x and y
private fun sendBleJoyXYData() {
    if(robotDeviceType == 1 ) {
        if (isBluetoothDevice) {
            MyApplication.bleManager.sendCommand(
                BleCommand.getBleCommand(
                    height = baseHeight,
                    roll = roll,
                    linearH = linearVel,
                    linearW = linearVel,
                    angular = angularVel,
                    stable = stableStatus,
                    joyX = joyX,
                    joyY = joyY
                )
            )
        } else {
            val jsonObject = JSONObject("""{"roll":$roll,"height":$baseHeight,"linear":$linearVel,"angular":$angularVel,"stable":$stableStatus,"joy_x":$joyX,"joyY":$joyY}""")
            webSocketManager.sendMessage(jsonObject.toString())
        }
    }
}

fun getDirection(x: Int, y: Int): String {
    val deadZone = 10

    if (kotlin.math.abs(x) < deadZone && kotlin.math.abs(y) < deadZone) {
        return "中心"
    }

    return when {
        x > deadZone && y > deadZone -> "右上"
        x > deadZone && y < -deadZone -> "右下"
        x < -deadZone && y > deadZone -> "左上"
        x < -deadZone && y < -deadZone -> "左下"
        x > deadZone -> "右"
        x < -deadZone -> "左"
        y > deadZone -> "上"
        y < -deadZone -> "下"
        else -> "中心"
    }
}

//send command base info(heiht...)
fun sendBleSettingData() {
    if(robotDeviceType == 1 ) {
        if(isBluetoothDevice) {
            MyApplication.bleManager.sendCommand(
                BleCommand.getBleCommand(
                    height = baseHeight,
                    roll = roll,
                    linearH = linearVel,
                    linearW = linearVel,
                    angular = angularVel,
                    stable = stableStatus,
                )
            )
        }else{
            val jsonObject = JSONObject("""{"roll":$roll,"height":$baseHeight,"linear":$linearVel,"angular":$angularVel,"stable":$stableStatus,"joy_y":0,"joyY":0}""")
            webSocketManager.sendMessage(jsonObject.toString())
        }
    }
}

//send jump command
fun sendBleJumpData() {
    if(robotDeviceType == 1 ) {
        if(isBluetoothDevice) {
            MyApplication.bleManager.sendCommand(
                BleCommand.getBleCommand(
                    height = baseHeight,
                    roll = roll,
                    linearH = linearVel,
                    linearW = linearVel,
                    angular = angularVel,
                    stable = stableStatus,
                    dir = 0x01
                )
            )
        }
    }
}

//connect to device
fun toConnectDevice() {
    if(robotDeviceType == 1 ) {
        if (isBluetoothDevice) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    MyApplication.bluetoothService?.toConnectDeviceForAddress(
                        activity.deviceAddress,
                        connectCallback!!
                    )
                }
            }
        }else{
            webSocketManager.connect()
        }
    }
}

//show toast
fun showToast(message: String) {
    CoroutineScope(Dispatchers.IO).launch {
        withContext(Dispatchers.Main) {
            Toast.makeText(MyApplication.application, message, Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun VerticalSlider(
    maxHeight: Dp = 200.dp,
    initialProgress: Float = 0.5f,
    onProgressChanged: (Float) -> Unit,
    canDrag: Boolean
) {
    val cornerRadius = 30.dp
    val maxHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
    val cornerRadiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
    var progressHeight by remember {
        mutableFloatStateOf(
            initialProgress.coerceIn(
                0f,
                1f
            ) * maxHeightPx
        )
    }
    val animatedHeight by animateFloatAsState(targetValue = progressHeight, label = "")

    Box(
        modifier = Modifier
            .size(width = 30.dp, height = maxHeight)
            .background(Color(0xFFE1E9F0), RoundedCornerShape(cornerRadius))
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (!isReady) {
                        showToast("Please turn on the ‘ROBOT GO’ button first.")
                    } else if (canDrag) {
                        val newHeight = (progressHeight - dragAmount).coerceIn(0f, maxHeightPx)
                        progressHeight = newHeight
                        onProgressChanged(newHeight / maxHeightPx)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                color = Color(0xFF007AFF),
                topLeft = Offset(0f, size.height - animatedHeight),
                size = Size(size.width, animatedHeight),
                cornerRadius = CornerRadius(cornerRadiusPx)
            )
        }
    }
}

@Composable
fun VerticalSliderView(
    verticalName: String,
    verticalUnit: String,
    baseVolume: Float,
    verticalPlusValue: Int,
    verticalAddValue: Int,
    canDrag: Boolean,
    isToggleOnStatus: Boolean,
    ) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize()
    ) {
        var volume by remember { mutableFloatStateOf(baseVolume) }
        var isToggleOn by remember { mutableStateOf(isToggleOnStatus) }

        VerticalSlider(
            initialProgress = volume,
            onProgressChanged = {
                if (!isReady) {
                    showToast("Please turn on the ‘ROBOT GO’ button first.")
                }else{
                    volume = it
                    if(verticalName == "Base Height") {
                        baseHeight = BleCommand.intToUnsignedByte((volume * verticalPlusValue + verticalAddValue).toInt())
                    }else if(verticalName == "roll"){
                        roll = BleCommand.intToUnsignedByte((volume * verticalPlusValue + verticalAddValue).toInt())
                    }else if(verticalName == "Linear Vel"){
                        linearVel = BleCommand.intToUnsignedByte((volume * verticalPlusValue + verticalAddValue).toInt())
                    }else if(verticalName == "Angular Vel"){
                        angularVel = BleCommand.intToUnsignedByte((volume * verticalPlusValue + verticalAddValue).toInt())
                    }
                    sendBleSettingData()
                }
            },
            canDrag = canDrag
        )

        Text(
            text = "${(volume * verticalPlusValue + verticalAddValue).toInt()}${verticalUnit}",
            textAlign = TextAlign.Center,
            fontSize = 8.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
        )

        Text(
            text = verticalName,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            fontSize = 10.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        )
    }
}


enum class DeadZoneMode { Radial, Axis }

private fun clampOffsetToRadius(o: Offset, r: Float): Offset {
    return Offset(
        x = o.x.coerceIn(-r, r),
        y = o.y.coerceIn(-r, r)
    )
}

private fun Offset.applyDeadZone(
    threshold: Float = 2f,
    mode: DeadZoneMode = DeadZoneMode.Radial
): Offset {
    return when (mode) {
        DeadZoneMode.Radial -> {
            val distance = hypot(x.toDouble(), y.toDouble()).toFloat()
            if (distance < threshold) Offset.Zero else this
        }
        DeadZoneMode.Axis -> {
            val newX = if (abs(x) < threshold) 0f else x
            val newY = if (abs(y) < threshold) 0f else y
            Offset(newX, newY)
        }
    }
}

private fun Offset.withEpsilonZero(epsilon: Float = 0.5f): Offset {
    val nx = if (abs(x) < epsilon) 0f else x
    val ny = if (abs(y) < epsilon) 0f else y
    return Offset(nx, ny)
}

class JoystickFilter(private val alpha: Float = 0.3f) {
    private var filteredX = 0f
    private var filteredY = 0f

    fun filter(input: Offset): Offset {
        filteredX = alpha * input.x + (1 - alpha) * filteredX
        filteredY = alpha * input.y + (1 - alpha) * filteredY
        return Offset(filteredX, filteredY)
    }

    fun reset() {
        filteredX = 0f
        filteredY = 0f
    }
}

class KalmanFilterProcessor {
    private var lastEstimate = Offset.Zero
    private var errorCovariance = Offset(1f, 1f)

    fun process(measurement: Offset): Offset {
        val predictedEstimate = lastEstimate
        val predictedErrorX = errorCovariance.x + 0.1f
        val predictedErrorY = errorCovariance.y + 0.1f
        val kalmanGainX = predictedErrorX / (predictedErrorX + 0.5f)
        val kalmanGainY = predictedErrorY / (predictedErrorY + 0.5f)
        val delta = measurement - predictedEstimate
        val newEstimateX = predictedEstimate.x + kalmanGainX * delta.x
        val newEstimateY = predictedEstimate.y + kalmanGainY * delta.y
        lastEstimate = Offset(newEstimateX, newEstimateY)
        val newErrorCovarianceX = (1f - kalmanGainX) * predictedErrorX
        val newErrorCovarianceY = (1f - kalmanGainY) * predictedErrorY
        errorCovariance = Offset(newErrorCovarianceX, newErrorCovarianceY)
        return lastEstimate
    }

    fun reset() {
        lastEstimate = Offset.Zero
        errorCovariance = Offset(1f, 1f)
    }
}

@Composable
fun Joystick(
    modifier: Modifier = Modifier,
    joystickSize: Dp = 120.dp,
    deadZoneMode: DeadZoneMode = DeadZoneMode.Axis,
) {
    val radius = joystickSize / 2f
    val density = LocalDensity.current
    val radiusPx = with(density) { radius.toPx() }
    var buttonOffset by remember { mutableStateOf(Offset.Zero) }
    val kalmanFilter = remember { KalmanFilterProcessor() }
    val filter = remember { JoystickFilter(alpha = 0.25f) }
    var isJoystickActive by remember { mutableStateOf(false) }
    val axisDeadZone = 6f
    val epsilonZero = 1.0f
    var lastSendTime by remember { mutableStateOf(0L) }
    val sendInterval = 80L

    fun positionChangeFromNormalized(normalized: Offset) {
        val kalmanOut = kalmanFilter.process(normalized)

        val afterDeadzone = kalmanOut.applyDeadZone(axisDeadZone, deadZoneMode)

        val afterFilter = filter.filter(afterDeadzone)

        val cleaned = afterFilter.withEpsilonZero(epsilonZero)

        val clamped = Offset(
            x = cleaned.x.coerceIn(-100f, 100f),
            y = cleaned.y.coerceIn(-100f, 100f)
        )

        if (normalized != Offset.Zero) {
            isJoystickActive = true
            sendJoystickData(clamped)
        } else if (isJoystickActive) {
            isJoystickActive = false
            sendJoystickData(Offset.Zero)
        }
    }

    Box(
        modifier = modifier
            .size(joystickSize)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        if (!isReady) {
                            showToast("Please turn on the ‘ROBOT GO’ button first.")
                        } else {
                            val newPx = clampOffsetToRadius(buttonOffset + dragAmount, radiusPx)
                            buttonOffset = newPx

                            val normalizedX = (buttonOffset.x / radiusPx) * 100f
                            val normalizedY = -(buttonOffset.y / radiusPx) * 100f
                            val now = System.currentTimeMillis()
                            if (now - lastSendTime > sendInterval) {
                                lastSendTime = now
                                positionChangeFromNormalized(Offset(normalizedX, normalizedY))
                            }
                            change.consume()
                        }
                    },
                    onDragEnd = {
                        buttonOffset = Offset.Zero
                        filter.reset()
                        kalmanFilter.reset()
                        positionChangeFromNormalized(Offset.Zero)
                    },
                )
            }
            .border(2.dp, Color(0xFF007AFF), CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = size
            val centerPx = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
            val finalPosition = centerPx + buttonOffset
            drawCircle(
                color = Color(0xFF007AFF),
                radius = radiusPx * 0.32f,
                center = finalPosition
            )
        }
    }
}

fun Float.format(digits: Int) = "%.${digits}f".format(this)

private fun Offset.normalize(): Offset {
    val length = kotlin.math.hypot(x.toDouble(), y.toDouble()).toFloat()
    return Offset(x / length, y / length)
}

private fun sendJoystickData(direction: Offset) {

    joyX = direction.x.toInt().toByte()
    joyY = direction.y.toInt().toByte()

    if (MyApplication.bleManager.bleManager.isConnected(detaildevice?.address)) {
//    if ((MyApplication.bleManager.bleManager.isConnected(detaildevice?.address))|| webSocketManager.isConnect()) {
        Log.d(
            "sendBleJoyXYData",
            "BleDevice Data Response to " +
                    "${getDirection(direction.x.toInt(), direction.y.toInt())} : " +
                    "\"joyX\": $joyX , \"joyY\": $joyY"
        )
        if(robotDeviceType == 1 ) {
            if (isBluetoothDevice) {
                MyApplication.bleManager.sendCommand(
                    BleCommand.getBleCommand(
                        height = baseHeight,
                        roll = roll,
                        linearH = linearVel,
                        linearW = linearVel,
                        angular = angularVel,
                        stable = stableStatus,
                        joyX =  direction.x.toInt().toByte(),
                        joyY =  direction.y.toInt().toByte()
                    )
                )
            } else {
                val jsonObject = JSONObject("""{"roll":$roll,"height":$baseHeight,"linear":$linearVel,"angular":$angularVel,"stable":$stableStatus,"joy_x":$joyX,"joyY":$joyY}""")
                webSocketManager.sendMessage(jsonObject.toString())
            }
        }

    } else {
        toConnectDevice()
    }
}

@OptIn(DelicateCoroutinesApi::class)
private fun showExpressionData(filename:String) {
    GlobalScope.launch {
        delay(500)
        MyApplication.bleManager.sendCommand(BleCommand.showExpression(filename, 0))
        showToast("Send successful")
    }
}
