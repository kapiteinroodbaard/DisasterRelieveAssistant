package org.disasterrelieveassistant

import org.disasterrelieveassistant.core.i18n.I18n
import org.disasterrelieveassistant.data.AppSettings
import org.disasterrelieveassistant.util.restartApp
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.DeploymentService
import org.disasterrelieveassistant.transport.Permissions
import org.disasterrelieveassistant.ui.AppRoot
import org.disasterrelieveassistant.ui.DraTheme
import org.disasterrelieveassistant.ui.InitialSyncScreen
import org.disasterrelieveassistant.ui.Nav
import org.disasterrelieveassistant.ui.OnboardingScreen
import org.disasterrelieveassistant.ui.Screen

class MainActivity : ComponentActivity() {
    private lateinit var repo: Repository

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        startDeployment()
        maybeAskBackgroundLocation()
    }
    private val backgroundLocation = registerForActivityResult(ActivityResultContracts.RequestPermission()) { startDeployment() }

    override fun onStop() {
        // Wat nog ongedaan gemaakt kon worden, nu vastleggen: de app kan op de achtergrond worden gestopt.
        if (::repo.isInitialized) repo.commitAllPending()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Telefoontaal gewisseld terwijl de app draaide (taal "zoals telefoon"): opnieuw starten in de nieuwe taal.
        val english = I18n.english
        I18n.use(AppSettings.language(this))
        if (I18n.english != english) { restartApp(this); return }
        repo = Repository.get(this)
        DeploymentService.createChannels(this)
        openScreen(intent)
        setContent {
            val settings by repo.settings.flow.collectAsState()
            DraTheme(settings.theme) {
                Surface(Modifier.fillMaxSize()) { Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                    val identity by repo.identity.collectAsState()
                    val creds by repo.credentials.collectAsState()
                    if (identity == null || creds == null) {
                        OnboardingScreen(repo)
                    } else {
                        val initialSync by repo.initialSyncPending.collectAsState()
                        val mapWait by repo.mapWaitPending.collectAsState()
                        var skipped by rememberSaveable { mutableStateOf(false) }
                        if ((initialSync || mapWait) && !skipped) {
                            InitialSyncScreen(repo, onSkip = { skipped = true })
                        } else {
                            BackHandler(enabled = nav.canGoBack) { nav.back() }
                            Box(Modifier.fillMaxSize()) { AppRoot(repo, nav, ::requestPermissions) }
                        }
                        androidx.compose.runtime.LaunchedEffect(Unit) { requestPermissions() }
                    }
                } }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openScreen(intent)
    }

    /** Een notificatie kan een scherm openen, bijv. het weerscherm bij een weerswaarschuwing. */
    private fun openScreen(intent: Intent?) {
        when (intent?.getStringExtra(EXTRA_SCREEN)) {
            SCREEN_WEATHER -> if (nav.current != Screen.Weather) nav.go(Screen.Weather)
            SCREEN_ANNOUNCEMENTS -> if (nav.current != Screen.Announcements) nav.go(Screen.Announcements)
            SCREEN_TASK -> intent.getStringExtra(EXTRA_TASK)?.let { id ->
                if (nav.current != Screen.TaskDetail(id)) nav.go(Screen.TaskDetail(id))
            }
        }
        intent?.removeExtra(EXTRA_SCREEN)
        intent?.removeExtra(EXTRA_TASK)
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
        if (repo.credentials.value != null && repo.identity.value != null && !DeploymentService.running.value && !repo.settings.value.sharingOff) {
            runCatching { DeploymentService.Control(this).start() }
        }
    }

    companion object {
        /** Navigatie overleeft een herstart van de activity (zie [Nav]); internal voor de screenshot-test. */
        internal val nav = Nav()
        const val EXTRA_SCREEN = "screen"
        const val SCREEN_WEATHER = "weather"
        const val SCREEN_TASK = "task"
        const val SCREEN_ANNOUNCEMENTS = "announcements"
        const val EXTRA_TASK = "task_id"
    }
}
