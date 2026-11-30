package org.disasterrelieveassistant

import android.app.Application
import org.disasterrelieveassistant.core.i18n.I18n
import org.disasterrelieveassistant.data.AppSettings
import org.disasterrelieveassistant.map.MapPackages

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // Taal als eerste: daarna gemaakte teksten (projectie, meldingskanalen, uitleg) volgen hem.
        I18n.use(AppSettings.language(this))
        MapPackages.init(this)
    }
}
