package org.disasterrelieveassistant.transport

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Runtime-permissies die de transports nodig hebben, per Android-versie. */
object Permissions {
    fun bluetooth(): List<String> =
        if (Build.VERSION.SDK_INT >= 31) {
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun wifiAware(): List<String> =
        if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        else listOf(Manifest.permission.ACCESS_FINE_LOCATION)

    private fun granted(context: Context, perms: List<String>) =
        perms.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    fun hasBluetooth(context: Context) = granted(context, bluetooth())
    fun hasWifiAware(context: Context) = granted(context, wifiAware())
}
