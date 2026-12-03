package de.haeuslebauer.core.rechnen

import de.haeuslebauer.core.modell.Annahmen
import de.haeuslebauer.core.modell.BankVariante
import de.haeuslebauer.core.modell.Energiestandard
import de.haeuslebauer.core.modell.Haushalt
import de.haeuslebauer.core.modell.Objekt
import de.haeuslebauer.core.modell.Objektart
import de.haeuslebauer.core.referenz.Referenz
import java.time.YearMonth
import kotlin.math.floor
import kotlin.math.max

/** Haushaltsrechnung nach Bank-Pauschalen. */
class Haushaltsrechnung(
    private val haushalt: Haushalt,
    private val objekt: Objekt,
    private val ref: Referenz,
    private val variante: BankVariante,
) {
    private val einkommen = Einkommen(haushalt, ref)
    private val hr = ref.haushaltsrechnung

    fun lebenshaltung(monat: YearMonth): Double {
        val erwachsene = haushalt.personen.size
        val kinder = haushalt.kinder.count { !it.geburt.isAfter(monat.atEndOfMonth()) }
        return when (variante) {
            BankVariante.VERMITTLER -> hr.vermittler.erstePerson + hr.vermittler.weiterePerson * (erwachsene + kinder - 1)
            BankVariante.VORSICHTIG -> hr.vorsichtig.erstePerson + hr.vorsichtig.partner * (erwachsene - 1) + hr.vorsichtig.kind * kinder
            BankVariante.EINKOMMENSABHAENGIG -> {
                val e = hr.einkommensabhaengig
                val netto = einkommen.nettoMonat(monat)
                val band = e.baender.first { it.nettoBis == null || netto <= it.nettoBis }
                val basis = if (erwachsene >= 2) band.paar else band.paar * e.einzelpersonAnteil
                basis + (if (kinder >= 1) band.ersteKind else 0.0) + band.weiteresKind * max(0, kinder - 1)
            }
        }
    }

    fun bewirtschaftung(): Double {
        val q = hr.bewirtschaftungProQmMonat
        var satz = when {
            objekt.art == Objektart.NEUBAU -> q.neubau
            objekt.baujahr != null && objekt.baujahr < hr.altbauAbBaujahrVor -> q.altbau
            else -> q.bestand
        }
        if (variante == BankVariante.EINKOMMENSABHAENGIG) satz = max(satz, hr.einkommensabhaengig.bewirtschaftungMinProQm)
        return satz * objekt.wohnflaeche
    }

    fun kfz(): Double = haushalt.fahrzeuge * when (variante) {
        BankVariante.VERMITTLER -> hr.vermittler.kfzProFahrzeug
        BankVariante.VORSICHTIG -> hr.vorsichtig.kfzProFahrzeug
        BankVariante.EINKOMMENSABHAENGIG -> hr.einkommensabhaengig.kfzProFahrzeug
    }

    /** Frei verfügbarer Überschuss vor Kreditrate. */
    fun ueberschuss(monat: YearMonth): Double =
        einkommen.nettoMonat(monat) + einkommen.kindergeldMonat(monat) -
            lebenshaltung(monat) - bewirtschaftung() - haushalt.pkvMonat - kfz() - haushalt.sonstigeRatenMonat

    /** Höchste tragbare Kreditrate (Überschuss abzüglich Reserve). */
    fun tragbareRate(monat: YearMonth): Double = ueberschuss(monat) * (1 - hr.reserveAnteil)
}

data class TragfaehigkeitMonat(val monat: YearMonth, val rate: Double, val tragbar: Double) {
    val differenz: Double get() = tragbar - rate
}

data class Tragfaehigkeit(
    val verlauf: List<TragfaehigkeitMonat>,
    /** Summe der Unterdeckungen in der Überbrückungszeit; muss zusätzlich als Rücklage angespart sein. */
    val ueberbrueckungsbedarf: Double,
    /** Nach der Überbrückungszeit in jedem geprüften Monat tragbar. */
    val dauerhaftTragbar: Boolean,
    val schlechtesterMonat: TragfaehigkeitMonat?,
    /** Differenz im ersten Monat nach Ende der Bank-Zinsbindung (zum Anschlusszins). */
    val anschlussDifferenz: Double?,
)

object TragfaehigkeitsPruefung {
    /**
     * [ueberbrueckbareMonate]: In so vielen Monaten ab Kauf darf eine Unterdeckung aus einer Rücklage gedeckt werden;
     * danach muss die Rate in jedem Monat des Prüfzeitraums tragbar sein.
     */
    fun pruefe(
        darlehen: List<Darlehen>,
        kaufmonat: YearMonth,
        haushaltsrechnung: Haushaltsrechnung,
        annahmen: Annahmen,
        ueberbrueckbareMonate: Int,
    ): Tragfaehigkeit {
        val pruefMonate = annahmen.tragfaehigkeitPruefJahre * 12
        val anschlussIndex = annahmen.bankZinsbindungJahre * 12
        val horizont = max(pruefMonate, anschlussIndex + 1)
        val raten = DoubleArray(horizont)
        darlehen.forEach { d -> d.simuliere(horizont, annahmen.anschlusszins).forEach { raten[it.index] += it.rate } }

        val verlauf = (0 until pruefMonate).map { i ->
            val m = kaufmonat.plusMonths(i.toLong())
            TragfaehigkeitMonat(m, raten[i], haushaltsrechnung.tragbareRate(m))
        }
        val ueber = verlauf.take(ueberbrueckbareMonate).sumOf { max(0.0, -it.differenz) }
        val dauerhaft = verlauf.drop(ueberbrueckbareMonate).all { it.differenz >= -0.005 }
        val anschluss = if (darlehen.isEmpty()) null else {
            val m = kaufmonat.plusMonths(anschlussIndex.toLong())
            haushaltsrechnung.tragbareRate(m) - raten[anschlussIndex]
        }
        return Tragfaehigkeit(verlauf, ueber, dauerhaft, verlauf.minByOrNull { it.differenz }, anschluss)
    }
}

/** Tragfähigkeitsprüfung der L-Bank nach Belastungstabelle (Anlage 4, Richtlinie 1.7). */
class LBankBelastung(
    private val haushalt: Haushalt,
    private val objekt: Objekt,
    private val ref: Referenz,
) {
    private val b = ref.lbank.belastung
    private val einkommen = Einkommen(haushalt, ref)

    /** Tabellenwert für Bruttoeinkommen und Haushaltsgröße; null = keine Belastung zulässig. */
    fun tabellenwert(brutto: Double, personen: Int): Double? {
        val t = b.tabelle
        val spalte = minOf(personen, 6) - 1
        val basis: Double? = if (brutto > t.bruttoBis.last()) {
            t.werte.last()[spalte]?.let { it + b.zuschlagJe100UeberTabelle * floor((brutto - t.bruttoBis.last()) / 100) }
        } else {
            val zeile = t.bruttoBis.indexOfFirst { brutto <= it }
            t.werte[zeile][spalte]
        }
        return basis?.let { it - b.abzugJeWeiterePersonUeber6 * max(0, personen - 6) }
    }

    fun maxBelastung(monat: YearMonth): Double {
        val personen = haushalt.personenzahl(monat.atDay(1))
        val tab = tabellenwert(einkommen.lbankBelastungsBrutto(monat), personen) ?: return 0.0
        return tab + einkommen.kindergeldMonat(monat) - haushalt.sonstigeRatenMonat
    }

    fun bewirtschaftung(): Double {
        val satz = when {
            objekt.art == Objektart.NEUBAU && (objekt.energiestandard == Energiestandard.EH40 || objekt.energiestandard == Energiestandard.EH40_QNG) -> b.bewirtschaftungProQmJahr.energiesparhaus
            objekt.art == Objektart.NEUBAU -> b.bewirtschaftungProQmJahr.neubau
            else -> b.bewirtschaftungProQmJahr.bestand
        }
        return satz * objekt.wohnflaeche / 12
    }

    fun belastungVorhaben(darlehen: List<Darlehen>): Double =
        darlehen.sumOf { d ->
            val rate = d.hoechsteRateInBindung
            if (d.bindungMonate < b.mindestBindungJahre * 12) max(rate, d.betrag * b.fiktiveAnnuitaetKurzeBindung / 12) else rate
        } + bewirtschaftung()

    fun tragbar(darlehen: List<Darlehen>, monat: YearMonth): Boolean = belastungVorhaben(darlehen) <= maxBelastung(monat)

    /**
     * Prüfmonat für die Tragfähigkeit: mit [rueckkehrAnrechnen] der Monat mit dem höchsten Einkommen
     * innerhalb von [fensterMonate] ab Kauf (Einkommen nach Elternzeit darf hinzugerechnet werden).
     */
    fun pruefmonat(kaufmonat: YearMonth, rueckkehrAnrechnen: Boolean, fensterMonate: Int): YearMonth =
        if (!rueckkehrAnrechnen) kaufmonat
        else (0 until fensterMonate).map { kaufmonat.plusMonths(it.toLong()) }.maxBy { einkommen.lbankBelastungsBrutto(it) }
}
