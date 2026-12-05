package de.haeuslebauer.app.ui.zeitstrahl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.haeuslebauer.app.daten.AppViewModel
import de.haeuslebauer.app.daten.ZeitstrahlDaten
import de.haeuslebauer.app.daten.ZeitstrahlZustand
import de.haeuslebauer.app.ui.Abschnitt
import de.haeuslebauer.app.ui.Hinweis
import de.haeuslebauer.app.ui.LinienDiagramm
import de.haeuslebauer.app.ui.LocalAmpel
import de.haeuslebauer.app.ui.Markierung
import de.haeuslebauer.app.ui.Reihe
import de.haeuslebauer.app.ui.ZurueckKnopf
import de.haeuslebauer.app.ui.programmText
import de.haeuslebauer.app.ui.reihenFarbe
import de.haeuslebauer.core.format.Zahlen
import de.haeuslebauer.core.rechnen.Machbarkeit

@Composable
fun ZeitstrahlScreen(vm: AppViewModel, zurueck: () -> Unit) {
    val daten by vm.daten.collectAsState()
    val zustand by vm.zeitstrahl.collectAsState()
    val gewaehlt = daten.zeitstrahlAuswahl.map { it.id }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ZurueckKnopf(zurueck)
        Text("Zeitstrahl", style = MaterialTheme.typography.headlineSmall)
        Hinweis("Wann reicht das Ersparte? Für jeden Monat: voraussichtlich verfügbar (nach Steuern) und Zielsparsumme der dann gewählten Finanzierung.")
        if (daten.objekte.size > 1) {
            Text("Objekte (bis zu drei gemeinsam)", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                daten.objekte.forEach { o ->
                    val an = o.id in gewaehlt
                    FilterChip(
                        selected = an,
                        onClick = {
                            vm.aendern { d ->
                                val alt = d.zeitstrahlAuswahl.map { it.id }
                                val neu = if (an) alt - o.id else (alt + o.id).takeLast(3)
                                d.copy(zeitstrahlObjekte = neu.ifEmpty { alt })
                            }
                        },
                        label = { Text(o.name) },
                    )
                }
            }
        }
        when (val z = zustand) {
            ZeitstrahlZustand.Laeuft -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Hinweis("Rechnet die nächsten Jahre Monat für Monat durch …")
                }
            }
            ZeitstrahlZustand.Fehlende -> Hinweis("Zuerst Haushalt und mindestens ein Objekt erfassen.")
            is ZeitstrahlZustand.Fehler -> Text(z.meldung, color = MaterialTheme.colorScheme.error)
            is ZeitstrahlZustand.Fertig -> Inhalt(vm, z.daten)
        }
    }
}

@Composable
private fun Inhalt(vm: AppViewModel, z: ZeitstrahlDaten) {
    var auswahl by remember(z) { mutableStateOf<Int?>(z.verlaeufe.firstOrNull()?.fruehester?.let { f -> z.monate.indexOf(f.kaufmonat) }) }
    val mehrere = z.verlaeufe.size > 1

    val reihen = buildList {
        add(Reihe("Verfügbar", reihenFarbe(0), z.verlaeufe.first().punkte.map { it.vermoegen.netto }))
        z.verlaeufe.forEachIndexed { i, v ->
            add(Reihe(if (mehrere) "Mindestens nötig: ${v.objekt.name}" else "Mindestens nötig", reihenFarbe(i + 1), v.punkte.map { it.mindestens }, gestrichelt = true))
        }
    }
    val markierungen = z.verlaeufe.mapIndexedNotNull { i, v ->
        v.fruehester?.let { f -> f.mindestens?.let { Markierung(z.monate.indexOf(f.kaufmonat), it, reihenFarbe(i + 1)) } }
    }

    Abschnitt("Erspartes und Zielsparsumme") {
        LinienDiagramm(z.monate, reihen, auswahl, { auswahl = it }, markierungen = markierungen)
        Hinweis("„Mindestens nötig“ ist die kleinste Zielsparsumme aller Finanzierungsvarianten des Monats. Liegt das Ersparte darüber, wählt die App unter den bezahlbaren Varianten die günstigste; deren Zielsparsumme kann höher sein. Tippen oder wischen wählt einen Monat, Punkte markieren den frühesten Kauf.")
    }

    Abschnitt("Frühester Kauf") {
        z.verlaeufe.forEach { v ->
            val f = v.fruehester
            Text(
                (if (mehrere) "${v.objekt.name}: " else "") + (f?.let { Zahlen.monat(it.kaufmonat) } ?: "nicht in den nächsten ${z.monate.size / 12} Jahren"),
                fontWeight = FontWeight.Medium,
            )
            f?.variante?.let { Hinweis("${programmText(it)} · Zielsparsumme ${Zahlen.euro(it.benoetigt)}") }
        }
    }

    auswahl?.let { i -> MonatsKarte(vm, z, i) }

    if (!mehrere) Wartekosten(z) else Hinweis("Den Vergleich „Kosten des Wartens“ zeigt der Zeitstrahl mit einem einzelnen Objekt.")
    Tabelle(z)
}

@Composable
private fun MonatsKarte(vm: AppViewModel, z: ZeitstrahlDaten, i: Int) {
    val ampel = LocalAmpel.current
    val monat = z.monate[i]
    Abschnitt(Zahlen.monat(monat)) {
        de.haeuslebauer.app.ui.Zeile("Verfügbar (nach Steuern)", Zahlen.euro(z.verlaeufe.first().punkte[i].vermoegen.netto))
        z.verlaeufe.forEach { v ->
            val p = v.punkte[i]
            val farbe = when (p.status) {
                Machbarkeit.MACHBAR -> ampel.gut
                Machbarkeit.KNAPP -> ampel.knapp
                else -> ampel.schlecht
            }
            HorizontalDivider()
            Text(v.objekt.name, fontWeight = FontWeight.Medium)
            val b = p.benoetigt
            if (b == null) {
                Text("Keine Finanzierung möglich", color = farbe)
            } else {
                p.mindestens?.let { de.haeuslebauer.app.ui.Zeile("Mindestens nötig", Zahlen.euro(it)) }
                de.haeuslebauer.app.ui.Zeile("Zielsparsumme gewählte Variante", Zahlen.euro(b))
                de.haeuslebauer.app.ui.Zeile(if (p.differenz!! >= 0) "Puffer" else "Fehlt", Zahlen.euro(kotlin.math.abs(p.differenz!!)), farbe = farbe)
                p.variante?.let { va ->
                    Hinweis(programmText(va))
                    va.finanzierung?.let { f -> Hinweis("Rate ${Zahlen.euro(f.hoechsteRate)} · Zinsen 10 J. ${Zahlen.euro(va.zinskosten)}") }
                }
            }
        }
        OutlinedButton(onClick = {
            vm.aendern { d -> d.copy(zielKaufmonat = monat, aktivesObjektId = z.verlaeufe.first().objekt.id) }
        }) { Text("Als Kaufmonat in der Übersicht verwenden") }
    }
}

/** Miete bis zum Kauf gegen Zinsen der ersten Jahre: Was kostet es, später zu kaufen? */
@Composable
private fun Wartekosten(z: ZeitstrahlDaten) {
    val v = z.verlaeufe.first()
    val f = v.fruehester
    Abschnitt("Kosten des Wartens", untertitel = "Kaltmiete bis zum Kauf plus Zinsen der ersten 10 Jahre nach dem Kauf, je Kaufmonat.") {
        if (z.mieteMonat <= 0) {
            Hinweis("Ohne Angabe der Miete unter Haushalt fehlt die Hälfte des Vergleichs.")
        }
        if (f == null) {
            Hinweis("Kein machbarer Kaufmonat im Zeitraum.")
            return@Abschnitt
        }
        val start = z.monate.indexOf(f.kaufmonat)
        val basis = z.mieteBis[start] + (f.variante?.zinskosten ?: 0.0)
        Kopf(listOf("Kauf", "Miete bis", "Zinsen 10 J.", "Summe", "zum frühesten"))
        (start until z.monate.size step 6).take(8).forEach { i ->
            val p = v.punkte[i]
            val zins = p.variante?.zinskosten ?: return@forEach
            val summe = z.mieteBis[i] + zins
            ZeileN(listOf(Zahlen.monatKurz(z.monate[i]), Zahlen.euro(z.mieteBis[i]), Zahlen.euro(zins), Zahlen.euro(summe), (if (summe >= basis) "+" else "−") + Zahlen.euro(kotlin.math.abs(summe - basis))))
        }
        Hinweis("Grobe Näherung: Nebenkosten, Tilgung und die Preisentwicklung (Annahme unter „Annahmen“) stecken nur über Zielsparsumme und Zinsen drin.")
    }
}

@Composable
private fun Tabelle(z: ZeitstrahlDaten) {
    val mehrere = z.verlaeufe.size > 1
    Abschnitt("Tabelle", untertitel = "Alle 6 Monate; ✓ = Ersparnis reicht") {
        Kopf(listOf("Monat", "Verfügbar") + z.verlaeufe.map { if (mehrere) it.objekt.name else "Mindestens nötig" })
        z.monate.indices.filter { it % 6 == 0 }.forEach { i ->
            ZeileN(listOf(Zahlen.monatKurz(z.monate[i]), Zahlen.euro(z.verlaeufe.first().punkte[i].vermoegen.netto)) +
                z.verlaeufe.map { v -> v.punkte[i].mindestens?.let { Zahlen.euro(it) + if (v.punkte[i].status == Machbarkeit.MACHBAR) " ✓" else "" } ?: "–" })
        }
    }
}

@Composable
private fun Kopf(spalten: List<String>) {
    Row(Modifier.fillMaxWidth()) {
        spalten.forEachIndexed { i, s ->
            Text(s, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = if (i == 0) TextAlign.Start else TextAlign.End)
        }
    }
    HorizontalDivider()
}

@Composable
private fun ZeileN(spalten: List<String>) {
    Row(Modifier.fillMaxWidth()) {
        spalten.forEachIndexed { i, s ->
            Text(s, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, textAlign = if (i == 0) TextAlign.Start else TextAlign.End)
        }
    }
}
