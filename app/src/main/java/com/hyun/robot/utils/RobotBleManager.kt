package com.hyun.robot.utils

import com.hyun.robot.ui.DeviceDisconnectResponse
import com.hyun.robot.ui.DeviceInfoResponse
import com.hyun.robot.ui.DeviceStatusResponse
import com.hyun.robot.ui.EmojiListResponse
import com.hyun.robot.ui.NetWorkChangedResponse
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.ficat.easyble.BleDevice
import com.ficat.easyble.BleManager
import com.ficat.easyble.gatt.BleHandlerThread
import com.ficat.easyble.gatt.callback.BleCallback
import com.ficat.easyble.gatt.callback.BleConnectCallback
import com.ficat.easyble.gatt.callback.BleNotifyCallback
import com.ficat.easyble.gatt.callback.BleWriteCallback
import com.ficat.easyble.scan.BleScanCallback
import com.google.gson.Gson
import com.google.gson.GsonBuilder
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
import kotlinx.coroutines.withTimeoutOrNull
import org.greenrobot.eventbus.EventBus
import org.json.JSONObject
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
    var uuidService: String? = "6E400011-B5A3-F393-E0A9-E50E24DCCA9E"
    var uuidNotify: String? = "6E400012-B5A3-F393-E0A9-E50E24DCCA9E"
    var uuidNotifyWrite: String? = "6E400012-B5A3-F393-E0A9-E50E24DCCA9E"
    private val tag = "RobotBleManager"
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

    private val commandQueue = LinkedBlockingQueue<CommandItem>()
    private var isProcessing = false
    private val queueScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val maxRetryCount = 3
    private val pendingLock = Any()
    @Volatile private var pendingNotify: CompletableDeferred<Boolean>? = null

    var deviceInfoArray = mutableListOf<ByteArray>()

    private data class CommandItem(val data: ByteArray, var attempts: Int = 0) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as CommandItem

            if (!data.contentEquals(other.data)) return false
            if (attempts != other.attempts) return false

            return true
        }

        override fun hashCode(): Int {
            var result = data.contentHashCode()
            result = 31 * result + attempts
            return result
        }
    }

    private val sendDataCallback = object : BleWriteCallback {
        override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
            Log.e(tag, "Write failed: code=$failureCode, info=$info")
        }
        override fun onWriteSuccess(data: ByteArray?, device: BleDevice?) {
            val byteValue = data?.getOrNull(12) ?: return
            val staleString = String.format("%02X", byteValue)
            if (staleString == "01") {
                data[12] = BleCommand.EMPTY_BYTE
                device?.let { bleDev ->
                    try {
                        sendDataToDevice(bleDev.bluetoothDevice, data)
                    } catch (_: Exception) {}
                }
            }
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
            val deviceStrings = persistedDevices.map { dev ->
                Gson().toJson(dev)
            }.toSet()
            prefs.edit { putStringSet("PERSISTED_DEVICES_NAVBOT", deviceStrings) }
        }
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

    private fun init() {
        try {
            initBleManager()
            val deiceFilterName = try {
                context.resources.getString(R.string.deice_filter_name)
            } catch (_: Exception) {
                ""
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
            
            // Add Demo Tank Robot always for testing
            val demoRobot = BleManagerDevice.BluetoothManagerDevice().apply {
                robotName = "Tank Test Robot"
                name = "Tank Test Robot"
                address = "00:11:22:33:44:55"
                connState = 1
            }
            pairedDevices.add(demoRobot)

            val list: List<BleDevice> = try {
                bleManager.connectedDevices
            } catch (_: Exception) {
                emptyList()
            }
            persistedDevices.forEach { dev ->
                for (bleDevice in list) {
                    if (dev.address == bleDevice.address) {
                        dev.device?.let { dObj -> 
                            if (!pairedDevices.any { p -> p.address == dObj.address }) pairedDevices.add(dObj) 
                        }
                    }
                }
                if (isFirst) {
                    dev.device?.let { dObj ->
                        if (!pairedDevices.any { p -> p.address == dObj.address }) {
                            pairedDevices.add(dObj)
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

    fun disconnectDevice(address: String) {
        try {
            if (bleManager.isConnected(address)) {
                bleManager.disconnect(address)
            }
        } catch (_: Exception) {}
    }

    fun disconnect() {
        try {
            if (bluetoothGatt != null) {
                bluetoothGatt!!.disconnect()
                bluetoothGatt = null
            } else {
                try {
                    mCurrentDevice?.let { dev ->
                        if (bleManager.isConnected(dev.address)) {
                            bleManager.disconnect(dev.address)
                        }
                    }
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
    }

    fun connectToDevice(mac: String, callback: BleConnectCallback) {
        connectDevice(mac, callback)
    }

    @SuppressLint("MissingPermission")
    fun connectDevice(mac: String, callback: BleConnectCallback) {
        try {
            if (isConnecting) return
            isConnecting = true
            mCurrentDevice = null

            checkDeviceBondStatus(mac, context) { isBonded ->
                if (!isBonded) {
                    callback.onFailure(103, "Pairing failed, please re-pair", null)
                    isConnecting = false
                    return@checkDeviceBondStatus
                }

                if (bleManager.isConnected(mac)) {
                    try {
                        bleManager.disconnect(mac)
                    } catch (_: Exception) {}
                }

                Handler(Looper.getMainLooper()).postDelayed({
                    bleManager.connect(mac, object : BleConnectCallback {
                        override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {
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
                                    } catch (_: Exception) {
                                        null
                                    }

                                    gatt?.let { g ->
                                        // Robust service discovery fallback
                                        val targetService = g.services?.find { s ->
                                            s.uuid.toString().equals(uuidService, ignoreCase = true)
                                        } ?: g.services?.find { it.uuid.toString().startsWith("6e40", ignoreCase = true) }
                                          ?: g.services?.firstOrNull { it.characteristics.size >= 2 }

                                        targetService?.let { service ->
                                            uuidService = service.uuid.toString()
                                            val writeCharacteristic =
                                                service.characteristics.find { char ->
                                                    (char.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or
                                                                    BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
                                                }

                                            writeCharacteristic?.let { wc ->
                                                uuidNotifyWrite = wc.uuid.toString()
                                                setupWriteCharacteristic(wc)
                                            } ?: run {
                                                this@RobotBleManager.disconnect()
                                                return@postDelayed
                                            }

                                            val notifyCharacteristic =
                                                service.characteristics.find { characteristic ->
                                                    (characteristic.properties and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or
                                                                    BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0
                                                }

                                            notifyCharacteristic?.let { nc ->
                                                uuidNotify = nc.uuid.toString()
                                                setNotify(bleDevice)
                                            }

                                            Handler(Looper.getMainLooper()).postDelayed({
                                                try {
                                                    g.requestMtu(517)
                                                } catch (_: Exception) {}
                                            }, 300)
                                        } ?: run {
                                            this@RobotBleManager.disconnect()
                                            return@postDelayed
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
                                        foundDevices.removeAll { it.address == bleDevice.address }

                                        if (!pairedDevices.any { it.address == bleDevice.address }) {
                                            pairedDevices.add(bmDevice)
                                        }

                                        saveDevice(bleDevice)
                                        callback.onConnected(device)
                                    } ?: run {
                                        this@RobotBleManager.disconnect()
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
        } catch (_: Exception) {
            isConnecting = false
        }
    }

    @SuppressLint("MissingPermission")
    fun sendDataToDevice(device: BluetoothDevice, dataToSend: ByteArray) {
        try {
            connectingDevice = device
            if (mCurrentDevice != null && bleManager.isConnected(device.address)) {
                sendCommand(dataToSend)
            } else if (mCurrentDevice != null && !bleDeviceIsConnected(device.address)) {
                connectToDevice(device.address, object : BleConnectCallback {
                    override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {}
                    override fun onStart(startSuccess: Boolean, info: String?, device: BleDevice?) {}
                    override fun onConnected(bleDevice: BleDevice?) {
                        if (bleDevice == null) return
                        mCurrentDevice = bleDevice
                        sendCommand(dataToSend)
                    }
                    override fun onDisconnected(info: String?, status: Int, device: BleDevice?) {}
                })
            }
        } catch (_: Exception) {}
    }

    private fun bleDeviceIsConnected(address: String): Boolean {
        return try { bleManager.isConnected(address) } catch (_: Exception) { false }
    }

    fun setNotify(mCurrentDevice: BleDevice?) {
        if (mCurrentDevice == null) return
        queueScope.launch {
            delay(200)
            try {
                bleManager.notify(mCurrentDevice, uuidService, uuidNotify, object : BleNotifyCallback {
                    override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) {}
                    override fun onCharacteristicChanged(data: ByteArray?, device: BleDevice?) {
                        data?.let {
                            if (data.size > 3) {
                                if (data[3] != 0x00.toByte()) {
                                    deviceInfoArray.add(data)
                                } else {
                                    deviceInfoArray.add(data)
                                    try {
                                        val deviceObject = parseListArrayToJsonObject(deviceInfoArray)
                                        deviceObject?.let { obj ->
                                            val localGson = Gson()
                                            if(obj.has("type")){
                                                if(obj.getString("type") == "get_device_info") {
                                                    EventBus.getDefault().postSticky(DeviceInfoResponse(localGson.fromJson(obj.toString(), DeviceData::class.java)))
                                                } else if(obj.getString("type") == "get_expression") {
                                                    EventBus.getDefault().postSticky(EmojiListResponse(localGson.fromJson(obj.toString(), ExpressionResponse::class.java)))
                                                } else if(obj.getString("type") == "NetWorkChanged") {
                                                    EventBus.getDefault().postSticky(NetWorkChangedResponse(localGson.fromJson(obj.toString(), NetWorkChangedData::class.java)))
                                                } else {
                                                    EventBus.getDefault().postSticky(DeviceStatusResponse(localGson.fromJson(obj.toString(), DeviceResponse::class.java)))
                                                }
                                            }
                                        }
                                    } catch (_: Exception) {} finally {
                                        deviceInfoArray = mutableListOf()
                                    }
                                }
                            }
                            synchronized(receivingBuffer) { receivingBuffer.addAll(it.toList()) }
                            completePending(true)
                        }
                    }
                    override fun onNotifySuccess(notifySuccessUuid: String?, device: BleDevice?) {}
                })
            } catch (_: Exception) {}
        }
    }

    fun sendCommand(command: ByteArray) {
        if (command.size > 2 && command[2] == 0x00.toByte()) {
            // Maneuver command: clear queue of older movements to prevent lag
            commandQueue.removeIf { it.data.size > 2 && it.data[2] == 0x00.toByte() }
        }
        commandQueue.offer(CommandItem(command))
        processQueue()
    }

    fun sendCommand(commandList: List<ByteArray>) {
        isOnline = true
        val device = mCurrentDevice
        if (device == null || !bleDeviceIsConnected(device.address)) {
            return
        }
        for (packet in commandList) {
            commandQueue.offer(CommandItem(packet))
        }
        processQueue()
    }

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
                            val deferred = CompletableDeferred<Boolean>()
                            synchronized(pendingLock) { pendingNotify = deferred }
                            
                            val device = mCurrentDevice
                            if (device == null || !bleDeviceIsConnected(device.address)) {
                                item.attempts = attempt
                                commandQueue.offer(item)
                                break
                            }
                            writeData(device, item.data, object : BleWriteCallback {
                                override fun onFailure(failureCode: Int, info: String?, device: BleDevice?) { completePending(false) }
                                override fun onWriteSuccess(justWrite: ByteArray?, device: BleDevice?) {
                                    justWrite?.let { jw -> sendDataCallback.onWriteSuccess(jw, device) }
                                    // High-frequency commands shouldn't wait for round-trip notifications
                                    completePending(true)
                                }
                            })
                            // Add timeout to prevent hanging if no notification received
                            val result = withTimeoutOrNull(200) { deferred.await() } ?: false
                            done = if (result) true
                            else {
                                attempt++
                                attempt >= maxRetryCount
                            }
                        } catch (_: Exception) {
                            attempt++
                            if (attempt >= maxRetryCount) done = true
                        } finally {
                            synchronized(pendingLock) { pendingNotify = null }
                        }
                        delay(10) // Gap between packets for stability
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
        val bluetoothManagerDevice = BleManagerDevice.BluetoothManagerDevice()
        bluetoothManagerDevice.address = device.bluetoothDevice.address
        bluetoothManagerDevice.name = device.bluetoothDevice.name
        bleManagerDevice.device = bluetoothManagerDevice
        persistedDevices.add(bleManagerDevice)
        val jsonSet = persistedDevices.map { dev -> gson.toJson(dev) }.toSet()
        prefs.edit { putStringSet("PERSISTED_DEVICES_NAVBOT", jsonSet) }
    }

    fun updateDeviceName(device: BleManagerDevice.BluetoothManagerDevice, name: String) {
        val mac = device.address ?: return
        updateDeviceName(mac, name)
    }

    fun updateDeviceName(mac:String, name: String) {
        val needEditDevice = persistedDevices.find { it.address == mac } ?: return
        needEditDevice.robotName = name
        needEditDevice.bluetoothDevice?.robotName = name
        needEditDevice.device?.robotName = name
        
        pairedDevices.find { it.address == mac }?.robotName = name
        
        val deviceStrings = persistedDevices.map { dev -> Gson().toJson(dev) }.toSet()
        prefs.edit { putStringSet("PERSISTED_DEVICES_NAVBOT", deviceStrings) }
    }

    private fun writeData(device: BleDevice, data: ByteArray, callback: BleWriteCallback) {
        try {
            bleManager.write(device, uuidService, uuidNotifyWrite, data, callback)
        } catch (e: Exception) {
            callback.onFailure(BleCallback.FAILURE_OTHER, e.message, device)
        }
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
            return JSONObject(core.toString(Charsets.UTF_8))
        } catch (_: Exception) {
            return JSONObject("""{"type":"error"}""")
        }
    }

    private fun setupWriteCharacteristic(characteristic: BluetoothGattCharacteristic) {
        characteristic.writeType = when {
            (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ->
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 ->
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            else -> BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
    }

    private fun checkDeviceBondStatus(mac: String, context: Context, bondStatusCallback: (Boolean) -> Unit) {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val bluetoothAdapter = bluetoothManager.adapter
        val device = try { bluetoothAdapter.getRemoteDevice(mac) } catch(_: Exception) { null }
        
        if (device == null) {
            bondStatusCallback(false)
            return
        }
        
        if (device.bondState == BluetoothDevice.BOND_BONDED) {
            bondStatusCallback(true)
            return
        }

        val bondReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == BluetoothDevice.ACTION_BOND_STATE_CHANGED) {
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)
                    val bondedDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    
                    if (bondedDevice?.address == mac) {
                        when (bondState) {
                            BluetoothDevice.BOND_BONDED -> {
                                try { context?.unregisterReceiver(this) } catch (_: Exception) {}
                                bondStatusCallback(true)
                            }
                            BluetoothDevice.BOND_NONE -> {
                                try { context?.unregisterReceiver(this) } catch (_: Exception) {}
                                bondStatusCallback(false)
                            }
                        }
                    }
                }
            }
        }
        
        context.registerReceiver(bondReceiver, IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED))
        
        try {
            if (!device.createBond()) {
                try { context.unregisterReceiver(bondReceiver) } catch (_: Exception) {}
                bondStatusCallback(false)
            }
        } catch (_: Exception) {
            try { context.unregisterReceiver(bondReceiver) } catch (_: Exception) {}
            bondStatusCallback(false)
        }
    }
}