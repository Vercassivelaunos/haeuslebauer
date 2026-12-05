package de.haeuslebauer.app.ui.finanzierung

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.haeuslebauer.app.daten.AppViewModel
import de.haeuslebauer.app.daten.Berechnung
import de.haeuslebauer.app.ui.Abschnitt
import de.haeuslebauer.app.ui.Hinweis
import de.haeuslebauer.app.ui.LinienDiagramm
import de.haeuslebauer.app.ui.LocalAmpel
import de.haeuslebauer.app.ui.Reihe
import de.haeuslebauer.app.ui.Zeile
import de.haeuslebauer.app.ui.ZurueckKnopf
import de.haeuslebauer.app.ui.programmText
import de.haeuslebauer.app.ui.reihenFarbe
import de.haeuslebauer.core.format.Zahlen
import de.haeuslebauer.core.modell.Annahmen
import de.haeuslebauer.core.rechnen.Darlehen
import de.haeuslebauer.core.rechnen.Tilgungsplan
import de.haeuslebauer.core.rechnen.Tragfaehigkeit
import de.haeuslebauer.core.rechnen.Variante

/** Detail einer Variante aus der Übersicht; [index] = Position in den Varianten, -1 = gewählte Variante. */
@Composable
fun FinanzierungScreen(vm: AppViewModel, index: Int, zurueck: () -> Unit) {
    val berechnung by vm.berechnung.collectAsState()
    val daten by vm.daten.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ZurueckKnopf(zurueck)
        val fertig = berechnung as? Berechnung.Fertig
        val punkt = fertig?.uebersicht?.punkt
        val v = punkt?.let { if (index < 0) it.variante else it.auswertung.varianten.getOrNull(index) }
        if (punkt == null || v == null) {
            Text("Keine Finanzierung zum Anzeigen.")
            return@Column
        }
        Text("Finanzierung im Detail", style = MaterialTheme.typography.headlineSmall)
        Hinweis("${fertig.uebersicht.objekt.name} · Kauf ${Zahlen.monat(punkt.kaufmonat)}")
        Ueberblick(v, punkt.auswertung.kosten.summe)
        v.finanzierung?.darlehen?.forEach { DarlehenKarte(it, daten.annahmen) }
        v.tragfaehigkeit?.let { TragfaehigkeitKarte(it, v) }
        v.finanzierung?.let { f -> PlanKarte(f.darlehen, daten.annahmen) }
    }
}

@Composable
private fun Ueberblick(v: Variante, gesamtkosten: Double) {
    Abschnitt(programmText(v)) {
        if (v.unterVorbehalt) Text("Unter Vorbehalt: Angaben für die Förderprüfung fehlen", color = LocalAmpel.current.knapp)
        Zeile("Gesamtkosten", Zahlen.euro(gesamtkosten))
        Zeile("Eigenkapital in der Finanzierung", Zahlen.euro(v.eigenkapital))
        if (v.ueberbrueckung > 0) Zeile("Rücklage bis zur Einkommensänderung", Zahlen.euro(v.ueberbrueckung))
        Zeile("Zielsparsumme", Zahlen.euro(v.benoetigt), fett = true)
        v.finanzierung?.let { f ->
            Zeile("Darlehen gesamt", Zahlen.euro(f.darlehenssumme))
            Zeile("Beleihungsauslauf", Zahlen.prozent(f.beleihung, 0))
            Zeile("Rate zu Beginn", Zahlen.euro(f.anfangsrate))
            Zeile("Höchste Rate in der Zinsbindung", Zahlen.euro(f.hoechsteRate))
            f.hinweise.forEach { Hinweis(it) }
        }
        Zeile("Zinsen erste 10 Jahre", Zahlen.euro(v.zinskosten))
    }
}

@Composable
private fun DarlehenKarte(d: Darlehen, a: Annahmen) {
    Abschnitt(d.name) {
        Zeile("Betrag", Zahlen.euro(d.betrag), fett = true)
        Zeile("Sollzins / effektiv", "${Zahlen.prozent(d.sollzins)} / ${Zahlen.prozent(d.effektivzins)}")
        Zeile("Zinsbindung", "${d.bindungMonate / 12} Jahre")
        if (d.tilgungsfreiMonate > 0) {
            Zeile("Tilgungsfrei", "${d.tilgungsfreiMonate / 12} Jahre")
            Zeile("Rate tilgungsfrei", Zahlen.euro(d.rateTilgungsfrei))
        }
        Zeile("Rate", Zahlen.euro(d.annuitaet))
        Zeile("Laufzeit bis zur Volltilgung", "%.1f Jahre".format(java.util.Locale.GERMANY, d.laufzeitMonate / 12.0))
        val zinsenBindung = d.simuliere(d.bindungMonate, a.anschlusszins).sumOf { it.zins }
        Zeile("Zinsen in der Zinsbindung", Zahlen.euro(zinsenBindung))
        val rest = d.restschuldEndeBindung
        Zeile("Restschuld nach Zinsbindung", Zahlen.euro(rest))
        if (rest > 1) {
            Zeile("Anschlussrate bei ${Zahlen.prozent(a.anschlusszins)}", Zahlen.euro(d.anschlussRate(a.anschlusszins)))
        }
    }
}

@Composable
private fun TragfaehigkeitKarte(t: Tragfaehigkeit, v: Variante) {
    var auswahl by remember(t) { mutableStateOf<Int?>(t.verlauf.indexOf(t.schlechtesterMonat).takeIf { it >= 0 }) }
    val ampel = LocalAmpel.current
    Abschnitt("Tragfähigkeit", untertitel = "Tragbare Rate laut Haushaltsrechnung der Bank gegen die Kreditrate, Monat für Monat.") {
        val monate = t.verlauf.map { it.monat }
        LinienDiagramm(
            monate,
            listOf(
                Reihe("Tragbare Rate", reihenFarbe(0), t.verlauf.map { it.tragbar }),
                Reihe("Kreditrate", reihenFarbe(1), t.verlauf.map { it.rate }),
            ),
            auswahl, { auswahl = it },
        )
        auswahl?.let { i ->
            val m = t.verlauf[i]
            Text(Zahlen.monat(m.monat), fontWeight = FontWeight.Medium)
            Zeile("Tragbare Rate", Zahlen.euro(m.tragbar))
            Zeile("Kreditrate", Zahlen.euro(m.rate))
            Zeile(if (m.differenz >= 0) "Spielraum" else "Unterdeckung", Zahlen.euro(kotlin.math.abs(m.differenz)), farbe = if (m.differenz >= 0) ampel.gut else ampel.schlecht)
        }
        HorizontalDivider()
        if (t.ueberbrueckungsbedarf > 0) Hinweis("Unterdeckungen bis zur Einkommensänderung: zusammen ${Zahlen.euro(t.ueberbrueckungsbedarf)}, als Rücklage eingeplant (${Zahlen.euro(v.ueberbrueckung)}).")
        t.anschlussDifferenz?.let {
            Hinweis(if (it >= 0) "Nach der Zinsbindung der Bank bleibt beim angenommenen Anschlusszins ein Spielraum von ${Zahlen.euro(it)} pro Monat."
            else "Nach der Zinsbindung der Bank wäre die Rate beim angenommenen Anschlusszins um ${Zahlen.euro(-it)} pro Monat zu hoch.")
        }
    }
}

@Composable
private fun PlanKarte(darlehen: List<Darlehen>, a: Annahmen) {
    val plan = Tilgungsplan.jahre(darlehen, a.anschlusszins)
    if (plan.isEmpty()) return
    Abschnitt("Tilgungsplan", untertitel = "Alle Darlehen zusammen, je Jahr nach dem Kauf. Nach Ende einer Zinsbindung gilt der Anschlusszins von ${Zahlen.prozent(a.anschlusszins)}.") {
        Row(Modifier.fillMaxWidth()) {
            listOf("Jahr", "Rate/Mon.", "Zinsen", "Tilgung", "Restschuld").forEachIndexed { i, s ->
                Text(s, Modifier.weight(if (i == 0) 0.6f else 1f), style = MaterialTheme.typography.labelSmall, textAlign = if (i == 0) TextAlign.Start else TextAlign.End)
            }
        }
        HorizontalDivider()
        plan.forEach { j ->
            Row(Modifier.fillMaxWidth()) {
                listOf(j.jahr.toString(), Zahlen.euro(j.rateMonat), Zahlen.euro(j.zinsen), Zahlen.euro(j.tilgung), Zahlen.euro(j.restschuld)).forEachIndexed { i, s ->
                    Text(s, Modifier.weight(if (i == 0) 0.6f else 1f), style = MaterialTheme.typography.bodySmall, textAlign = if (i == 0) TextAlign.Start else TextAlign.End)
                }
            }
            if (j.bindungsende.isNotEmpty()) Hinweis("   Ende Zinsbindung: ${j.bindungsende.joinToString()}")
        }
        Zeile("Zinsen gesamt", Zahlen.euro(plan.sumOf { it.zinsen }), fett = true)
    }
}
