package app.devblink

import android.Manifest
import android.content.pm.PackageManager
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            val colors = when {
                Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(this)
                Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(this)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            MaterialTheme(colorScheme = colors) { Surface(Modifier.fillMaxSize()) { DevBlinkScreen() } }
        }
    }
}

/** Everything the screens show that can change outside them. */
data class Status(
    val hasPermission: Boolean,
    val shizuku: ShizukuState,
    val canNotify: Boolean,
    val tileAdded: Boolean,
    val on: Set<DevSetting>,
    val secondsLeft: Long?,
)

private fun DevBlinkApp.status() = Status(
    hasPermission = hasPermission,
    shizuku = shizuku.state(),
    canNotify = Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
    tileAdded = preferences.tileAdded,
    on = DevSetting.entries.filter(settings::isOn).toSet(),
    secondsLeft = controller.session?.let { (controller.remaining(it) + 999) / 1000 },
)

@Composable
private fun DevBlinkScreen() {
    val app = LocalContext.current.devBlink
    val lifecycle = LocalLifecycleOwner.current
    var status by remember { mutableStateOf(app.status()) }

    // Settings can change from the tile, the timer, Shizuku or adb, so keep checking while visible.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                status = app.status()
                delay(500)
            }
        }
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).safeDrawingPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("DevBlink", style = MaterialTheme.typography.headlineLarge)
        if (status.hasPermission) {
            MainScreen(status) { status = app.status() }
        } else {
            SetupScreen(status.shizuku)
        }
    }
}
