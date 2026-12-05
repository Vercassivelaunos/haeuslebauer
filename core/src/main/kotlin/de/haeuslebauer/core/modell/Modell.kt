package de.haeuslebauer.core.modell

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth

// Eingaben der Nutzer. Beträge in Euro, Zinssätze als Anteil (0,04 = 4 %).

@Serializable
data class Haushalt(
    val personen: List<Person>,
    val kinder: List<Kind>,
    val wohneigentumVorhanden: Boolean,
    /** Zu versteuerndes Haushaltseinkommen laut Steuerbescheid je Kalenderjahr. */
    val zuVersteuerndesEinkommen: Map<Int, JahresWert> = emptyMap(),
    val pkvMonat: Double = 0.0,
    val fahrzeuge: Int = 0,
    val sonstigeRatenMonat: Double = 0.0,
    /** Aktuelle Kaltmiete; entfällt mit dem Kauf. Für die Kosten des Wartens. */
    val mieteMonat: Double = 0.0,
    val bausparvertrag: Bausparvertrag? = null,
) {
    fun personenzahl(stichtag: LocalDate): Int =
        personen.size + kinder.count { !it.geburt.isAfter(stichtag) }
}

@Serializable
data class JahresWert(val betrag: Double, val geschaetzt: Boolean = false)

@Serializable
data class Person(
    val name: String,
    /** Einkommensphasen; jede gilt ab ihrem Monat bis zum Beginn der nächsten. Vor der ersten Phase: kein Einkommen. */
    val einkommen: List<EinkommensPhase>,
) {
    fun phaseIm(monat: YearMonth): EinkommensPhase? =
        einkommen.filter { !it.ab.isAfter(monat) }.maxByOrNull { it.ab }
}

@Serializable
data class EinkommensPhase(
    @Serializable(with = YearMonthSerializer::class) val ab: YearMonth,
    /** Monatliches Brutto inkl. Zulagen und Familienzuschlag. */
    val bruttoMonat: Double,
    /** Monatliches Netto vor PKV. */
    val nettoMonat: Double,
    val beamter: Boolean = true,
    /** Werbungskosten pro Jahr; null = Arbeitnehmer-Pauschbetrag, 0 bei Phasen ohne Einkommen. */
    val werbungskostenJahr: Double? = null,
    val bezeichnung: String = "",
)

@Serializable
data class Kind(
    val name: String,
    @Serializable(with = LocalDateSerializer::class) val geburt: LocalDate,
) {
    fun alterAm(tag: LocalDate): Int = java.time.Period.between(geburt, tag).years
    fun unter(jahre: Int, tag: LocalDate): Boolean = !geburt.isAfter(tag) && alterAm(tag) < jahre
}

@Serializable
data class Bausparvertrag(
    val bausparsumme: Double,
    val darlehenszins: Double,
    /** Monatlicher Zins- und Tilgungsbeitrag in Promille der Bausparsumme. */
    val tilgungsbeitragPromille: Double,
    /** Das Guthaben wird als Konto vom Typ BAUSPAR geführt; hier nur, ob das Bauspardarlehen genutzt werden soll. */
    val darlehenNutzen: Boolean = true,
)

@Serializable
enum class Objektart { NEUBAU, BESTAND }

@Serializable
enum class Energiestandard {
    /** EH40 mit Lebenszyklusanforderung und QNG-Zertifikat. */
    EH40_QNG,
    /** EH40 mit Lebenszyklusanforderung (ohne Zertifikat). */
    EH40,
    /** EH55 bzw. „Neubaustandard Plus“. */
    EH55,
    /** Gesetzlicher Mindeststandard. */
    GEG,
}

@Serializable
data class Objekt(
    val id: String,
    val name: String,
    val art: Objektart,
    val kaufpreis: Double,
    val wohnflaeche: Double,
    /** Nur Neubau: Grundstücksanteil am Kaufpreis (bei KfW 300 nicht förderfähig). */
    val grundstueckspreis: Double = 0.0,
    val energiestandard: Energiestandard? = null,
    /** Nur Bestand: Energieeffizienzklasse laut Ausweis, z. B. "G". */
    val energieklasse: String? = null,
    val baujahr: Int? = null,
    val sanierungskosten: Double = 0.0,
    val makler: Boolean = true,
)

@Serializable
enum class Kontotyp { TAGESGELD, DEPOT, BAUSPAR }

@Serializable
data class Konto(
    val id: String,
    val name: String,
    val typ: Kontotyp,
    val sparrateMonat: Double = 0.0,
    /** Erwartete Rendite bzw. Verzinsung pro Jahr. */
    val renditeJahr: Double = 0.0,
    /** Nur Depot: Anteil Aktienfonds für die Teilfreistellung. */
    val aktienfondsAnteil: Double = 1.0,
    val staende: List<Kontostand> = emptyList(),
) {
    fun letzterStandBis(tag: LocalDate): Kontostand? =
        staende.filter { !it.datum.isAfter(tag) }.maxByOrNull { it.datum }
}

@Serializable
data class Kontostand(
    @Serializable(with = LocalDateSerializer::class) val datum: LocalDate,
    val betrag: Double,
    /** Nur Depot: Summe der Einzahlungen (Einstandswert). */
    val einstandswert: Double? = null,
)

@Serializable
enum class BankVariante { VERMITTLER, VORSICHTIG, EINKOMMENSABHAENGIG }

/** Rangfolge im Grundbuch bei L-Bank-Förderung (Z15/Z20). */
@Serializable
enum class Rangfolge(val anzeige: String) {
    /** L-Bank erstrangig (15 % Eigenkapital), Bankdarlehen nachrangig mit Zinsaufschlag. */
    LBANK_VOR_BANK("L-Bank erstrangig, Bank nachrangig"),
    /** L-Bank erstrangig, Rest über die Ergänzungsfinanzierung der L-Bank statt über eine Bank. */
    LBANK_ERGAENZUNG("L-Bank erstrangig mit Ergänzungsfinanzierung"),
    /** Bank erstrangig, L-Bank nachrangig; verlangt 25 % Eigenkapital. */
    BANK_VOR_LBANK("Bank erstrangig, L-Bank nachrangig"),
}

@Serializable
enum class Optimierung { MIN_EIGENKAPITAL, MIN_ZINSKOSTEN }

@Serializable
enum class Foerderprogramm(val anzeige: String) {
    KFW_300("KfW 300 Wohneigentum für Familien"),
    KFW_308("KfW 308 Jung kauft Alt"),
    KFW_297("KfW 297 Klimafreundlicher Neubau"),
    KFW_124("KfW 124 Wohneigentumsprogramm"),
    LBANK_Z15("L-Bank Z15"),
    LBANK_Z20("L-Bank Z20 (Energiesparhaus)"),
    LBANK_WOHNEN_MIT_KIND("L-Bank Wohnen mit Kind"),
}

/** Annahmen und Szenario-Parameter. */
@Serializable
data class Annahmen(
    val bankVariante: BankVariante = BankVariante.VORSICHTIG,
    /** Zuschlag auf die Bauzinsen der Referenzdaten (Szenario „Zinsen steigen“). */
    val zinsAufschlag: Double = 0.0,
    val bankZinsbindungJahre: Int = 10,
    val bankTilgung: Double = 0.02,
    /** Zins für Anschlussfinanzierungen nach Ablauf der Zinsbindung (Restlaufzeit wie ursprünglich geplant). */
    val anschlusszins: Double = 0.055,
    val maxBeleihung: Double = 1.1,
    val nebenkostenAusEigenkapital: Boolean = true,
    /** Monate zwischen Förderantrag und Kaufvertrag. */
    val antragVorlaufMonate: Int = 3,
    /** Vorlauf bei L-Bank Z15/Z20: laut L-Bank derzeit mindestens ein Jahr bis zur Bewilligung. */
    val lbankVorlaufMonate: Int = 12,
    /**
     * Eine Unterdeckung nach dem Kauf (z. B. Rest-Elternzeit) darf aus einer Rücklage überbrückt werden,
     * bis zur letzten bekannten Einkommensänderung, höchstens aber so viele Monate.
     */
    val ueberbrueckungMaxMonate: Int = 48,
    /** Prüfzeitraum der Tragfähigkeit nach Kauf. */
    val tragfaehigkeitPruefJahre: Int = 10,
    val kfwVariante: Int = 0,
    val kfw124Nutzen: Boolean = false,
    val wohnenMitKindNutzen: Boolean = false,
    /** L-Bank-Tragfähigkeit: Einkommen nach Rückkehr aus Elternzeit innerhalb der Überbrückungszeit anrechnen (Richtlinie 1.7.1). */
    val lbankRueckkehrAnrechnen: Boolean = true,
    /** Nach welchem Kriterium die beste Förderkombination gewählt wird. */
    val optimierung: Optimierung = Optimierung.MIN_ZINSKOSTEN,
    /** Zeitraum für den Zinskostenvergleich der Varianten. */
    val zinskostenJahre: Int = 10,
    val kaufpreisFaktor: Double = 1.0,
    /** Jährliche Steigerung der Kaufpreise ab heute (Szenario für spätere Kaufmonate). */
    val preissteigerungJahr: Double = 0.0,
    val renditeFaktor: Double = 1.0,
    val kirchensteuer: Double = 0.0,
    /** Zinsaufschlag auf ein Bankdarlehen hinter der L-Bank (Quellen: 0,3–0,9 PP). */
    val nachrangAufschlag: Double = 0.006,
    /** Ergänzungsfinanzierung der L-Bank als Alternative zum nachrangigen Bankdarlehen rechnen. */
    val lbankErgaenzungNutzen: Boolean = true,
)
