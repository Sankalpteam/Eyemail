package app.eyemail.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The theme has to be readable as state, or changing it in Settings does nothing
 * until the app restarts. This holds the value the whole app watches.
 */
object ThemeState {
    var dark by mutableStateOf(false)
        private set

    /** "light", "dark" or "system": the phone's own choice is followed for "system". */
    var mode by mutableStateOf("light")
        private set

    private var context: Context? = null

    /** Compact rows or comfortable ones. State, so the list redraws the moment it changes. */
    var compact by mutableStateOf(false)
        private set

    fun load(context: Context? = null) {
        if (context != null) this.context = context.applicationContext
        mode = SettingsStore.theme()
        dark = when (mode) {
            "dark" -> true
            "system" -> phoneIsDark()
            else -> false
        }
        compact = SettingsStore.density() == "compact"
    }

    fun set(value: String) {
        SettingsStore.setTheme(value)
        mode = value
        dark = when (value) {
            "dark" -> true
            "system" -> phoneIsDark()
            else -> false
        }
    }

    /** The phone's own light or dark choice. */
    private fun phoneIsDark(): Boolean {
        val held = context ?: return false
        val night = held.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK
        return night == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    fun setDensity(value: String) {
        SettingsStore.setDensity(value)
        compact = value == "compact"
    }
}
