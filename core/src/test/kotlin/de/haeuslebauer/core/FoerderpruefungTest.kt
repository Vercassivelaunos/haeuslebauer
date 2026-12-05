package de.haeuslebauer.core

import de.haeuslebauer.core.modell.Foerderprogramm
import de.haeuslebauer.core.modell.JahresWert
import de.haeuslebauer.core.rechnen.Foerderpruefung
import de.haeuslebauer.core.rechnen.Kosten
import de.haeuslebauer.core.rechnen.LBankBelastung
import de.haeuslebauer.core.rechnen.Pruefstatus
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FoerderpruefungTest {
    private val ref = Beispiel.ref
    private fun pruefung(h: de.haeuslebauer.core.modell.Haushalt) = Foerderpruefung(h, ref, Beispiel.annahmen)

    @Test
    fun `Kaufnebenkosten BW`() {
        val k = Kosten.berechne(Beispiel.bestand.copy(kaufpreis = 500_000.0, sanierungskosten = 0.0), ref)
        assertEquals(25_000.0, k.grunderwerbsteuer, 1e-6)
        assertEquals(10_000.0, k.notarGrundbuch, 1e-6)
        assertEquals(17_850.0, k.makler, 1e-6)
        assertEquals(552_850.0, k.summe, 1e-6)
    }

    @Test
    fun `Z15 mit einem Einkommen zulaessig`() {
        val e = pruefung(Beispiel.haushalt(rueckkehr = YearMonth.of(2029, 1)))
            .pruefe(Foerderprogramm.LBANK_Z15, Beispiel.bestand, kaufmonat = YearMonth.of(2027, 6))
        // 6.454,27 × 12 − 1.230 = 76.221 € ≤ 90.000 € (4 Personen)
        assertEquals(Pruefstatus.ZULAESSIG, e.status, e.punkte.toString())
        assertEquals(344_500.0, e.hoechstbetrag)
    }

    @Test
    fun `Z15 Rueckkehr im 12-Monats-Fenster zaehlt voll`() {
        // Antrag 2028-03 (Kauf 2029-03, 12 Monate Vorlauf bei der L-Bank), Rückkehr 2028-09 liegt im Fenster bis 2029-02.
        val e = pruefung(Beispiel.haushalt(rueckkehr = YearMonth.of(2028, 9)))
            .pruefe(Foerderprogramm.LBANK_Z15, Beispiel.bestand, kaufmonat = YearMonth.of(2029, 3))
        assertEquals(Pruefstatus.NICHT_ZULAESSIG, e.status)
        assertTrue(e.hinweise.any { "volle 12 Monate" in it })
    }

    @Test
    fun `Z20 nur fuer Neubau EH40`() {
        val p = pruefung(Beispiel.haushalt(rueckkehr = null))
        assertEquals(Pruefstatus.NICHT_ZULAESSIG, p.pruefe(Foerderprogramm.LBANK_Z20, Beispiel.bestand, YearMonth.of(2027, 6)).status)
        val z20 = p.pruefe(Foerderprogramm.LBANK_Z20, Beispiel.neubau, YearMonth.of(2027, 6))
        assertEquals(Pruefstatus.ZULAESSIG, z20.status, z20.punkte.toString())
        assertEquals(394_500.0, z20.hoechstbetrag)
    }

    @Test
    fun `KfW 308 Einkommensgrenze aus Steuerbescheiden`() {
        val kauf = YearMonth.of(2027, 6) // Antrag 2027-03 → Jahre 2024 und 2025
        val unter = pruefung(Beispiel.haushalt(zve = mapOf(2024 to JahresWert(95_000.0), 2025 to JahresWert(99_000.0))))
            .pruefe(Foerderprogramm.KFW_308, Beispiel.bestand, kauf)
        assertEquals(Pruefstatus.ZULAESSIG, unter.status, unter.punkte.toString())
        assertEquals(160_000.0, unter.hoechstbetrag)

        val ueber = pruefung(Beispiel.haushalt(zve = mapOf(2024 to JahresWert(105_000.0), 2025 to JahresWert(99_000.0))))
            .pruefe(Foerderprogramm.KFW_308, Beispiel.bestand, kauf)
        assertEquals(Pruefstatus.NICHT_ZULAESSIG, ueber.status)

        val fehlt = pruefung(Beispiel.haushalt(zve = mapOf(2024 to JahresWert(95_000.0))))
            .pruefe(Foerderprogramm.KFW_308, Beispiel.bestand, kauf)
        assertEquals(Pruefstatus.UNKLAR, fehlt.status)
    }

    @Test
    fun `KfW 300 nicht fuer Bestand, KfW 308 nicht bei falscher Energieklasse`() {
        val p = pruefung(Beispiel.haushalt(zve = mapOf(2024 to JahresWert(90_000.0), 2025 to JahresWert(90_000.0))))
        assertEquals(Pruefstatus.NICHT_ZULAESSIG, p.pruefe(Foerderprogramm.KFW_300, Beispiel.bestand, YearMonth.of(2027, 6)).status)
        assertEquals(Pruefstatus.NICHT_ZULAESSIG, p.pruefe(Foerderprogramm.KFW_308, Beispiel.bestand.copy(energieklasse = "D"), YearMonth.of(2027, 6)).status)
        assertEquals(Pruefstatus.ZULAESSIG, p.pruefe(Foerderprogramm.KFW_300, Beispiel.neubau, YearMonth.of(2027, 6)).status)
    }

    @Test
    fun `L-Bank Belastungstabelle`() {
        val b = LBankBelastung(Beispiel.haushalt(), Beispiel.bestand, ref)
        assertEquals(880.0, b.tabellenwert(5_000.0, 4))
        assertEquals(880.0, b.tabellenwert(4_950.0, 4))
        assertEquals(1_400.0, b.tabellenwert(6_250.0, 4))
        assertEquals(null, b.tabellenwert(3_200.0, 4))
        assertEquals(270.0, b.tabellenwert(6_000.0, 7))
    }
}
