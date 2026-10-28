package org.disasterrelieveassistant.share

import android.net.Uri
import androidx.core.content.FileProvider

/**
 * FileProvider die een APK als `application/zip` aanbiedt. De Bluetooth-app van Android accepteert het APK-type
 * niet (niet bij delen en mogelijk ook niet bij ontvangen); een APK is een zip-bestand, en met de naam `.apk`
 * installeert de ontvanger hem gewoon.
 */
class ShareFileProvider : FileProvider() {
    override fun getType(uri: Uri): String? =
        if (uri.path?.endsWith(".apk", ignoreCase = true) == true) APK_AS_ZIP else super.getType(uri)

    companion object {
        const val APK_AS_ZIP = "application/zip"
    }
}
