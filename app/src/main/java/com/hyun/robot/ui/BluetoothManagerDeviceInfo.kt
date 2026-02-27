package com.hyun.robot.ui

import android.os.Parcel
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class BluetoothManagerDeviceInfo(
    var name: String = "",
    var address: String? = "",
    var robotName: String = "",
    var connState: Int = 1
) : Parcelable {
    constructor(parcel: Parcel) : this(
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readInt()
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(name)
        parcel.writeString(address)
        parcel.writeString(robotName)
        parcel.writeInt(connState)
    }

    override fun describeContents() = 0

    companion object CREATOR : Parcelable.Creator<BluetoothManagerDeviceInfo> {
        override fun createFromParcel(parcel: Parcel) = BluetoothManagerDeviceInfo(parcel)
        override fun newArray(size: Int) = arrayOfNulls<BluetoothManagerDeviceInfo>(size)
    }
}