package com.hyun.robot.ui

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf

data class DeviceInfoData(
    var deviceID: MutableState<String> = mutableStateOf(""),
    var deviceAddress: MutableState<String> = mutableStateOf(""),
    var cloudToken: MutableState<String> = mutableStateOf(""),
    var openAIToken: MutableState<String> = mutableStateOf(""),
    var name: MutableState<String> = mutableStateOf(""),
    var wifiName: MutableState<String> = mutableStateOf(""),
    var password: MutableState<String> = mutableStateOf(""),
)

class WifiInfo {
    var SSID :String = ""
}

data class DeviceData(
    var type: String="",
    var pcb_version: String ="1.0",
    var battery_level: Double=0.0,
    var battery_voltage: Double=0.0,
    var centigrade: Int=0,
    var mac: String = "",
    var name:String = "",
    var cloud_token:String = "",
    var openAI_token:String = "",
    var IP:String = "",
    var charge:Boolean = false,
    )

data class DeviceResponse(
    var type: String="",
    var status: Double=1.0,
)

data class EmojiData(
    var name: String = "",
    var image_name: String = "",
    var index: Int  = 0,
)

data class ExpressionResponse(
    var type:String ="",
    val expression: List<String> = emptyList<String>(),
)

data class NetWorkChangedData(
    var type: String="",
    var Status: String ="",
    var IP: String ="",
    var Wifi: String ="",
    var Password: String ="",
)




