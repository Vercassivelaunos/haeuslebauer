package de.haeuslebauer.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.haeuslebauer.core.format.Zahlen
import java.time.LocalDate
import java.time.YearMonth

/**
 * Zahlenfeld: Der Text bleibt während der Eingabe unverändert; gültige Werte werden sofort gemeldet.
 * [faktor] rechnet zwischen Anzeige und Wert um (z. B. 100 für Prozent).
 */
@Composable
fun ZahlFeld(
    label: String,
    wert: Double?,
    onWert: (Double?) -> Unit,
    modifier: Modifier = Modifier,
    einheit: String = "€",
    faktor: Double = 1.0,
    hinweis: String? = null,
    leerErlaubt: Boolean = false,
) {
    var text by remember { mutableStateOf(wert?.let { Zahlen.eingabe(it * faktor) } ?: "") }
    val gelesen = Zahlen.lies(text)
    val fehler = text.isNotBlank() && gelesen == null || text.isBlank() && !leerErlaubt
    OutlinedTextField(
        value = text,
        onValueChange = { neu ->
            text = neu
            val z = Zahlen.lies(neu)
            if (z != null) onWert(z / faktor) else if (neu.isBlank() && leerErlaubt) onWert(null)
        },
        label = { Text(label) },
        suffix = { Text(einheit) },
        isError = fehler,
        supportingText = hinweis?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun BetragFeld(label: String, wert: Double, onWert: (Double) -> Unit, modifier: Modifier = Modifier, hinweis: String? = null) =
    ZahlFeld(label, wert, { onWert(it ?: 0.0) }, modifier, "€", 1.0, hinweis)

@Composable
fun ProzentFeld(label: String, anteil: Double, onAnteil: (Double) -> Unit, modifier: Modifier = Modifier, hinweis: String? = null) =
    ZahlFeld(label, anteil, { onAnteil(it ?: 0.0) }, modifier, "%", 100.0, hinweis)

@Composable
fun GanzzahlFeld(label: String, wert: Int, onWert: (Int) -> Unit, modifier: Modifier = Modifier, einheit: String = "", hinweis: String? = null) =
    ZahlFeld(label, wert.toDouble(), { onWert(it?.toInt() ?: 0) }, modifier, einheit, 1.0, hinweis)

@Composable
fun TextFeld(label: String, wert: String, onWert: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(value = wert, onValueChange = onWert, label = { Text(label) }, singleLine = true, modifier = modifier.fillMaxWidth())
}

@Composable
fun MonatFeld(label: String, wert: YearMonth?, onWert: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf(wert?.let { Zahlen.monatKurz(it) } ?: "") }
    val gelesen = Zahlen.liesMonat(text)
    OutlinedTextField(
        value = text,
        onValueChange = { neu -> text = neu; Zahlen.liesMonat(neu)?.let(onWert) },
        label = { Text(label) },
        placeholder = { Text("MM.JJJJ") },
        isError = gelesen == null,
        supportingText = { Text(gelesen?.let { Zahlen.monat(it) } ?: "Format MM.JJJJ") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun DatumFeld(label: String, wert: LocalDate?, onWert: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf(wert?.let { Zahlen.datum(it) } ?: "") }
    val gelesen = Zahlen.liesDatum(text)
    OutlinedTextField(
        value = text,
        onValueChange = { neu -> text = neu; Zahlen.liesDatum(neu)?.let(onWert) },
        label = { Text(label) },
        placeholder = { Text("TT.MM.JJJJ") },
        isError = gelesen == null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun SchalterZeile(text: String, an: Boolean, onAendern: (Boolean) -> Unit, hinweis: String? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            if (hinweis != null) Text(hinweis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = an, onCheckedChange = onAendern)
    }
}

/** Auswahl aus wenigen Werten als Chips. */
@Composable
fun <T> ChipAuswahl(optionen: List<T>, gewaehlt: T, beschriftung: (T) -> String, onWahl: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        optionen.forEach { o -> FilterChip(selected = o == gewaehlt, onClick = { onWahl(o) }, label = { Text(beschriftung(o)) }) }
    }
}

/** Auswahl aus einer längeren Liste als Menü. */
@Composable
fun <T> MenueAuswahl(label: String, optionen: List<T>, gewaehlt: T, beschriftung: (T) -> String, onWahl: (T) -> Unit) {
    var offen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = { offen = true }, modifier = Modifier.fillMaxWidth()) { Text(beschriftung(gewaehlt)) }
        DropdownMenu(expanded = offen, onDismissRequest = { offen = false }) {
            optionen.forEach { o -> DropdownMenuItem(text = { Text(beschriftung(o)) }, onClick = { onWahl(o); offen = false }) }
        }
    }
}

@Composable
fun Abschnitt(titel: String, modifier: Modifier = Modifier, untertitel: String? = null, inhalt: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titel, style = MaterialTheme.typography.titleMedium)
            if (untertitel != null) Text(untertitel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            inhalt()
        }
    }
}

@Composable
fun Hinweis(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Dialog zum Bearbeiten mit Speichern/Abbrechen und optional Löschen. */
@Composable
fun BearbeitenDialog(
    titel: String,
    onSpeichern: () -> Unit,
    onAbbrechen: () -> Unit,
    speichernAktiv: Boolean = true,
    onLoeschen: (() -> Unit)? = null,
    inhalt: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(titel) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), content = inhalt)
        },
        confirmButton = { TextButton(onClick = onSpeichern, enabled = speichernAktiv) { Text("Speichern") } },
        dismissButton = {
            Row {
                if (onLoeschen != null) TextButton(onClick = onLoeschen) { Text("Löschen", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onAbbrechen) { Text("Abbrechen") }
            }
        },
    )
}
