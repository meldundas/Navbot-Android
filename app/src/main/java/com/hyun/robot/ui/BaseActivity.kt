package com.hyun.robot.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.hyun.robot.MyApplication
import com.hyun.robot.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

open class BaseActivity : ComponentActivity(){

    fun checkPermission(){
        val content = this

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
                        XXPermissions.startPermissionActivity(content, deniedList)
                    }
                }
            }


    }

    fun showToast(context: Context, message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    @RequiresApi(Build.VERSION_CODES.P)
    override fun onCreate(savedInstanceState: Bundle?, persistentState: PersistableBundle?) {
        super.onCreate(savedInstanceState, persistentState)
    }

    //load screen
    @Composable
    fun LoadingScreen(onTimeout: () -> Unit) {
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

        LaunchedEffect(Unit) {
            delay(100)
            onTimeout()
        }

    }

    fun getStringResource(context: Context, resId: Int): String {
        return context.resources.getString(resId)
    }

    //connecting screen
    @Composable
    fun LoadingConnectingScreen(
        isConnecting: Boolean,
        loadingText :String,
        color:Color = Color.Black,
        background:Color = Color.Transparent,
        onTimeout: () -> Unit
    ) {
        var dotCount by remember { mutableStateOf(1) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .fillMaxWidth()
                .fillMaxHeight()
                .clickable { }
                .background(background),
            contentAlignment = Alignment.Center
        ) {
            if (isConnecting) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.background(Color.Transparent)
                ) {
                    CircularProgressIndicator(
                        color = color,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = loadingText,
                        fontSize = 16.sp,
                        color = color,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    repeat(dotCount) {
                        Text(
                            text = ".",
                            color = color,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }
            }
            LaunchedEffect(Unit) {
                while (isConnecting) {
                    delay(500)
                    dotCount = if (dotCount < 3) dotCount + 1 else 1
                }
                delay(5000)
                onTimeout()
            }
        }
    }

    @Composable
    fun LoadingAlertConnectingDialog(
        isConnecting: Boolean,
        loadingText: String,
        color: Color = Color.Black,
        background: Color = Color.White,
        onTimeout: () -> Unit,
        onDismiss: () -> Unit = {}
    ) {
        var dotCount by remember { mutableStateOf(1) }

        if (isConnecting) {
            Dialog(
                onDismissRequest = { onDismiss() }
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = background,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .wrapContentSize()
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        CircularProgressIndicator(
                            color = color,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = loadingText,
                            fontSize = 16.sp,
                            color = color,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        repeat(dotCount) {
                            Text(
                                text = ".",
                                color = color,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }

            LaunchedEffect(isConnecting) {
                if (isConnecting) {
                    val startTime = System.currentTimeMillis()
                    while (isConnecting) {
                        delay(20000)
                        dotCount = if (dotCount < 3) dotCount + 1 else 1

                        if (System.currentTimeMillis() - startTime > 5000) {
                            onTimeout()
                            break
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun BackToHome() {
        val intent = Intent(LocalContext.current, MainActivity::class.java)
        val bundle = Bundle()
        ContextCompat.startActivity(LocalContext.current, intent, bundle)
        finish()
    }

   // wifi
    @SuppressLint("LaunchDuringComposition")
    @Composable
    fun WifiListDialog(
        onDismiss: () -> Unit,
        onConnect: (ScanResult) -> Unit,
        modifier: Modifier = Modifier
    ) {
        val context = LocalContext.current
        var wifiList by remember { mutableStateOf<List<ScanResult>>(emptyList()) }
        var isLoading by remember { mutableStateOf(false) }
        var showWifiDisabledWarning by remember { mutableStateOf(false) }
        var showPermissionWarning by remember { mutableStateOf(false) }
        val wifiManager = remember { context.getSystemService(WIFI_SERVICE) as WifiManager }
        var showPasswordAlert by remember { mutableStateOf(true) }
        var wifiPassword by remember { mutableStateOf("") }
        val wifiSsid by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        var lastScanTime by remember { mutableStateOf(0L) }

        fun canScanWifi(): Boolean {
            return (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED) && wifiManager.isWifiEnabled
        }

        val locationPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (isGranted) {
                startWifiScan(wifiManager, scope, context, ::canScanWifi,
                    { isLoading = true }) { showPermissionWarning = false }
            } else {
                showPermissionWarning = true
            }
        }

        fun startWifiScan() {
            if (!canScanWifi()) {
                if (!wifiManager.isWifiEnabled) {
                    showWifiDisabledWarning = true
                } else {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
                return
            }
            scope.launch(Dispatchers.IO) {
                try {
                    withContext(Dispatchers.Main) { isLoading = true }
                    val success = wifiManager.startScan()
                    if (!success) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "Scan startup failed", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: SecurityException) {
                    withContext(Dispatchers.Main) {
                        showPermissionWarning = true
                    }
                }
            }
        }

        val wifiReceiver = remember {
            object : BroadcastReceiver() {
                @SuppressLint("MissingPermission")
                override fun onReceive(context: Context, intent: Intent) {
                    when (intent.action) {
                        WifiManager.SCAN_RESULTS_AVAILABLE_ACTION -> {
                            wifiList = wifiManager.scanResults
                                ?.filter { !it.SSID.isNullOrBlank() }
                                ?.sortedByDescending { it.level }
                                ?: emptyList()
                            isLoading = false
                            lastScanTime = System.currentTimeMillis()
                        }

                        WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                            when (intent.getIntExtra(
                                WifiManager.EXTRA_WIFI_STATE,
                                WifiManager.WIFI_STATE_UNKNOWN
                            )) {
                                WifiManager.WIFI_STATE_ENABLED -> {
                                    showWifiDisabledWarning = false
                                    startWifiScan()
                                }
                            }
                        }
                    }
                }
            }
        }

        DisposableEffect(Unit) {
            val filter = IntentFilter().apply {
                addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            }
            context.registerReceiver(wifiReceiver, filter)
            onDispose { context.unregisterReceiver(wifiReceiver) }
        }

        LaunchedEffect(Unit) {
            startWifiScan()
        }
       XXPermissions.with(this)
           .permission(PermissionLists.getNearbyWifiDevicesPermission())
           .request { grantedList, deniedList ->
               run {
                   if (grantedList.size > 0) {
                       showWifiDisabledWarning = false

                   } else if (deniedList.size > 0) {
                       showWifiDisabledWarning = true
                       XXPermissions.startPermissionActivity(context, deniedList)
                   }
               }
           }


        if (showPasswordAlert) {
            AlertDialog(
                containerColor = Color.LightGray,
                onDismissRequest = onDismiss,
                title = { Text(wifiSsid) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                    ) {
                        Text(
                            "Connect Wifi Password",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        OutlinedTextField(
                            value = wifiPassword,
                            onValueChange = { wifiPassword = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showPasswordAlert = true
                        },
                    ) {
                        Text(
                            "Connect", fontSize = 14.sp,
                        )
                    }
                },
                dismissButton = {
                    Button(
                        onClick = {
                            showPasswordAlert = false
                            wifiPassword = ""
                        }
                    ) {
                        Text("Close", fontSize = 14.sp)
                    }
                },
                modifier = modifier
            )
        }

        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("WLAN") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                ) {
                    if (isLoading) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    } else {
                        if (wifiList.isEmpty()) {
                            Text(
                                "No Wifi found",
                                fontSize = 14.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn {
                                items(wifiList) { result ->
                                    WifiListItem(
                                        context = context,
                                        result = result,
                                        onClick = {
                                            onConnect(result)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (canScanWifi()) {
                            if (System.currentTimeMillis() - lastScanTime > 15000) {
                                isLoading = true
                                wifiManager.startScan()
                                lastScanTime = System.currentTimeMillis()
                            }
                        } else {
                            showPermissionWarning = true
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                     modifier = Modifier.height(48.dp)
                        .width(130.dp)
                        .padding(end = 16.dp)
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
                        "Scan",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .width(130.dp)
                        .height(48.dp)
                        .padding(start = 16.dp)
                    ,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.dp, Color(0x80949799)),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 1.dp
                    )
                ) {
                    Text(
                        text = "Close",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
        )
    }

    //scan wifi
    private fun startWifiScan(
        wifiManager: WifiManager,
        scope: CoroutineScope,
        context: Context,
        canScanCheck: () -> Boolean,
        onScanStart: () -> Unit,
        onPermissionDenied: () -> Unit
    ) {
        if (!canScanCheck()) {
            onPermissionDenied()
            return
        }

        scope.launch(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) { onScanStart() }
                val success = wifiManager.startScan()
                if (!success) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Scan startup failed", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: SecurityException) {
                withContext(Dispatchers.Main) {
                    onPermissionDenied()
                }
            }
        }
    }

    private fun getConnectedWifiBssid(context: Context): String? {
        val wifiManager = context.getSystemService(WIFI_SERVICE) as WifiManager
        return wifiManager.connectionInfo?.bssid?.takeIf { it != "02:00:00:00:00:00" }
    }

    fun getConnectedWifiSsid(context: Context): String? {
        val wifiManager = context.getSystemService(WIFI_SERVICE) as WifiManager
        val rawSsid = wifiManager.connectionInfo?.ssid ?: ""
        return rawSsid.removeSurrounding("\"")
    }

    @Composable
    fun WifiListItem(
        context: Context,
        result: ScanResult,
        onClick: () -> Unit,
        modifier: Modifier = Modifier
    ) {
        val (signalStrength, securityType) = remember(result) {
            Pair(
                when {
                    result.level > -50 -> 4
                    result.level > -60 -> 3
                    result.level > -70 -> 2
                    else -> 1
                },
                when {
                    result.capabilities.contains("WPA2") -> "WPA2"
                    result.capabilities.contains("WPA") -> "WPA"
                    result.capabilities.contains("WEP") -> "WEP"
                    else -> "Open"
                }
            )
        }

        Card(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(8.dp),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Row(
                modifier = Modifier
                    .background(Color.White)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = when (signalStrength) {
                            4 -> painterResource(R.drawable.wifi_4)
                            3 -> painterResource(R.drawable.wifi_3)
                            2 -> painterResource(R.drawable.wifi_2)
                            else -> painterResource(R.drawable.wifi_1)
                        },
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.SSID ?: "Hide Wifi",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0068BB),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(8.dp))
                        if (result.BSSID == getConnectedWifiBssid(context)) {
                            Text(
                                fontWeight = FontWeight.Bold,
                                text = "Connected",
                                color = Color.Gray,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BatteryIndicator(
    level: Int, // 0-100
    modifier: Modifier = Modifier,
    charge: Boolean = false
) {
    val image = ImageBitmap.imageResource(R.drawable.ic_not_connect)
    Box(modifier = modifier) {
        val canvasColor = when {
            level == 0 -> Color(0xffcdcdcd)
            level < 20 -> Color(0x80FF3B30)
//            level < 50 -> Color.Yellow
            else -> Color(0x8034C759)
        }

        //Battery frame
        Image(
            painter = painterResource(R.drawable.ic_battery),
            contentDescription = "",
            modifier = Modifier.fillMaxSize(),
            colorFilter = ColorFilter.tint(canvasColor)
        )

        //Battery filling strip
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

        // If the battery level is 0, a fork will be displayed
        if (level == 0) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .padding(start = 11.dp, end = 11.dp, top = 12.dp, bottom = 12.dp)
            ) {

//                val strokeWidth = 2.dp.toPx()
//                drawLine(
//                    color = Color.Red,
//                    start = Offset(0f, 0f),
//                    end = Offset(size.width, size.height),
//                    strokeWidth = strokeWidth
//                )
//                drawLine(
//                    color = Color.Red,
//                    start = Offset(size.width, 0f),
//                    end = Offset(0f, size.height),
//                    strokeWidth = strokeWidth
//                )
                drawImage(image = image, topLeft = Offset(size.width / 2 - image.width/ 2, size.height / 2 - image.height / 2))
            }
        }

        // ⚡ If charging, display lightning icon
        if (charge) {
            Image(
                painter = painterResource(R.drawable.ic_charging),
                colorFilter = ColorFilter.tint(
                    when {
                        level < 20 -> Color.Yellow
                        level < 50 -> Color.White
                    else -> Color.White
                }),
                contentDescription = "Charging",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp) // Control the size/position of the lightning icon, adjustable
            )
        }
    }
}
