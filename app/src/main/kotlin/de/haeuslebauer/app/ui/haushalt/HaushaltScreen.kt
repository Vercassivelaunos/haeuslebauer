package de.haeuslebauer.app.ui.haushalt

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import de.haeuslebauer.app.ui.GanzzahlFeld
import de.haeuslebauer.app.ui.Hinweis
import de.haeuslebauer.app.ui.MenueAuswahl
import de.haeuslebauer.app.ui.MonatFeld
import de.haeuslebauer.app.ui.ProzentFeld
import de.haeuslebauer.app.ui.SchalterZeile
import de.haeuslebauer.app.ui.TextFeld
import de.haeuslebauer.app.ui.ZahlFeld
import de.haeuslebauer.core.format.Zahlen
import de.haeuslebauer.core.modell.Bausparvertrag
import de.haeuslebauer.core.modell.EinkommensPhase
import de.haeuslebauer.core.modell.Haushalt
import de.haeuslebauer.core.modell.JahresWert
import de.haeuslebauer.core.modell.Kind
import de.haeuslebauer.core.modell.Person
import de.haeuslebauer.core.referenz.Referenz
import de.haeuslebauer.core.rechnen.Besoldung
import java.time.LocalDate
import java.time.YearMonth

/** Welcher Dialog offen ist; Index -1 = neu. */
private sealed interface Dialog {
    data class PersonName(val index: Int) : Dialog
    data class Phase(val person: Int, val index: Int) : Dialog
    data class KindD(val index: Int) : Dialog
    data class Zve(val jahr: Int?) : Dialog
}

@Composable
fun HaushaltScreen(vm: AppViewModel) {
    val daten by vm.daten.collectAsState()
    val h = daten.haushalt
    var dialog by remember { mutableStateOf<Dialog?>(null) }
    fun setze(f: (Haushalt) -> Haushalt) = vm.aendern { it.copy(haushalt = f(it.haushalt)) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Haushalt", style = MaterialTheme.typography.headlineSmall)

        Abschnitt("Personen und Einkommen", untertitel = "Jede Phase gilt ab ihrem Monat bis zur nächsten. Elternzeit oder Teilzeit als eigene Phase eintragen, die Rückkehr ebenso.") {
            if (h.personen.isEmpty()) Hinweis("Noch niemand erfasst.")
            h.personen.forEachIndexed { pi, p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { dialog = Dialog.PersonName(pi) }) { Text("Name") }
                }
                p.einkommen.sortedBy { it.ab }.forEach { ph ->
                    val idx = p.einkommen.indexOf(ph)
                    Column(Modifier.fillMaxWidth().clickable { dialog = Dialog.Phase(pi, idx) }.padding(vertical = 4.dp)) {
                        Text("ab ${Zahlen.monat(ph.ab)}${if (ph.bezeichnung.isNotBlank()) " · ${ph.bezeichnung}" else ""}", style = MaterialTheme.typography.bodyMedium)
                        Hinweis("Brutto ${Zahlen.euro(ph.bruttoMonat)} · Netto ${Zahlen.euro(ph.nettoMonat)} · ${if (ph.beamter) "Beamtin/Beamter" else "angestellt"}")
                        if (ph.bruttoMonat > 0 && ph.nettoMonat <= 0) Text("Netto fehlt", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                TextButton(onClick = { dialog = Dialog.Phase(pi, -1) }) { Text("+ Einkommensphase") }
            }
            OutlinedButton(onClick = { dialog = Dialog.PersonName(-1) }) { Text("+ Person") }
        }

        Abschnitt("Kinder") {
            h.kinder.forEachIndexed { i, k ->
                Text("${k.name} · geboren ${Zahlen.datum(k.geburt)} · ${k.alterAm(LocalDate.now())} Jahre",
                    modifier = Modifier.fillMaxWidth().clickable { dialog = Dialog.KindD(i) }.padding(vertical = 4.dp))
            }
            OutlinedButton(onClick = { dialog = Dialog.KindD(-1) }) { Text("+ Kind") }
        }

        Abschnitt("Wohneigentum und Steuern") {
            SchalterZeile("Bereits Wohneigentum vorhanden", h.wohneigentumVorhanden, { an -> setze { it.copy(wohneigentumVorhanden = an) } },
                hinweis = "Schließt KfW 300/308 aus; bei der L-Bank je nach Programm.")
            Text("Zu versteuerndes Einkommen (Steuerbescheide)", style = MaterialTheme.typography.titleSmall)
            Hinweis("KfW: Durchschnitt des zweiten und dritten Jahres vor Antrag. Geschätzte Werte werden in der Prüfung als vorläufig markiert.")
            h.zuVersteuerndesEinkommen.toSortedMap().forEach { (jahr, w) ->
                Text("$jahr: ${Zahlen.euro(w.betrag)}${if (w.geschaetzt) " (geschätzt)" else ""}",
                    modifier = Modifier.fillMaxWidth().clickable { dialog = Dialog.Zve(jahr) }.padding(vertical = 4.dp))
            }
            OutlinedButton(onClick = { dialog = Dialog.Zve(null) }) { Text("+ Jahr") }
        }

        Abschnitt("Laufende Ausgaben", untertitel = "Ergänzt die Pauschalen der Bank in der Haushaltsrechnung.") {
            BetragFeld("Private Kranken- und Pflegeversicherung (Beiträge Haushalt)", h.pkvMonat, { v -> setze { it.copy(pkvMonat = v) } }, hinweis = "pro Monat")
            GanzzahlFeld("Fahrzeuge", h.fahrzeuge, { v -> setze { it.copy(fahrzeuge = v.coerceAtLeast(0)) } })
            BetragFeld("Sonstige Raten und Verpflichtungen", h.sonstigeRatenMonat, { v -> setze { it.copy(sonstigeRatenMonat = v) } }, hinweis = "pro Monat, z. B. Leasing oder Kredite")
            BetragFeld("Aktuelle Kaltmiete", h.mieteMonat, { v -> setze { it.copy(mieteMonat = v) } }, hinweis = "pro Monat; entfällt mit dem Kauf. Für die Kosten des Wartens im Zeitstrahl")
        }

        BausparAbschnitt(h.bausparvertrag) { b -> setze { it.copy(bausparvertrag = b) } }
    }

    when (val d = dialog) {
        null -> {}
        is Dialog.PersonName -> PersonDialog(h, d.index, { dialog = null }) { neu -> setze { neu }; dialog = null }
        is Dialog.Phase -> PhaseDialog(vm.referenz, h, d.person, d.index, { dialog = null }) { neu -> setze { neu }; dialog = null }
        is Dialog.KindD -> KindDialog(h, d.index, { dialog = null }) { neu -> setze { neu }; dialog = null }
        is Dialog.Zve -> ZveDialog(h, d.jahr, { dialog = null }) { neu -> setze { neu }; dialog = null }
    }
}

@Composable
private fun PersonDialog(h: Haushalt, index: Int, abbrechen: () -> Unit, speichern: (Haushalt) -> Unit) {
    var name by remember { mutableStateOf(h.personen.getOrNull(index)?.name ?: "") }
    BearbeitenDialog(
        titel = if (index < 0) "Person hinzufügen" else "Person",
        onSpeichern = {
            speichern(
                if (index < 0) h.copy(personen = h.personen + Person(name.trim(), emptyList()))
                else h.copy(personen = h.personen.mapIndexed { i, p -> if (i == index) p.copy(name = name.trim()) else p }),
            )
        },
        onAbbrechen = abbrechen,
        speichernAktiv = name.isNotBlank(),
        onLoeschen = if (index >= 0) ({ speichern(h.copy(personen = h.personen.filterIndexed { i, _ -> i != index })) }) else null,
    ) {
        TextFeld("Name", name, { name = it })
        if (index < 0) Hinweis("Einkommensphasen danach über „+ Einkommensphase“ ergänzen.")
    }
}

@Composable
private fun PhaseDialog(ref: Referenz, h: Haushalt, person: Int, index: Int, abbrechen: () -> Unit, speichern: (Haushalt) -> Unit) {
    val p = h.personen[person]
    val alt = p.einkommen.getOrNull(index)
    var ph by remember { mutableStateOf(alt ?: EinkommensPhase(ab = YearMonth.now(), bruttoMonat = 0.0, nettoMonat = 0.0)) }
    var wkEigen by remember { mutableStateOf(alt?.werbungskostenJahr != null) }
    var bruttoVersion by remember { mutableIntStateOf(0) }
    var hilfeOffen by remember { mutableStateOf(false) }

    BearbeitenDialog(
        titel = "${p.name}: Einkommen",
        onSpeichern = {
            val neu = ph.copy(werbungskostenJahr = if (wkEigen) ph.werbungskostenJahr ?: 0.0 else null)
            val liste = if (index < 0) p.einkommen + neu else p.einkommen.mapIndexed { i, e -> if (i == index) neu else e }
            speichern(h.copy(personen = h.personen.mapIndexed { i, x -> if (i == person) x.copy(einkommen = liste.sortedBy { it.ab }) else x }))
        },
        onAbbrechen = abbrechen,
        onLoeschen = if (index >= 0) ({
            speichern(h.copy(personen = h.personen.mapIndexed { i, x -> if (i == person) x.copy(einkommen = x.einkommen.filterIndexed { j, _ -> j != index }) else x }))
        }) else null,
    ) {
        MonatFeld("Gilt ab", ph.ab, { ph = ph.copy(ab = it) })
        TextFeld("Bezeichnung (z. B. Elternzeit, Teilzeit 50 %)", ph.bezeichnung, { ph = ph.copy(bezeichnung = it) })
        ChipAuswahl(listOf(true, false), ph.beamter, { if (it) "Beamtin/Beamter" else "Angestellt" }) { ph = ph.copy(beamter = it) }
        key(bruttoVersion) {
            BetragFeld("Brutto pro Monat", ph.bruttoMonat, { ph = ph.copy(bruttoMonat = it) }, hinweis = "inkl. Zulagen und Familienzuschlag, ohne Kindergeld")
        }
        if (ph.beamter) {
            TextButton(onClick = { hilfeOffen = !hilfeOffen }) { Text(if (hilfeOffen) "Tabellenrechner schließen" else "Brutto aus Besoldungstabelle A13 (BW) berechnen") }
            if (hilfeOffen) A13Hilfe(ref, h.kinder.size) { brutto -> ph = ph.copy(bruttoMonat = brutto); bruttoVersion++; hilfeOffen = false }
        }
        BetragFeld("Netto pro Monat", ph.nettoMonat, { ph = ph.copy(nettoMonat = it) },
            hinweis = if (ph.bruttoMonat > 0 && ph.nettoMonat <= 0) "Bitte eintragen: Die Bank rechnet mit dem Netto (vor Abzug der PKV, laut Bezügemitteilung)"
            else "vor Abzug der PKV, laut Bezügemitteilung")
        SchalterZeile("Eigene Werbungskosten", wkEigen, { wkEigen = it }, hinweis = "sonst Arbeitnehmer-Pauschbetrag")
        if (wkEigen) BetragFeld("Werbungskosten pro Jahr", ph.werbungskostenJahr ?: 0.0, { ph = ph.copy(werbungskostenJahr = it) })
    }
}

@Composable
private fun A13Hilfe(ref: Referenz, kinderAnzahl: Int, uebernehmen: (Double) -> Unit) {
    var stufe by remember { mutableIntStateOf(5) }
    var verheiratet by remember { mutableStateOf(true) }
    var teilen by remember { mutableStateOf(true) }
    var kinderZuschlag by remember { mutableStateOf(true) }
    var kinder by remember { mutableIntStateOf(kinderAnzahl.coerceAtMost(2)) }
    val ergebnis = runCatching { Besoldung.a13Brutto(ref, stufe, verheiratet, teilen, kinder, kinderZuschlag) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MenueAuswahl("Erfahrungsstufe", Besoldung.stufen, stufe, { "Stufe $it" }) { stufe = it }
        SchalterZeile("Verheiratet", verheiratet, { verheiratet = it })
        if (verheiratet) SchalterZeile("Ehegatte ebenfalls im öffentlichen Dienst", teilen, { teilen = it }, hinweis = "Ehebezogener Teil je zur Hälfte")
        ChipAuswahl(listOf(0, 1, 2), kinder, { "$it Kinder" }) { kinders -> kinder = kinders }
        if (kinder > 0) SchalterZeile("Kinderanteile bei dieser Person", kinderZuschlag, { kinderZuschlag = it }, hinweis = "Erhält nur ein Elternteil")
        ergebnis.fold(
            onSuccess = { b ->
                Text("Brutto ${Zahlen.euroGenau(b)}", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { uebernehmen(b) }) { Text("Übernehmen") }
            },
            onFailure = { Hinweis(it.message ?: "Nicht berechenbar") },
        )
        Hinweis("Stand der Tabelle: ${ref.quellen[ref.besoldungA13.quellen.firstOrNull()]?.stand ?: "?"}")
    }
}

@Composable
private fun KindDialog(h: Haushalt, index: Int, abbrechen: () -> Unit, speichern: (Haushalt) -> Unit) {
    val alt = h.kinder.getOrNull(index)
    var name by remember { mutableStateOf(alt?.name ?: "") }
    var geburt by remember { mutableStateOf(alt?.geburt) }
    BearbeitenDialog(
        titel = if (index < 0) "Kind hinzufügen" else "Kind",
        onSpeichern = {
            val k = Kind(name.trim(), geburt!!)
            speichern(h.copy(kinder = (if (index < 0) h.kinder + k else h.kinder.mapIndexed { i, x -> if (i == index) k else x }).sortedBy { it.geburt }))
        },
        onAbbrechen = abbrechen,
        speichernAktiv = name.isNotBlank() && geburt != null,
        onLoeschen = if (index >= 0) ({ speichern(h.copy(kinder = h.kinder.filterIndexed { i, _ -> i != index })) }) else null,
    ) {
        TextFeld("Name", name, { name = it })
        DatumFeld("Geburtsdatum", geburt, { geburt = it })
        Hinweis("Ein geplantes Kind mit erwartetem Geburtsdatum eintragen; es zählt ab dann.")
    }
}

@Composable
private fun ZveDialog(h: Haushalt, jahrAlt: Int?, abbrechen: () -> Unit, speichern: (Haushalt) -> Unit) {
    val alt = jahrAlt?.let { h.zuVersteuerndesEinkommen[it] }
    var jahr by remember { mutableIntStateOf(jahrAlt ?: (LocalDate.now().year - 1)) }
    var betrag by remember { mutableStateOf(alt?.betrag ?: 0.0) }
    var geschaetzt by remember { mutableStateOf(alt?.geschaetzt ?: false) }
    BearbeitenDialog(
        titel = "Zu versteuerndes Einkommen",
        onSpeichern = {
            val m = h.zuVersteuerndesEinkommen.toMutableMap()
            if (jahrAlt != null) m.remove(jahrAlt)
            m[jahr] = JahresWert(betrag, geschaetzt)
            speichern(h.copy(zuVersteuerndesEinkommen = m))
        },
        onAbbrechen = abbrechen,
        speichernAktiv = jahr in 2000..2100 && betrag > 0,
        onLoeschen = if (jahrAlt != null) ({ speichern(h.copy(zuVersteuerndesEinkommen = h.zuVersteuerndesEinkommen - jahrAlt)) }) else null,
    ) {
        GanzzahlFeld("Jahr", jahr, { jahr = it })
        BetragFeld("Zu versteuerndes Einkommen (gemeinsam)", betrag, { betrag = it }, hinweis = "Zeile „zu versteuerndes Einkommen“ im Bescheid")
        SchalterZeile("Geschätzt (noch kein Bescheid)", geschaetzt, { geschaetzt = it })
    }
}

@Composable
private fun BausparAbschnitt(b: Bausparvertrag?, setze: (Bausparvertrag?) -> Unit) {
    Abschnitt("Bausparvertrag", untertitel = "Das Guthaben wird unter Konten als Bausparkonto geführt.") {
        SchalterZeile("Bausparvertrag vorhanden", b != null, { an -> setze(if (an) Bausparvertrag(50_000.0, 0.02, 6.0) else null) })
        if (b != null) {
            BetragFeld("Bausparsumme", b.bausparsumme, { setze(b.copy(bausparsumme = it)) })
            ProzentFeld("Darlehenszins", b.darlehenszins, { setze(b.copy(darlehenszins = it)) })
            ZahlFeld("Zins- und Tilgungsbeitrag", b.tilgungsbeitragPromille, { setze(b.copy(tilgungsbeitragPromille = it ?: 0.0)) }, einheit = "‰ mtl.",
                hinweis = "Promille der Bausparsumme pro Monat, laut Vertrag")
            SchalterZeile("Bauspardarlehen nutzen", b.darlehenNutzen, { setze(b.copy(darlehenNutzen = it)) })
        }
    }
}
