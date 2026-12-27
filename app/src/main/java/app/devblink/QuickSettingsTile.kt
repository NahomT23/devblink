package app.devblink

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.core.content.edit

/** Puts DevBlink's tile in the Quick Settings dropdown. */
class QuickSettingsTile(private val context: Context) {
    private val component = ComponentName(context, BlinkTileService::class.java)
    private val spec = "custom(${component.flattenToShortString()})"

    private val prefs = context.getSharedPreferences("tile", Context.MODE_PRIVATE)

    /** Adds the tile the first time only, so it doesn't come back after the user removes it. */
    fun addOnce(onResult: (Boolean) -> Unit) {
        if (prefs.getBoolean("offered", false)) return
        prefs.edit { putBoolean("offered", true) }
        add(onResult)
    }

    /** Calls [onResult] with whether the tile is now in the dropdown. */
    fun add(onResult: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                component,
                context.getString(R.string.tile_label),
                Icon.createWithResource(context, R.drawable.ic_tile),
                context.mainExecutor,
            ) { result ->
                onResult(
                    result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                        result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED,
                )
            }
        } else {
            addDirectly(onResult)
        }
    }

    /** Before Android 13 there is no pop-up for this, so edit the system's list of tiles. */
    private fun addDirectly(onResult: (Boolean) -> Unit) {
        try {
            Settings.Secure.putString(context.contentResolver, TILES, tilesWith(spec, currentTiles()))
        } catch (e: SecurityException) {
            Log.w("DevBlink", "Can't edit the Quick Settings tiles", e)
            onResult(false)
            return
        }
        // Some phones undo the edit straight away, so check that it stayed.
        Handler(Looper.getMainLooper()).postDelayed(
            { onResult(currentTiles()?.split(",")?.contains(spec) == true) }, 1_000,
        )
    }

    private fun currentTiles(): String? = Settings.Secure.getString(context.contentResolver, TILES)

    private companion object {
        const val TILES = "sysui_qs_tiles" // Not in the public SDK.
    }
}

/** Adds [spec] after airplane mode, or at the end, and keeps every other tile where it was. */
internal fun tilesWith(spec: String, current: String?): String {
    // An empty list means the phone's standard tiles, which Android calls "default".
    val tiles = current?.split(",")?.filter(String::isNotBlank).orEmpty().ifEmpty { listOf("default") }
    if (spec in tiles) return tiles.joinToString(",")
    val airplane = tiles.indexOf("airplane")
    val position = if (airplane >= 0) airplane + 1 else tiles.size
    return (tiles.take(position) + spec + tiles.drop(position)).joinToString(",")
}
