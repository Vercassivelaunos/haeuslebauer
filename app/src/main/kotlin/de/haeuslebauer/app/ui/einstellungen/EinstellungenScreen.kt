package de.haeuslebauer.app.ui.einstellungen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import de.haeuslebauer.app.daten.AppViewModel
import de.haeuslebauer.app.ui.Abschnitt
import de.haeuslebauer.app.ui.ChipAuswahl
import de.haeuslebauer.app.ui.GanzzahlFeld
import de.haeuslebauer.app.ui.Hinweis
import de.haeuslebauer.app.ui.MenueAuswahl
import de.haeuslebauer.app.ui.ProzentFeld
import de.haeuslebauer.app.ui.SchalterZeile
import de.haeuslebauer.core.format.Zahlen
import de.haeuslebauer.core.modell.Annahmen
import de.haeuslebauer.core.modell.BankVariante
import de.haeuslebauer.core.modell.Optimierung

@Composable
fun EinstellungenScreen(vm: AppViewModel) {
    val daten by vm.daten.collectAsState()
    val a = daten.annahmen
    val ref = vm.referenz
    fun setze(f: (Annahmen) -> Annahmen) = vm.aendern { it.copy(annahmen = f(it.annahmen)) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Annahmen", style = MaterialTheme.typography.headlineSmall)

        Abschnitt("Förderkombination wählen nach") {
            ChipAuswahl(Optimierung.entries, a.optimierung, {
                if (it == Optimierung.MIN_ZINSKOSTEN) "Geringe Zinskosten" else "Wenig Eigenkapital"
            }) { o -> setze { it.copy(optimierung = o) } }
            Hinweis("Der Kaufmonat ist immer der früheste, in dem das Ersparte für irgendeine Kombination reicht. Erst unter den dann bezahlbaren Kombinationen entscheidet diese Einstellung. Der Kauf wird also nie verschoben, nur um Zinsen zu sparen.")
            GanzzahlFeld("Zeitraum für den Zinskostenvergleich", a.zinskostenJahre, { v -> setze { it.copy(zinskostenJahre = v.coerceIn(1, 40)) } }, einheit = "Jahre")
        }

        Abschnitt("Bankdarlehen") {
            MenueAuswahl("Haushaltsrechnung der Bank", BankVariante.entries, a.bankVariante, ::bankText) { v -> setze { it.copy(bankVariante = v) } }
            ChipAuswahl(listOf(5, 10, 15, 20), a.bankZinsbindungJahre, { "$it Jahre" }) { j -> setze { it.copy(bankZinsbindungJahre = j) } }
            ProzentFeld("Anfängliche Tilgung", a.bankTilgung, { v -> setze { it.copy(bankTilgung = v) } })
            ProzentFeld("Höchste Beleihung", a.maxBeleihung, { v -> setze { it.copy(maxBeleihung = v) } }, hinweis = "Darlehen im Verhältnis zum Kaufpreis")
            SchalterZeile("Nebenkosten aus Eigenkapital", a.nebenkostenAusEigenkapital, { v -> setze { it.copy(nebenkostenAusEigenkapital = v) } },
                hinweis = "Üblich; sonst höherer Zinsaufschlag")
        }

        Abschnitt("Szenarien", untertitel = "Unsicherheiten durchspielen; die Übersicht rechnet sofort neu.") {
            ProzentFeld("Zinsaufschlag auf heutige Bauzinsen", a.zinsAufschlag, { v -> setze { it.copy(zinsAufschlag = v) } })
            ProzentFeld("Zins der Anschlussfinanzierung", a.anschlusszins, { v -> setze { it.copy(anschlusszins = v) } })
            ProzentFeld("Kaufpreis gegenüber Objekt", a.kaufpreisFaktor, { v -> setze { it.copy(kaufpreisFaktor = v) } }, hinweis = "100 % = wie eingetragen; 110 % = Preise steigen um 10 %")
            ProzentFeld("Preissteigerung pro Jahr", a.preissteigerungJahr, { v -> setze { it.copy(preissteigerungJahr = v) } }, hinweis = "Ab heute; macht spätere Kaufmonate teurer")
            ProzentFeld("Rendite gegenüber Konten", a.renditeFaktor, { v -> setze { it.copy(renditeFaktor = v) } }, hinweis = "50 % = halbe erwartete Rendite")
        }

        Abschnitt("Förderung") {
            val kfwVarianten = ref.kfw.p300.varianten
            MenueAuswahl("Laufzeitvariante KfW 300/308", kfwVarianten.indices.toList(), a.kfwVariante.coerceIn(kfwVarianten.indices), { i ->
                val v = kfwVarianten[i]
                "${v.laufzeitJahre} J. Laufzeit, ${v.bindungJahre} J. Bindung, ${Zahlen.prozent(v.sollzins)}"
            }) { i -> setze { it.copy(kfwVariante = i) } }
            val n = ref.bauzinsen.nachrang
            ProzentFeld("Zinsaufschlag Bank hinter der L-Bank", a.nachrangAufschlag, { v -> setze { it.copy(nachrangAufschlag = v) } },
                hinweis = "Wenn die L-Bank den ersten Rang hat (15 % Eigenkapital). Quellen: ${Zahlen.prozent(n.aufschlagVon)} bis ${Zahlen.prozent(n.aufschlagBis)}. Ab 25 % Eigenkapital kann die Bank in den ersten Rang.")
            SchalterZeile("Ergänzungsfinanzierung der L-Bank rechnen", a.lbankErgaenzungNutzen, { v -> setze { it.copy(lbankErgaenzungNutzen = v) } },
                hinweis = "Rest über die L-Bank statt über eine Bank; nur wenn die Hausbank ablehnt.")
            SchalterZeile("KfW 124 einbeziehen", a.kfw124Nutzen, { v -> setze { it.copy(kfw124Nutzen = v) } })
            SchalterZeile("L-Bank „Wohnen mit Kind“ einbeziehen", a.wohnenMitKindNutzen, { v -> setze { it.copy(wohnenMitKindNutzen = v) } })
            SchalterZeile("L-Bank: Einkommen nach Elternzeit anrechnen", a.lbankRueckkehrAnrechnen, { v -> setze { it.copy(lbankRueckkehrAnrechnen = v) } },
                hinweis = "Richtlinie 1.7.1: feststehende Rückkehr zählt")
            GanzzahlFeld("Vorlauf Förderantrag bis Kaufvertrag", a.antragVorlaufMonate, { v -> setze { it.copy(antragVorlaufMonate = v.coerceIn(0, 24)) } }, einheit = "Monate")
            GanzzahlFeld("Vorlauf bei L-Bank Z15/Z20", a.lbankVorlaufMonate, { v -> setze { it.copy(lbankVorlaufMonate = v.coerceIn(0, 36)) } }, einheit = "Monate",
                hinweis = "Laut L-Bank derzeit mindestens ein Jahr bis zur Bewilligung")
        }

        Abschnitt("Tragfähigkeit") {
            GanzzahlFeld("Prüfzeitraum nach Kauf", a.tragfaehigkeitPruefJahre, { v -> setze { it.copy(tragfaehigkeitPruefJahre = v.coerceIn(1, 30)) } }, einheit = "Jahre")
            GanzzahlFeld("Überbrückung höchstens", a.ueberbrueckungMaxMonate, { v -> setze { it.copy(ueberbrueckungMaxMonate = v.coerceIn(0, 120)) } }, einheit = "Monate",
                hinweis = "Unterdeckung bis zur letzten bekannten Einkommensänderung aus Rücklage")
            ProzentFeld("Kirchensteuer", a.kirchensteuer, { v -> setze { it.copy(kirchensteuer = v) } }, hinweis = "Baden-Württemberg 8 %, sonst 0 %; wirkt auf Depotgewinne")
        }

        Abschnitt("Referenzdaten", untertitel = "Stand ${ref.version}. Aktualisierung nur auf Anweisung.") {
            if (ref.hinweis.isNotBlank()) Hinweis(ref.hinweis)
            val uri = LocalUriHandler.current
            ref.quellen.values.sortedBy { it.titel }.forEach { q ->
                Column(Modifier.fillMaxWidth().clickable { runCatching { uri.openUri(q.url) } }.padding(vertical = 4.dp)) {
                    Text(q.titel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
                    Hinweis("abgerufen ${q.stand}")
                }
            }
        }
    }
}

private fun bankText(v: BankVariante) = when (v) {
    BankVariante.VERMITTLER -> "Vermittler-Pauschalen (großzügig)"
    BankVariante.VORSICHTIG -> "Vorsichtige Pauschalen"
    BankVariante.EINKOMMENSABHAENGIG -> "Einkommensabhängig (Volksbank)"
}
