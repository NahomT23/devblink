package app.devblink

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.annotation.RequiresApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

private val TIMERS = listOf(30 to "30 sec", 60 to "1 min", 180 to "3 min", 300 to "5 min", 600 to "10 min")

@Composable
fun MainScreen(status: Status, onChanged: () -> Unit) {
    val app = LocalContext.current.devBlink
    var failed by remember { mutableStateOf(false) }

    BigSwitch(status) { on ->
        failed = if (on) !app.turnOn() else app.hide() == HideResult.FAILED
        onChanged()
    }
    if (failed) Text("Android refused the change. Try again.", color = MaterialTheme.colorScheme.error)

    FinishSetup(status, onChanged)
    Options(enabled = status.secondsLeft == null)
}

@Composable
private fun BigSwitch(status: Status, onToggle: (Boolean) -> Unit) {
    val left = status.secondsLeft
    val on = left == null && DevSetting.DEVELOPER_OPTIONS in status.on
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .toggleable(on, role = Role.Switch, onValueChange = onToggle)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Developer mode", style = MaterialTheme.typography.titleLarge)
                Text(
                    when {
                        left != null -> "Hidden, back in %d:%02d".format(left / 60, left % 60)
                        on -> "On"
                        else -> "Off"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(on, onCheckedChange = null, Modifier.scale(1.4f).padding(end = 8.dp))
        }
    }
}

/** Optional extras, shown until they're done or dismissed. */
@Composable
private fun FinishSetup(status: Status, onChanged: () -> Unit) {
    val context = LocalContext.current
    val preferences = context.devBlink.preferences
    var dismissed by remember { mutableStateOf(preferences.setupDismissed) }
    val askToNotify = rememberLauncherForActivityResult(RequestPermission()) { onChanged() }
    if (dismissed || (status.tileAdded && status.canNotify)) return

    TitledCard("Finish setting up") {
        if (!status.tileAdded) {
            Text("Add DevBlink to Quick Settings to switch without opening the app.")
            if (Build.VERSION.SDK_INT >= 33) {
                OutlinedButton({ context.requestTile(onChanged) }) { Text("Add the tile") }
            } else {
                Text("Swipe down twice, tap the edit pencil, and drag \"Developer mode\" into your tiles.")
            }
        }
        if (Build.VERSION.SDK_INT >= 33 && !status.canNotify) {
            Text("Allow notifications to see the countdown while developer mode is hidden.")
            OutlinedButton({ askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                Text("Allow notifications")
            }
        }
        TextButton({
            dismissed = true
            preferences.setupDismissed = true
        }) { Text("Not now") }
    }
}

@RequiresApi(33)
private fun Context.requestTile(onChanged: () -> Unit) {
    getSystemService(StatusBarManager::class.java).requestAddTileService(
        ComponentName(this, BlinkTileService::class.java),
        getString(R.string.tile_label),
        Icon.createWithResource(this, R.drawable.ic_tile),
        mainExecutor,
    ) { result ->
        if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
            result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
        ) {
            devBlink.preferences.tileAdded = true
            onChanged()
        }
    }
}

@Composable
private fun Options(enabled: Boolean) {
    val preferences = LocalContext.current.devBlink.preferences
    var expanded by rememberSaveable { mutableStateOf(false) }
    var mode by remember { mutableStateOf(preferences.mode) }
    var seconds by remember { mutableIntStateOf(preferences.seconds) }
    fun choose(value: Mode) {
        mode = value
        preferences.mode = value
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (expanded) "Close options" else "Open options") { expanded = !expanded }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Options", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${if (mode == Mode.FULL) "Full" else "Light"} mode, back after ${TIMERS.first { it.first == seconds }.second}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(if (expanded) "Close" else "Change", color = MaterialTheme.colorScheme.primary)
        }
        if (expanded) {
            Text("What to hide", style = MaterialTheme.typography.titleSmall)
            Column(Modifier.selectableGroup()) {
                ModeRow("Light", "Developer options only. Debugging stays connected.", mode == Mode.LIGHT, enabled) {
                    choose(Mode.LIGHT)
                }
                ModeRow(
                    "Full", "USB and wireless debugging too. Use it if your bank still complains in Light mode.",
                    mode == Mode.FULL, enabled,
                ) { choose(Mode.FULL) }
            }
            Text("Bring it back after", style = MaterialTheme.typography.titleSmall)
            TimerChips(seconds, enabled) {
                seconds = it
                preferences.seconds = it
            }
        }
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
