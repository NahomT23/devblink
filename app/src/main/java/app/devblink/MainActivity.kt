package app.devblink

import android.Manifest
import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

private const val GRANT_COMMAND =
    "adb shell pm grant app.devblink android.permission.WRITE_SECURE_SETTINGS"

private val TIMERS = listOf(30 to "30 sec", 60 to "1 min", 180 to "3 min", 300 to "5 min", 600 to "10 min")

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
            MaterialTheme(colorScheme = colors) { Surface(Modifier.fillMaxSize()) { MainScreen() } }
        }
    }
}

private data class Status(
    val hasPermission: Boolean,
    val canNotify: Boolean,
    val on: Set<DevSetting>,
    val secondsLeft: Long?,
)

private fun DevBlinkApp.status() = Status(
    hasPermission = hasPermission,
    canNotify = Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
    on = DevSetting.entries.filter(settings::isOn).toSet(),
    secondsLeft = controller.session?.let { (controller.remaining(it) + 999) / 1000 },
)

@Composable
private fun MainScreen() {
    val app = LocalContext.current.devBlink
    val lifecycle = LocalLifecycleOwner.current
    var status by remember { mutableStateOf(app.status()) }
    var mode by remember { mutableStateOf(app.preferences.mode) }
    var seconds by remember { mutableIntStateOf(app.preferences.seconds) }
    var failed by remember { mutableStateOf(false) }

    // Settings can change from the tile, the timer or adb, so keep checking while visible.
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

        if (!status.hasPermission) PermissionCard()

        StatusCard(status, failed) {
            failed = if (status.secondsLeft != null) {
                app.restore() == RestoreResult.FAILED
            } else {
                app.hide() == HideResult.FAILED
            }
            status = app.status()
        }

        val editable = status.secondsLeft == null
        Section("What to hide") {
            Column(Modifier.selectableGroup()) {
                ModeRow("Light", "Developer options only. Debugging stays connected.", mode == Mode.LIGHT, editable) {
                    mode = Mode.LIGHT
                    app.preferences.mode = mode
                }
                ModeRow(
                    "Full", "USB and wireless debugging too. Use it if your bank still complains in Light mode.",
                    mode == Mode.FULL, editable,
                ) {
                    mode = Mode.FULL
                    app.preferences.mode = mode
                }
            }
        }
        Section("Bring it back after") { TimerChips(seconds, editable) { seconds = it; app.preferences.seconds = it } }

        ExtrasSection(status.canNotify)
    }
}

@Composable
private fun StatusCard(status: Status, failed: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val left = status.secondsLeft
            val on = DevSetting.DEVELOPER_OPTIONS in status.on
            Text(
                when {
                    left != null -> "Hidden, back in %d:%02d".format(left / 60, left % 60)
                    on -> "Developer mode is on"
                    else -> "Developer mode is off"
                },
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                "USB debugging ${onOff(DevSetting.USB_DEBUGGING in status.on)}, " +
                    "wireless debugging ${onOff(DevSetting.WIRELESS_DEBUGGING in status.on)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick,
                Modifier.fillMaxWidth(),
                enabled = status.hasPermission && (left != null || status.on.isNotEmpty()),
            ) { Text(if (left != null) "Restore now" else "Hide now") }
            if (failed) {
                Text("Android refused the change. Try the setup command again.", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun onOff(on: Boolean) = if (on) "on" else "off"

@Composable
private fun PermissionCard() {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("One-time setup", style = MaterialTheme.typography.titleLarge)
            Text("Connect this phone to your computer with USB debugging on, then run:")
            SelectionContainer {
                Text(GRANT_COMMAND, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton({
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("adb command", GRANT_COMMAND))
            }) { Text("Copy command") }
            Text("This card disappears once it works.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun ModeRow(title: String, detail: String, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, enabled, Role.RadioButton, onClick = onSelect)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null, enabled = enabled)
        Column {
            Text(title)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimerChips(selected: Int, enabled: Boolean, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TIMERS.forEach { (value, label) ->
            FilterChip(value == selected, { onSelect(value) }, { Text(label) }, enabled = enabled)
        }
    }
}

@Composable
private fun ExtrasSection(canNotify: Boolean) {
    val context = LocalContext.current
    val askToNotify = rememberLauncherForActivityResult(RequestPermission()) {}
    Section("Quick access") {
        if (Build.VERSION.SDK_INT >= 33) {
            OutlinedButton({
                context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                    ComponentName(context, BlinkTileService::class.java),
                    context.getString(R.string.tile_label),
                    Icon.createWithResource(context, R.drawable.ic_tile),
                    context.mainExecutor,
                ) {}
            }) { Text("Add the Quick Settings tile") }
            if (!canNotify) {
                OutlinedButton({ askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text("Show the countdown notification")
                }
            }
        } else {
            Text("Swipe down twice, tap the edit pencil, and drag \"Developer mode\" into your tiles.")
        }
    }
}
