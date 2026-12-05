package de.haeuslebauer.core.rechnen

import de.haeuslebauer.core.modell.Annahmen
import de.haeuslebauer.core.modell.Foerderprogramm
import de.haeuslebauer.core.modell.Haushalt
import de.haeuslebauer.core.modell.Objekt
import de.haeuslebauer.core.modell.Rangfolge
import de.haeuslebauer.core.referenz.KreditVariante
import de.haeuslebauer.core.referenz.Referenz
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

data class Finanzierung(
    val programme: Set<Foerderprogramm>,
    val kosten: Gesamtkosten,
    val eigenkapital: Double,
    val darlehen: List<Darlehen>,
    /** Summe aller Darlehen / (Kaufpreis + Sanierung). */
    val beleihung: Double,
    val hinweise: List<String>,
) {
    val darlehenssumme: Double get() = darlehen.sumOf { it.betrag }
    val anfangsrate: Double get() = darlehen.sumOf { it.rateTilgungsfrei.takeIf { _ -> it.tilgungsfreiMonate > 0 } ?: it.annuitaet }
    val hoechsteRate: Double get() = darlehen.sumOf { it.hoechsteRateInBindung }

    /** Summe der gezahlten Zinsen in den ersten [monate] Monaten (nach Zinsbindung zum [anschlusszins]). */
    fun zinskosten(monate: Int, anschlusszins: Double): Double =
        darlehen.sumOf { d -> d.simuliere(monate, anschlusszins).sumOf { it.zins } }

    fun restschuldNach(monate: Int, anschlusszins: Double): Double =
        darlehen.sumOf { d -> d.simuliere(monate, anschlusszins).lastOrNull()?.restschuld ?: d.betrag }
}

class FinanzierungsAufbau(
    private val haushalt: Haushalt,
    private val ref: Referenz,
    private val annahmen: Annahmen,
) {
    /**
     * Baut die Darlehen für [eigenkapital] auf: Förderdarlehen bis zum Höchstbetrag (günstigste zuerst),
     * dann Bauspardarlehen, dann Bankdarlehen für den Rest. [hoechstbetraege] stammt aus der Förderprüfung.
     */
    fun baue(
        objekt: Objekt,
        kosten: Gesamtkosten,
        eigenkapital: Double,
        programme: Set<Foerderprogramm>,
        hoechstbetraege: Map<Foerderprogramm, Double>,
        bausparGuthaben: Double,
        rang: Rangfolge? = null,
    ): Finanzierung {
        val darlehen = mutableListOf<Darlehen>()
        val hinweise = mutableListOf<String>()
        var rest = max(0.0, kosten.summe - eigenkapital)

        fun nimm(betrag: Double): Double {
            val b = min(max(0.0, betrag), rest)
            rest -= b
            return b
        }

        val kfwVarIdx = annahmen.kfwVariante
        if (Foerderprogramm.KFW_300 in programme) {
            val foerderfaehig = kosten.summe - objekt.grundstueckspreis * annahmen.kaufpreisFaktor
            val b = nimm(min(hoechstbetraege.getValue(Foerderprogramm.KFW_300), foerderfaehig))
            if (b > 0) darlehen += kfw("KfW 300", Foerderprogramm.KFW_300, b, ref.kfw.p300.varianten.getOrElse(kfwVarIdx) { ref.kfw.p300.varianten.first() })
        }
        if (Foerderprogramm.KFW_308 in programme) {
            val foerderfaehig = kosten.kaufpreis + kosten.nebenkosten
            val b = nimm(min(hoechstbetraege.getValue(Foerderprogramm.KFW_308), foerderfaehig))
            if (b > 0) darlehen += kfw("KfW 308", Foerderprogramm.KFW_308, b, ref.kfw.p308.varianten.getOrElse(kfwVarIdx) { ref.kfw.p308.varianten.first() })
        }
        val lbank = programme.firstOrNull { it == Foerderprogramm.LBANK_Z20 || it == Foerderprogramm.LBANK_Z15 }
        if (lbank != null) {
            val b = nimm(hoechstbetraege.getValue(lbank))
            if (b > 0) {
                val z = ref.lbank.z15
                val z20 = lbank == Foerderprogramm.LBANK_Z20
                val bindung = (if (z20) ref.lbank.z20.bindungJahre else z.bindungJahre) * 12
                val zins = if (z20) ref.lbank.z20.sollzins else z.sollzins
                darlehen += annuitaetendarlehen(
                    name = if (z20) "L-Bank Z20" else "L-Bank Z15", programm = lbank, betrag = b,
                    sollzins = zins, effektivzins = if (z20) ref.lbank.z20.effektivzins else z.effektivzins,
                    tilgung = z.tilgung, tilgungsfreiMonate = z.tilgungsfreiMonate, bindungMonate = bindung,
                )
                if (z20) hinweise += "Z20: Tilgungszuschuss von ${eur(ref.lbank.z20.tilgungszuschuss)} ist nicht eingerechnet."
            }
        }
        if (Foerderprogramm.KFW_297 in programme) {
            val b = nimm(hoechstbetraege.getValue(Foerderprogramm.KFW_297))
            if (b > 0) darlehen += kfw("KfW 297", Foerderprogramm.KFW_297, b, ref.kfw.p297.varianten.first())
        }
        haushalt.bausparvertrag?.takeIf { it.darlehenNutzen }?.let { bv ->
            val b = nimm(bv.bausparsumme - bausparGuthaben)
            if (b > 0) {
                val rate = bv.bausparsumme * bv.tilgungsbeitragPromille / 1000
                val laufzeit = laufzeitMonate(b, bv.darlehenszins / 12, rate) ?: error("Bauspar-Rate deckt die Zinsen nicht")
                darlehen += Darlehen("Bauspardarlehen", null, b, bv.darlehenszins, bv.darlehenszins, laufzeit, 0, laufzeit, Tilgungsart.FesteRate(rate))
            }
        }
        if (Foerderprogramm.KFW_124 in programme) {
            val b = nimm(hoechstbetraege.getValue(Foerderprogramm.KFW_124))
            if (b > 0) darlehen += kfw("KfW 124", Foerderprogramm.KFW_124, b, ref.kfw.p124.varianten.first())
        }
        if (Foerderprogramm.LBANK_WOHNEN_MIT_KIND in programme) {
            val w = ref.lbank.wohnenMitKind
            if (rest >= w.minBetrag) {
                val b = nimm(w.maxBetrag)
                darlehen += kfw("L-Bank Wohnen mit Kind", Foerderprogramm.LBANK_WOHNEN_MIT_KIND, b, w.varianten.first())
            }
        }

        val objektwert = kosten.kaufpreis + kosten.sanierung
        val beleihung = if (objektwert > 0) (kosten.summe - eigenkapital).coerceAtLeast(0.0) / objektwert else 0.0
        if (rest > 0.5 && rang == Rangfolge.LBANK_ERGAENZUNG) {
            // Restfinanzierung über die L-Bank selbst, erstrangig zusammen mit dem Z15/Z20-Darlehen.
            val e = ref.lbank.ergaenzung
            val z = e.bindungen.minBy { kotlin.math.abs(it.jahre - annahmen.bankZinsbindungJahre) }
            val aufschlag = (if (rest <= e.kleindarlehenBis) e.kleindarlehenAufschlag else 0.0) + annahmen.zinsAufschlag
            darlehen += annuitaetendarlehen(
                name = "L-Bank Ergänzungsfinanzierung", programm = null, betrag = rest, sollzins = z.sollzins + aufschlag,
                effektivzins = z.effektivzins + aufschlag, tilgung = e.tilgung, tilgungsfreiMonate = 0, bindungMonate = z.jahre * 12,
            )
            hinweise += "Ergänzungsfinanzierung der L-Bank mit ${z.jahre} J. Zinsbindung: nur mit Z15/Z20-Zusage und wenn die Hausbank den Rest nicht finanziert; der Zins wird am Tag der Zusage festgelegt."
            rest = 0.0
        } else if (rest > 0.5) {
            // Beleihungsauslauf aus Sicht der Bank: ihr eigenes Darlehen plus alles, was vor oder neben ihr steht.
            // KfW-Darlehen laufen über die Hausbank und zählen mit; Bauspardarlehen stehen dahinter;
            // die L-Bank zählt nur mit, wenn sie vorgeht.
            val lbankNachrangig = rang == Rangfolge.BANK_VOR_LBANK
            val vorUndNeben = darlehen.filter { d ->
                d.programm != null && !(lbankNachrangig && (d.programm == Foerderprogramm.LBANK_Z15 || d.programm == Foerderprogramm.LBANK_Z20))
            }.sumOf { it.betrag }
            val bankBeleihung = if (objektwert > 0) (vorUndNeben + rest) / objektwert else 0.0
            val nachrang = rang == Rangfolge.LBANK_VOR_BANK
            val zins = bankzins(annahmen.bankZinsbindungJahre, bankBeleihung) + annahmen.zinsAufschlag + if (nachrang) annahmen.nachrangAufschlag else 0.0
            darlehen += annuitaetendarlehen(
                name = "Bankdarlehen", programm = null, betrag = rest, sollzins = zins, effektivzins = zins,
                tilgung = annahmen.bankTilgung, tilgungsfreiMonate = 0, bindungMonate = annahmen.bankZinsbindungJahre * 12,
            )
            hinweise += "Bankzins ${"%.2f".format(java.util.Locale.GERMANY, zins * 100)} % bei ${kotlin.math.round(bankBeleihung * 100).toInt()} % Beleihung aus Sicht der Bank" +
                (if (nachrang) ", inkl. ${"%.2f".format(java.util.Locale.GERMANY, annahmen.nachrangAufschlag * 100)} PP Aufschlag für den Nachrang hinter der L-Bank" else "") +
                " (Effektivzins als Näherung für den Sollzins)."
            if (nachrang) hinweise += "Nicht jede Bank finanziert nachrangig hinter der L-Bank; vorher anfragen."
            rest = 0.0
        }
        return Finanzierung(programme, kosten, eigenkapital, darlehen, beleihung, hinweise)
    }

    /** Effektivzins laut Referenztabelle: Stufe = nächsthöhere Beleihungsstufe, Zinsbindung = nächstliegende. */
    fun bankzins(bindungJahre: Int, beleihung: Double): Double {
        val bz = ref.bauzinsen
        val zeile = bz.zinsbindungen.minBy { kotlin.math.abs(it.jahre - bindungJahre) }
        val idx = bz.beleihungsStufen.indexOfFirst { beleihung <= it + 1e-9 }
        return if (idx >= 0) zeile.effektivzins[idx] else zeile.effektivzins.last()
    }

    private fun kfw(name: String, programm: Foerderprogramm, betrag: Double, v: KreditVariante) = Darlehen(
        name = name, programm = programm, betrag = betrag, sollzins = v.sollzins, effektivzins = v.effektivzins,
        bindungMonate = v.bindungJahre * 12, tilgungsfreiMonate = v.tilgungsfreiJahre * 12, laufzeitMonate = v.laufzeitJahre * 12,
        tilgungsart = Tilgungsart.VolltilgungBisLaufzeitende,
    )

    private fun annuitaetendarlehen(
        name: String, programm: Foerderprogramm?, betrag: Double, sollzins: Double, effektivzins: Double,
        tilgung: Double, tilgungsfreiMonate: Int, bindungMonate: Int,
    ): Darlehen {
        val rate = betrag * (sollzins + tilgung) / 12
        val laufzeit = tilgungsfreiMonate + (laufzeitMonate(betrag, sollzins / 12, rate) ?: 600)
        return Darlehen(name, programm, betrag, sollzins, effektivzins, bindungMonate, tilgungsfreiMonate, max(laufzeit, bindungMonate + 1), Tilgungsart.AnfaenglicheTilgung(tilgung))
    }

    companion object {
        /** Monate bis zur vollständigen Tilgung bei konstanter Rate; null, wenn die Rate die Zinsen nicht deckt. */
        fun laufzeitMonate(betrag: Double, monatszins: Double, rate: Double): Int? {
            if (betrag <= 0) return 1
            if (monatszins == 0.0) return ceil(betrag / rate).toInt()
            val x = 1 - betrag * monatszins / rate
            if (x <= 0) return null
            return ceil(-ln(x) / ln(1 + monatszins)).toInt()
        }
    }
}
