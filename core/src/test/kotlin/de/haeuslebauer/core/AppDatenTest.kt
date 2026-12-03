package de.haeuslebauer.core

import de.haeuslebauer.core.modell.AppDaten
import de.haeuslebauer.core.rechnen.Sparplan
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppDatenTest {
    @Test
    fun `Rundreise ueber JSON erhaelt alle Daten`() {
        val daten = AppDaten(
            haushalt = Beispiel.haushalt(),
            objekte = listOf(Beispiel.bestand, Beispiel.neubau),
            konten = Beispiel.konten(),
            sparplan = Sparplan(Beispiel.heute, Beispiel.konten()),
            aktivesObjektId = "n1",
            zielKaufmonat = YearMonth.of(2028, 3),
        )
        val zurueck = AppDaten.ausJson(daten.alsJson())
        assertEquals(daten, zurueck)
        assertEquals("n1", zurueck.aktivesObjekt?.id)
        assertTrue(zurueck.eingerichtet)
    }

    @Test
    fun `leere Daten und unbekannte Felder`() {
        val leer = AppDaten.ausJson("""{"neuesFeld": 1}""")
        assertFalse(leer.eingerichtet)
        assertEquals(null, leer.aktivesObjekt)
    }
}
