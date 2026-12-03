package de.haeuslebauer.core.rechnen

import de.haeuslebauer.core.modell.Foerderprogramm
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Wie die Annuität nach der tilgungsfreien Zeit bestimmt wird. */
sealed interface Tilgungsart {
    /** Annuität = Betrag × (Sollzins + Tilgung) / 12 (Bankdarlehen, L-Bank). */
    data class AnfaenglicheTilgung(val satz: Double) : Tilgungsart

    /** Annuität so, dass das Darlehen zum Ende der Laufzeit getilgt ist (KfW). */
    data object VolltilgungBisLaufzeitende : Tilgungsart

    /** Feste Monatsrate (Bauspardarlehen). */
    data class FesteRate(val rate: Double) : Tilgungsart
}

data class Darlehen(
    val name: String,
    val programm: Foerderprogramm?,
    val betrag: Double,
    val sollzins: Double,
    val effektivzins: Double,
    val bindungMonate: Int,
    val tilgungsfreiMonate: Int,
    val laufzeitMonate: Int,
    val tilgungsart: Tilgungsart,
    /** Für die L-Bank-Belastungsprüfung: Zinsbindung unter 8 Jahren wird fiktiv mit 7 % angesetzt. */
    val grundpfandrechtlichGesichert: Boolean = true,
) {
    init {
        require(betrag >= 0) { "Darlehensbetrag negativ" }
        require(tilgungsfreiMonate in 0 until laufzeitMonate) { "tilgungsfreie Zeit muss kürzer als die Laufzeit sein" }
    }

    private val monatszins = sollzins / 12

    /** Monatsrate nach der tilgungsfreien Zeit, solange die Zinsbindung läuft. */
    val annuitaet: Double = when (val art = tilgungsart) {
        is Tilgungsart.AnfaenglicheTilgung -> betrag * (sollzins + art.satz) / 12
        is Tilgungsart.VolltilgungBisLaufzeitende -> annuitaetFuer(betrag, monatszins, laufzeitMonate - tilgungsfreiMonate)
        is Tilgungsart.FesteRate -> art.rate
    }

    /** Rate während der tilgungsfreien Zeit (nur Zinsen). */
    val rateTilgungsfrei: Double get() = betrag * monatszins

    /** Höchste Rate innerhalb der Zinsbindung (nach Ablauf der tilgungsfreien Zeit). */
    val hoechsteRateInBindung: Double get() = if (tilgungsfreiMonate >= bindungMonate) rateTilgungsfrei else max(annuitaet, rateTilgungsfrei)

    /** Restschuld nach [monate] Monaten (ohne Anschlussfinanzierung). */
    fun restschuldNach(monate: Int): Double = simuliere(min(monate, bindungMonate), anschlusszins = sollzins).lastOrNull()?.restschuld ?: betrag

    val restschuldEndeBindung: Double get() = restschuldNach(bindungMonate)

    /**
     * Monatlicher Verlauf über [monate] Monate. Nach Ablauf der Zinsbindung wird die Restschuld
     * zum [anschlusszins] über die verbleibende Laufzeit (mindestens 12 Monate) neu verrentet.
     */
    fun simuliere(monate: Int, anschlusszins: Double): List<DarlehensMonat> {
        val ergebnis = ArrayList<DarlehensMonat>(monate)
        var rest = betrag
        var zinsMonat = monatszins
        var rate = annuitaet
        for (m in 0 until monate) {
            if (rest <= 0.005) {
                ergebnis += DarlehensMonat(m, 0.0, 0.0, 0.0, 0.0)
                continue
            }
            if (m == bindungMonate) {
                zinsMonat = anschlusszins / 12
                val restlaufzeit = max(12, laufzeitMonate - bindungMonate)
                rate = annuitaetFuer(rest, zinsMonat, restlaufzeit)
            }
            val zins = rest * zinsMonat
            val zahlung = if (m < tilgungsfreiMonate) zins else min(rate, rest + zins)
            val tilgung = zahlung - zins
            rest -= tilgung
            ergebnis += DarlehensMonat(m, zahlung, zins, tilgung, max(0.0, rest))
        }
        return ergebnis
    }

    /** Rate im ersten Monat nach Ablauf der Zinsbindung bei [anschlusszins]. */
    fun anschlussRate(anschlusszins: Double): Double {
        val rest = restschuldEndeBindung
        if (rest <= 0.005) return 0.0
        val restlaufzeit = max(12, laufzeitMonate - bindungMonate)
        return annuitaetFuer(rest, anschlusszins / 12, restlaufzeit)
    }

    companion object {
        fun annuitaetFuer(betrag: Double, monatszins: Double, monate: Int): Double {
            if (betrag <= 0) return 0.0
            if (monatszins == 0.0) return betrag / monate
            return betrag * monatszins / (1 - (1 + monatszins).pow(-monate))
        }
    }
}

data class DarlehensMonat(
    val index: Int,
    val rate: Double,
    val zins: Double,
    val tilgung: Double,
    val restschuld: Double,
)
