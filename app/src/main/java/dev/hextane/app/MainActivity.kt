package dev.hextane.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import dev.hextane.app.ui.AppRoot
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
            HextaneTheme(settings) { AppRoot(this) }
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
