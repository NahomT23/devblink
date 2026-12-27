package app.devblink

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    /** What Android refused to change on the last try, here or from the tile. */
    private var failed by mutableStateOf(emptyList<DevSetting>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val fromRecents = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        failed = when {
            savedInstanceState != null -> settingsNamed(savedInstanceState.getStringArray(FAILED))
            fromRecents -> emptyList()
            else -> settingsNamed(intent.getStringArrayExtra(FAILED))
        }
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            val colors = when {
                Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(this)
                Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(this)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize()) {
                    DevBlinkScreen(failed, onFailedChange = { failed = it })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        failed = settingsNamed(intent.getStringArrayExtra(FAILED))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArray(FAILED, names(failed))
    }

    companion object {
        private const val FAILED = "failed"

        /** Opens the app and explains what couldn't be changed. */
        fun intent(context: Context, failed: List<DevSetting>): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(FAILED, names(failed))

        private fun names(settings: List<DevSetting>) = settings.map { it.name }.toTypedArray()

        private fun settingsNamed(names: Array<String>?) = DevSetting.entries.filter { it.name in names.orEmpty() }
    }
}

@Composable
private fun DevBlinkScreen(failed: List<DevSetting>, onFailedChange: (List<DevSetting>) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val developerMode = remember { DeveloperMode(context) }
    val shizuku = remember { ShizukuSetup(context.applicationContext) }
    var hasPermission by remember { mutableStateOf(developerMode.hasPermission) }
    var on by remember { mutableStateOf(developerMode.isOn) }
    var shizukuState by remember { mutableStateOf(shizuku.state()) }
    var status by remember { mutableStateOf(developerMode.status) }
    var together by remember { mutableStateOf(developerMode.together) }

    // These can change from the tile, Settings, Shizuku or adb, so keep checking while visible.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                hasPermission = developerMode.hasPermission
                on = developerMode.isOn
                status = developerMode.status
                if (!hasPermission) shizukuState = shizuku.state()
                delay(500)
            }
        }
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).safeDrawingPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("DevBlink", style = MaterialTheme.typography.headlineLarge)
        if (hasPermission) {
            MainScreen(
                on = on,
                status = status,
                problem = developerMode.problem(failed),
                together = together,
                onToggle = {
                    onFailedChange(developerMode.set(it))
                    on = developerMode.isOn
                    status = developerMode.status
                },
                onTogetherChange = {
                    onFailedChange(developerMode.choose(it))
                    together = it
                },
            )
        } else {
            SetupScreen(shizuku, shizukuState)
        }
    }
}
