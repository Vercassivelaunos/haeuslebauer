package de.haeuslebauer.core.referenz

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Recherchierte Referenzdaten (Zinsen, Pauschalen, Förderregeln).
 * Quelle ist `data/referenz.json`; jeder Abschnitt verweist über `quellen` auf Einträge in [quellen].
 */
@Serializable
data class Referenz(
    val version: String,
    val hinweis: String = "",
    val quellen: Map<String, Quelle>,
    val kaufnebenkosten: Kaufnebenkosten,
    val bauzinsen: Bauzinsen,
    val haushaltsrechnung: Haushaltsrechnung,
    val steuer: Steuer,
    val kfw: Kfw,
    val lbank: LBank,
    val besoldungA13: BesoldungA13,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = false }

        fun parse(text: String): Referenz = json.decodeFromString(serializer(), text)

        /** Lädt die in den Rechenkern eingebettete Referenzdatei. */
        fun eingebettet(): Referenz {
            val stream = Referenz::class.java.classLoader.getResourceAsStream("referenz.json")
                ?: error("referenz.json nicht im Klassenpfad")
            return parse(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        }
    }
}

@Serializable
data class Quelle(val titel: String, val url: String, val stand: String)

@Serializable
data class Kaufnebenkosten(
    val grunderwerbsteuer: Double,
    val notarGrundbuch: Double,
    val makler: Double,
    val quellen: List<String>,
)

@Serializable
data class Bauzinsen(
    val hinweis: String = "",
    val beleihungsStufen: List<Double>,
    val zinsbindungen: List<ZinsbindungZeile>,
    val quellen: List<String>,
    val nachrang: Nachrang,
)

/** Spanne des Zinsaufschlags für ein nur nachrangig besichertes Bankdarlehen. */
@Serializable
data class Nachrang(val hinweis: String = "", val aufschlagVon: Double, val aufschlagBis: Double, val quellen: List<String>)

@Serializable
data class ZinsbindungZeile(val jahre: Int, val effektivzins: List<Double>)

@Serializable
data class Haushaltsrechnung(
    val vermittler: PauschaleVermittler,
    val vorsichtig: PauschaleVorsichtig,
    val einkommensabhaengig: PauschaleEinkommensabhaengig,
    val bewirtschaftungProQmMonat: BewirtschaftungQm,
    val altbauAbBaujahrVor: Int,
    val reserveAnteil: Double,
    val reserveQuellen: List<String>,
    val kindergeldMonat: Double,
    val kindergeldBisAlter: Int,
    val kindergeldQuellen: List<String>,
)

@Serializable
data class PauschaleVermittler(
    val erstePerson: Double,
    val weiterePerson: Double,
    val kfzProFahrzeug: Double,
    val quellen: List<String>,
)

@Serializable
data class PauschaleVorsichtig(
    val erstePerson: Double,
    val partner: Double,
    val kind: Double,
    val kfzProFahrzeug: Double,
    val quellen: List<String>,
)

@Serializable
data class PauschaleEinkommensabhaengig(
    val baender: List<EinkommensBand>,
    val einzelpersonAnteil: Double,
    val kfzProFahrzeug: Double,
    val bewirtschaftungMinProQm: Double,
    val hinweis: String = "",
    val quellen: List<String>,
)

@Serializable
data class EinkommensBand(
    val nettoBis: Double? = null,
    val paar: Double,
    val ersteKind: Double,
    val weiteresKind: Double,
)

@Serializable
data class BewirtschaftungQm(
    val neubau: Double,
    val bestand: Double,
    val altbau: Double,
    val quellen: List<String>,
)

@Serializable
data class Steuer(
    val abgeltungsteuer: Double,
    val soli: Double,
    val teilfreistellungAktienfonds: Double,
    val sparerPauschbetragPaar: Double,
    val werbungskostenPauschaleJahr: Double,
    val quellen: List<String>,
)

@Serializable
data class Kfw(
    val p300: KfwFamilienprogramm,
    val p308: KfwFamilienprogramm,
    val p297: KfwFestbetragProgramm,
    val p124: KfwFestbetragProgramm,
)

@Serializable
data class KfwFamilienprogramm(
    val einkommensgrenzeBasis: Double,
    val einkommensgrenzeJeWeiteresKind: Double,
    val hoechstbetrag: List<HoechstbetragStufe>,
    val energieklassen: List<String> = emptyList(),
    val sanierungFristMonate: Int? = null,
    val varianten: List<KreditVariante>,
    val quellen: List<String>,
)

@Serializable
data class HoechstbetragStufe(val kinderBis: Int, val betrag: Double, val betragQng: Double)

@Serializable
data class KfwFestbetragProgramm(
    val hoechstbetrag: Double,
    val hoechstbetragQng: Double? = null,
    val varianten: List<KreditVariante>,
    val quellen: List<String>,
)

@Serializable
data class KreditVariante(
    val laufzeitJahre: Int,
    val tilgungsfreiJahre: Int,
    val bindungJahre: Int,
    val sollzins: Double,
    val effektivzins: Double,
)

@Serializable
data class LBank(
    val z15: Z15,
    val z20: Z20,
    val ergaenzung: Ergaenzung,
    val wohnenMitKind: WohnenMitKind,
    val belastung: LBankBelastung,
)

@Serializable
data class Z15(
    val sollzins: Double,
    val effektivzins: Double,
    val bindungJahre: Int,
    val tilgung: Double,
    val tilgungsfreiMonate: Int,
    val hoechstbetragSockel: Double,
    val hoechstbetragNachKindern: List<Double>,
    val hoechstbetragJeWeiteresKind: Double,
    val einkommensgrenzeBis2Personen: Double,
    val einkommensgrenzeJeWeiterePerson: Double,
    /** Mindesteigenkapital bei erstrangiger L-Bank-Grundschuld. */
    val eigenkapitalMinAnteil: Double,
    /** Ab diesem Eigenkapital geht die L-Bank in den zweiten Rang, die Hausbank in den ersten. */
    val eigenkapitalMinAnteilNachrang: Double,
    val echtesEigenkapitalMinAnteil: Double,
    val vermoegenMaxAnteil: Double,
    val wohnflaecheMin4Personen: Double,
    val wohnflaecheMax4Personen: Double,
    val wohnflaecheMaxJeWeiterePerson: Double,
    val quellen: List<String>,
)

@Serializable
data class Z20(
    val sollzins: Double,
    val effektivzins: Double,
    val bindungJahre: Int,
    val zusatzbetrag: Double,
    val tilgungszuschuss: Double,
    val quellen: List<String>,
)

/** Ergänzungsfinanzierung der L-Bank (erstrangig, nur zusammen mit Z15/Z20). */
@Serializable
data class Ergaenzung(
    val hinweis: String = "",
    val tilgung: Double,
    val kleindarlehenBis: Double,
    val kleindarlehenAufschlag: Double,
    val bindungen: List<ErgaenzungZins>,
    val quellen: List<String>,
)

@Serializable
data class ErgaenzungZins(val jahre: Int, val sollzins: Double, val effektivzins: Double)

@Serializable
data class WohnenMitKind(
    val minBetrag: Double,
    val maxBetrag: Double,
    val einkommensgrenzeFamilie: Double,
    val varianten: List<KreditVariante>,
    val quellen: List<String>,
)

@Serializable
data class LBankBelastung(
    val beamtenZuschlag: Double,
    val abzugJeWeiterePersonUeber6: Double,
    val zuschlagJe100UeberTabelle: Double,
    val bewirtschaftungProQmJahr: LBankBewirtschaftung,
    val fiktiveAnnuitaetKurzeBindung: Double,
    val mindestBindungJahre: Int,
    val tabelle: Belastungstabelle,
    val quellen: List<String>,
)

@Serializable
data class LBankBewirtschaftung(val bestand: Double, val neubau: Double, val energiesparhaus: Double)

/** Zeile i: Bruttoeinkommen „bis zu“ [bruttoBis] i; Spalte j: Haushalt mit j+1 Personen. `null` = keine Belastung zulässig. */
@Serializable
data class Belastungstabelle(val bruttoBis: List<Double>, val werte: List<List<Double?>>)

@Serializable
data class BesoldungA13(
    val grundgehalt: Map<String, Double>,
    val strukturzulage: Double,
    val familienzuschlagVerheiratet: Double,
    val familienzuschlagJeKind: Double,
    val erhoehungErstesKind: Double,
    val erhoehungZweitesKindNachStufe: Map<String, Double>,
    val gueltigAb: String,
    val quellen: List<String>,
)
