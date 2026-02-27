package com.hyun.robot.utils

import DeviceDisconnectResponse
import DeviceInfoResponse
import DeviceStatusResponse
import EmojiListResponse
import NetWorkChangedResponse
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ficat.easyble.BleDevice
import com.ficat.easyble.BleManager
import com.ficat.easyble.gatt.BleHandlerThread
import com.ficat.easyble.gatt.callback.BleCallback
import com.ficat.easyble.gatt.callback.BleConnectCallback
import com.ficat.easyble.gatt.callback.BleNotifyCallback
import com.ficat.easyble.gatt.callback.BleReadCallback
import com.ficat.easyble.gatt.callback.BleWriteCallback
import com.ficat.easyble.scan.BleScanCallback
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.hyun.robot.MyApplication
import com.hyun.robot.R
import com.hyun.robot.ui.DeviceData
import com.hyun.robot.ui.DeviceResponse
import com.hyun.robot.ui.ExpressionResponse
import com.hyun.robot.ui.NetWorkChangedData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.greenrobot.eventbus.EventBus
import org.json.JSONArray
import org.json.JSONObject
import java.util.LinkedList
import java.util.Queue
import java.util.Timer
import java.util.TimerTask
import java.util.concurrent.LinkedBlockingQueue

@SuppressLint("MissingPermission")
class RobotBleManager private constructor(context: Context) {
    private val context: Context = context.applicationContext
    private var bluetoothGatt: BluetoothGatt? = null
    private var scanCallback: BleScanCallback? = null
    var pairedDevices = mutableStateListOf<BleManagerDevice.BluetoothManagerDevice>()
    var foundDevices = mutableStateListOf<BleManagerDevice.BluetoothManagerDevice>()
    var mCurrentDevice: BleDevice? = null
    var connectingDevice by mutableStateOf<BluetoothDevice?>(null)
    private val prefs = this.context.getSharedPreferences("BT_DEVICES_NAVBOT", Context.MODE_PRIVATE)
    private val gson = GsonBuilder().serializeNulls().create()
    var connectedDevices = mutableStateListOf<BleDevice>()
    var uuid_service: String? = "6E400011-B5A3-F393-E0A9-E50E24DCCA9E"
    var uuid_notify: String? = "6E400012-B5A3-F393-E0A9-E50E24DCCA9E"
    var uuid_notify_write: String? = "6E400012-B5A3-F393-E0A9-E50E24DCCA9E"
    var TAG = "RobotBleManager"
    lateinit var bleManager: BleManager
    var bluetoothEnabled = true
    var isConnecting = false
    private var isFirst: Boolean = true
    private val receivingBuffer = mutableListOf<Byte>()
    var isOnline = true
    private val timer = Timer()
    private var timerTask: TimerTask? = null

    var persistedDevices = mutableSetOf<BleManagerDevice>().apply {
        prefs.getStringSet("PERSISTED_DEVICES_NAVBOT", mutableSetOf())?.forEach { json ->
            try {
                gson.fromJson(json, BleManagerDevice::class.java)?.let { add(it) }
            } catch (_: Exception) {}
        }
    }

    //New strict sequential instruction queue, waiting for notification return before continuing
    private data class CommandItem(val data: ByteArray, var attempts: Int = 0)

    data class CommandTask(
        val commands: List<ByteArray>,
        var currentIndex: Int = 0,
        var attempts: Int = 0
    )

    private val taskQueue: Queue<CommandTask> = LinkedList()
    private var currentTask: CommandTask? = null
    private val commandQueue = LinkedBlockingQueue<CommandItem>()
    private var isProcessing = false
    private val queueScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val maxRetryCount = 3
    private val pendingLock = Any()
    @Volatile private var pendingNotify: CompletableDeferred<Boolean>? = null

    var deviceInfoArray = mutableListOf<ByteArray>()

    private val sendDataCallback = object : BleWriteCallback {
        override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
            //Write failure does not continue directly, the queue waits for notification of the failure or continues to wait
            Log.e(TAG, "Write failed: code=$failureCode, info=$info")
        }
        override fun onWriteSuccess(data: ByteArray?, device: BleDevice?) {
            val byteValue = data?.getOrNull(12) ?: return
            val staleString = String.format("%02X", byteValue)
            if (staleString == "01") {
                data[12] = BleCommand.EMPTY_BYTE
                device?.let {
                    try {
                        sendDataToDevice(it.bluetoothDevice, data)
                    } catch (_: Exception) {}
                }
            }
        }
    }

    //Notification callback for packaging: Push the current queue item upon receiving success/failure
    private var notifyCallback = object : MyApplication.NotifyCallback {
        override fun onSuccess(data: ByteArray?) {
            //Original notification data processing
            //Note: Any change in characteristic will be considered as a response to the current instruction and pushed into the queue
            completePending(true)
        }
        override fun onError(data: String?) {
            //Notification failure (usually subscription failure) is considered a failure of the current instruction and triggers a retry
            completePending(false)
        }
    }

    private fun completePending(success: Boolean) {
        synchronized(pendingLock) {
            pendingNotify?.let {
                if (!it.isCompleted) {
                    it.complete(success)
                }
            }
        }
    }

    companion object {
        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var INSTANCE: RobotBleManager? = null
        fun getInstance(context: Context): RobotBleManager =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: RobotBleManager(context).also { INSTANCE = it }
            }
    }

    init {
        init()
    }

    fun removePersistedDevicesDevice(device: BleManagerDevice.BluetoothManagerDevice) {
        val needRemoveDevice = persistedDevices.find { it.address == device.address }
        if (needRemoveDevice != null) {
            persistedDevices.remove(needRemoveDevice)
            val deviceStrings = persistedDevices.map {
                Gson().toJson(it)
            }.toSet()
            prefs.edit().putStringSet("PERSISTED_DEVICES_NAVBOT", deviceStrings).apply()
        }
    }

    fun removeFoundDevicesDevice(device: BleManagerDevice.BluetoothManagerDevice) {
        foundDevices.remove(device)
    }

    fun removePairedDevicesDevice(device: BleManagerDevice.BluetoothManagerDevice) {
        pairedDevices.remove(device)
    }

    private fun initBleManager() {
        if (!BleManager.supportBle(context)) {
            return
        }
        val scanOptions = BleManager.ScanOptions
            .newInstance()
            .scanPeriod(8000)
            .scanDeviceName(null)
        val connectionOptions = BleManager.ConnectionOptions
            .newInstance()
            .connectionPeriod(15000)
        bleManager = BleManager
            .getInstance()
            .setScanOptions(scanOptions)
            .setConnectionOptions(connectionOptions)
            .setLog(true, "RobotBle")
            .init(context)
        if (timerTask == null) {
            timerTask = object : TimerTask() {
                override fun run() {
                    isOnline = false
                }
            }
            timer.schedule(timerTask, 5000)
        }
    }

    private fun getStringResource(context: Context, resId: Int): String {
        return context.resources.getString(resId)
    }

    // Initialization method
    private fun init() {
        try {
            initBleManager()
            val deiceFilterName = try {
                getStringResource(context, R.string.deice_filter_name)
            } catch (e: Exception) {
                "" // fallback
            }
            scanCallback = object : BleScanCallback {
                @SuppressLint("SuspiciousIndentation")
                override fun onLeScan(bleDevice: BleDevice?, rssi: Int, scanRecord: ByteArray?) {
                    if (bleDevice != null && !bleDevice.name.isNullOrEmpty() && bleDevice.name.contains(deiceFilterName)) {
                        val bmDevice = BleManagerDevice.BluetoothManagerDevice().apply {
                            name = bleDevice.name
                            address = bleDevice.bluetoothDevice.address
                            connState = bleDevice.connectionState
                        }
                        var haveDevice = false
                        run {
                            for (bluetoothManagerDevice in persistedDevices) {
                                if (bmDevice.address == bluetoothManagerDevice.address) {
                                    haveDevice = true
                                    break
                                }
                            }
                        }
                        if (!haveDevice) {
                            for (bluetoothManagerDevice in foundDevices) {
                                if (bmDevice.address == bluetoothManagerDevice.address) {
                                    haveDevice = true
                                    break
                                }
                            }
                        }
                        if (!haveDevice) {
                            for (bluetoothManagerDevice in pairedDevices) {
                                if (bmDevice.address == bluetoothManagerDevice.address) {
                                    haveDevice = true
                                    break
                                }
                            }
                        }
                        if (!haveDevice) {
                            foundDevices.add(bmDevice)
                        }
                    }
                }
                override fun onStart(startScanSuccess: Boolean, info: String?) {
                    foundDevices.clear()
                    bluetoothEnabled = startScanSuccess
                }
                override fun onFinish() {
                    bluetoothEnabled = true
                }
            }
            pairedDevices.clear()
            val list: List<BleDevice> = try {
                bleManager.connectedDevices
            } catch (e: Exception) {
                emptyList()
            }
            persistedDevices.forEach { dev ->
                for (bleDevice in list) {
                    if (dev.address == bleDevice.address) {
                        dev.device?.let { if (!pairedDevices.contains(it)) pairedDevices.add(it) }
                    }
                }
                if (isFirst) {
                    dev.device?.let {
                        if (!pairedDevices.contains(it)) {
                            pairedDevices.add(it)
                        }
                    }
                }
            }
            isFirst = false
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun startDiscovery(callback: BleScanCallback) {
        foundDevices.clear()
        try {
            bleManager.startScan(callback)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun stopDiscovery() {
        try {
            bleManager.stopScan()
        } catch (_: Exception) {}
    }

    fun isBluetoothEnabled(): Boolean {
        return bluetoothEnabled
    }

    fun disconnectDevice(address: String) {
        try {
            if (bleManager.isConnected(address)) {
                bleManager.disconnect(address)
                showToast("Disconnect")
            }
        } catch (_: Exception) {}
    }

    /************************************  connect device  ****************************/
    private fun connectToDevice(device: BluetoothDevice, callback: BleConnectCallback) {
        try {
            mCurrentDevice = null
            checkDeviceBondStatus(device.address, context) { isBonded ->
                if (isBonded) {
                    bleManager.connect(device.address, object : BleConnectCallback {
                        override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
                            showToast("Connect failed,$info")
                            when (failureCode) {
                                BleCallback.FAILURE_CONNECTION_NOT_ESTABLISHED -> {}
                                BleCallback.FAILURE_SERVICE_NOT_FOUND -> {}
                                BleCallback.FAILURE_CHARACTERISTIC_NOT_FOUND_IN_SERVICE -> {}
                                BleCallback.FAILURE_WRITE_UNSUPPORTED -> {}
                                BleCallback.FAILURE_OTHER -> {}
                            }
                            callback.onFailure(failureCode, info, device)
                        }
                        override fun onStart(startSuccess: Boolean, info: String?, device: BleDevice?) {
                        }
                        override fun onConnected(device: BleDevice?) {
//                            showToast("Connect successfully")
                            device?.let { bledevice ->
                                mCurrentDevice = bledevice
                                connectedDevices.remove(bledevice)
                                connectedDevices.add(bledevice)
                                Handler(Looper.getMainLooper()).postDelayed({
                                    val gatt = try {
                                        bleManager.getBluetoothGatt(bledevice.address)
                                    } catch (e: Exception) {
                                        null
                                    }
                                    gatt?.let { g ->
                                        val targetService = g.services?.find { it.uuid.toString().equals(uuid_service, ignoreCase = true) }
                                        targetService?.let { service ->
                                            uuid_service = service.uuid.toString()
                                            val writeCharacteristic = service.characteristics.find { characteristic ->
                                                (characteristic.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
                                            }
                                            writeCharacteristic?.let {
                                                uuid_notify_write = it.uuid.toString()
                                                setupWriteCharacteristic(it)
                                            } ?: run {
                                                showToast("Device cannot write")
                                                disconnect()
                                                return@postDelayed
                                            }
                                            val notifyCharacteristic = service.characteristics.find { characteristic ->
                                                (characteristic.properties and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0
                                            }
                                            notifyCharacteristic?.let {
                                                uuid_notify = it.uuid.toString()
                                                setNotify(bledevice)
                                            }
                                        } ?: run {
                                            showToast("Service error")
                                            disconnect()
                                            return@postDelayed
                                        }
                                        try {
                                            g.requestMtu(517)
                                        } catch (_: Exception) {
                                        }
                                        callback.onConnected(bledevice)
                                    } ?: run {
                                        showToast("Failed to get Bluetooth GATT")
                                        disconnect()
                                    }
                                }, 500)
                            }
                        }
                        override fun onDisconnected(info: String?, status: Int, device: BleDevice?) {
                            if (device != null) {
                                EventBus.getDefault().post(DeviceDisconnectResponse(device.address))
                            }
                            callback.onDisconnected(info, status, device)
                        }
                    }, BleHandlerThread("connectToDevice"))
                }
            }
        } catch (e: Exception) {
            showToast(e.message.toString())
        }
    }

    fun connectToDevice(mac: String, callback: BleConnectCallback) {
        try {
            if (isConnecting) {
                return
            }
            isConnecting = true
            mCurrentDevice = null
            checkDeviceBondStatus(mac, context) { isBonded ->
                if (isBonded) {
                    if (bleManager.isConnected(mac)) {
                        bleManager.disconnect(mac)
                    }
                    bleManager.connect(mac, object : BleConnectCallback {
                        override fun onFailure(
                            failureCode: Int,
                            info: String?,
                            device: BleDevice?
                        ) {
                            showToast("Connect Failed,error:$info")
                            when (failureCode) {
                                BleCallback.FAILURE_CONNECTION_NOT_ESTABLISHED -> {}
                                BleCallback.FAILURE_SERVICE_NOT_FOUND -> {}
                                BleCallback.FAILURE_CHARACTERISTIC_NOT_FOUND_IN_SERVICE -> {}
                                BleCallback.FAILURE_WRITE_UNSUPPORTED -> {}
                                BleCallback.FAILURE_OTHER -> {}
                            }
                            callback.onFailure(failureCode, info, device)
                            isConnecting = false
                        }
                        override fun onStart(
                            startSuccess: Boolean,
                            info: String?,
                            device: BleDevice?
                        ) {
                            callback.onStart(startSuccess, info, device)
                            isConnecting = false
                        }
                        override fun onConnected(device: BleDevice?) {
//                            showToast("Connect successfully")
                            device?.let { bleDevice ->
                                mCurrentDevice = bleDevice
                                connectedDevices.remove(bleDevice)
                                connectedDevices.add(bleDevice)
                                Handler(Looper.getMainLooper()).postDelayed({
                                    val gatt = try {
                                        bleManager.getBluetoothGatt(bleDevice.address)
                                    } catch (e: Exception) {
                                        null
                                    }
                                    gatt?.let { g ->
                                        val targetService = g.services?.find {
                                            it.uuid.toString()
                                                .equals(uuid_service, ignoreCase = true)
                                        }
                                        targetService?.let { service ->
                                            uuid_service = service.uuid.toString()
                                            val writeCharacteristic =
                                                service.characteristics.find { characteristic ->
                                                    (characteristic.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
                                                }
                                            writeCharacteristic?.let {
                                                uuid_notify_write = it.uuid.toString()
                                                setupWriteCharacteristic(it)
                                            } ?: run {
                                                showToast("Device cannot write")
                                                disconnect()
                                                return@postDelayed
                                            }
                                            val notifyCharacteristic =
                                                service.characteristics.find { characteristic ->
                                                    (characteristic.properties and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0
                                                }
                                            notifyCharacteristic?.let {
                                                uuid_notify = it.uuid.toString()
                                                setNotify(bleDevice)
                                            }
                                        } ?: run {
                                            showToast("Service error")
                                            disconnect()
                                            return@postDelayed
                                        }
                                        try {
                                            g.requestMtu(517)
                                        } catch (_: Exception) {
                                        }
                                        callback.onConnected(device)
                                    } ?: run {
                                        showToast("Failed to get Bluetooth GATT")
                                        disconnect()
                                    }
                                }, 500)
                            }
                        }
                        override fun onDisconnected(
                            info: String?,
                            status: Int,
                            device: BleDevice?
                        ) {
                            if (device != null) {
                                EventBus.getDefault().post(DeviceDisconnectResponse(device.address))
                            }
                            callback.onDisconnected(info, status, device)
                            isConnecting = false
                        }
                    }, BleHandlerThread("connectToDevice"))
                }else{
                    callback.onFailure(103,"Pairing failed, please re-pair",null)
                }
            }
        } catch (e: Exception) {
            showToast(e.message.toString())
            isConnecting = false
        }
    }

    @SuppressLint("MissingPermission")
    fun connectDevice(mac: String, callback: BleConnectCallback) {
        try {
            // Prevent multiple connection attempts at once
            if (isConnecting) return
            isConnecting = true
            mCurrentDevice = null

            val bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
            val device = bluetoothAdapter.getRemoteDevice(mac)

            // ✅ Step 1: Check if device is already bonded (paired)
            if (device.bondState != BluetoothDevice.BOND_BONDED) {
                showToast("Device not paired, starting pairing...")

                // Register broadcast receiver to listen for pairing (bonding) result
                val bondReceiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        val action = intent.action
                        if (BluetoothDevice.ACTION_BOND_STATE_CHANGED == action) {
                            val bondedDevice =
                                intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                            if (bondedDevice?.address == mac) {
                                when (bondedDevice.bondState) {
                                    // Pairing succeeded → start connecting
                                    BluetoothDevice.BOND_BONDED -> {
                                        context.unregisterReceiver(this)
                                        showToast("Pairing successful, connecting...")
                                        Handler(Looper.getMainLooper()).postDelayed({
                                            connectDevice(mac, callback)
                                        }, 500)
                                    }

                                    // Pairing failed or canceled
                                    BluetoothDevice.BOND_NONE -> {
                                        context.unregisterReceiver(this)
                                        showToast("Pairing failed, please try again")
                                        callback.onFailure(103, "Pairing failed", null)
                                        isConnecting = false
                                    }
                                }
                            }
                        }
                    }
                }

                // Register the broadcast receiver to monitor bond state
                context.registerReceiver(
                    bondReceiver,
                    IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                )

                // Try to trigger system pairing dialog
                try {
                    val method = device.javaClass.getMethod("createBond")
                    method.invoke(device)
                } catch (e: Exception) {
                    showToast("Pairing not supported: ${e.message}")
                    callback.onFailure(104, "Pairing not supported", null)
                    isConnecting = false
                }

                // Stop here – connection will continue once pairing is done
                return
            }

            // ✅ Step 2: If already paired, proceed to connect
            checkDeviceBondStatus(mac, context) { isBonded ->
                if (!isBonded) {
                    callback.onFailure(103, "Pairing failed, please re-pair", null)
                    isConnecting = false
                    return@checkDeviceBondStatus
                }

                // Disconnect if currently connected
                if (bleManager.isConnected(mac)) {
                    try {
                        bleManager.disconnect(mac)
                    } catch (_: Exception) {}
                }

                // Slight delay before initiating connection
                Handler(Looper.getMainLooper()).postDelayed({
                    bleManager.connect(mac, object : BleConnectCallback {

                        override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
                            showToast("Connect Failed, error: $info (code=$failureCode)")
                            callback.onFailure(failureCode, info, device)
                            isConnecting = false
                        }

                        override fun onStart(startSuccess: Boolean, info: String?, device: BleDevice?) {
                            callback.onStart(startSuccess, info, device)
                            isConnecting = false
                        }

                        override fun onConnected(device: BleDevice?) {
                            device?.let { bleDevice ->
                                Handler(Looper.getMainLooper()).postDelayed({
                                    val gatt = try {
                                        bleManager.getBluetoothGatt(bleDevice.address)
                                    } catch (e: Exception) {
                                        null
                                    }

                                    gatt?.let { g ->
                                        // Find target BLE service
                                        val targetService = g.services?.find {
                                            it.uuid.toString().equals(uuid_service, ignoreCase = true)
                                        }

                                        targetService?.let { service ->
                                            uuid_service = service.uuid.toString()

                                            // Find writable characteristic
                                            val writeCharacteristic =
                                                service.characteristics.find { characteristic ->
                                                    (characteristic.properties and
                                                            (BluetoothGattCharacteristic.PROPERTY_WRITE or
                                                                    BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
                                                }

                                            writeCharacteristic?.let {
                                                uuid_notify_write = it.uuid.toString()
                                                setupWriteCharacteristic(it)
                                            } ?: run {
                                                showToast("Device cannot write")
                                                disconnect()
                                                return@postDelayed
                                            }

                                            // Find notification characteristic
                                            val notifyCharacteristic =
                                                service.characteristics.find { characteristic ->
                                                    (characteristic.properties and
                                                            (BluetoothGattCharacteristic.PROPERTY_NOTIFY or
                                                                    BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0
                                                }

                                            notifyCharacteristic?.let {
                                                uuid_notify = it.uuid.toString()
                                                setNotify(bleDevice)
                                            }

                                            // Request larger MTU for higher data throughput
                                            Handler(Looper.getMainLooper()).postDelayed({
                                                try {
                                                    g.requestMtu(517)
                                                } catch (_: Exception) {}
                                            }, 300)
                                        } ?: run {
                                            showToast("Service error")
                                            disconnect()
                                            return@postDelayed
                                        }

                                        // Cache and save connected device info
                                        val bmDevice = BleManagerDevice.BluetoothManagerDevice().apply {
                                            name = bleDevice.bluetoothDevice.name
                                            address = bleDevice.bluetoothDevice.address
                                            connState = bleDevice.connectionState
                                        }

                                        connectingDevice = bleDevice.bluetoothDevice
                                        mCurrentDevice = bleDevice
                                        connectedDevices.remove(bleDevice)
                                        connectedDevices.add(bleDevice)
                                        foundDevices.removeAll { it.address == bleDevice.address }

                                        if (!pairedDevices.any { it.address == bleDevice.address }) {
                                            pairedDevices.add(bmDevice)
                                        }

                                        saveDevice(bleDevice)
                                        callback.onConnected(device)
                                    } ?: run {
                                        showToast("Failed to get Bluetooth GATT")
                                        disconnect()
                                    }
                                }, 500)
                            }
                        }

                        override fun onDisconnected(info: String?, status: Int, device: BleDevice?) {
                            if (device != null) {
                                EventBus.getDefault().post(DeviceDisconnectResponse(device.address))
                            }
                            callback.onDisconnected(info, status, device)
                            isConnecting = false
                        }
                    }, BleHandlerThread("connectToDevice"))
                }, 400)
            }
        } catch (e: Exception) {
            showToast(e.message.toString())
            isConnecting = false
        }
    }

    @SuppressLint("MissingPermission")
    fun sendDataToDevice(device: BluetoothDevice, dataToSend: ByteArray) {
        try {
            connectingDevice = device
            if (mCurrentDevice != null && bleManager.isConnected(device.address)) {
                //Change to follow the queue to ensure progress according to notifications
                sendCommand(dataToSend)
            } else if (mCurrentDevice != null && !bleManager.isConnected(device.address)) {
                connectToDevice(device, object : BleConnectCallback {
                    override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
                    }
                    override fun onStart(startSuccess: Boolean, info: String?, device: BleDevice?) {
                    }
                    override fun onConnected(bleDevice: BleDevice?) {
                        if (bleDevice == null) {
                            return
                        }
                        val bmDevice = BleManagerDevice.BluetoothManagerDevice().apply {
                            name = bleDevice.bluetoothDevice.name
                            address = bleDevice.bluetoothDevice.address
                            connState = bleDevice.connectionState
                        }
                        connectingDevice = bleDevice.bluetoothDevice
                        mCurrentDevice = bleDevice
                        connectedDevices.remove(bleDevice)
                        connectedDevices.add(bleDevice)
                        if (bleDevice.bluetoothDevice.bondState != BluetoothDevice.BOND_BONDED) {
                            try {
                                bleDevice.bluetoothDevice.createBond()
                            } catch (_: Exception) {}
                        }
                        saveDevice(bleDevice)
                        foundDevices.removeAll { it.address == bleDevice.address }
                        if (!pairedDevices.any { it.address == bleDevice.address }) {
                            pairedDevices.add(bmDevice)
                        }
                        connectingDevice = null

                        val gatt = try { bleManager.getBluetoothGatt(bleDevice.address) } catch (e: Exception) { null }
                        gatt?.let { g ->
                            val targetService = g.services?.find { service ->
                                service.uuid.toString().equals(uuid_service, ignoreCase = true)
                            }
                            targetService?.let { service ->
                                uuid_service = service.uuid.toString()
                                val writeCharacteristic =
                                    service.characteristics.find { characteristic ->
                                        (characteristic.properties and
                                                (BluetoothGattCharacteristic.PROPERTY_WRITE or
                                                        BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
                                    }
                                writeCharacteristic?.let {
                                    uuid_notify_write = it.uuid.toString()
                                    setupWriteCharacteristic(it)
                                } ?: run {
                                    Log.e(TAG, "not found ")
                                    showToast("Device can not write")
                                    disconnect()
                                }
                                val notifyCharacteristic =
                                    service.characteristics.find { characteristic ->
                                        (characteristic.properties and
                                                (BluetoothGattCharacteristic.PROPERTY_NOTIFY or
                                                        BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0
                                    }
                                notifyCharacteristic?.let {
                                    uuid_notify = it.uuid.toString()
                                    setNotify(bleDevice)
                                }
                            } ?: run {
                                Log.e(TAG, "not found")
                                showToast("Service error")
                                disconnect()
                            }
                            try {
                                g.requestMtu(517)
                            } catch (_: Exception) {}
                        }
                        //Change to queue
                        this@RobotBleManager.sendCommand(dataToSend)
                    }
                    override fun onDisconnected(info: String?, status: Int, device: BleDevice?) {
                        if (device != null) {
                            EventBus.getDefault().post(DeviceDisconnectResponse(device.address))
                        }
                    }
                })
            } else {
                sendDataToDevice(device.address, dataToSend)
            }
        } catch (e: Exception) {
            showToast(e.message.toString())
        }
    }

    @SuppressLint("MissingPermission")
    fun sendDataToDevice(device: String, dataToSend: ByteArray) {
        try {
            connectToDevice(device, object : BleConnectCallback {
                override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
                    showToast("Connect Failed,error:$info")
                }
                override fun onStart(startSuccess: Boolean, info: String?, device: BleDevice?) {
                }
                override fun onConnected(bleDevice: BleDevice?) {
                    if (bleDevice == null) {
                        return
                    }
                    val bmDevice = BleManagerDevice.BluetoothManagerDevice().apply {
                        name = bleDevice.bluetoothDevice.name
                        address = bleDevice.bluetoothDevice.address
                        connState = bleDevice.connectionState
                    }
                    connectingDevice = bleDevice.bluetoothDevice
                    mCurrentDevice = bleDevice
                    connectedDevices.remove(bleDevice)
                    connectedDevices.add(bleDevice)
                    if (bleDevice.bluetoothDevice.bondState != BluetoothDevice.BOND_BONDED) {
                        try {
                            bleDevice.bluetoothDevice.createBond()
                        } catch (_: Exception) {}
                    }
                    saveDevice(bleDevice)
                    foundDevices.removeAll { it.address == bleDevice.address }
                    if (!pairedDevices.any { it.address == bleDevice.address }) {
                        pairedDevices.add(bmDevice)
                    }
                    connectingDevice = null
                    val gatt = try { bleManager.getBluetoothGatt(bleDevice.address) } catch (e: Exception) { null }
                    gatt?.let { g ->
                        val targetService = g.services?.find { service ->
                            service.uuid.toString().equals(uuid_service, ignoreCase = true)
                        }
                        targetService?.let { service ->
                            uuid_service = service.uuid.toString()
                            val writeCharacteristic =
                                service.characteristics.find { characteristic ->
                                    (characteristic.properties and
                                            (BluetoothGattCharacteristic.PROPERTY_WRITE or
                                                    BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
                                }
                            writeCharacteristic?.let {
                                uuid_notify_write = it.uuid.toString()
                                setupWriteCharacteristic(it)
                            } ?: run {
                                Log.e(TAG, "not found ")
                                showToast("Device can not write")
                                disconnect()
                            }
                            val notifyCharacteristic =
                                service.characteristics.find { characteristic ->
                                    (characteristic.properties and
                                            (BluetoothGattCharacteristic.PROPERTY_NOTIFY or
                                                    BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0
                                }
                            notifyCharacteristic?.let {
                                uuid_notify = it.uuid.toString()
                                setNotify(bleDevice)
                            }
                        } ?: run {
                            Log.e(TAG, "not found")
                            showToast("Service error")
                            disconnect()
                        }
                        try {
                            g.requestMtu(517)
                        } catch (_: Exception) {}
                    }
                    //Change to queue
                    this@RobotBleManager.sendCommand(dataToSend)
                }
                override fun onDisconnected(info: String?, status: Int, device: BleDevice?) {
                    if (device != null) {
                        EventBus.getDefault().post(DeviceDisconnectResponse(device.address))
                    }
                }
            })
        } catch (e: Exception) {
            showToast(e.message.toString())
        }
    }

    @SuppressLint("MissingPermission")
    fun sendDataToDevice(device: String, data: List<ByteArray>) {
        try {
            connectToDevice(device, object : BleConnectCallback {
                override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
                    showToast("Connect Failed,error:$info")
                }
                override fun onStart(startSuccess: Boolean, info: String?, device: BleDevice?) {
                }
                override fun onConnected(bleDevice: BleDevice?) {
                    if (bleDevice == null) {
                        return
                    }
                    val bmDevice = BleManagerDevice.BluetoothManagerDevice().apply {
                        name = bleDevice.bluetoothDevice.name
                        address = bleDevice.bluetoothDevice.address
                        connState = bleDevice.connectionState
                    }
                    connectingDevice = bleDevice.bluetoothDevice
                    mCurrentDevice = bleDevice
                    connectedDevices.remove(bleDevice)
                    connectedDevices.add(bleDevice)
                    if (bleDevice.bluetoothDevice.bondState != BluetoothDevice.BOND_BONDED) {
                        try {
                            bleDevice.bluetoothDevice.createBond()
                        } catch (_: Exception) {}
                    }
                    saveDevice(bleDevice)
                    foundDevices.removeAll { it.address == bleDevice.address }
                    if (!pairedDevices.any { it.address == bleDevice.address }) {
                        pairedDevices.add(bmDevice)
                    }
                    connectingDevice = null
                    val gatt = try { bleManager.getBluetoothGatt(bleDevice.address) } catch (e: Exception) { null }
                    gatt?.let { g ->
                        val targetService = g.services?.find { service ->
                            service.uuid.toString().equals(uuid_service, ignoreCase = true)
                        }
                        targetService?.let { service ->
                            uuid_service = service.uuid.toString()
                            val writeCharacteristic =
                                service.characteristics.find { characteristic ->
                                    (characteristic.properties and
                                            (BluetoothGattCharacteristic.PROPERTY_WRITE or
                                                    BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
                                }
                            writeCharacteristic?.let {
                                uuid_notify_write = it.uuid.toString()
                                setupWriteCharacteristic(it)
                            } ?: run {
                                Log.e(TAG, "not found ")
                                showToast("Device can not write")
                                disconnect()
                            }
                            val notifyCharacteristic =
                                service.characteristics.find { characteristic ->
                                    (characteristic.properties and
                                            (BluetoothGattCharacteristic.PROPERTY_NOTIFY or
                                                    BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0
                                }
                            notifyCharacteristic?.let {
                                uuid_notify = it.uuid.toString()
                                setNotify(bleDevice)
                            }
                        } ?: run {
                            Log.e(TAG, "not found")
                            showToast("Service error")
                            disconnect()
                        }
                        try {
                            g.requestMtu(517)
                        } catch (_: Exception) {}
                    }
                    //Change to a queue and push forward item by item
                    sendCommand(data)
                }
                override fun onDisconnected(info: String?, status: Int, device: BleDevice?) {
                    if (device != null) {
                        EventBus.getDefault().post(DeviceDisconnectResponse(device.address))
                    }
                }
            })
        } catch (e: Exception) {
            showToast(e.message.toString())
        }
    }
    /************************************  connect device end  ****************************/

    fun setNotify(mCurrentDevice: BleDevice?) {
        if (mCurrentDevice == null) {
            return
        }
        queueScope.launch {
            delay(200)
            try {
                bleManager.notify(mCurrentDevice,
                    uuid_service,
                    uuid_notify,
                    object : BleNotifyCallback {
                        override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
                            notifyCallback.onError(info)
                            when (failureCode) {
                                BleCallback.FAILURE_CONNECTION_NOT_ESTABLISHED -> {}
                                BleCallback.FAILURE_SERVICE_NOT_FOUND -> {}
                                BleCallback.FAILURE_CHARACTERISTIC_NOT_FOUND_IN_SERVICE -> {}
                                BleCallback.FAILURE_NOTIFICATION_OR_INDICATION_UNSUPPORTED -> {}
                                BleCallback.FAILURE_OTHER -> {}
                            }
                        }
                        @SuppressLint("SuspiciousIndentation")
                        override fun onCharacteristicChanged(data: ByteArray?, device: BleDevice?) {
                            data?.let {
                                Log.d(TAG, "BleDevice Data Response onCharacteristicChanged: ${data}")
                                Log.d(TAG, "BleDevice Data Response onCharacteristicChanged: ${data.HextoString()}")
                                if (data.size > 3) {
                                    if (data[3] != 0x00.toByte()) {
                                        deviceInfoArray.add(data)
                                    } else {
                                        deviceInfoArray.add(data)
                                        try {
                                            val deviceObject = parseListArrayToJsonObject(deviceInfoArray)
//                                            Log.d(TAG, "BleDevice Data Response : ${deviceObject.toString()}")
                                            deviceObject?.let {
                                                val gson = Gson()
                                                if(deviceObject.has("type")){
                                                    if(deviceObject.getString("type") == "get_device_info" && deviceObject.has("mac") ) {
                                                        try {
                                                            EventBus.getDefault().postSticky(DeviceInfoResponse(gson.fromJson(it.toString(), DeviceData::class.java)))
                                                        } catch (e: Exception) {
                                                            e.printStackTrace()
                                                        }
                                                    }else if(deviceObject.has("type") && deviceObject.getString("type") == "get_expression" && deviceObject.has("expression")){
                                                        try {
                                                            EventBus.getDefault().postSticky(EmojiListResponse(gson.fromJson(it.toString(), ExpressionResponse::class.java)))
                                                        } catch (e: Exception) {
                                                            e.printStackTrace()
                                                        }
                                                    }else if(deviceObject.getString("type") == "NetWorkChanged") {
                                                        try {
                                                            EventBus.getDefault().postSticky(NetWorkChangedResponse(gson.fromJson(it.toString(), NetWorkChangedData::class.java)))
                                                        } catch (e: Exception) {
                                                            e.printStackTrace()
                                                        }
                                                    }else{
                                                        EventBus.getDefault().postSticky(DeviceStatusResponse(gson.fromJson(it.toString(), DeviceResponse::class.java)))
                                                    }
                                                }else {
                                                    if( deviceObject.has("type") && deviceObject.has("expression")){
                                                        try {
                                                            EventBus.getDefault().postSticky(EmojiListResponse(gson.fromJson(it.toString(), ExpressionResponse::class.java)))
                                                        } catch (e: Exception) {
                                                            e.printStackTrace()
                                                        }
                                                    }
                                                }
                                            }
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                        } finally {
                                            deviceInfoArray = mutableListOf()
                                        }
                                    }
                                }
                                synchronized(receivingBuffer) {
                                    receivingBuffer.addAll(it.toList())
                                }
//                                if (data.size >= 4 && data[3] == 0x00.toByte()) {
//                                    synchronized(pendingLock) {
//                                        pendingNotify?.complete(true)
//                                    }
//                                } else {
//                                    Log.d(TAG, "Notify received but not complete signal: ${data.HextoString()}")
//                                }
                                notifyCallback.onSuccess(data)
                            }
                        }
                        override fun onNotifySuccess(notifySuccessUuid: String?, device: BleDevice?) {
                        }
                    })
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun ByteArray.HextoString(): String {
        return this.joinToString(separator = " ") { byte ->
            String.format("%02X", byte)
        }
    }

    fun disconnect() {
        try {
            if (bluetoothGatt != null) {
                bluetoothGatt!!.disconnect()
                bluetoothGatt = null
            } else {
                try {
                    mCurrentDevice?.let {
                        if (bleManager.isConnected(it.address)) {
                            bleManager.disconnect(it.address)
                        }
                    }
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
    }

    private fun showToast(message: String) {
        if (message.isBlank()) return
        CoroutineScope(Dispatchers.IO).launch {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun writeData(device: BleDevice, data: ByteArray, callback: BleWriteCallback) {
        try {
            bleManager.write(
                device,
                uuid_service,
                uuid_notify_write,
                data,
                callback
            )
        } catch (e: Exception) {
            callback.onFailure(BleCallback.FAILURE_OTHER, e.message, device)
        }
    }

    fun readData(mCurrentDevice: BleDevice) {
        val scanCallback1 = object : BleReadCallback {
            override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
            }
            override fun onReadSuccess(data: ByteArray?, device: BleDevice?) {
            }
        }
        try {
            bleManager.read(
                mCurrentDevice,
                uuid_service,
                uuid_notify,
                scanCallback1
            )
        } catch (_: Exception) {}
    }

    fun parseListArrayToJsonObject(deviceInfoArray: List<ByteArray>): JSONObject? {
        if (deviceInfoArray.isEmpty()) return null
        try {
            val payload = deviceInfoArray
                .sortedByDescending { it[3].toInt() and 0xFF }
                .flatMap { it.drop(5) }
                .toByteArray()
            val start = payload.indexOf('{'.code.toByte()).takeIf { it >= 0 } ?: 0
            val end = payload.lastIndexOf('}'.code.toByte()).takeIf { it >= 0 } ?: (payload.size - 1)
            val core = if (end >= start) payload.copyOfRange(start, end + 1) else payload
            val sanitized = core.filter { b ->
                val v = b.toInt() and 0xFF
                v == 0x09 || v == 0x0A || v == 0x0D || v in 0x20..0x7E
            }.toByteArray()
            val jsonString = sanitized.toString(Charsets.UTF_8)
            return JSONObject(jsonString)
        }catch (e:Exception){
            return JSONObject("""{"type":"error"}""")
        }
    }

    private fun setupWriteCharacteristic(characteristic: BluetoothGattCharacteristic) {
        characteristic.writeType = when {
            (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ->
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 ->
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            else -> {
                Log.e(TAG, "can not write")
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            }
        }
    }

    //New queue entry: Single command
    fun sendCommand(command: ByteArray) {
        sendCommand(listOf(command))
    }

    // New queue entry: Multiple commands, waiting for notification to advance one by one
    fun sendCommand(commandList: List<ByteArray>) {
        isOnline = true
        if (mCurrentDevice == null) {
            Log.e(TAG, "No connected device")
            MyApplication.currentDevice?.address?.let { sendDataToDevice(it, commandList) }
            return
        }
        if (!bleManager.isConnected(mCurrentDevice!!.address)) {
            Log.e(TAG, "Device is not connected")
            MyApplication.currentDevice?.address?.let { sendDataToDevice(it, commandList) }
            return
        }
        for (packet in commandList) {
            commandQueue.offer(CommandItem(packet))
        }
//        taskQueue.offer(CommandTask(commandList))
        processQueue()
    }

    // New processing logic: Write each item and wait for the notifycallback callback before continuing.
//    private fun processQueue() {
//        if (isProcessing) return
//        isProcessing = true
//
//        queueScope.launch {
//            try {
//                while (true) {
//                    val task = taskQueue.poll() ?: break
//                    Log.d(TAG, "Start new task with ${task.commands.size} commands")
//
//                    for (i in task.currentIndex until task.commands.size) {
//                        val command = task.commands[i]
//                        var done = false
//                        var attempt = 0
//
//                        while (!done && attempt < maxRetryCount) {
//                            try {
//                                val deferred = CompletableDeferred<Boolean>()
//                                synchronized(pendingLock) { pendingNotify = deferred }
//
//                                val device = mCurrentDevice
//                                if (device == null || !bleManager.isConnected(device.address)) {
//                                    Log.e(TAG, "Device lost during queue processing")
//                                    task.currentIndex = i
//                                    taskQueue.offer(task)
//                                    done = true
//                                    break
//                                }
//
//                                writeData(device, command, object : BleWriteCallback {
//                                    override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
//                                        Log.e(TAG, "Write failed: code=$failureCode info=$info")
//                                        completePending(false)
//                                    }
//
//                                    override fun onWriteSuccess(justWrite: ByteArray?, device: BleDevice?) {
//                                        justWrite?.let {
//                                            Log.d(TAG, "Write success: ${it.HextoString()}")
//                                            sendDataCallback.onWriteSuccess(it, device)
//                                        }
//                                    }
//                                })
//
//                                val result = deferred.await() // wait CharacteristicChanged
//                                if (result) {
//                                    done = true
//                                    task.currentIndex = i + 1
//                                    Log.d(TAG, "Command completed by notify success")
//                                } else {
//                                    attempt++
//                                    if (attempt < maxRetryCount) {
//                                        Log.w(TAG, "Notify failed, retry command attempt=$attempt")
//                                    } else {
//                                        Log.e(TAG, "Command failed after $attempt attempts")
//                                        done = true
//                                        task.currentIndex = i + 1
//                                    }
//                                }
//                            } catch (e: Exception) {
//                                Log.e(TAG, "Error processing command", e)
//                                attempt++
//                                if (attempt >= maxRetryCount) done = true
//                            } finally {
//                                synchronized(pendingLock) { pendingNotify = null }
//                            }
//                        }
//                    }
//
//                    Log.d(TAG, "Task finished: ${task.commands.size} commands sent")
//                }
//            } finally {
//                isProcessing = false
//            }
//        }
//    }

    private fun processQueue() {
        if (isProcessing) return
        isProcessing = true
        queueScope.launch {
            try {
                while (true) {
                    val item = commandQueue.poll() ?: break
                    var done = false
                    var attempt = item.attempts
                    while (!done) {
                        try {
                            // Create a pending for this command
                            val deferred = CompletableDeferred<Boolean>()
                            synchronized(pendingLock) {
                                pendingNotify = deferred
                            }

                            // Command
                            delay(100)
                            val device = mCurrentDevice
                            if (device == null || !bleManager.isConnected(device.address)) {
                                Log.e(TAG, "Device lost during queue processing")
                                // Cannot continue, put it back at the top of the queue for later retry
                                item.attempts = attempt
                                commandQueue.offer(item)
                                break
                            }
                            writeData(device!!, item.data, object : BleWriteCallback {
                                override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
                                    Log.e(TAG, "Write failed in queue: code=$failureCode, info=$info")
                                    // Write failure directly marks this failure and hands it over to retry logic
                                    completePending(false)
                                }
                                override fun onWriteSuccess(justWrite: ByteArray?, device: BleDevice?) {
                                    justWrite?.let {
                                        val dataString = it.HextoString()
                                        Log.d(TAG, "Queue write success: $dataString")
                                        sendDataCallback.onWriteSuccess(it, device)
                                    }
                                }
                            })
//                            done = true
//                             Waiting for notification callback: success/failure
                            val result = deferred.await() // If the device does not return, it will wait indefinitely
                            if (result) {
                                done = true
                                Log.d(TAG, "Command completed by notify success")
                            } else {
                                attempt++
                                if (attempt < maxRetryCount) {
                                    Log.w(TAG, "Notify failed, retry command. attempt=$attempt")
                                    // Try the same command again
                                    continue
                                } else {
                                    Log.e(TAG, "Command failed after $attempt attempts, giving up.")
                                    done = true
                                }
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Queue task failed", e)
                            attempt++
                            if (attempt >= maxRetryCount) {
                                done = true
                            }
                        } finally {
                            synchronized(pendingLock) {
                                pendingNotify = null
                            }
                        }
                    }
                }
            } finally {
                isProcessing = false
            }
        }
    }

    fun saveDevice(device: BleDevice) {
        val bleManagerDevice = BleManagerDevice()
        bleManagerDevice.address = device.address
        bleManagerDevice.name = device.name
        bleManagerDevice.connState = device.connectionState
        val bluetoothManagerDevice: BleManagerDevice.BluetoothManagerDevice =
            BleManagerDevice.BluetoothManagerDevice()
        bluetoothManagerDevice.address = device.bluetoothDevice.address
        bluetoothManagerDevice.name = device.bluetoothDevice.name
        bleManagerDevice.device = bluetoothManagerDevice
        persistedDevices.add(bleManagerDevice)
        val jsonSet = persistedDevices.map { gson.toJson(it) }.toSet()
        prefs.edit().putStringSet("PERSISTED_DEVICES_NAVBOT", jsonSet).apply()
    }

    fun removeDevice(device: BleManagerDevice) {
        persistedDevices.remove(device)
        val deviceStrings = persistedDevices.map {
            Gson().toJson(it)
        }.toSet()
        prefs.edit().putStringSet("PERSISTED_DEVICES_NAVBOT", deviceStrings).apply()
    }

    fun updateDeviceName(device: BleManagerDevice.BluetoothManagerDevice, name: String) {
        var needEditDevice = BleManagerDevice()
        var currentDevice = BleManagerDevice()
        for (bleManagerDevice in persistedDevices) {
            if (bleManagerDevice.address == device.address) {
                needEditDevice = bleManagerDevice
                currentDevice = bleManagerDevice
                needEditDevice.robotName = name
                needEditDevice.connState = device.connState
                if (needEditDevice.bluetoothDevice != null) {
                    needEditDevice.bluetoothDevice!!.robotName = name
                    needEditDevice.bluetoothDevice!!.connState = needEditDevice.connState
                }
                if (needEditDevice.device != null) {
                    needEditDevice.device!!.robotName = name
                    needEditDevice.device!!.connState = needEditDevice.connState
                }
            }
        }
        for (bleManagerDevice in pairedDevices) {
            if (bleManagerDevice.address == device.address) {
                bleManagerDevice.robotName = name
            }
        }
        persistedDevices.remove(currentDevice)
        persistedDevices.add(needEditDevice)
        val deviceStrings = persistedDevices.map {
            Gson().toJson(it)
        }.toSet()
        prefs.edit().putStringSet("PERSISTED_DEVICES_NAVBOT", deviceStrings).apply()
        showToast("Save successful")
    }

    fun updateDeviceName(mac:String, name: String) {
        var needEditDevice = BleManagerDevice()
        var currentDevice = BleManagerDevice()
        for (bleManagerDevice in persistedDevices) {
            if (bleManagerDevice.address ==mac) {
                needEditDevice = bleManagerDevice
                currentDevice = bleManagerDevice
                needEditDevice.robotName = name
                if (needEditDevice.bluetoothDevice != null) {
                    needEditDevice.bluetoothDevice!!.robotName = name
                    needEditDevice.bluetoothDevice!!.connState = needEditDevice.connState
                }
                if (needEditDevice.device != null) {
                    needEditDevice.device!!.robotName = name
                    needEditDevice.device!!.connState = needEditDevice.connState
                }
            }
        }
        for (bleManagerDevice in pairedDevices) {
            if (bleManagerDevice.address == mac) {
                bleManagerDevice.robotName = name
            }
        }
        persistedDevices.remove(currentDevice)
        persistedDevices.add(needEditDevice)
        val deviceStrings = persistedDevices.map {
            Gson().toJson(it)
        }.toSet()
        prefs.edit().putStringSet("PERSISTED_DEVICES_NAVBOT", deviceStrings).apply()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    fun testConnectWifi(context: Context, ssid:String, password:String, callback: ConnectivityManager.NetworkCallback) {
        val specifier = WifiNetworkSpecifier.Builder()
            .setSsid(ssid)
            .setWpa2Passphrase(password) // or setWpa3Passphrase
            .build()
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .setNetworkSpecifier(specifier)
            .build()
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        // Fix: Avoid variable name masking causing recursive calls
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                super.onAvailable(network)
                try {
                    callback.onAvailable(network)
                } catch (_: Exception) {}
                connectivityManager.bindProcessToNetwork(network)
            }
            override fun onUnavailable() {
                super.onUnavailable()
                try {
                    callback.onUnavailable()
                } catch (_: Exception) {}
            }
            override fun onLost(network: Network) {
                super.onLost(network)
                try {
                    callback.onLost(network)
                } catch (_: Exception) {}
                connectivityManager.bindProcessToNetwork(null)
            }
        }
        connectivityManager.requestNetwork(request, networkCallback)
    }

    fun updateDeviceWifiInfo(address: String, wifiName: String, password: String) {
        val prefsKey = "PERSISTED_DEVICES_NAVBOT_WIFI"
        val existingJson = prefs.getString(prefsKey, null)
        val  jsonArray = if (existingJson.isNullOrEmpty()) {
            JSONArray()
        } else {
            JSONArray(existingJson)
        }
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            if (obj.getString("address") == address) {
                jsonArray.remove(i)
                break
            }
        }
        val newDevice = JSONObject().apply {
            put("address", address)
            put("wifiName", wifiName)
            put("password", password)
        }
        jsonArray.put(newDevice)
        prefs.edit().putString(prefsKey, jsonArray.toString()).apply()
    }

    fun getDeviceWifiInfo(address: String): Triple<String, String, String>? {
        val prefsKey = "PERSISTED_DEVICES_NAVBOT_WIFI"
        val existingJson = prefs.getString(prefsKey, null) ?: return null
        val jsonArray = JSONArray(existingJson)
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            if (obj.getString("address") == address) {
                val wifiName = obj.getString("wifiName")
                val password = obj.getString("password")
                return Triple(address, wifiName, password)
            }
        }
        return null
    }

    fun updateToken(key: String, type: String, value: String) {
        val address = key.replace("[^a-zA-Z0-9]".toRegex(), "")
        val prefsKey = "PERSISTED_DEVICES_NAVBOT_${type}_${address}"
        prefs.edit().putString(prefsKey, value).apply()
    }

    fun getToken(key: String, type: String): String? {
        val address = key.replace("[^a-zA-Z0-9]".toRegex(), "")
        val prefsKey = "PERSISTED_DEVICES_NAVBOT_${type}_${address}"
        return  prefs.getString(prefsKey, null)
    }

    private val bluetoothAdapter: BluetoothAdapter = BluetoothAdapter.getDefaultAdapter()

    private fun checkDeviceBondStatus(mac: String, context: Context, bondStatusCallback: (Boolean) -> Unit) {
        val device = bluetoothAdapter.getRemoteDevice(mac)
        if (device.bondState == BluetoothDevice.BOND_BONDED) {
            // Matched, direct callback successful, do not register for broadcast
            bondStatusCallback(true)
            return
        }

        // Not paired, attempt to initiate pairing and listen for pairing results
        try {
            if (device.bondState == BluetoothDevice.BOND_NONE) {
                device.createBond()
            }
        } catch (_: Exception) {}

        val bondReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (BluetoothDevice.ACTION_BOND_STATE_CHANGED == intent?.action) {
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)
                    val prevBondState = intent.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, -1)
                    if (bondState == BluetoothDevice.BOND_BONDED && prevBondState == BluetoothDevice.BOND_BONDING) {
                        try { context?.unregisterReceiver(this) } catch (_: Exception) {}
                        bondStatusCallback(true)
                    } else if (bondState == BluetoothDevice.BOND_NONE && prevBondState == BluetoothDevice.BOND_BONDING) {
                        showToast("Pairing failed, please re-pair")
                        try { context?.unregisterReceiver(this) } catch (_: Exception) {}
                        bondStatusCallback(false)
                    }
                }
            }
        }
        try {
            context.registerReceiver(bondReceiver, IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED))
        } catch (_: Exception) {}

        // Initial state callback once (unpaired)
        if (device.bondState != BluetoothDevice.BOND_BONDED) {
            bondStatusCallback(false)
        }
    }
}
