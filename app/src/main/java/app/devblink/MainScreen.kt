package app.devblink

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed

@Composable
fun MainScreen(
    on: Boolean,
    status: String,
    problem: String?,
    together: Together,
    onToggle: (Boolean) -> Unit,
    onTogetherChange: (Together) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .toggleable(on, role = Role.Switch, onValueChange = onToggle)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Developer options", style = MaterialTheme.typography.titleLarge)
                Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(on, onCheckedChange = null, Modifier.scale(1.4f).padding(end = 8.dp))
        }
    }
    if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)
    AddTileButton()
    TogetherOptions(together, onTogetherChange)
}

@Composable
private fun TogetherOptions(together: Together, onChange: (Together) -> Unit) {
    Column {
        Text("Turn on together", style = MaterialTheme.typography.titleMedium)
        Text(
            "Ticking one turns it on with developer options. After that, DevBlink only turns back on what was on before.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OptionRow("USB debugging", null, together.usb) { onChange(together.copy(usb = it)) }
        OptionRow("Wireless debugging", "Android may ask you to allow your Wi-Fi network.", together.wireless) {
            onChange(together.copy(wireless = it))
        }
        if (together.any) {
            OptionRow(
                "Turn these off too",
                "Ends your adb session. Only needed if your bank checks for debugging.",
                together.turnOffToo,
            ) { onChange(together.copy(turnOffToo = it)) }
        }
    }
}

@Composable
private fun OptionRow(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = null)
        Column {
            Text(title)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AddTileButton() {
    val context = LocalContext.current
    val tile = remember { QuickSettingsTile(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var added by remember { mutableStateOf<Boolean?>(null) }

    // Android only shows its "Add tile" pop-up for an app that is on screen.
    LaunchedEffect(tile) {
        lifecycle.withResumed { tile.addOnce { added = it } }
    }

    Button({ tile.add { added = it } }, Modifier.fillMaxWidth()) { Text("Add to dropdown") }
    when (added) {
        true -> Text("Added. Swipe down from the top and look for the closed-eye icon.")
        false -> Text(
            "Not added. You can do it yourself: swipe down, tap the edit icon, " +
                "and drag \"Developer options\" into your tiles.",
        )
        null -> Unit
    }
}
