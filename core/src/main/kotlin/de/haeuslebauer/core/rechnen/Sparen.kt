package de.haeuslebauer.core.rechnen

import de.haeuslebauer.core.modell.Annahmen
import de.haeuslebauer.core.modell.Konto
import de.haeuslebauer.core.modell.Kontotyp
import de.haeuslebauer.core.referenz.Referenz
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.pow

data class KontoWert(val konto: Konto, val wert: Double, val einstand: Double) {
    val gewinn: Double get() = wert - einstand
}

data class Vermoegen(val konten: List<KontoWert>, val steuerAufGewinne: Double) {
    val brutto: Double get() = konten.sumOf { it.wert }
    /** Nach Abgeltungsteuer auf Depotgewinne bei Verkauf. */
    val netto: Double get() = brutto - steuerAufGewinne
    fun wertVon(typ: Kontotyp): Double = konten.filter { it.konto.typ == typ }.sumOf { it.wert }
}

/**
 * Projiziert Kontostände ab dem letzten erfassten Stand mit Sparrate und Rendite.
 * Konten ohne Stand starten bei 0 am [heute].
 */
class Sparprognose(
    private val konten: List<Konto>,
    private val ref: Referenz,
    private val annahmen: Annahmen,
    private val heute: LocalDate,
) {
    fun kontoAm(konto: Konto, tag: LocalDate): KontoWert {
        val stand = konto.letzterStandBis(tag)
        val start = stand?.datum ?: heute
        var wert = stand?.betrag ?: 0.0
        var einstand = stand?.einstandswert ?: wert
        val monate = if (tag.isAfter(start)) ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(tag)).toInt() else 0
        val faktor = (1 + konto.renditeJahr * annahmen.renditeFaktor).pow(1.0 / 12)
        repeat(monate) {
            wert = wert * faktor + konto.sparrateMonat
            einstand += konto.sparrateMonat
        }
        return KontoWert(konto, wert, einstand)
    }

    /** Vermögen zum Ende des Vormonats von [monat] (verfügbar für einen Kauf in [monat]). */
    fun verfuegbarFuerKauf(monat: YearMonth): Vermoegen = am(monat.minusMonths(1).atEndOfMonth())

    fun am(tag: LocalDate): Vermoegen {
        val werte = konten.map { kontoAm(it, tag) }
        val s = ref.steuer
        val steuerpflichtig = werte.filter { it.konto.typ == Kontotyp.DEPOT }
            .sumOf { max(0.0, it.gewinn) * (1 - s.teilfreistellungAktienfonds * it.konto.aktienfondsAnteil) }
        val basis = max(0.0, steuerpflichtig - s.sparerPauschbetragPaar)
        val steuer = basis * s.abgeltungsteuer * (1 + s.soli + annahmen.kirchensteuer)
        return Vermoegen(werte, steuer)
    }
}

/** Festgehaltener Sparplan: Kontostände und Sparraten zum [stichtag]. */
@kotlinx.serialization.Serializable
data class Sparplan(
    @kotlinx.serialization.Serializable(with = de.haeuslebauer.core.modell.LocalDateSerializer::class) val stichtag: LocalDate,
    val konten: List<Konto>,
)

data class PlanIstPunkt(val monat: YearMonth, val plan: Double, val ist: Double?)

object PlanIst {
    /** Plan aus dem festgehaltenen Sparplan, Ist aus den tatsächlich erfassten Ständen (letzter Stand bis Monatsende). */
    fun verlauf(plan: Sparplan, aktuelleKonten: List<Konto>, ref: Referenz, annahmen: Annahmen, bis: YearMonth, heute: LocalDate): List<PlanIstPunkt> {
        val planPrognose = Sparprognose(plan.konten.map { k -> k.copy(staende = k.letzterStandBis(plan.stichtag)?.let { listOf(it) } ?: emptyList()) }, ref, annahmen, plan.stichtag)
        val punkte = mutableListOf<PlanIstPunkt>()
        var m = YearMonth.from(plan.stichtag)
        while (!m.isAfter(bis)) {
            val ende = m.atEndOfMonth()
            val ist = if (ende.isAfter(heute) && m != YearMonth.from(heute)) null
            else aktuelleKonten.mapNotNull { it.letzterStandBis(ende)?.betrag }.takeIf { it.isNotEmpty() }?.sum()
            punkte += PlanIstPunkt(m, planPrognose.am(ende).brutto, ist)
            m = m.plusMonths(1)
        }
        return punkte
    }
}
