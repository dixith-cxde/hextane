package dev.hextane.app.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import dev.hextane.app.ui.components.RoundIcon
import dev.hextane.app.ui.components.HextaneMark
import dev.hextane.app.ui.components.Symbols
import dev.hextane.app.ui.components.UpdateButton
import dev.hextane.app.ui.components.Backdrop
import dev.hextane.app.ui.components.slowSpin

/**
 * First launch, one page: what Hextane is, and the two ways in: start fresh, or bring the apps
 * over from Obtainium.
 */
@Composable
fun OnboardingScreen(onStart: () -> Unit, onImportObtainium: () -> Unit) {
    BackHandler(onBack = onStart)
    val c = MaterialTheme.colorScheme
    val pop = remember { Animatable(0.5f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { pop.animateTo(1f, spec) }
    val spin by slowSpin(60_000)
    val big = ButtonDefaults.MediumContainerHeight

    // A Surface, not a background: it also sets onSurface as the content color (no black text in dark mode).
    Surface(Modifier.fillMaxSize(), color = c.surface) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(48.dp))
            Box(Modifier.size(148.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }, contentAlignment = Alignment.Center) {
                Backdrop(c.primaryContainer, Modifier.matchParentSize().graphicsLayer { rotationZ = spin })
                HextaneMark(Modifier.size(72.dp), tint = c.onPrimaryContainer)
            }
            Spacer(Modifier.height(28.dp))
            Text("Welcome to Hextane", style = MaterialTheme.typography.displaySmallEmphasized, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text(
                "Install and update Android apps straight from where they're published.",
                style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Point(Symbols.Code, "Any public source", "GitHub, GitLab, Codeberg, F-Droid, IzzyOnDroid and pages with APK links. No accounts or keys.")
                Point(Symbols.Update, "Updates, pre-releases too", "Hextane checks in the background and tells you when something new is out.")
                Point(Symbols.InstallMobile, "You stay in control", "Android asks before every install, and downloads are checked against their published checksums.")
                Point(Symbols.SwapHoriz, "Coming from Obtainium?", "Bring your apps along: export them from Obtainium's Import/Export tab and import the file here. We'll walk you through it.", tertiary = true)
            }
            Spacer(Modifier.height(24.dp))
        }
        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onStart, shapes = ButtonDefaults.shapesFor(big), modifier = Modifier.fillMaxWidth().height(big)) {
                Text("Get started", style = ButtonDefaults.textStyleFor(big))
            }
            FilledTonalButton(onClick = onImportObtainium, shapes = ButtonDefaults.shapesFor(big), modifier = Modifier.fillMaxWidth().height(big)) {
                Icon(painterResource(Symbols.FileOpen), null, Modifier.size(ButtonDefaults.iconSizeFor(big)))
                Spacer(Modifier.width(8.dp))
                Text("Import from Obtainium", style = ButtonDefaults.textStyleFor(big))
            }
        }
    }
    }
}

@Composable
private fun Point(icon: Int, title: String, body: String, tertiary: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
        RoundIcon(icon, tertiary = tertiary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
