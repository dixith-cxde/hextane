package dev.hextane.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import dev.hextane.app.ui.AppRoot
import dev.hextane.app.ui.components.Symbols
import dev.hextane.app.data.ThemeMode
import dev.hextane.app.ui.theme.HextaneTheme

class MainActivity : ComponentActivity() {
    /** Things other apps or notifications asked for: a shared link to add, a tab to show. */
    val sharedUrl = MutableStateFlow<String?>(null)
    val openTab = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        setContent {
            val settings by hextane.settings.settings.collectAsStateWithLifecycle()
            // Tell the system the app's own Light/Dark choice (Android 12+), so the window shown
            // before Compose draws matches it instead of flashing the system theme.
            // The activity handles uiMode changes itself (manifest), so a Theme switch doesn't
            // rebuild it; only the system bars need telling which icons to use.
            val dark = dev.hextane.app.ui.theme.isDark(settings)
            androidx.compose.runtime.LaunchedEffect(dark) {
                val style = androidx.activity.SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            androidx.compose.runtime.LaunchedEffect(settings.theme) {
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    val mode = when (settings.theme) {
                        ThemeMode.System -> android.app.UiModeManager.MODE_NIGHT_AUTO
                        ThemeMode.Light -> android.app.UiModeManager.MODE_NIGHT_NO
                        ThemeMode.Dark -> android.app.UiModeManager.MODE_NIGHT_YES
                    }
                    getSystemService(android.app.UiModeManager::class.java)?.setApplicationNightMode(mode)
                }
            }
            // Look swaps the icon set; Symbols.sketch is snapshot state, so screens just recompose.
            androidx.compose.runtime.LaunchedEffect(settings.look) {
                Symbols.sketch = settings.look == dev.hextane.app.data.Look.Sketch
            }
            // Splash once per launch (not on rotation or a Look switch, which rebuild the activity).
            var splash by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(savedInstanceState == null) }
            HextaneTheme(settings) {
                androidx.compose.foundation.layout.Box {
                    AppRoot(this@MainActivity)
                    if (splash) dev.hextane.app.ui.splash.SplashOverlay { splash = false }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        // Versions may have changed while away (installed or removed elsewhere).
        hextane.store.refreshInstalled()
        hextane.selfUpdater.checkOnOpen(hextane.appScope)
        // Opening Hextane shows fresh results: check every app if the last check is over 30 minutes old.
        val store = hextane.store
        val last = maxOf(store.lastCheck.value, store.apps.value.maxOfOrNull { it.lastChecked } ?: 0L)
        if (store.apps.value.isNotEmpty() && store.checking.value.isEmpty() && System.currentTimeMillis() - last > 30 * 60_000L) {
            hextane.appScope.launch { store.checkAll() }
        }
    }

    private fun handle(intent: Intent?) {
        intent ?: return
        if (intent.action == Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedUrl.value = it }
        intent.getStringExtra(EXTRA_TAB)?.let { openTab.value = it }
    }

    companion object {
        const val EXTRA_TAB = "tab"
    }
}
