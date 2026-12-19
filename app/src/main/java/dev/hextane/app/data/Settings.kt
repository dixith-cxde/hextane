package dev.hextane.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) { System("System"), Light("Light"), Dark("Dark") }

/** Seed colors for the custom palettes. Each one becomes a full Material scheme. */
enum class Palette(val label: String, val seed: Int) {
    /** Hextane's own warm ivory + terracotta "ink on paper" scheme (hand-tuned, not seed math). */
    Paper("Paper", 0xFFD97757.toInt()),
    Indigo("Indigo", 0xFF4355B9.toInt()),
    Ocean("Ocean", 0xFF0061A4.toInt()),
    Sky("Sky", 0xFF0091EA.toInt()),
    Teal("Teal", 0xFF00897B.toInt()),
    Forest("Forest", 0xFF2E7D32.toInt()),
    Lime("Lime", 0xFF7CB342.toInt()),
    Amber("Amber", 0xFFFFB300.toInt()),
    Sunset("Sunset", 0xFFF4511E.toInt()),
    Crimson("Crimson", 0xFFD32F2F.toInt()),
    Rose("Rose", 0xFFD81B60.toInt()),
    Grape("Grape", 0xFF8E24AA.toInt()),
    Lavender("Lavender", 0xFF7E57C2.toInt()),
    Mocha("Mocha", 0xFF795548.toInt()),
}

/**
 * The app's overall look. Both use the same Material 3 Expressive components; Sketch swaps in
 * hand-drawn icons and illustrations, the warm Paper colors and Inter, Classic keeps Material
 * Symbols, expressive shapes and Rubik.
 */
enum class Look(val label: String) { Classic("Classic"), Sketch("Sketch") }

/** How strongly the palette's seed colors the scheme (Material color utilities scheme variants). */
enum class PaletteStyle(val label: String) {
    Tonal("Tonal"), Vibrant("Vibrant"), Expressive("Expressive"), Fidelity("Faithful"),
}

data class AppSettings(
    val look: Look = Look.Sketch,
    val theme: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false,
    val palette: Palette = Palette.Paper,
    val style: PaletteStyle = PaletteStyle.Tonal,
    val pureBlack: Boolean = false,
    /** Hours between background checks; 0 turns them off. */
    val checkHours: Int = 12,
    val wifiOnly: Boolean = false,
    val notify: Boolean = true,
    /** Background checks also install updates (only for apps Hextane installed itself). */
    val autoInstall: Boolean = false,
    val defaultPreReleases: Boolean = false,
    val selfCheckOnOpen: Boolean = true,
    val selfPreReleases: Boolean = false,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    val value: AppSettings get() = _settings.value

    fun update(change: (AppSettings) -> AppSettings) {
        val s = change(_settings.value)
        _settings.value = s
        prefs.edit()
            .putString("look", s.look.name)
            .putString("theme", s.theme.name)
            .putBoolean("dynamic_color", s.dynamicColor)
            .putString("palette", s.palette.name)
            .putString("style", s.style.name)
            .putBoolean("pure_black", s.pureBlack)
            .putInt("check_hours", s.checkHours)
            .putBoolean("wifi_only", s.wifiOnly)
            .putBoolean("notify", s.notify)
            .putBoolean("auto_install", s.autoInstall)
            .putBoolean("default_pre", s.defaultPreReleases)
            .putBoolean("self_check", s.selfCheckOnOpen)
            .putBoolean("self_pre", s.selfPreReleases)
            .apply()
    }

    private fun read(): AppSettings {
        val d = AppSettings()
        // One-time move to the sketch skin: earlier installs saved wallpaper colors / Indigo.
        if (prefs.getInt("skin", 0) < 1) {
            prefs.edit().putInt("skin", 1).putString("palette", Palette.Paper.name).putBoolean("dynamic_color", false).apply()
        }
        return AppSettings(
            look = enumOr(prefs.getString("look", null), d.look),
            theme = enumOr(prefs.getString("theme", null), d.theme),
            dynamicColor = prefs.getBoolean("dynamic_color", d.dynamicColor),
            palette = enumOr(prefs.getString("palette", null), d.palette),
            style = enumOr(prefs.getString("style", null), d.style),
            pureBlack = prefs.getBoolean("pure_black", d.pureBlack),
            checkHours = prefs.getInt("check_hours", d.checkHours),
            wifiOnly = prefs.getBoolean("wifi_only", d.wifiOnly),
            notify = prefs.getBoolean("notify", d.notify),
            autoInstall = prefs.getBoolean("auto_install", d.autoInstall),
            defaultPreReleases = prefs.getBoolean("default_pre", d.defaultPreReleases),
            selfCheckOnOpen = prefs.getBoolean("self_check", d.selfCheckOnOpen),
            selfPreReleases = prefs.getBoolean("self_pre", d.selfPreReleases),
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default
}
