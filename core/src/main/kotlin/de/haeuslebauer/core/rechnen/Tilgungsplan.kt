package de.haeuslebauer.core.rechnen

import kotlin.math.max

/** Ein Jahr des gemeinsamen Tilgungsplans aller Darlehen. */
data class TilgungsJahr(
    /** 1 = erstes Jahr nach Kauf. */
    val jahr: Int,
    /** Monatsrate aller Darlehen im ersten Monat dieses Jahres. */
    val rateMonat: Double,
    val zinsen: Double,
    val tilgung: Double,
    /** Restschuld aller Darlehen am Ende des Jahres. */
    val restschuld: Double,
    /** Namen der Darlehen, deren Zinsbindung in diesem Jahr endet. */
    val bindungsende: List<String>,
)

object Tilgungsplan {
    /**
     * Jahresübersicht bis alle Darlehen getilgt sind, höchstens [maxJahre].
     * Nach Ende einer Zinsbindung gilt der [anschlusszins].
     */
    fun jahre(darlehen: List<Darlehen>, anschlusszins: Double, maxJahre: Int = 40): List<TilgungsJahr> {
        if (darlehen.isEmpty()) return emptyList()
        val monate = darlehen.maxOf { max(it.laufzeitMonate, it.bindungMonate) }.coerceAtMost(maxJahre * 12)
        val verlaeufe = darlehen.map { it.simuliere(monate, anschlusszins) }
        val jahre = (monate + 11) / 12
        return (0 until jahre).map { j ->
            val von = j * 12
            val bis = minOf(von + 12, monate)
            fun summe(f: (DarlehensMonat) -> Double) = verlaeufe.sumOf { v -> (von until bis).sumOf { i -> v.getOrNull(i)?.let(f) ?: 0.0 } }
            TilgungsJahr(
                jahr = j + 1,
                rateMonat = verlaeufe.sumOf { v -> v.getOrNull(von)?.rate ?: 0.0 },
                zinsen = summe { it.zins },
                tilgung = summe { it.tilgung },
                restschuld = verlaeufe.zip(darlehen).sumOf { (v, d) -> v.getOrNull(bis - 1)?.restschuld ?: if (v.isEmpty()) d.betrag else 0.0 },
                bindungsende = darlehen.filter { it.bindungMonate in (von + 1)..bis }.map { it.name },
            )
        }.takeWhile { it.jahr == 1 || it.zinsen + it.tilgung > 0.005 }
    }
}
