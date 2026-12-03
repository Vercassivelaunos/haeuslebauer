package de.haeuslebauer.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Hell = lightColorScheme(
    primary = Color(0xFF2E5E4E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB4EFD7),
    onPrimaryContainer = Color(0xFF002117),
    secondary = Color(0xFF4C6358),
    background = Color(0xFFF8FAF6),
    surface = Color(0xFFF8FAF6),
)

private val Dunkel = darkColorScheme(
    primary = Color(0xFF98D3BC),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF14503F),
    onPrimaryContainer = Color(0xFFB4EFD7),
    secondary = Color(0xFFB3CCBF),
)

/** Ampelfarben für Status, unabhängig vom dynamischen Farbschema, damit die Bedeutung stabil bleibt. */
@Immutable
data class Ampel(val gut: Color, val knapp: Color, val schlecht: Color, val neutral: Color)

val LocalAmpel = staticCompositionLocalOf { Ampel(Color(0xFF1B7F4B), Color(0xFFB26A00), Color(0xFFB3261E), Color(0xFF5F6368)) }

@Composable
fun HaeuslebauerTheme(content: @Composable () -> Unit) {
    val dunkel = isSystemInDarkTheme()
    val schema = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dunkel) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
        dunkel -> Dunkel
        else -> Hell
    }
    MaterialTheme(colorScheme = schema, content = content)
}
