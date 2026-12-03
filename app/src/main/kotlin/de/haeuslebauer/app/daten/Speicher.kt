package de.haeuslebauer.app.daten

import de.haeuslebauer.core.modell.AppDaten
import java.io.File

/**
 * Lokale Speicherung des gesamten Datenbestands als JSON-Datei.
 * Geschrieben wird erst in eine temporäre Datei und dann umbenannt, damit ein Absturz keine halbe Datei hinterlässt.
 */
class Speicher(verzeichnis: File) {
    private val datei = File(verzeichnis, "daten.json")
    private val temp = File(verzeichnis, "daten.json.tmp")

    fun laden(): AppDaten =
        if (datei.exists()) runCatching { AppDaten.ausJson(datei.readText()) }.getOrElse { sichernDefekt(); AppDaten() }
        else AppDaten()

    @Synchronized
    fun speichern(daten: AppDaten) {
        temp.writeText(daten.alsJson())
        if (!temp.renameTo(datei)) {
            datei.delete()
            temp.renameTo(datei)
        }
    }

    /** Eine unlesbare Datei wird nicht überschrieben, sondern zur Fehlersuche beiseitegelegt. */
    private fun sichernDefekt() {
        datei.renameTo(File(datei.parentFile, "daten-defekt-${System.currentTimeMillis()}.json"))
    }
}
