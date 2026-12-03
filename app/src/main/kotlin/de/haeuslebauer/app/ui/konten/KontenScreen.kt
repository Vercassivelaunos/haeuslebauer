package de.haeuslebauer.app.ui.konten

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.haeuslebauer.app.daten.AppViewModel
import de.haeuslebauer.app.ui.Abschnitt
import de.haeuslebauer.app.ui.BearbeitenDialog
import de.haeuslebauer.app.ui.BetragFeld
import de.haeuslebauer.app.ui.ChipAuswahl
import de.haeuslebauer.app.ui.DatumFeld
import de.haeuslebauer.app.ui.Hinweis
import de.haeuslebauer.app.ui.ProzentFeld
import de.haeuslebauer.app.ui.TextFeld
import de.haeuslebauer.app.ui.ZahlFeld
import de.haeuslebauer.core.format.Zahlen
import de.haeuslebauer.core.modell.Konto
import de.haeuslebauer.core.modell.Kontostand
import de.haeuslebauer.core.modell.Kontotyp
import de.haeuslebauer.core.rechnen.Sparprognose
import java.time.LocalDate
import java.util.UUID

internal fun typText(t: Kontotyp) = when (t) {
    Kontotyp.TAGESGELD -> "Tagesgeld"
    Kontotyp.DEPOT -> "Depot"
    Kontotyp.BAUSPAR -> "Bausparen"
}

@Composable
fun KontenScreen(vm: AppViewModel, bearbeiten: (String) -> Unit) {
    val daten by vm.daten.collectAsState()
    val heute = LocalDate.now()
    val vermoegen = Sparprognose(daten.konten, vm.referenz, daten.annahmen, heute).am(heute)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Konten", style = MaterialTheme.typography.headlineSmall)
            if (daten.konten.isEmpty()) {
                Hinweis("Noch keine Konten. Stände werden von Hand eingetragen, wann immer es passt; dazwischen rechnet die App mit Sparrate und Rendite weiter.")
            } else {
                Abschnitt("Heute geschätzt") {
                    Text(Zahlen.euro(vermoegen.netto), style = MaterialTheme.typography.headlineSmall)
                    Hinweis("Brutto ${Zahlen.euro(vermoegen.brutto)}, abzüglich ${Zahlen.euro(vermoegen.steuerAufGewinne)} Steuer bei Verkauf der Depots")
                }
            }
            vermoegen.konten.forEach { kw ->
                val k = kw.konto
                val letzter = k.staende.maxByOrNull { it.datum }
                Card(Modifier.fillMaxWidth().clickable { bearbeiten(k.id) }) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(k.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(Zahlen.euro(kw.wert), style = MaterialTheme.typography.titleMedium)
                        }
                        Hinweis("${typText(k.typ)} · Sparrate ${Zahlen.euro(k.sparrateMonat)}/Monat · ${Zahlen.prozent(k.renditeJahr)} p. a.")
                        Hinweis(letzter?.let { "Letzter Stand ${Zahlen.euro(it.betrag)} am ${Zahlen.datum(it.datum)}" } ?: "Noch kein Stand eingetragen")
                    }
                }
            }
            Box(Modifier.padding(bottom = 72.dp))
        }
        ExtendedFloatingActionButton(onClick = { bearbeiten("neu") }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) { Text("+ Konto") }
    }
}

@Composable
fun KontoEditor(vm: AppViewModel, id: String, fertig: () -> Unit) {
    val daten by vm.daten.collectAsState()
    val vorhanden = daten.konten.firstOrNull { it.id == id }
    var k by remember { mutableStateOf(vorhanden ?: Konto(id = UUID.randomUUID().toString(), name = "", typ = Kontotyp.TAGESGELD, renditeJahr = 0.02)) }
    var standIndex by remember { mutableStateOf<Int?>(null) }
    var loeschenFragen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (vorhanden == null) "Konto anlegen" else "Konto bearbeiten", style = MaterialTheme.typography.headlineSmall)
        Abschnitt("Konto") {
            TextFeld("Bezeichnung", k.name, { k = k.copy(name = it) })
            ChipAuswahl(Kontotyp.entries, k.typ, ::typText) { k = k.copy(typ = it) }
            BetragFeld("Sparrate pro Monat", k.sparrateMonat, { k = k.copy(sparrateMonat = it) })
            ProzentFeld(if (k.typ == Kontotyp.DEPOT) "Erwartete Rendite p. a." else "Zins p. a.", k.renditeJahr, { k = k.copy(renditeJahr = it) },
                hinweis = if (k.typ == Kontotyp.DEPOT) "Langfristig vorsichtig ansetzen; Szenarien unter Annahmen" else null)
            if (k.typ == Kontotyp.DEPOT) {
                ProzentFeld("Anteil Aktienfonds", k.aktienfondsAnteil, { k = k.copy(aktienfondsAnteil = it.coerceIn(0.0, 1.0)) },
                    hinweis = "Für die Teilfreistellung von 30 % auf Gewinne")
            }
        }
        Abschnitt("Stände", untertitel = "Neuester zuerst. Tippen zum Ändern.") {
            k.staende.withIndex().sortedByDescending { it.value.datum }.forEach { (i, s) ->
                Text(
                    "${Zahlen.datum(s.datum)}: ${Zahlen.euro(s.betrag)}" + (s.einstandswert?.let { " (eingezahlt ${Zahlen.euro(it)})" } ?: ""),
                    modifier = Modifier.fillMaxWidth().clickable { standIndex = i }.padding(vertical = 4.dp),
                )
            }
            OutlinedButton(onClick = { standIndex = -1 }) { Text("+ Stand eintragen") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                vm.aendern { d -> d.copy(konten = if (vorhanden == null) d.konten + k else d.konten.map { if (it.id == k.id) k else it }) }
                fertig()
            }, enabled = k.name.isNotBlank()) { Text("Speichern") }
            OutlinedButton(onClick = fertig) { Text("Abbrechen") }
            if (vorhanden != null) TextButton(onClick = { loeschenFragen = true }) { Text("Löschen", color = MaterialTheme.colorScheme.error) }
        }
    }

    standIndex?.let { idx ->
        StandDialog(k, idx, { standIndex = null }) { neu -> k = neu; standIndex = null }
    }
    if (loeschenFragen) {
        AlertDialog(
            onDismissRequest = { loeschenFragen = false },
            title = { Text("Konto löschen?") },
            text = { Text("„${k.name}“ und alle eingetragenen Stände werden entfernt.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.aendern { d -> d.copy(konten = d.konten.filter { it.id != k.id }) }
                    loeschenFragen = false
                    fertig()
                }) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { loeschenFragen = false }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun StandDialog(k: Konto, index: Int, abbrechen: () -> Unit, speichern: (Konto) -> Unit) {
    val alt = k.staende.getOrNull(index)
    var datum by remember { mutableStateOf(alt?.datum ?: LocalDate.now()) }
    var betrag by remember { mutableStateOf(alt?.betrag ?: 0.0) }
    var einstand by remember { mutableStateOf(alt?.einstandswert) }
    BearbeitenDialog(
        titel = if (index < 0) "Stand eintragen" else "Stand ändern",
        onSpeichern = {
            val s = Kontostand(datum, betrag, if (k.typ == Kontotyp.DEPOT) einstand else null)
            speichern(k.copy(staende = (if (index < 0) k.staende + s else k.staende.mapIndexed { i, x -> if (i == index) s else x }).sortedBy { it.datum }))
        },
        onAbbrechen = abbrechen,
        onLoeschen = if (index >= 0) ({ speichern(k.copy(staende = k.staende.filterIndexed { i, _ -> i != index })) }) else null,
    ) {
        DatumFeld("Datum", datum, { datum = it })
        BetragFeld("Kontostand", betrag, { betrag = it })
        if (k.typ == Kontotyp.DEPOT) {
            ZahlFeld("Davon eingezahlt (Einstandswert)", einstand, { einstand = it }, leerErlaubt = true,
                hinweis = "Leer lassen, wenn unbekannt; dann wird kein Gewinn angenommen")
        }
    }
}
