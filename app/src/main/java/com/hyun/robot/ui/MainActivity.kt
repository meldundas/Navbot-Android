package com.hyun.robot.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Parcelable
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.hyun.robot.MyApplication
import com.hyun.robot.R
import com.hyun.robot.ui.theme.RobotTheme
import com.hyun.robot.utils.BleManagerDevice


class MainActivity : BaseActivity() {
    private lateinit var context: Context

    companion object {
        private const val REQUEST_CODE: Int = 0x01
    }

    private fun requestBLEPermission() {
        ActivityCompat.requestPermissions(
            this, arrayOf(
                android.Manifest.permission.BLUETOOTH_ADMIN,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            ), REQUEST_CODE
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView)?.let { controller ->
            controller.hide(WindowInsetsCompat.Type.statusBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        
        actionBar?.hide()
        context = this
        setContent {
            RobotTheme {
                var showSplash by remember { mutableStateOf(true) }
                if (showSplash) {
                    LoadingScreen(onTimeout = { showSplash = false })
                } else {
                    MainScreen()
                }
            }
        }
        requestBLEPermission()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            if (::context.isInitialized) {
                MyApplication.bleManager.stopDiscovery()
            }
        } catch (e: Exception) {}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Preview(
    showBackground = true, showSystemUi = true,
    device = "spec:parent=pixel_5,orientation=landscape"
)
fun MainScreen() {
    val context = LocalContext.current
    val bleManager = MyApplication.bleManager
    
    // Add demo data if the list is empty
    LaunchedEffect(Unit) {
        val hasDemo = bleManager.pairedDevices.any { it.robotName == "Tank Test Robot" }
        if (!hasDemo) {
            val test = BleManagerDevice.BluetoothManagerDevice().apply {
                robotName = "Tank Test Robot"
                name = "Tank Test Robot"
                address = "00:11:22:33:44:55"
                connState = 1
            }
            bleManager.pairedDevices.add(test)
        }
    }
    
    val image = painterResource(R.drawable.bg_robot_list)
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
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    ),
                    title = {
                        @Suppress("DEPRECATION")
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
                    onClick = {
                        // Fix: Start activity directly in onClick to avoid ANR loop
                        val intent = Intent(context, AddDeviceActivity::class.java)
                        context.startActivity(intent)
                    },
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
                            device = device,
                            modifier = Modifier
                                .aspectRatio(1f)
                                .padding(4.dp)
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun ShowDetail(device: BleManagerDevice.BluetoothManagerDevice) {
    val context = LocalContext.current
    val intent = Intent(context, DeviceDetailActivity::class.java).apply {
        putExtra("DEVICE_ADDRESS", device.address)
        putExtra("DEVICE_NAME", device.robotName ?: device.name)
    }
    LaunchedEffect(Unit) {
        context.startActivity(intent)
    }
}

fun getFirst8CharsOfMac(macAddress: String): String {
    val cleanMac = macAddress.replace(":", "")
    if (cleanMac.length < 4) return cleanMac
    return cleanMac.substring(0, 4)
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("MissingPermission")
@Composable
private fun GridItem(
    device: BleManagerDevice.BluetoothManagerDevice,
    modifier: Modifier = Modifier
) {
    var isShowDetail by remember { mutableStateOf(false) }
    val backgroundColor = Color.White
    
    val deviceName = when {
        !device.robotName.isNullOrEmpty() -> device.robotName!!
        !device.name.isNullOrEmpty() || !device.address.isNullOrEmpty() -> {
            val name = device.name ?: ""
            val suffix = device.address?.let { getFirst8CharsOfMac(it) } ?: ""
            name + suffix
        }
        else -> "Unknown"
    }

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
                device = device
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
                    level = 10,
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
                    contentScale = ContentScale.Fit,
                )
            }

            if (isShowDetail) {
                ShowDetail(device)
            }
        }
    }
}


@Composable
fun BatteryIndicator(
    level: Int,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        val canvasColor = when {
            level < 20 -> Color.Red
            level < 50 -> Color.Yellow
            else -> Color.Green
        }
        Image(
            painter = painterResource(R.drawable.ic_battery),
            contentDescription = "",
            modifier = Modifier.fillMaxSize(),
            colorFilter = ColorFilter.tint(canvasColor)
        )

        Canvas(
            modifier = Modifier
                .matchParentSize()
                .alpha(0.4f)
                .padding(start = 2.dp, end = 2.dp, top = 10.dp, bottom = 10.dp)
        ) {
            val fillWidth = size.width * (level / 100f) * 0.8f
            drawRect(
                color = canvasColor,
                size = Size(fillWidth, size.height * 0.7f),
                topLeft = Offset(size.width * 0.05f, size.height * 0.15f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShowRobotSettingModal(
    onDismiss: () -> Unit,
    onShowDialog: (Boolean) -> Unit,
    onShowSettingDialog: (Boolean) -> Unit,
    onShowRemoveDialog: (Boolean) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnClickOutside = true,
            dismissOnBackPress = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Card(
                modifier = Modifier
                    .wrapContentSize()
                    .background(Color.White, shape = RoundedCornerShape(12.dp))
                    .wrapContentHeight(Alignment.Bottom),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(modifier = Modifier.padding(8.dp)) {
                    IconButton(modifier = Modifier.size(70.dp), onClick = {
                        onDismiss()
                        onShowDialog(true)
                    }) {
                        Icon(
                            tint = Color.Black,
                            painter = painterResource(R.drawable.ic_item_rename),
                            contentDescription = "Rename",
                            modifier = Modifier.fillMaxSize().padding(12.dp)
                        )
                    }

                    IconButton(modifier = Modifier.size(70.dp), onClick = {
                        onShowSettingDialog(true)
                        onDismiss()
                    }) {
                        Icon(
                            tint = Color.Black,
                            painter = painterResource(R.drawable.ic_item_settings),
                            contentDescription = "Settings",
                            modifier = Modifier.fillMaxSize().padding(12.dp)
                        )
                    }

                    IconButton(modifier = Modifier.size(70.dp), onClick = {
                        onShowRemoveDialog(true)
                        onDismiss()
                    }) {
                        Icon(
                            tint = Color.Red,
                            painter = painterResource(R.drawable.ic_item_remove),
                            contentDescription = "Remove",
                            modifier = Modifier.fillMaxSize().padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RemoveModal(device: BleManagerDevice.BluetoothManagerDevice, onDismiss: (Boolean) -> Unit) {
    Dialog(onDismissRequest = { onDismiss(false) }) {
        Card(
            modifier = Modifier.wrapContentSize().width(400.dp).padding(16.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                @Suppress("DEPRECATION")
                Text(
                    textAlign = TextAlign.Center,
                    text = "Are you sure you want to remove this device?",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    modifier = Modifier.height(50.dp).fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = { onDismiss(false) },
                        modifier = Modifier.weight(1f).height(48.dp).padding(end = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.dp, Color(0x80949799))
                    ) {
                        Text("No", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = {
                            MyApplication.bleManager.removePersistedDevicesDevice(device)
                            MyApplication.bleManager.removePairedDevicesDevice(device)
                            onDismiss(true)
                        },
                        modifier = Modifier.weight(1f).height(48.dp).padding(start = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF))
                    ) {
                        Text("Yes", fontSize = 14.sp, color = Color.White)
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
    onDismiss: () -> Unit
) {
    val editText = remember { mutableStateOf(device.robotName ?: "") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier.wrapContentSize().width(330.dp).padding(16.dp),
            shape = RoundedCornerShape(24.dp),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    @Suppress("DEPRECATION")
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
                    modifier = Modifier.width(240.dp).height(70.dp).padding(top = 20.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0x4FC4BEBE),
                        unfocusedContainerColor = Color(0x4FC4BEBE),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    )
                )
                Button(
                    onClick = {
                        MyApplication.bleManager.updateDeviceName(device, editText.value)
                        onDismiss()
                    },
                    modifier = Modifier.width(240.dp).height(70.dp).padding(top = 30.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF))
                ) {
                    Text("OK", fontSize = 14.sp, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun ShowDeviceSettingPage(device: BleManagerDevice.BluetoothManagerDevice) {
    val context = LocalContext.current
    val intent = Intent(context, DeviceSettingActivity::class.java).apply {
        putExtra("DEVICE_ADDRESS", device.address)
        putExtra("DEVICE_NAME", device.robotName ?: device.name)
        val deviceInfo = BluetoothManagerDeviceInfo(
            name = device.name ?: "",
            address = device.address,
            robotName = device.robotName ?: "",
            connState = device.connState ?: 1
        )
        putExtra("DEVICE", deviceInfo as Parcelable)
    }
    LaunchedEffect(Unit) {
        context.startActivity(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RobotItemTopView(
    initialText: String,
    device: BleManagerDevice.BluetoothManagerDevice,
) {
    var isEditing by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showSettingPage by remember { mutableStateOf(false) }
    var showRemoveDialog by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    ) {
        Box(modifier = Modifier.weight(1f).clickable { isEditing = true }) {
            @Suppress("DEPRECATION")
            Text(
                modifier = Modifier.padding(start = 16.dp),
                text = initialText,
                color = Color.Black,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                maxLines = 2,
            )
        }

        IconButton(
            onClick = { isEditing = !isEditing },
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
                onDismiss = { isEditing = false },
                onShowDialog = { showRenameDialog = it },
                onShowSettingDialog = { showSettingPage = it },
                onShowRemoveDialog = { showRemoveDialog = it }
            )
        }

        if (showRenameDialog) {
            ShowRenameModal(device = device, onDismiss = { showRenameDialog = false })
        }

        if (showSettingPage) {
            ShowDeviceSettingPage(device)
            showSettingPage = false
        }
        
        if (showRemoveDialog) {
            RemoveModal(device = device, onDismiss = { showRemoveDialog = false })
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DefaultPreview() {
    RobotTheme {
        MainScreen()
    }
}
