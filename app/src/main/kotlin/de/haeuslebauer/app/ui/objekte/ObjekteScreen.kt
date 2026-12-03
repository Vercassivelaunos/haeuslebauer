package de.haeuslebauer.app.ui.objekte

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
import de.haeuslebauer.app.ui.BetragFeld
import de.haeuslebauer.app.ui.ChipAuswahl
import de.haeuslebauer.app.ui.GanzzahlFeld
import de.haeuslebauer.app.ui.Hinweis
import de.haeuslebauer.app.ui.MenueAuswahl
import de.haeuslebauer.app.ui.SchalterZeile
import de.haeuslebauer.app.ui.TextFeld
import de.haeuslebauer.app.ui.ZahlFeld
import de.haeuslebauer.core.format.Zahlen
import de.haeuslebauer.core.modell.Energiestandard
import de.haeuslebauer.core.modell.Objekt
import de.haeuslebauer.core.modell.Objektart
import de.haeuslebauer.core.rechnen.Kosten
import java.util.UUID

@Composable
fun ObjekteScreen(vm: AppViewModel, bearbeiten: (String) -> Unit) {
    val daten by vm.daten.collectAsState()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Objekte", style = MaterialTheme.typography.headlineSmall)
            if (daten.objekte.isEmpty()) Hinweis("Noch kein Objekt angelegt. Ein Objekt kann auch ein grobes Szenario sein, z. B. „Reihenhaus um 500.000 €“.")
            daten.objekte.forEach { o ->
                val k = Kosten.berechne(o, vm.referenz)
                Card(Modifier.fillMaxWidth().clickable { bearbeiten(o.id) }) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(o.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (o.id == daten.aktivesObjekt?.id) Text("in Übersicht", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Hinweis(beschreibung(o))
                        Text("Gesamtkosten ${Zahlen.euro(k.summe)} (Nebenkosten ${Zahlen.euro(k.nebenkosten)})", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Box(Modifier.padding(bottom = 72.dp))
        }
        ExtendedFloatingActionButton(onClick = { bearbeiten("neu") }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) { Text("+ Objekt") }
    }
}

private fun beschreibung(o: Objekt): String = buildString {
    append(if (o.art == Objektart.NEUBAU) "Neubau" else "Bestand")
    append(" · ${Zahlen.euro(o.kaufpreis)} · ${o.wohnflaeche.toInt()} m²")
    if (o.art == Objektart.NEUBAU) o.energiestandard?.let { append(" · ${standardText(it)}") }
    else o.energieklasse?.let { append(" · Klasse $it") }
}

internal fun standardText(s: Energiestandard) = when (s) {
    Energiestandard.EH40_QNG -> "EH40 mit QNG-Siegel"
    Energiestandard.EH40 -> "EH40"
    Energiestandard.EH55 -> "EH55"
    Energiestandard.GEG -> "Gesetzlicher Standard (GEG)"
}

private val klassen = listOf("A+", "A", "B", "C", "D", "E", "F", "G", "H")

@Composable
fun ObjektEditor(vm: AppViewModel, id: String, fertig: () -> Unit) {
    val daten by vm.daten.collectAsState()
    val vorhanden = daten.objekte.firstOrNull { it.id == id }
    var o by remember {
        mutableStateOf(
            vorhanden ?: Objekt(
                id = UUID.randomUUID().toString(), name = "Neues Objekt", art = Objektart.BESTAND,
                kaufpreis = 500_000.0, wohnflaeche = 130.0, energieklasse = "E", energiestandard = Energiestandard.EH40,
            ),
        )
    }
    var loeschenFragen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (vorhanden == null) "Objekt anlegen" else "Objekt bearbeiten", style = MaterialTheme.typography.headlineSmall)
        Abschnitt("Grunddaten") {
            TextFeld("Bezeichnung", o.name, { o = o.copy(name = it) })
            ChipAuswahl(Objektart.entries, o.art, { if (it == Objektart.NEUBAU) "Neubau" else "Bestand" }) { o = o.copy(art = it) }
            BetragFeld("Kaufpreis", o.kaufpreis, { o = o.copy(kaufpreis = it) },
                hinweis = if (o.art == Objektart.NEUBAU) "Inklusive Grundstück und Baukosten" else null)
            ZahlFeld("Wohnfläche", o.wohnflaeche, { o = o.copy(wohnflaeche = it ?: 0.0) }, einheit = "m²")
            SchalterZeile("Mit Makler", o.makler, { o = o.copy(makler = it) }, hinweis = "Käuferanteil ${Zahlen.prozent(vm.referenz.kaufnebenkosten.makler)}")
        }
        if (o.art == Objektart.NEUBAU) {
            Abschnitt("Neubau") {
                BetragFeld("davon Grundstück", o.grundstueckspreis, { o = o.copy(grundstueckspreis = it) }, hinweis = "Bei KfW 300 nicht förderfähig")
                MenueAuswahl("Energiestandard", Energiestandard.entries, o.energiestandard ?: Energiestandard.GEG, ::standardText) { o = o.copy(energiestandard = it) }
                Hinweis("KfW 300 und 297 sowie L-Bank Z20 setzen EH40 voraus, Z15 mindestens EH55.")
            }
        } else {
            Abschnitt("Bestand") {
                MenueAuswahl("Energieeffizienzklasse laut Ausweis", klassen, o.energieklasse ?: "E", { it }) { o = o.copy(energieklasse = it) }
                Hinweis("KfW 308 „Jung kauft Alt“ gilt nur für Klasse F, G oder H und verlangt eine Sanierung.")
                GanzzahlFeld("Baujahr", o.baujahr ?: 0, { o = o.copy(baujahr = it.takeIf { j -> j > 0 }) }, hinweis = "Vor 1980: höhere Bewirtschaftungskosten in der Haushaltsrechnung")
                BetragFeld("Sanierungskosten", o.sanierungskosten, { o = o.copy(sanierungskosten = it) })
            }
        }
        val k = Kosten.berechne(o, vm.referenz)
        Abschnitt("Gesamtkosten") {
            Text("Grunderwerbsteuer ${Zahlen.euro(k.grunderwerbsteuer)} · Notar/Grundbuch ${Zahlen.euro(k.notarGrundbuch)} · Makler ${Zahlen.euro(k.makler)}", style = MaterialTheme.typography.bodySmall)
            Text("Summe ${Zahlen.euro(k.summe)}", style = MaterialTheme.typography.titleMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                vm.aendern { d ->
                    val liste = if (vorhanden == null) d.objekte + o else d.objekte.map { if (it.id == o.id) o else it }
                    d.copy(objekte = liste, aktivesObjektId = d.aktivesObjektId ?: o.id)
                }
                fertig()
            }, enabled = o.name.isNotBlank() && o.kaufpreis > 0 && o.wohnflaeche > 0) { Text("Speichern") }
            OutlinedButton(onClick = fertig) { Text("Abbrechen") }
            if (vorhanden != null) TextButton(onClick = { loeschenFragen = true }) { Text("Löschen", color = MaterialTheme.colorScheme.error) }
        }
    }
    if (loeschenFragen) {
        AlertDialog(
            onDismissRequest = { loeschenFragen = false },
            title = { Text("Objekt löschen?") },
            text = { Text("„${o.name}“ wird entfernt.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.aendern { d -> d.copy(objekte = d.objekte.filter { it.id != o.id }, aktivesObjektId = d.aktivesObjektId.takeIf { it != o.id }) }
                    loeschenFragen = false
                    fertig()
                }) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { loeschenFragen = false }) { Text("Abbrechen") } },
        )
    }
}
