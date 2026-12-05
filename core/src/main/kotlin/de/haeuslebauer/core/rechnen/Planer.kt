package de.haeuslebauer.core.rechnen

import de.haeuslebauer.core.modell.Annahmen
import de.haeuslebauer.core.modell.Foerderprogramm
import de.haeuslebauer.core.modell.Haushalt
import de.haeuslebauer.core.modell.Konto
import de.haeuslebauer.core.modell.Kontotyp
import de.haeuslebauer.core.modell.Objekt
import de.haeuslebauer.core.modell.Optimierung
import de.haeuslebauer.core.modell.Rangfolge
import de.haeuslebauer.core.referenz.Referenz
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.ceil

/** Ergebnis für eine Kombination von Förderprogrammen bei einem Kaufmonat. */
data class Variante(
    val programme: Set<Foerderprogramm>,
    /** true, wenn mindestens ein Programm nur „unklar“ geprüft werden konnte (z. B. fehlender Steuerbescheid). */
    val unterVorbehalt: Boolean,
    val machbar: Boolean,
    /** Eigenkapital, das in die Finanzierung fließt. */
    val eigenkapital: Double,
    /** Rücklage für Unterdeckungen in der Überbrückungszeit. */
    val ueberbrueckung: Double,
    val finanzierung: Finanzierung?,
    val tragfaehigkeit: Tragfaehigkeit?,
    val gruende: List<String>,
    /** Zinsen in den ersten Jahren (Annahmen.zinskostenJahre). */
    val zinskosten: Double = 0.0,
    /** Warum weniger Eigenkapital nicht reicht (Gründe der Prüfung knapp unterhalb des Ergebnisses). */
    val engpass: List<String> = emptyList(),
    /** Rangfolge im Grundbuch, nur bei L-Bank-Förderung. */
    val rang: Rangfolge? = null,
) {
    /** Insgesamt anzusparender Betrag. */
    val benoetigt: Double get() = eigenkapital + ueberbrueckung
}

data class Auswertung(
    val kaufmonat: YearMonth,
    val kosten: Gesamtkosten,
    val foerderung: Map<Foerderprogramm, Foerderergebnis>,
    val varianten: List<Variante>,
    val optimierung: Optimierung = Optimierung.MIN_EIGENKAPITAL,
) {
    private fun kriterium(v: Variante): Double = when (optimierung) {
        Optimierung.MIN_EIGENKAPITAL -> v.benoetigt
        Optimierung.MIN_ZINSKOSTEN -> v.zinskosten
    }

    /** Beste machbare Variante ohne Vorbehalt. */
    val beste: Variante? get() = varianten.filter { it.machbar && !it.unterVorbehalt }.minByOrNull(::kriterium)
    /** Beste machbare Variante einschließlich solcher unter Vorbehalt. */
    val besteMitVorbehalt: Variante? get() = varianten.filter { it.machbar }.minByOrNull(::kriterium)

    /**
     * Variante für ein verfügbares Vermögen: Unter den Varianten, die sich damit bezahlen lassen, entscheidet die
     * Optimierung. Reicht das Vermögen für keine, gilt die mit der kleinsten Zielsparsumme – der Kauf wird also
     * nie verschoben, nur um Zinsen zu sparen. Varianten ohne Vorbehalt haben Vorrang.
     */
    fun waehle(verfuegbar: Double): Variante? {
        val machbar = varianten.filter { it.machbar }
        for (kandidaten in listOf(machbar.filter { !it.unterVorbehalt }, machbar)) {
            kandidaten.filter { it.benoetigt <= verfuegbar }.minByOrNull(::kriterium)?.let { return it }
        }
        for (kandidaten in listOf(machbar.filter { !it.unterVorbehalt }, machbar)) {
            kandidaten.minWithOrNull(compareBy<Variante> { it.benoetigt }.thenBy(::kriterium))?.let { return it }
        }
        return null
    }
}

class Planer(
    private val haushalt: Haushalt,
    private val ref: Referenz,
    private val annahmen: Annahmen,
    private val heute: YearMonth? = null,
) {
    private val pruefung = Foerderpruefung(haushalt, ref, annahmen, heute)
    private val aufbau = FinanzierungsAufbau(haushalt, ref, annahmen)

    /** Objekt zu den Preisen im [kaufmonat]: Kaufpreis, Grundstück und Sanierung steigen mit [Annahmen.preissteigerungJahr]. */
    fun objektIm(objekt: Objekt, kaufmonat: YearMonth): Objekt {
        val h = heute ?: return objekt
        if (annahmen.preissteigerungJahr == 0.0 || !kaufmonat.isAfter(h)) return objekt
        val jahre = java.time.temporal.ChronoUnit.MONTHS.between(h, kaufmonat) / 12.0
        val f = Math.pow(1 + annahmen.preissteigerungJahr, jahre)
        return objekt.copy(kaufpreis = objekt.kaufpreis * f, grundstueckspreis = objekt.grundstueckspreis * f, sanierungskosten = objekt.sanierungskosten * f)
    }

    fun werte(objektHeute: Objekt, kaufmonat: YearMonth, vermoegen: Vermoegen?): Auswertung {
        val objekt = objektIm(objektHeute, kaufmonat)
        val kosten = Kosten.berechne(objekt, ref, annahmen.kaufpreisFaktor)
        val foerderung = pruefung.alle(objekt, kaufmonat, vermoegen?.brutto)
        val bauspar = vermoegen?.wertVon(Kontotyp.BAUSPAR) ?: 0.0
        val varianten = kombinationen(foerderung).map { k ->
            minimalesEigenkapital(objekt, kosten, kaufmonat, k.programme, foerderung, bauspar, k.rang).copy(unterVorbehalt = k.vorbehalt)
        }.filter(::rangSinnvoll)
        return Auswertung(kaufmonat, kosten, foerderung, varianten, annahmen.optimierung)
    }

    data class Kombination(val programme: Set<Foerderprogramm>, val vorbehalt: Boolean, val rang: Rangfolge?)

    /** Alle sinnvollen Programmkombinationen; mit L-Bank je Rangfolge im Grundbuch eine eigene Kombination. */
    fun kombinationen(f: Map<Foerderprogramm, Foerderergebnis>): List<Kombination> {
        fun moeglich(p: Foerderprogramm) = f[p]?.status != Pruefstatus.NICHT_ZULAESSIG
        fun unklar(p: Foerderprogramm) = f[p]?.status == Pruefstatus.UNKLAR

        val kfw = listOf<Foerderprogramm?>(null) + listOf(Foerderprogramm.KFW_300, Foerderprogramm.KFW_308, Foerderprogramm.KFW_297).filter(::moeglich)
        val lbank = listOf<Foerderprogramm?>(null) + listOfNotNull(
            Foerderprogramm.LBANK_Z20.takeIf(::moeglich) ?: Foerderprogramm.LBANK_Z15.takeIf(::moeglich),
        )
        val extras = buildSet {
            if (annahmen.kfw124Nutzen) add(Foerderprogramm.KFW_124)
            if (annahmen.wohnenMitKindNutzen && moeglich(Foerderprogramm.LBANK_WOHNEN_MIT_KIND)) add(Foerderprogramm.LBANK_WOHNEN_MIT_KIND)
        }
        return kfw.flatMap { k -> lbank.map { l -> (setOfNotNull(k, l) + extras) } }
            .distinct()
            .flatMap { set ->
                val raenge: List<Rangfolge?> = if (set.any { it == Foerderprogramm.LBANK_Z15 || it == Foerderprogramm.LBANK_Z20 }) {
                    listOfNotNull(Rangfolge.LBANK_VOR_BANK, Rangfolge.LBANK_ERGAENZUNG.takeIf { annahmen.lbankErgaenzungNutzen }, Rangfolge.BANK_VOR_LBANK)
                } else listOf(null)
                raenge.map { Kombination(set, set.any(::unklar), it) }
            }
    }

    /**
     * Eine Rangfolge ist nur sinnvoll, wenn es das Darlehen gibt, um das es geht: „Bank erstrangig“ braucht ein
     * Darlehen der Hausbank (Bank oder KfW), „Ergänzungsfinanzierung“ braucht eine Ergänzungsfinanzierung.
     * Sonst wäre die Variante nur eine teurere Kopie von „L-Bank erstrangig“.
     */
    private fun rangSinnvoll(v: Variante): Boolean {
        val d = v.finanzierung?.darlehen ?: return true
        return when (v.rang) {
            Rangfolge.BANK_VOR_LBANK -> d.any { it.name == "Bankdarlehen" || it.programm in setOf(Foerderprogramm.KFW_300, Foerderprogramm.KFW_308, Foerderprogramm.KFW_297, Foerderprogramm.KFW_124) }
            Rangfolge.LBANK_ERGAENZUNG -> d.any { it.name == "L-Bank Ergänzungsfinanzierung" }
            else -> true
        }
    }

    /** Monate ab Kauf bis zur letzten bekannten Einkommensänderung, begrenzt auf [Annahmen.ueberbrueckungMaxMonate]. */
    fun ueberbrueckbareMonate(kaufmonat: YearMonth): Int {
        val letzte = haushalt.personen.flatMap { p -> p.einkommen.map { it.ab } }.filter { it.isAfter(kaufmonat) }.maxOrNull()
            ?: return 0
        val monate = java.time.temporal.ChronoUnit.MONTHS.between(kaufmonat, letzte).toInt()
        return minOf(monate, annahmen.ueberbrueckungMaxMonate)
    }

    private data class Pruefung(val ok: Boolean, val finanzierung: Finanzierung, val trag: Tragfaehigkeit?, val gruende: List<String>)

    private fun pruefe(
        objekt: Objekt, kosten: Gesamtkosten, kaufmonat: YearMonth, ek: Double,
        programme: Set<Foerderprogramm>, f: Map<Foerderprogramm, Foerderergebnis>, bauspar: Double, rang: Rangfolge?,
    ): Pruefung {
        val hoechst = f.mapValues { it.value.hoechstbetrag }
        val fin = aufbau.baue(objekt, kosten, ek, programme, hoechst, bauspar, rang)
        val gruende = mutableListOf<String>()
        if (annahmen.nebenkostenAusEigenkapital && ek < kosten.nebenkosten - 0.5)
            gruende += "Kaufnebenkosten (${eur(kosten.nebenkosten)}) müssen aus Eigenkapital kommen."
        val lbank = programme.any { it == Foerderprogramm.LBANK_Z15 || it == Foerderprogramm.LBANK_Z20 }
        if (lbank) {
            val anteil = if (rang == Rangfolge.BANK_VOR_LBANK) ref.lbank.z15.eigenkapitalMinAnteilNachrang else ref.lbank.z15.eigenkapitalMinAnteil
            val min = anteil * kosten.summe
            if (ek < min - 0.5) gruende += "L-Bank verlangt ${if (rang == Rangfolge.BANK_VOR_LBANK) "im zweiten Rang" else "im ersten Rang"} mindestens ${(anteil * 100).toInt()} % Eigenkapital (${eur(min)})."
        }
        if (fin.beleihung > annahmen.maxBeleihung + 1e-9)
            gruende += "Beleihung ${(fin.beleihung * 100).toInt()} % über dem Maximum von ${(annahmen.maxBeleihung * 100).toInt()} %."
        var trag: Tragfaehigkeit? = null
        if (fin.darlehen.isNotEmpty()) {
            val hr = Haushaltsrechnung(haushalt, objekt, ref, annahmen.bankVariante)
            trag = TragfaehigkeitsPruefung.pruefe(fin.darlehen, kaufmonat, hr, annahmen, ueberbrueckbareMonate(kaufmonat))
            if (!trag.dauerhaftTragbar) {
                val m = trag.verlauf.drop(ueberbrueckbareMonate(kaufmonat)).minBy { it.differenz }
                gruende += if (m.tragbar <= 0) {
                    "Im ${monatText(m.monat)} bleibt laut Haushaltsrechnung nichts für eine Kreditrate übrig (${eur(m.tragbar)}). Einkommen und Ausgaben im Haushalt prüfen."
                } else {
                    "Rate ${eur(m.rate)} übersteigt im ${monatText(m.monat)} die tragbare Rate von ${eur(m.tragbar)}."
                }
            }
            if (lbank) {
                val lb = LBankBelastung(haushalt, objekt, ref)
                val monat = lb.pruefmonat(kaufmonat, annahmen.lbankRueckkehrAnrechnen, ueberbrueckbareMonate(kaufmonat) + 1)
                if (!lb.tragbar(fin.darlehen, monat)) gruende += "Belastung über dem Höchstwert der L-Bank-Belastungstabelle."
            }
        }
        return Pruefung(gruende.isEmpty(), fin, trag, gruende)
    }

    /** Kleinstes Eigenkapital (auf 100 € gerundet), bei dem die Kombination machbar ist. */
    fun minimalesEigenkapital(
        objekt: Objekt, kosten: Gesamtkosten, kaufmonat: YearMonth,
        programme: Set<Foerderprogramm>, f: Map<Foerderprogramm, Foerderergebnis>, bauspar: Double, rang: Rangfolge? = null,
    ): Variante {
        val obergrenze = kosten.summe
        val maxPruefung = pruefe(objekt, kosten, kaufmonat, obergrenze, programme, f, bauspar, rang)
        // Förderprogramme brauchen ein Darlehen; ganz ohne Darlehen ist eine Kombination mit Förderung sinnlos.
        if (!maxPruefung.ok) {
            return Variante(programme, false, false, obergrenze, 0.0, maxPruefung.finanzierung, maxPruefung.trag, maxPruefung.gruende, rang = rang)
        }
        var lo = 0.0
        var hi = obergrenze
        var bester = maxPruefung
        if (pruefe(objekt, kosten, kaufmonat, 0.0, programme, f, bauspar, rang).let { if (it.ok) { bester = it; true } else false }) {
            hi = 0.0
        } else {
            while (hi - lo > 50) {
                val mid = (lo + hi) / 2
                val p = pruefe(objekt, kosten, kaufmonat, mid, programme, f, bauspar, rang)
                if (p.ok) { hi = mid; bester = p } else lo = mid
            }
        }
        val ek = ceil(hi / 100) * 100
        val p = pruefe(objekt, kosten, kaufmonat, ek, programme, f, bauspar, rang).takeIf { it.ok } ?: bester
        val ueber = p.trag?.ueberbrueckungsbedarf ?: 0.0
        val foerderOhneDarlehen = programme.filter { prog -> p.finanzierung.darlehen.none { it.programm == prog } }
        val gruende = foerderOhneDarlehen.map { "${it.anzeige} wird bei diesem Eigenkapital nicht gebraucht." }
        val zinsen = p.finanzierung.zinskosten(annahmen.zinskostenJahre * 12, annahmen.anschlusszins)
        val engpass = if (ek > 0) pruefe(objekt, kosten, kaufmonat, ek - 100, programme, f, bauspar, rang).gruende else emptyList()
        return Variante(programme, false, true, p.finanzierung.eigenkapital, ceil(ueber / 100) * 100, p.finanzierung, p.trag, gruende, zinsen, engpass, rang)
    }
}

enum class Machbarkeit { MACHBAR, KNAPP, NICHT_MACHBAR, UNMOEGLICH }

data class ZeitstrahlPunkt(
    val kaufmonat: YearMonth,
    val auswertung: Auswertung,
    val vermoegen: Vermoegen,
) {
    val variante: Variante? get() = auswertung.waehle(vermoegen.netto)
    val benoetigt: Double? get() = variante?.benoetigt
    /** Kleinste Zielsparsumme aller machbaren Varianten: ab diesem Vermögen ist der Kauf möglich. */
    val mindestens: Double? get() = auswertung.varianten.filter { it.machbar }.minOfOrNull { it.benoetigt }
    val differenz: Double? get() = benoetigt?.let { vermoegen.netto - it }
    val status: Machbarkeit get() {
        val b = benoetigt ?: return Machbarkeit.UNMOEGLICH
        return when {
            vermoegen.netto >= b -> Machbarkeit.MACHBAR
            vermoegen.netto >= b * 0.95 -> Machbarkeit.KNAPP
            else -> Machbarkeit.NICHT_MACHBAR
        }
    }
}

class Zeitstrahl(
    private val haushalt: Haushalt,
    private val konten: List<Konto>,
    private val ref: Referenz,
    private val annahmen: Annahmen,
    private val heute: LocalDate,
) {
    private val planer = Planer(haushalt, ref, annahmen, YearMonth.from(heute))
    private val prognose = Sparprognose(konten, ref, annahmen, heute)

    /** Kaltmiete von heute bis zum Monat vor dem [kaufmonat]. */
    fun mieteBis(kaufmonat: YearMonth): Double {
        val monate = java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(heute), kaufmonat).coerceAtLeast(0)
        return haushalt.mieteMonat * monate
    }

    fun punkt(objekt: Objekt, kaufmonat: YearMonth): ZeitstrahlPunkt {
        val vermoegen = prognose.verfuegbarFuerKauf(kaufmonat)
        return ZeitstrahlPunkt(kaufmonat, planer.werte(objekt, kaufmonat, vermoegen), vermoegen)
    }

    fun berechne(objekt: Objekt, von: YearMonth, monate: Int, schritt: Int = 1): List<ZeitstrahlPunkt> =
        (0 until monate step schritt).map { punkt(objekt, von.plusMonths(it.toLong())) }

    /** Mehrere Objekte auf demselben Zeitstrahl. */
    fun berechneMehrere(objekte: List<Objekt>, von: YearMonth, monate: Int, schritt: Int = 1): Map<Objekt, List<ZeitstrahlPunkt>> =
        objekte.associateWith { berechne(it, von, monate, schritt) }

    fun fruehesterKauf(objekt: Objekt, von: YearMonth, monate: Int): ZeitstrahlPunkt? =
        (0 until monate).asSequence().map { punkt(objekt, von.plusMonths(it.toLong())) }.firstOrNull { it.status == Machbarkeit.MACHBAR }

    /**
     * Umkehrrechnung: höchster Kaufpreis (auf 1.000 € gerundet), der in [kaufmonat] mit dem prognostizierten Vermögen machbar ist.
     * Grundstücks- und Sanierungsanteil werden proportional skaliert.
     */
    fun hoechsterKaufpreis(vorlage: Objekt, kaufmonat: YearMonth, obergrenze: Double = 3_000_000.0): Double? {
        val vermoegen = prognose.verfuegbarFuerKauf(kaufmonat)
        fun machbar(preis: Double): Boolean {
            val f = preis / vorlage.kaufpreis
            val o = vorlage.copy(kaufpreis = preis, grundstueckspreis = vorlage.grundstueckspreis * f, sanierungskosten = vorlage.sanierungskosten * f)
            val v = planer.werte(o, kaufmonat, vermoegen).waehle(vermoegen.netto) ?: return false
            return v.benoetigt <= vermoegen.netto
        }
        if (!machbar(10_000.0)) return null
        var lo = 10_000.0
        var hi = obergrenze
        while (hi - lo > 1_000) {
            val mid = (lo + hi) / 2
            if (machbar(mid)) lo = mid else hi = mid
        }
        return kotlin.math.floor(lo / 1000) * 1000
    }
}

internal fun monatText(m: YearMonth): String = "%02d/%d".format(m.monthValue, m.year)
