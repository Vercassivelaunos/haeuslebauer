package de.haeuslebauer.core.rechnen

import de.haeuslebauer.core.modell.Annahmen
import de.haeuslebauer.core.modell.Energiestandard
import de.haeuslebauer.core.modell.Foerderprogramm
import de.haeuslebauer.core.modell.Haushalt
import de.haeuslebauer.core.modell.Objekt
import de.haeuslebauer.core.modell.Objektart
import de.haeuslebauer.core.referenz.KfwFamilienprogramm
import de.haeuslebauer.core.referenz.Referenz
import java.time.YearMonth

enum class Pruefstatus { ZULAESSIG, NICHT_ZULAESSIG, UNKLAR }

/** Ein einzelner Prüfpunkt; [erfuellt] = null heißt: Daten fehlen. */
data class Pruefpunkt(val text: String, val erfuellt: Boolean?)

data class Foerderergebnis(
    val programm: Foerderprogramm,
    val antragsmonat: YearMonth,
    val punkte: List<Pruefpunkt>,
    val hoechstbetrag: Double,
    val hinweise: List<String> = emptyList(),
) {
    val status: Pruefstatus = when {
        punkte.any { it.erfuellt == false } -> Pruefstatus.NICHT_ZULAESSIG
        punkte.any { it.erfuellt == null } -> Pruefstatus.UNKLAR
        else -> Pruefstatus.ZULAESSIG
    }
    val zulaessig: Boolean get() = status == Pruefstatus.ZULAESSIG
}

class Foerderpruefung(
    private val haushalt: Haushalt,
    private val ref: Referenz,
    private val annahmen: Annahmen,
    /** Aktueller Monat; liegt der nötige Antragsmonat davor, ist das Programm nicht mehr erreichbar. null = nicht prüfen. */
    private val heute: YearMonth? = null,
) {
    private val einkommen = Einkommen(haushalt, ref)

    /** Monate zwischen Antrag und Kaufvertrag; bei der L-Bank (Z15/Z20) wegen der Bearbeitungszeit länger. */
    fun vorlaufMonate(programm: Foerderprogramm): Int = when (programm) {
        Foerderprogramm.LBANK_Z15, Foerderprogramm.LBANK_Z20 -> annahmen.lbankVorlaufMonate
        else -> annahmen.antragVorlaufMonate
    }

    /**
     * Prüft alle Programme für einen Kauf im [kaufmonat].
     * [vermoegen] = voraussichtliches Gesamtvermögen bei Antrag (für die Z15-Vermögensgrenze), null = nicht prüfen.
     */
    fun alle(objekt: Objekt, kaufmonat: YearMonth, vermoegen: Double? = null): Map<Foerderprogramm, Foerderergebnis> =
        Foerderprogramm.entries.associateWith { pruefe(it, objekt, kaufmonat, vermoegen) }

    fun pruefe(programm: Foerderprogramm, objekt: Objekt, kaufmonat: YearMonth, vermoegen: Double? = null): Foerderergebnis {
        val antrag = kaufmonat.minusMonths(vorlaufMonate(programm).toLong())
        val ergebnis = when (programm) {
            Foerderprogramm.KFW_300 -> kfwFamilie(programm, ref.kfw.p300, objekt, antrag)
            Foerderprogramm.KFW_308 -> kfwFamilie(programm, ref.kfw.p308, objekt, antrag)
            Foerderprogramm.KFW_297 -> kfw297(objekt, antrag)
            Foerderprogramm.KFW_124 -> Foerderergebnis(programm, antrag, listOf(Pruefpunkt("Keine Einkommens-, Kinder- oder Energievorgaben", true)), ref.kfw.p124.hoechstbetrag)
            Foerderprogramm.LBANK_Z15 -> z15(programm, objekt, antrag, vermoegen)
            Foerderprogramm.LBANK_Z20 -> z15(programm, objekt, antrag, vermoegen)
            Foerderprogramm.LBANK_WOHNEN_MIT_KIND -> wohnenMitKind(antrag)
        }
        if (heute == null) return ergebnis
        val frist = Pruefpunkt(
            "Antrag ${vorlaufMonate(programm)} Monate vor dem Kauf, also bis ${monatText(antrag)} (heute ${monatText(heute)})",
            !antrag.isBefore(heute),
        )
        return ergebnis.copy(punkte = listOf(frist) + ergebnis.punkte)
    }

    private fun kindPunkt(antrag: YearMonth): Pruefpunkt {
        val n = einkommen.kinderUnter18(antrag.atDay(1))
        return Pruefpunkt("Kinder unter 18 bei Antrag ($antrag): $n (mindestens 1 nötig)", n >= 1)
    }

    private fun kfwFamilie(programm: Foerderprogramm, p: KfwFamilienprogramm, objekt: Objekt, antrag: YearMonth): Foerderergebnis {
        val punkte = mutableListOf<Pruefpunkt>()
        val hinweise = mutableListOf<String>()
        punkte += kindPunkt(antrag)
        punkte += Pruefpunkt("Kein vorhandenes Wohneigentum in Deutschland", !haushalt.wohneigentumVorhanden)

        val qng = objekt.energiestandard == Energiestandard.EH40_QNG
        if (programm == Foerderprogramm.KFW_300) {
            val ok = objekt.art == Objektart.NEUBAU &&
                (objekt.energiestandard == Energiestandard.EH40 || objekt.energiestandard == Energiestandard.EH40_QNG)
            punkte += Pruefpunkt("Neubau im Standard EH40 mit Lebenszyklusanforderung", ok)
        } else {
            val klasse = objekt.energieklasse?.uppercase()
            val ok = objekt.art == Objektart.BESTAND && klasse != null && klasse in p.energieklassen
            punkte += Pruefpunkt("Bestandsobjekt mit Energieklasse ${p.energieklassen.joinToString("/")} (Objekt: ${klasse ?: "unbekannt"})", ok)
            hinweise += "Sanierungspflicht innerhalb von ${p.sanierungFristMonate} Monaten: EH 85 EE oder alle vier Einzelmaßnahmen (Heizung, Fenster, Außenwand, Dach)."
            if (objekt.sanierungskosten <= 0) hinweise += "Für das Objekt sind keine Sanierungskosten eingeplant."
        }

        val kinder = einkommen.kinderUnter18(antrag.atDay(1))
        val grenze = p.einkommensgrenzeBasis + p.einkommensgrenzeJeWeiteresKind * maxOf(0, kinder - 1)
        val jahre = listOf(antrag.year - 2, antrag.year - 3)
        val werte = jahre.map { haushalt.zuVersteuerndesEinkommen[it] }
        if (werte.any { it == null }) {
            val fehlend = jahre.filterIndexed { i, _ -> werte[i] == null }
            punkte += Pruefpunkt("Zu versteuerndes Einkommen ${fehlend.joinToString(" und ")} fehlt (Durchschnitt ${jahre.sorted().joinToString("/")} ≤ ${eur(grenze)})", null)
        } else {
            val schnitt = werte.sumOf { it!!.betrag } / 2
            punkte += Pruefpunkt("Ø zu versteuerndes Einkommen ${jahre.sorted().joinToString("/")}: ${eur(schnitt)} ≤ ${eur(grenze)}", schnitt <= grenze)
            if (werte.any { it!!.geschaetzt }) hinweise += "Einkommen enthält geschätzte Werte; maßgeblich sind die Steuerbescheide."
        }

        val stufe = p.hoechstbetrag.firstOrNull { kinder <= it.kinderBis } ?: p.hoechstbetrag.last()
        return Foerderergebnis(programm, antrag, punkte, if (qng) stufe.betragQng else stufe.betrag, hinweise)
    }

    private fun kfw297(objekt: Objekt, antrag: YearMonth): Foerderergebnis {
        val ok = objekt.art == Objektart.NEUBAU &&
            (objekt.energiestandard == Energiestandard.EH40 || objekt.energiestandard == Energiestandard.EH40_QNG)
        val p = ref.kfw.p297
        val hoechst = if (objekt.energiestandard == Energiestandard.EH40_QNG) p.hoechstbetragQng ?: p.hoechstbetrag else p.hoechstbetrag
        return Foerderergebnis(
            Foerderprogramm.KFW_297, antrag,
            listOf(Pruefpunkt("Neubau im Standard EH40 (EH55 seit 01.12.2026 geschlossen)", ok)),
            hoechst,
            listOf("Nicht mit KfW 300 für dasselbe Objekt kombinierbar."),
        )
    }

    /** Einkommen für die Z15-Grenze: Stand am Ende des 12-Monats-Fensters, für volle 12 Monate (bekannte Änderungen). */
    fun z15Einkommen(antrag: YearMonth): Double {
        val ende = antrag.plusMonths(11)
        return einkommen.bruttoMonat(ende) * 12 - einkommen.werbungskostenJahr(ende)
    }

    fun z15Grenze(personen: Int): Double {
        val z = ref.lbank.z15
        return z.einkommensgrenzeBis2Personen + z.einkommensgrenzeJeWeiterePerson * maxOf(0, personen - 2)
    }

    fun z15Hoechstbetrag(kinder: Int): Double {
        val z = ref.lbank.z15
        return when {
            kinder <= 0 -> z.hoechstbetragSockel
            kinder <= z.hoechstbetragNachKindern.size -> z.hoechstbetragNachKindern[kinder - 1]
            else -> z.hoechstbetragNachKindern.last() + z.hoechstbetragJeWeiteresKind * (kinder - z.hoechstbetragNachKindern.size)
        }
    }

    private fun z15(programm: Foerderprogramm, objekt: Objekt, antrag: YearMonth, vermoegen: Double?): Foerderergebnis {
        val z = ref.lbank.z15
        val punkte = mutableListOf<Pruefpunkt>()
        val hinweise = mutableListOf<String>()
        val stichtag = antrag.atDay(1)
        punkte += kindPunkt(antrag)

        when (objekt.art) {
            Objektart.NEUBAU -> {
                val std = objekt.energiestandard
                if (programm == Foerderprogramm.LBANK_Z20) {
                    punkte += Pruefpunkt("Neubau als Energiesparhaus (EH40)", std == Energiestandard.EH40 || std == Energiestandard.EH40_QNG)
                } else {
                    punkte += Pruefpunkt("Neubau mindestens „Neubaustandard Plus“ (EH55)", std != null && std != Energiestandard.GEG)
                }
            }
            Objektart.BESTAND -> {
                if (programm == Foerderprogramm.LBANK_Z20) punkte += Pruefpunkt("Z20 nur für Neubau", false)
                else punkte += Pruefpunkt("Gebrauchterwerb (Gebäude älter als 4 Jahre)", true)
            }
        }

        val personen = haushalt.personenzahl(stichtag)
        val grenze = z15Grenze(personen)
        val ek = z15Einkommen(antrag)
        punkte += Pruefpunkt("Einkommen der 12 Monate ab Antrag (Brutto − Werbungskosten): ${eur(ek)} ≤ ${eur(grenze)} ($personen Personen)", ek <= grenze)
        val ende = antrag.plusMonths(11)
        val aenderungen = haushalt.personen.flatMap { p -> p.einkommen.filter { it.ab.isAfter(antrag) && !it.ab.isAfter(ende) }.map { p.name to it } }
        aenderungen.forEach { (name, phase) ->
            hinweise += "Einkommensänderung bei $name ab ${phase.ab} liegt im 12-Monats-Fenster und zählt für volle 12 Monate."
        }

        if (personen >= 4) {
            val max = z.wohnflaecheMax4Personen + z.wohnflaecheMaxJeWeiterePerson * (personen - 4)
            val min = z.wohnflaecheMin4Personen
            punkte += Pruefpunkt("Wohnfläche ${objekt.wohnflaeche.toInt()} m² zwischen ${min.toInt()} und ${max.toInt()} m²", objekt.wohnflaeche in min..max)
        } else {
            hinweise += "Wohnflächengrenzen für $personen Personen nicht hinterlegt; bei der Förderstelle erfragen."
        }

        if (vermoegen != null) {
            val g = Kosten.berechne(objekt, ref, annahmen.kaufpreisFaktor).summe
            punkte += Pruefpunkt("Vermögen ${eur(vermoegen)} ≤ ${(z.vermoegenMaxAnteil * 100).toInt()} % der Gesamtkosten (${eur(g * z.vermoegenMaxAnteil)})", vermoegen <= g * z.vermoegenMaxAnteil)
        }

        hinweise += "Antrag muss vor Kauf- bzw. Bauvertrag vollständig bei der Wohnraumförderungsstelle sein."
        var hoechst = z15Hoechstbetrag(einkommen.kinderUnter18(stichtag))
        if (programm == Foerderprogramm.LBANK_Z20) hoechst += ref.lbank.z20.zusatzbetrag
        return Foerderergebnis(programm, antrag, punkte, hoechst, hinweise)
    }

    private fun wohnenMitKind(antrag: YearMonth): Foerderergebnis {
        val w = ref.lbank.wohnenMitKind
        val einkuenfte = einkommen.bruttoMonat(antrag) * 12 - einkommen.werbungskostenJahr(antrag)
        return Foerderergebnis(
            Foerderprogramm.LBANK_WOHNEN_MIT_KIND, antrag,
            listOf(
                kindPunkt(antrag),
                Pruefpunkt("Summe positiver Einkünfte ca. ${eur(einkuenfte)} ≤ ${eur(w.einkommensgrenzeFamilie)}", einkuenfte <= w.einkommensgrenzeFamilie),
            ),
            w.maxBetrag,
            listOf("Maßgeblich ist der letzte Steuerbescheid; hier aus dem aktuellen Einkommen geschätzt."),
        )
    }
}

internal fun eur(betrag: Double): String = "%,.0f €".format(java.util.Locale.GERMANY, betrag)
