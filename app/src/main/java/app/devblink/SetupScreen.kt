package app.devblink

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private const val GRANT_COMMAND =
    "adb shell pm grant app.devblink android.permission.WRITE_SECURE_SETTINGS"

/** Shown until DevBlink has its permission. The caller swaps it out as soon as that happens. */
@Composable
fun SetupScreen(shizuku: ShizukuSetup, state: ShizukuState) {
    Text(
        "DevBlink needs one permission to switch developer options off and on. " +
            "Android has no pop-up for it, so choose one of these ways. You only do this once.",
    )
    ShizukuCard(shizuku, state)
    ComputerCard()
}

@Composable
private fun ShizukuCard(setup: ShizukuSetup, state: ShizukuState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<GrantResult?>(null) }

    TitledCard("On this phone") {
        Text(
            when (state) {
                ShizukuState.NOT_INSTALLED -> "Install Shizuku, a free app that can grant the permission. Then come back here."
                ShizukuState.NOT_RUNNING -> "Shizuku is installed but not running. Open it, start it with wireless debugging, then come back here."
                ShizukuState.READY -> "Shizuku is running. Tap the button, then allow DevBlink."
            },
        )
        if (state == ShizukuState.READY) {
            Button(
                onClick = {
                    working = true
                    result = null
                    scope.launch {
                        try {
                            result = setup.grant()
                        } finally {
                            working = false
                        }
                    }
                },
                enabled = !working,
            ) {
                Text(
                    when {
                        working -> "Waiting for Shizuku"
                        result == GrantResult.NO_ANSWER -> "Try again"
                        else -> "Grant with Shizuku"
                    },
                )
            }
        } else {
            Button({ context.openShizuku(setup) }) {
                Text(if (state == ShizukuState.NOT_INSTALLED) "Get Shizuku" else "Open Shizuku")
            }
        }
        val problem = when (result) {
            GrantResult.DENIED -> "Shizuku didn't allow DevBlink. Try again, or allow it inside Shizuku under authorized apps."
            GrantResult.NO_ANSWER -> "Shizuku didn't answer. Open Shizuku, check that it's running, then try again."
            GrantResult.FAILED -> "That didn't work. Restart Shizuku and try again, or use a computer."
            GrantResult.GRANTED, null -> null
        }
        if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)
    }
}

private fun Context.openShizuku(setup: ShizukuSetup) {
    try {
        startActivity(setup.openIntent())
    } catch (_: ActivityNotFoundException) {
        // No browser to show the download page. The computer option is still on screen.
    }
}

@Composable
private fun ComputerCard() {
    val context = LocalContext.current
    TitledCard("With a computer") {
        Text("Connect this phone with USB debugging on, then run:")
        SelectionContainer {
            Text(GRANT_COMMAND, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton({
            context.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("adb command", GRANT_COMMAND))
        }) { Text("Copy command") }
    }
}

@Composable
private fun TitledCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}
