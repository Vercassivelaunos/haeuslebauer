package de.haeuslebauer.app.ui.uebersicht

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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.haeuslebauer.app.daten.AppViewModel
import de.haeuslebauer.app.daten.Berechnung
import de.haeuslebauer.app.daten.Uebersicht
import de.haeuslebauer.app.ui.Abschnitt
import de.haeuslebauer.app.ui.BearbeitenDialog
import de.haeuslebauer.app.ui.ChipAuswahl
import de.haeuslebauer.app.ui.Hinweis
import de.haeuslebauer.app.ui.LocalAmpel
import de.haeuslebauer.app.ui.MonatFeld
import de.haeuslebauer.app.ui.Zeile
import de.haeuslebauer.app.ui.programmText
import de.haeuslebauer.core.format.Zahlen
import de.haeuslebauer.core.modell.Optimierung
import de.haeuslebauer.core.modell.AppDaten
import de.haeuslebauer.core.rechnen.Einkommen
import de.haeuslebauer.core.rechnen.Foerderergebnis
import de.haeuslebauer.core.rechnen.Haushaltsrechnung
import de.haeuslebauer.core.rechnen.Machbarkeit
import de.haeuslebauer.core.rechnen.Pruefstatus
import de.haeuslebauer.core.rechnen.Variante
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun UebersichtScreen(
    vm: AppViewModel, zuHaushalt: () -> Unit, zuObjekte: () -> Unit, zuKonten: () -> Unit,
    zuZeitstrahl: () -> Unit, zuFinanzierung: (Int) -> Unit,
) {
    val daten by vm.daten.collectAsState()
    val berechnung by vm.berechnung.collectAsState()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Übersicht", style = MaterialTheme.typography.headlineSmall)
        when (val b = berechnung) {
            is Berechnung.Laeuft -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is Berechnung.Fehlende -> Willkommen(daten.eingerichtet, daten.objekte.isNotEmpty(), daten.konten.isNotEmpty(), zuHaushalt, zuObjekte, zuKonten)
            is Berechnung.Fehler -> Abschnitt("Berechnung fehlgeschlagen") { Text(b.meldung, color = MaterialTheme.colorScheme.error) }
            is Berechnung.Fertig -> {
                if (daten.objekte.size > 1) {
                    ChipAuswahl(daten.objekte, b.uebersicht.objekt, { it.name }) { o -> vm.aendern { it.copy(aktivesObjektId = o.id) } }
                }
                NettoFehlt(daten, zuHaushalt)
                Ergebnis(vm, b.uebersicht, daten.annahmen.optimierung, zuZeitstrahl, zuFinanzierung)
                HaushaltsrechnungKarte(vm, daten, b.uebersicht)
                if (daten.konten.isEmpty()) {
                    Abschnitt("Noch keine Konten erfasst") {
                        Hinweis("Ohne Kontostände rechnet die App mit 0 € Ersparnis.")
                        OutlinedButton(onClick = zuKonten) { Text("Konten erfassen") }
                    }
                }
            }
        }
        ReferenzStand(vm)
    }
}

@Composable
private fun Willkommen(haushalt: Boolean, objekt: Boolean, konten: Boolean, zuHaushalt: () -> Unit, zuObjekte: () -> Unit, zuKonten: () -> Unit) {
    Abschnitt("Willkommen", untertitel = "Drei Schritte, dann berechnet die App eure Zielsparsumme und den frühesten möglichen Kaufmonat.") {
        Schritt(1, "Haushalt erfassen: Einkommen, Kinder, Steuerbescheide", haushalt, zuHaushalt)
        Schritt(2, "Objekt anlegen: Kaufpreis, Neubau oder Bestand", objekt, zuObjekte)
        Schritt(3, "Konten erfassen: Stände und Sparraten", konten, zuKonten)
    }
}

@Composable
private fun Schritt(nr: Int, text: String, erledigt: Boolean, los: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(if (erledigt) "✓" else "$nr.", Modifier.padding(end = 12.dp), fontWeight = FontWeight.Bold)
        Text(text, Modifier.weight(1f))
        if (!erledigt) TextButton(onClick = los) { Text("Los") }
    }
}

@Composable
private fun Ergebnis(vm: AppViewModel, u: Uebersicht, optimierung: Optimierung, zuZeitstrahl: () -> Unit, zuFinanzierung: (Int) -> Unit) {
    val ampel = LocalAmpel.current
    val p = u.punkt
    var monatDialog by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Kaufmonat", style = MaterialTheme.typography.labelMedium)
            Text(Zahlen.monat(p.kaufmonat), style = MaterialTheme.typography.titleLarge)
            Hinweis(if (u.kaufmonatGewaehlt) "selbst gewählt" else if (u.fruehester != null) "frühester machbarer Monat" else "kein machbarer Monat gefunden, Beispielmonat")
        }
        OutlinedButton(onClick = { monatDialog = true }) { Text("Ändern") }
    }
    if (monatDialog) {
        var neu by remember { mutableStateOf(p.kaufmonat) }
        BearbeitenDialog(
            titel = "Kaufmonat",
            onSpeichern = { vm.aendern { it.copy(zielKaufmonat = neu) }; monatDialog = false },
            onAbbrechen = { monatDialog = false },
        ) {
            MonatFeld("Kaufmonat", neu, { neu = it })
            TextButton(onClick = { vm.aendern { it.copy(zielKaufmonat = null) }; monatDialog = false }) { Text("Frühesten machbaren Monat verwenden") }
        }
    }

    val farbe = when (p.status) {
        Machbarkeit.MACHBAR -> ampel.gut
        Machbarkeit.KNAPP -> ampel.knapp
        Machbarkeit.NICHT_MACHBAR, Machbarkeit.UNMOEGLICH -> ampel.schlecht
    }
    Abschnitt(u.objekt.name) {
        Text(
            when (p.status) {
                Machbarkeit.MACHBAR -> "Machbar"
                Machbarkeit.KNAPP -> "Knapp"
                Machbarkeit.NICHT_MACHBAR -> "Noch nicht machbar"
                Machbarkeit.UNMOEGLICH -> "Keine Finanzierung möglich"
            },
            color = farbe, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        )
        val benoetigt = p.benoetigt
        if (benoetigt != null) {
            Zeile("Zielsparsumme", Zahlen.euro(benoetigt), fett = true)
            Zeile("Voraussichtlich verfügbar (nach Steuern)", Zahlen.euro(p.vermoegen.netto))
            p.differenz?.let { Zeile(if (it >= 0) "Puffer" else "Fehlt noch", Zahlen.euro(kotlin.math.abs(it)), farbe = farbe) }
            val heute = u.vermoegenHeute.netto
            Zeile("Heute vorhanden (nach Steuern)", Zahlen.euro(heute))
            LinearProgressIndicator(progress = { (heute / benoetigt).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        } else {
            Hinweis("Mit keiner Förderkombination ist das Objekt zu diesem Zeitpunkt finanzierbar. Gründe stehen unten bei den Varianten.")
        }
    }

    Abschnitt("Frühester machbarer Kauf") {
        val f = u.fruehester
        if (f != null) {
            Text(Zahlen.monat(f.kaufmonat), style = MaterialTheme.typography.titleLarge)
            f.benoetigt?.let { Hinweis("Zielsparsumme dann ${Zahlen.euro(it)}") }
        } else {
            Text("In den nächsten ${u.suchzeitraumMonate / 12} Jahren nicht machbar")
        }
        OutlinedButton(onClick = zuZeitstrahl) { Text("Zeitstrahl ansehen") }
    }

    p.variante?.let {
        VarianteKarte(it, titel = "Gewählte Finanzierung", untertitel = if (optimierung == Optimierung.MIN_ZINSKOSTEN) "Von den bezahlbaren Varianten die mit den geringsten Zinskosten" else "Variante mit dem geringsten Eigenkapital") {
            if (it.finanzierung?.darlehen?.isNotEmpty() == true) OutlinedButton(onClick = { zuFinanzierung(-1) }) { Text("Finanzierung im Detail") }
        }
    }

    val andere = p.auswertung.varianten.filter { it != p.variante }
    if (andere.isNotEmpty()) {
        Abschnitt("Weitere Varianten") {
            andere.sortedWith(compareBy({ !it.machbar }, { it.zinskosten })).forEachIndexed { i, v ->
                if (i > 0) HorizontalDivider()
                VarianteKurz(v) { zuFinanzierung(p.auswertung.varianten.indexOf(v)) }
            }
        }
    }

    Abschnitt("Förderprüfung", untertitel = "Für einen Kauf im ${Zahlen.monat(p.kaufmonat)}; der Antrag muss vor dem Kaufvertrag gestellt sein.") {
        p.auswertung.foerderung.values.forEachIndexed { i, f ->
            if (i > 0) HorizontalDivider()
            FoerderZeile(f)
        }
    }
}

@Composable
private fun VarianteKarte(v: Variante, titel: String, untertitel: String, extra: @Composable () -> Unit = {}) {
    Abschnitt(titel, untertitel = untertitel) {
        Text(programmText(v), fontWeight = FontWeight.Bold)
        if (v.unterVorbehalt) Text("Unter Vorbehalt: Angaben für die Förderprüfung fehlen", color = LocalAmpel.current.knapp)
        Zeile("Eigenkapital in der Finanzierung", Zahlen.euro(v.eigenkapital))
        if (v.ueberbrueckung > 0) Zeile("Rücklage bis zur Einkommensänderung", Zahlen.euro(v.ueberbrueckung))
        Zeile("Zinskosten erste 10 Jahre", Zahlen.euro(v.zinskosten))
        v.finanzierung?.let { f ->
            Zeile("Höchste Monatsrate (Zinsbindung)", Zahlen.euro(f.hoechsteRate))
            Zeile("Beleihungsauslauf", Zahlen.prozent(f.beleihung, 0))
            HorizontalDivider()
            f.darlehen.forEach { d ->
                Zeile(d.name, Zahlen.euro(d.betrag))
                Hinweis("${Zahlen.prozent(d.sollzins)} Sollzins, ${d.bindungMonate / 12} J. Bindung" +
                    (if (d.tilgungsfreiMonate > 0) ", ${d.tilgungsfreiMonate / 12} J. tilgungsfrei" else "") +
                    ", Rate ${Zahlen.euro(d.hoechsteRateInBindung)}")
            }
            f.hinweise.forEach { Hinweis(it) }
        }
        v.tragfaehigkeit?.anschlussDifferenz?.let {
            if (it < 0) Text("Nach Ende der Zinsbindung wäre die Rate beim angenommenen Anschlusszins um ${Zahlen.euro(-it)} pro Monat zu hoch.", color = LocalAmpel.current.knapp)
        }
        v.gruende.forEach { Hinweis(it) }
        if (v.finanzierung?.darlehen?.isEmpty() == true) {
            Text("Kein Kredit tragbar: Die App findet keinen Darlehensbetrag, den die Haushaltsrechnung trägt. Der Kauf ginge nur komplett aus Eigenkapital.",
                color = LocalAmpel.current.schlecht)
        }
        Engpass(v)
        extra()
    }
}

@Composable
private fun Engpass(v: Variante) {
    if (v.engpass.isEmpty()) return
    Text("Warum nicht weniger Eigenkapital?", style = MaterialTheme.typography.labelLarge)
    v.engpass.forEach { Hinweis("• $it") }
}

/** Warnung, wenn eine Einkommensphase Brutto, aber kein Netto hat – dann ist keine Kreditrate tragbar. */
@Composable
private fun NettoFehlt(daten: AppDaten, zuHaushalt: () -> Unit) {
    val fehlend = daten.haushalt.personen.flatMap { p -> p.einkommen.filter { it.bruttoMonat > 0 && it.nettoMonat <= 0 }.map { p.name to it } }
    if (fehlend.isEmpty()) return
    Abschnitt("Netto fehlt") {
        fehlend.forEach { (name, ph) -> Text("$name ab ${Zahlen.monat(ph.ab)}: Brutto ${Zahlen.euro(ph.bruttoMonat)}, Netto 0 €", color = LocalAmpel.current.schlecht) }
        Hinweis("Die Haushaltsrechnung der Bank rechnet mit dem Netto. Ohne Netto ist keine Kreditrate tragbar.")
        OutlinedButton(onClick = zuHaushalt) { Text("Zum Haushalt") }
    }
}

/** Haushaltsrechnung im Kaufmonat und im engsten Monat der Tragfähigkeitsprüfung. */
@Composable
private fun HaushaltsrechnungKarte(vm: AppViewModel, daten: AppDaten, u: Uebersicht) {
    val hr = Haushaltsrechnung(daten.haushalt, u.objekt, vm.referenz, daten.annahmen.bankVariante)
    val ek = Einkommen(daten.haushalt, vm.referenz)
    val monat = u.punkt.kaufmonat
    val reserve = vm.referenz.haushaltsrechnung.reserveAnteil
    Abschnitt("Haushaltsrechnung im ${Zahlen.monat(monat)}", untertitel = "So rechnet die Bank; daraus ergibt sich die tragbare Rate.") {
        Zeile("Netto", Zahlen.euro(ek.nettoMonat(monat)))
        Zeile("Kindergeld", Zahlen.euro(ek.kindergeldMonat(monat)))
        Zeile("Lebenshaltung (Pauschale)", "− " + Zahlen.euro(hr.lebenshaltung(monat)))
        Zeile("Bewirtschaftung (${u.objekt.wohnflaeche.toInt()} m²)", "− " + Zahlen.euro(hr.bewirtschaftung()))
        if (daten.haushalt.pkvMonat > 0) Zeile("Private Krankenversicherung", "− " + Zahlen.euro(daten.haushalt.pkvMonat))
        if (hr.kfz() > 0) Zeile("Fahrzeuge", "− " + Zahlen.euro(hr.kfz()))
        if (daten.haushalt.sonstigeRatenMonat > 0) Zeile("Sonstige Raten", "− " + Zahlen.euro(daten.haushalt.sonstigeRatenMonat))
        val ueberschuss = hr.ueberschuss(monat)
        Zeile("Überschuss", Zahlen.euro(ueberschuss))
        if (ueberschuss > 0) Zeile("Reserve ${Zahlen.prozent(reserve, 0)}", "− " + Zahlen.euro(ueberschuss * reserve))
        Zeile("Tragbare Rate", Zahlen.euro(hr.tragbareRate(monat)), fett = true)
        u.punkt.variante?.tragfaehigkeit?.schlechtesterMonat?.let { m ->
            if (m.monat != monat) {
                HorizontalDivider()
                Hinweis("Engster Monat im Prüfzeitraum: ${Zahlen.monat(m.monat)} mit tragbarer Rate ${Zahlen.euro(m.tragbar)} bei einer Rate von ${Zahlen.euro(m.rate)}.")
            }
        }
    }
}

@Composable
private fun VarianteKurz(v: Variante, details: () -> Unit) {
    var offen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { offen = !offen }.padding(vertical = 4.dp)) {
        Text(programmText(v), fontWeight = FontWeight.Medium)
        if (v.machbar) {
            Hinweis("Zielsparsumme ${Zahlen.euro(v.benoetigt)} · Zinsen 10 J. ${Zahlen.euro(v.zinskosten)}" + if (v.unterVorbehalt) " · unter Vorbehalt" else "")
        } else {
            Text("nicht machbar", color = LocalAmpel.current.schlecht, style = MaterialTheme.typography.bodySmall)
        }
        if (offen) {
            v.finanzierung?.darlehen?.forEach { d -> Hinweis("${d.name}: ${Zahlen.euro(d.betrag)} zu ${Zahlen.prozent(d.sollzins)}") }
            v.gruende.forEach { Hinweis(it) }
            Engpass(v)
            if (v.machbar && v.finanzierung?.darlehen?.isNotEmpty() == true) TextButton(onClick = details) { Text("Im Detail") }
        }
    }
}

@Composable
private fun FoerderZeile(f: Foerderergebnis) {
    val ampel = LocalAmpel.current
    var offen by remember { mutableStateOf(f.status != Pruefstatus.NICHT_ZULAESSIG) }
    val (zeichen, farbe) = when (f.status) {
        Pruefstatus.ZULAESSIG -> "✓" to ampel.gut
        Pruefstatus.UNKLAR -> "?" to ampel.knapp
        Pruefstatus.NICHT_ZULAESSIG -> "✗" to ampel.schlecht
    }
    Column(Modifier.fillMaxWidth().clickable { offen = !offen }.padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(zeichen, color = farbe, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
            Text(f.programm.anzeige, Modifier.weight(1f))
            if (f.status != Pruefstatus.NICHT_ZULAESSIG) Text("bis ${Zahlen.euro(f.hoechstbetrag)}", style = MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.padding(start = 20.dp)) { Hinweis("Antrag spätestens ${Zahlen.monat(f.antragsmonat)}") }
        if (offen) {
            f.punkte.forEach { pp ->
                val z = when (pp.erfuellt) { true -> "✓"; false -> "✗"; null -> "?" }
                val c = when (pp.erfuellt) { true -> ampel.gut; false -> ampel.schlecht; null -> ampel.knapp }
                Row(Modifier.padding(start = 20.dp)) {
                    Text(z, color = c, modifier = Modifier.padding(end = 6.dp), style = MaterialTheme.typography.bodySmall)
                    Text(pp.text, style = MaterialTheme.typography.bodySmall)
                }
            }
            f.hinweise.forEach { Row(Modifier.padding(start = 20.dp)) { Hinweis("ℹ $it") } }
        }
    }
}

@Composable
private fun ReferenzStand(vm: AppViewModel) {
    val stand = vm.referenz.quellen["interhyp_zinsen"]?.stand?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val alter = stand?.let { ChronoUnit.DAYS.between(it, LocalDate.now()) }
    val text = "Referenzdaten vom ${Zahlen.datum(LocalDate.parse(vm.referenz.version))}"
    if (alter != null && alter > 60) {
        Text("$text – Zinsdaten sind $alter Tage alt. Bitte aktualisieren lassen.", color = LocalAmpel.current.knapp, style = MaterialTheme.typography.bodySmall)
    } else {
        Hinweis(text)
    }
}
