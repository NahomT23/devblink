package app.devblink

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
fun MainScreen(on: Boolean, failed: Boolean, onToggle: (Boolean) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .toggleable(on, role = Role.Switch, onValueChange = onToggle)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Developer options", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Switch(on, onCheckedChange = null, Modifier.scale(1.4f).padding(end = 8.dp))
        }
    }
    if (failed) Text("Android refused the change. Try again.", color = MaterialTheme.colorScheme.error)
    AddTileButton()
    Text("USB and wireless debugging stay as they are, so your session keeps running.")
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
