package com.hyun.robot.ui

import com.hyun.robot.ui.DeviceData
import com.hyun.robot.ui.DeviceResponse
import com.hyun.robot.ui.ExpressionResponse
import com.hyun.robot.ui.NetWorkChangedData

data class DeviceInfoResponse(val deviceInfo : DeviceData)
data class EmojiListResponse(val data : ExpressionResponse)
data class DeviceStatusResponse(val deviceInfo : DeviceResponse)
data class NetWorkChangedResponse(val data : NetWorkChangedData)
class DeviceDisconnectResponse(val data : String)