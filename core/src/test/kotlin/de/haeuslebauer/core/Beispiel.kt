package de.haeuslebauer.core

import de.haeuslebauer.core.modell.Annahmen
import de.haeuslebauer.core.modell.EinkommensPhase
import de.haeuslebauer.core.modell.Energiestandard
import de.haeuslebauer.core.modell.Haushalt
import de.haeuslebauer.core.modell.JahresWert
import de.haeuslebauer.core.modell.Kind
import de.haeuslebauer.core.modell.Konto
import de.haeuslebauer.core.modell.Kontostand
import de.haeuslebauer.core.modell.Kontotyp
import de.haeuslebauer.core.modell.Objekt
import de.haeuslebauer.core.modell.Objektart
import de.haeuslebauer.core.modell.Person
import de.haeuslebauer.core.referenz.Referenz
import java.time.LocalDate
import java.time.YearMonth

/** Erfundener Beispielhaushalt: zwei A13-Beamte, zwei Kinder, eine Person in Elternzeit. */
object Beispiel {
    val ref: Referenz by lazy { Referenz.eingebettet() }
    val heute: LocalDate = LocalDate.of(2026, 12, 3)

    fun haushalt(rueckkehr: YearMonth? = YearMonth.of(2028, 9), zve: Map<Int, JahresWert> = emptyMap()) = Haushalt(
        personen = listOf(
            Person("A", listOf(EinkommensPhase(YearMonth.of(2020, 1), bruttoMonat = 6454.27, nettoMonat = 5535.0))),
            Person("B", buildList {
                add(EinkommensPhase(YearMonth.of(2024, 3), bruttoMonat = 0.0, nettoMonat = 0.0, bezeichnung = "Elternzeit"))
                if (rueckkehr != null) add(EinkommensPhase(rueckkehr, bruttoMonat = 5900.0, nettoMonat = 4300.0, bezeichnung = "Rückkehr"))
            }),
        ),
        kinder = listOf(Kind("K1", LocalDate.of(2021, 5, 10)), Kind("K2", LocalDate.of(2024, 2, 20))),
        wohneigentumVorhanden = false,
        zuVersteuerndesEinkommen = zve,
        pkvMonat = 650.0,
        fahrzeuge = 1,
    )

    val bestand = Objekt(
        id = "b1", name = "Reihenhaus Bestand", art = Objektart.BESTAND, kaufpreis = 520_000.0,
        wohnflaeche = 130.0, energieklasse = "G", baujahr = 1975, sanierungskosten = 80_000.0, makler = true,
    )

    val neubau = Objekt(
        id = "n1", name = "Neubau EH40", art = Objektart.NEUBAU, kaufpreis = 620_000.0, grundstueckspreis = 220_000.0,
        wohnflaeche = 140.0, energiestandard = Energiestandard.EH40, makler = false,
    )

    fun konten() = listOf(
        Konto("t1", "Tagesgeld 1", Kontotyp.TAGESGELD, sparrateMonat = 800.0, renditeJahr = 0.02,
            staende = listOf(Kontostand(LocalDate.of(2026, 11, 30), 40_000.0))),
        Konto("d1", "Depot 1", Kontotyp.DEPOT, sparrateMonat = 500.0, renditeJahr = 0.04,
            staende = listOf(Kontostand(LocalDate.of(2026, 11, 30), 60_000.0, einstandswert = 45_000.0))),
        Konto("b1", "Bausparen", Kontotyp.BAUSPAR, staende = listOf(Kontostand(LocalDate.of(2026, 11, 30), 15_000.0))),
    )

    val annahmen = Annahmen()
}
