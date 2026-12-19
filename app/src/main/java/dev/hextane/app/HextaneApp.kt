package dev.hextane.app

import dev.hextane.app.data.Look
import dev.hextane.app.ui.components.Symbols

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import dev.hextane.app.data.AppStore
import dev.hextane.app.data.Http
import dev.hextane.app.data.IconRepo
import dev.hextane.app.data.SettingsStore
import dev.hextane.app.install.Installer
import dev.hextane.app.update.SelfUpdater
import dev.hextane.app.work.UpdateWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class HextaneApp : Application() {
    /** Outlives screens: downloads and installs keep going when a sheet closes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** True while a Hextane screen is visible (Android only shows install screens over our own). */
    @Volatile var inForeground = false
        private set
    private var started = 0

    lateinit var settings: SettingsStore private set
    lateinit var store: AppStore private set
    lateinit var installer: Installer private set
    lateinit var selfUpdater: SelfUpdater private set

    override fun onCreate() {
        super.onCreate()
        Http.init(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: android.app.Activity) { started++; inForeground = true }
            override fun onActivityStopped(a: android.app.Activity) { started--; inForeground = started > 0 }
            override fun onActivityCreated(a: android.app.Activity, b: android.os.Bundle?) {}
            override fun onActivityResumed(a: android.app.Activity) {}
            override fun onActivityPaused(a: android.app.Activity) {}
            override fun onActivitySaveInstanceState(a: android.app.Activity, b: android.os.Bundle) {}
            override fun onActivityDestroyed(a: android.app.Activity) {}
        })
        settings = SettingsStore(this)
        // Icon set for the whole process (screens and notifications) follows the Look setting.
        Symbols.sketch = settings.value.look == Look.Sketch
        store = AppStore(this, appScope)
        installer = Installer(this)
        selfUpdater = SelfUpdater(this)
        settings.value.let { UpdateWorker.schedule(this, it.checkHours, it.wifiOnly) }

        // Apps installed, updated or removed anywhere: refresh versions and icons.
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                store.refreshInstalled()
                IconRepo.invalidatePackages()
            }
        }, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}

val Context.hextane: HextaneApp get() = applicationContext as HextaneApp
