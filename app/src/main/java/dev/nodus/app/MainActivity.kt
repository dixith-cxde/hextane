package dev.nodus.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import dev.nodus.app.ui.AppRoot
import dev.nodus.app.ui.theme.NodusTheme

private const val PREFS = "settings"
private const val KEY_DYNAMIC_COLOR = "dynamic_color"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        setContent {
            var dynamicColor by remember { mutableStateOf(prefs.getBoolean(KEY_DYNAMIC_COLOR, true)) }
            NodusTheme(dynamicColor = dynamicColor) {
                AppRoot(
                    dynamicColor = dynamicColor,
                    onDynamicColorChange = {
                        dynamicColor = it
                        prefs.edit { putBoolean(KEY_DYNAMIC_COLOR, it) }
                    },
                )
            }
        }
    }
}
