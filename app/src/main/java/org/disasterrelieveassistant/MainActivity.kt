package org.disasterrelieveassistant

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.DeploymentService
import org.disasterrelieveassistant.transport.Permissions
import org.disasterrelieveassistant.ui.AppRoot
import org.disasterrelieveassistant.ui.DraTheme
import org.disasterrelieveassistant.ui.Nav
import org.disasterrelieveassistant.ui.OnboardingScreen

class MainActivity : ComponentActivity() {
    private lateinit var repo: Repository
    private var unlockedAt = 0L
    private var backgroundedAt = 0L

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        startDeployment()
        maybeAskBackgroundLocation()
    }
    private val backgroundLocation = registerForActivityResult(ActivityResultContracts.RequestPermission()) { startDeployment() }
    private val unlock = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) unlockedAt = SystemClock.elapsedRealtime() else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = Repository.get(this)
        DeploymentService.createChannels(this)
        setContent {
            val settings by repo.settings.flow.collectAsState()
            DraTheme(settings.theme) {
                Surface(Modifier.fillMaxSize()) { Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                    val identity by repo.identity.collectAsState()
                    val creds by repo.credentials.collectAsState()
                    if (identity == null || creds == null) {
                        OnboardingScreen(repo)
                    } else {
                        BackHandler(enabled = nav.canGoBack) { nav.back() }
                        Box(Modifier.fillMaxSize()) { AppRoot(repo, nav, ::requestPermissions) }
                        androidx.compose.runtime.LaunchedEffect(Unit) { requestPermissions() }
                    }
                } }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        maybeLock()
    }

    override fun onStop() {
        super.onStop()
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    /** App-vergrendeling via de schermvergrendeling van het toestel (taak 3.7). */
    private fun maybeLock() {
        if (!repo.settings.value.appLock) return
        val now = SystemClock.elapsedRealtime()
        val recentlyUnlocked = unlockedAt != 0L && (backgroundedAt == 0L || now - backgroundedAt < LOCK_AFTER_MS)
        if (recentlyUnlocked) return
        val km = getSystemService(KeyguardManager::class.java)
        if (!km.isDeviceSecure) return
        @Suppress("DEPRECATION")
        val intent: Intent = km.createConfirmDeviceCredentialIntent("Rampenhulp ontgrendelen", "Bevestig je schermvergrendeling") ?: return
        unlock.launch(intent)
    }

    private fun missing(perms: List<String>) = perms.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    fun requestPermissions() {
        val wanted = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            addAll(Permissions.bluetooth())
            addAll(Permissions.wifiAware())
        }.distinct()
        val todo = missing(wanted)
        if (todo.isEmpty()) startDeployment() else permissionRequest.launch(todo.toTypedArray())
    }

    private fun maybeAskBackgroundLocation() {
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine && missing(listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION)).isNotEmpty() && !askedBackground) {
            askedBackground = true
            backgroundLocation.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }

    private var askedBackground = false

    private fun startDeployment() {
        if (repo.credentials.value != null && repo.identity.value != null && !DeploymentService.running.value) {
            runCatching { DeploymentService.Control(this).start() }
        }
    }

    companion object {
        private const val LOCK_AFTER_MS = 2 * 60_000L

        /** Navigatie overleeft een herstart van de activity (zie [Nav]). */
        private val nav = Nav()
    }
}
