package app.devblink

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun MainScreen(on: Boolean, failed: Boolean, onToggle: (Boolean) -> Unit) {
    val context = LocalContext.current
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
    Text("USB and wireless debugging stay as they are, so your session keeps running.")

    if (Build.VERSION.SDK_INT >= 33) {
        OutlinedButton({ context.requestTile() }) { Text("Add to Quick Settings") }
    } else {
        Text("For one-tap access, swipe down, tap the edit icon, and drag \"Developer options\" into your tiles.")
    }
}

@RequiresApi(33)
private fun Context.requestTile() {
    getSystemService(StatusBarManager::class.java).requestAddTileService(
        ComponentName(this, BlinkTileService::class.java),
        getString(R.string.tile_label),
        Icon.createWithResource(this, R.drawable.ic_tile),
        mainExecutor,
    ) {}
}
