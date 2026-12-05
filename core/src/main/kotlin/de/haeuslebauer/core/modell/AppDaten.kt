package de.haeuslebauer.core.modell

import de.haeuslebauer.core.rechnen.Sparplan
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.YearMonth

/** Gesamter Datenbestand der App; wird als ein Dokument gespeichert und synchronisiert. */
@Serializable
data class AppDaten(
    val formatVersion: Int = 1,
    val haushalt: Haushalt = Haushalt(personen = emptyList(), kinder = emptyList(), wohneigentumVorhanden = false),
    val objekte: List<Objekt> = emptyList(),
    val konten: List<Konto> = emptyList(),
    val annahmen: Annahmen = Annahmen(),
    val sparplan: Sparplan? = null,
    /** In der Übersicht gewähltes Objekt. */
    val aktivesObjektId: String? = null,
    /** In der Übersicht gewählter Kaufmonat; null = frühester machbarer. */
    @Serializable(with = YearMonthSerializer::class) val zielKaufmonat: YearMonth? = null,
    /** Im Zeitstrahl gemeinsam gezeigte Objekte; leer = das Objekt der Übersicht. */
    val zeitstrahlObjekte: List<String> = emptyList(),
) {
    /** Objekte für den Zeitstrahl, höchstens drei. */
    val zeitstrahlAuswahl: List<Objekt> get() =
        objekte.filter { it.id in zeitstrahlObjekte }.take(3).ifEmpty { listOfNotNull(aktivesObjekt) }

    val eingerichtet: Boolean get() = haushalt.personen.isNotEmpty()
    val aktivesObjekt: Objekt? get() = objekte.firstOrNull { it.id == aktivesObjektId } ?: objekte.firstOrNull()

    fun alsJson(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }

        fun ausJson(text: String): AppDaten = json.decodeFromString(serializer(), text)
    }
}
