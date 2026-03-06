package com.hyun.robot.ui

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class BluetoothManagerDeviceInfo(
    var name: String = "",
    var address: String? = "",
    var robotName: String = "",
    var connState: Int = 1
) : Parcelable
