package org.disasterrelieveassistant

import android.app.Application
import org.disasterrelieveassistant.map.MapPackages

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        MapPackages.init(this)
    }
}
