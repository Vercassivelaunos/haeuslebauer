package de.haeuslebauer.core.rechnen

import de.haeuslebauer.core.modell.Haushalt
import de.haeuslebauer.core.modell.Objekt
import de.haeuslebauer.core.referenz.Referenz
import java.time.LocalDate
import java.time.YearMonth

data class Gesamtkosten(
    val kaufpreis: Double,
    val grunderwerbsteuer: Double,
    val notarGrundbuch: Double,
    val makler: Double,
    val sanierung: Double,
) {
    val nebenkosten: Double get() = grunderwerbsteuer + notarGrundbuch + makler
    val summe: Double get() = kaufpreis + nebenkosten + sanierung
}

object Kosten {
    fun berechne(objekt: Objekt, ref: Referenz, kaufpreisFaktor: Double = 1.0): Gesamtkosten {
        val preis = objekt.kaufpreis * kaufpreisFaktor
        val nk = ref.kaufnebenkosten
        return Gesamtkosten(
            kaufpreis = preis,
            grunderwerbsteuer = preis * nk.grunderwerbsteuer,
            notarGrundbuch = preis * nk.notarGrundbuch,
            makler = if (objekt.makler) preis * nk.makler else 0.0,
            sanierung = objekt.sanierungskosten * kaufpreisFaktor,
        )
    }
}

/** Abfragen auf den Einkommensverlauf eines Haushalts. */
class Einkommen(private val haushalt: Haushalt, private val ref: Referenz) {

    fun bruttoMonat(monat: YearMonth): Double =
        haushalt.personen.sumOf { it.phaseIm(monat)?.bruttoMonat ?: 0.0 }

    fun nettoMonat(monat: YearMonth): Double =
        haushalt.personen.sumOf { it.phaseIm(monat)?.nettoMonat ?: 0.0 }

    /** Werbungskosten pro Jahr der in [monat] gültigen Phasen; Pauschbetrag nur für Phasen mit Einkommen. */
    fun werbungskostenJahr(monat: YearMonth): Double =
        haushalt.personen.sumOf { p ->
            val phase = p.phaseIm(monat) ?: return@sumOf 0.0
            phase.werbungskostenJahr ?: if (phase.bruttoMonat > 0) ref.steuer.werbungskostenPauschaleJahr else 0.0
        }

    /**
     * Brutto für die L-Bank-Belastungstabelle: Brutto − Werbungskosten, bei Beamten um 15 % angehoben.
     */
    fun lbankBelastungsBrutto(monat: YearMonth): Double =
        haushalt.personen.sumOf { p ->
            val phase = p.phaseIm(monat) ?: return@sumOf 0.0
            val wk = phase.werbungskostenJahr ?: if (phase.bruttoMonat > 0) ref.steuer.werbungskostenPauschaleJahr else 0.0
            val basis = phase.bruttoMonat - wk / 12
            if (phase.beamter) basis * (1 + ref.lbank.belastung.beamtenZuschlag) else basis
        }

    fun kindergeldMonat(monat: YearMonth): Double {
        val stichtag = monat.atDay(1)
        val hr = ref.haushaltsrechnung
        return haushalt.kinder.count { it.unter(hr.kindergeldBisAlter, stichtag) } * hr.kindergeldMonat
    }

    fun kinderUnter18(stichtag: LocalDate): Int = haushalt.kinder.count { it.unter(18, stichtag) }
}
