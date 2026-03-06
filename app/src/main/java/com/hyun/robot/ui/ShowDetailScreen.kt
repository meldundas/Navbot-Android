package com.hyun.robot.ui

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.ficat.easyble.BleDevice
import com.ficat.easyble.gatt.callback.BleConnectCallback
import com.hyun.robot.MyApplication
import com.hyun.robot.R
import com.hyun.robot.utils.BaseBlueManager
import com.hyun.robot.utils.BleCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShowDetailScreen(content: DeviceDetailActivity) {
    var showSplash by remember { mutableStateOf(true) }
    val image = painterResource(R.drawable.bg_detail)
    var gotoHome by remember { mutableStateOf(false) }
    val deviceName by remember { mutableStateOf(content.deviceName) }
    var loadingText by remember { mutableStateOf("Connecting") }
    var isConnectDevice by remember { mutableStateOf(false) }
    var isToggleReady by remember { mutableStateOf(false) }
    
    // Control States
    var baseHeightState by remember { mutableStateOf(BleCommand.BASE_HEIGHT) }
    var rollState by remember { mutableStateOf(BleCommand.EMPTY_BYTE) }
    var linearVelState by remember { mutableStateOf(BleCommand.EMPTY_BYTE) }
    var angularVelState by remember { mutableStateOf(BleCommand.EMPTY_BYTE) }
    var leftJoyYState by remember { mutableStateOf(BleCommand.EMPTY_BYTE) }
    var rightJoyYState by remember { mutableStateOf(BleCommand.EMPTY_BYTE) }
    var stableStatusState by remember { mutableStateOf(BleCommand.BYTE_01) }
    var bDevice by remember { mutableStateOf<BluetoothDevice?>(null) }

    val sendCommand = { mode: Int ->
        val device = bDevice ?: MyApplication.bleManager.mCurrentDevice?.bluetoothDevice
        if (device != null) {
            val data = when (mode) {
                1 -> BleCommand.getBleCommand( // Jump/Reset
                    height = baseHeightState,
                    roll = rollState,
                    linearH = linearVelState,
                    linearW = linearVelState,
                    angular = angularVelState,
                    stable = stableStatusState,
                    dir = 0x01
                )
                else -> BleCommand.getBleCommand( // Regular maneuver
                    height = baseHeightState,
                    roll = rollState,
                    linearH = linearVelState,
                    linearW = linearVelState,
                    angular = angularVelState,
                    stable = stableStatusState,
                    joyY = leftJoyYState,
                    joyX = rightJoyYState
                )
            }
            MyApplication.bleManager.sendCommand(data)
        }
    }

    val connectCallback = remember {
        object : BleConnectCallback {
            override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
                MyApplication.bleManager.mCurrentDevice = null
                showSplash = false
                isConnectDevice = false
            }

            override fun onStart(startSuccess: Boolean, info: String?, device: BleDevice?) {
                loadingText = "Connecting"
                showSplash = true
            }

            override fun onConnected(device: BleDevice?) {
                if (device != null) {
                    isConnectDevice = true
                    bDevice = device.bluetoothDevice
                    MyApplication.bleManager.mCurrentDevice = device
                }
                showSplash = false
                leftJoyYState = 0x00
                rightJoyYState = 0x00
                sendCommand(0)
            }

            override fun onDisconnected(info: String?, status: Int, device: BleDevice?) {
                isConnectDevice = false
                bDevice = null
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
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    ),
                    navigationIcon = {
                        IconButton(
                            modifier = Modifier.size(40.dp),
                            onClick = { gotoHome = true },
                        ) {
                            Icon(
                                modifier = Modifier.size(40.dp),
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "BACK"
                            )
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = deviceName,
                                color = Color.Black,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(24.dp))
                            Text(
                                fontSize = 14.sp,
                                text = "ROBOT GO",
                                color = Color.Black
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(checked = isToggleReady, onCheckedChange = { status ->
                                if (isConnectDevice) {
                                    isToggleReady = status
                                    sendCommand(0)
                                } else {
                                    Toast.makeText(content, "Please connect first.", Toast.LENGTH_SHORT).show()
                                }
                            }, colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF007AFF),
                            ))
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (isConnectDevice) {
                                    MyApplication.bleManager.disconnectDevice(content.deviceAddress)
                                } else {
                                    MyApplication.bleManager.connectToDevice(content.deviceAddress, connectCallback)
                                }
                            },
                            modifier = Modifier.size(40.dp).padding(end = 10.dp),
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
                    }
                )
            }
        ) { padding ->
            Column(modifier = Modifier.padding(padding)) {
                Spacer(modifier = Modifier.weight(1f))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Left Tank Joystick
                    Box(modifier = Modifier.weight(4f).padding(16.dp)) {
                        Joystick(
                            context = content,
                            isReady = isToggleReady,
                            onValueChange = { offset ->
                                if (isConnectDevice) {
                                    leftJoyYState = ((-offset.y).coerceIn(-100f, 100f)).toInt().toByte()
                                    sendCommand(0)
                                }
                            },
                            onRelease = {
                                leftJoyYState = 0x00
                                sendCommand(0)
                            }
                        )
                    }

                    // Middle Sliders
                    Row(modifier = Modifier.weight(10f)) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                            VerticalSliderView(content, "Base Height", "mm", 0.0f, 53, 32, true, isToggleReady) {
                                baseHeightState = BleCommand.intToUnsignedByte(it.toInt())
                                sendCommand(0)
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                            VerticalSliderView(content, "roll", "°", 0.5f, 60, -30, true, isToggleReady) {
                                rollState = BleCommand.intToUnsignedByte(it.toInt())
                                sendCommand(0)
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                            VerticalSliderView(content, "Linear Vel", "mm/s", 0.5f, 400, -200, true, isToggleReady) {
                                linearVelState = BleCommand.intToUnsignedByte(it.toInt())
                                sendCommand(0)
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                            VerticalSliderView(content, "Angular Vel", "°/s", 0.5f, 200, -100, true, isToggleReady) {
                                angularVelState = BleCommand.intToUnsignedByte(it.toInt())
                                sendCommand(0)
                            }
                        }
                    }

                    // Reset Button
                    Box(modifier = Modifier.padding(bottom = 40.dp).weight(3f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                        IconButton(
                            onClick = {
                                if (!isToggleReady) {
                                    Toast.makeText(content, "Please turn on 'ROBOT GO' first.", Toast.LENGTH_SHORT).show()
                                } else {
                                    sendCommand(1)
                                }
                            },
                            modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_reset),
                                contentDescription = "Reset",
                                modifier = Modifier.size(60.dp)
                            )
                        }
                    }

                    // Right Tank Joystick
                    Box(modifier = Modifier.weight(4f).padding(16.dp)) {
                        Joystick(
                            context = content,
                            isReady = isToggleReady,
                            onValueChange = { offset ->
                                if (isConnectDevice) {
                                    rightJoyYState = ((-offset.y).coerceIn(-100f, 100f)).toInt().toByte()
                                    sendCommand(0)
                                }
                            },
                            onRelease = {
                                rightJoyYState = 0x00
                                sendCommand(0)
                            }
                        )
                    }
                }
            }
        }
        if (gotoHome) content.BackToHome()
    }
    
    LaunchedEffect(Unit) {
        if (!MyApplication.bleManager.bleManager.isConnected(content.deviceAddress)) {
            MyApplication.bleManager.connectToDevice(content.deviceAddress, connectCallback)
        } else {
            isConnectDevice = true
            bDevice = MyApplication.bleManager.mCurrentDevice?.bluetoothDevice
            showSplash = false
        }
    }

    if (showSplash) {
        content.LoadingAlertConnectingDialog(
            isConnecting = showSplash, 
            loadingText = loadingText,
            onTimeout = { showSplash = false }
        )
    }
}

@Composable
fun VerticalSlider(context: Context, isReady: Boolean, maxHeight: Dp = 200.dp, initialProgress: Float = 0.5f, onProgressChanged: (Float) -> Unit, canDrag: Boolean) {
    val cornerRadius = 30.dp
    val maxHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
    val cornerRadiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
    var progressHeight by remember { mutableFloatStateOf(initialProgress.coerceIn(0f, 1f) * maxHeightPx) }
    val animatedHeight by animateFloatAsState(targetValue = progressHeight, label = "")

    Box(
        modifier = Modifier
            .size(width = 30.dp, height = maxHeight)
            .background(Color(0xFFE1E9F0), RoundedCornerShape(cornerRadius))
            .pointerInput(isReady, canDrag) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (!isReady) {
                        // Toast handled in parent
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
fun VerticalSliderView(context: Context, verticalName: String, verticalUnit: String, baseVolume: Float, verticalPlusValue: Int, verticalAddValue: Int, canDrag: Boolean, isReady: Boolean, onValueUpdate: (Float) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
        var volume by remember { mutableFloatStateOf(baseVolume) }
        VerticalSlider(
            context = context,
            isReady = isReady,
            initialProgress = volume,
            onProgressChanged = {
                if (isReady) {
                    volume = it
                    onValueUpdate(volume * verticalPlusValue + verticalAddValue)
                }
            },
            canDrag = canDrag
        )
        Text(text = "${(volume * verticalPlusValue + verticalAddValue).toInt()}${verticalUnit}", textAlign = TextAlign.Center, fontSize = 8.sp, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
        Text(text = verticalName, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}

@Composable
fun Joystick(
    context: Context,
    isReady: Boolean,
    modifier: Modifier = Modifier,
    joystickSize: Dp = 130.dp,
    onValueChange: (Offset) -> Unit,
    onRelease: () -> Unit
) {
    val radius = joystickSize / 2
    val center = remember { Offset(0.5f, 0.5f) }
    var buttonOffset by remember { mutableStateOf(Offset(0f, 0f)) }
    val kalmanFilter = remember { BaseActivity.KalmanFilterProcessor() }

    Box(
        modifier = modifier
            .size(joystickSize)
            .pointerInput(isReady) {
                detectDragGestures(
                    onDrag = { _, dragAmount ->
                        if (!isReady) {
                            // Show toast or ignore
                        } else {
                            val newOffset = Offset(
                                x = (buttonOffset.x + dragAmount.x).coerceIn(-radius.toPx(), radius.toPx()),
                                y = (buttonOffset.y + dragAmount.y).coerceIn(-radius.toPx(), radius.toPx())
                            )
                            buttonOffset = newOffset
                            val normalizedX = (buttonOffset.x / radius.toPx()).coerceIn(-1f..1f) * 100
                            val normalizedY = (buttonOffset.y / radius.toPx()).coerceIn(-1f..1f) * 100
                            
                            val processed = kalmanFilter.process(Offset(normalizedX, normalizedY))
                            onValueChange(processed)
                        }
                    },
                    onDragEnd = {
                        buttonOffset = Offset(0f, 0f)
                        onRelease()
                    }
                )
            }
            .border(Dp(2f), Color(0xFF007AFF), CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = size
            val absoluteCenter = Offset(x = canvasSize.width * center.x, y = canvasSize.height * center.y)
            val finalPosition = absoluteCenter + buttonOffset
            drawCircle(color = Color(0xFF007AFF), radius = radius.toPx() * 0.4f, center = finalPosition)
        }
    }
}
