package de.haeuslebauer.app.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import de.haeuslebauer.core.rechnen.Variante

/** Beschriftung einer Variante: Programme und gegebenenfalls Rangfolge. */
fun programmText(v: Variante) =
    (if (v.programme.isEmpty()) "Ohne Förderung" else v.programme.joinToString(" + ") { it.anzeige }) +
        (v.rang?.let { " · ${it.anzeige}" } ?: "")

/** Zeile „Bezeichnung … Wert“. */
@Composable
fun Zeile(text: String, wert: String, fett: Boolean = false, farbe: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth()) {
        Text(text, Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium)
        Text(wert, fontWeight = if (fett) FontWeight.Bold else FontWeight.Normal, color = farbe, softWrap = false)
    }
}

@Composable
fun ZurueckKnopf(zurueck: () -> Unit) {
    TextButton(onClick = zurueck) { Text("‹ Zurück") }
}
