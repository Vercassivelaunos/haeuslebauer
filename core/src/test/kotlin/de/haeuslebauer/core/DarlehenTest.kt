package de.haeuslebauer.core

import de.haeuslebauer.core.rechnen.Darlehen
import de.haeuslebauer.core.rechnen.FinanzierungsAufbau
import de.haeuslebauer.core.rechnen.Tilgungsart
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DarlehenTest {
    private fun bank(betrag: Double, zins: Double, tilgung: Double, bindungJahre: Int = 10) = Darlehen(
        "Bank", null, betrag, zins, zins, bindungJahre * 12, 0, 400, Tilgungsart.AnfaenglicheTilgung(tilgung),
    )

    @Test
    fun `Annuitaet aus anfaenglicher Tilgung`() {
        assertEquals(500.0, bank(100_000.0, 0.04, 0.02).annuitaet, 1e-9)
    }

    @Test
    fun `Restschuld entspricht der geschlossenen Formel`() {
        val d = bank(300_000.0, 0.041, 0.02)
        val q = 1 + 0.041 / 12
        val n = 120
        val erwartet = 300_000.0 * q.pow(n) - d.annuitaet * (q.pow(n) - 1) / (q - 1)
        assertEquals(erwartet, d.restschuldEndeBindung, 0.01)
    }

    @Test
    fun `KfW-Darlehen ist zum Laufzeitende getilgt und zahlt anfangs nur Zinsen`() {
        val d = Darlehen("KfW 300", null, 170_000.0, 0.0078, 0.0078, 120, 60, 420, Tilgungsart.VolltilgungBisLaufzeitende)
        val verlauf = d.simuliere(420, anschlusszins = 0.0078)
        assertEquals(170_000.0 * 0.0078 / 12, verlauf[0].rate, 1e-9)
        assertEquals(170_000.0, verlauf[59].restschuld, 1e-6)
        assertEquals(d.annuitaet, verlauf[60].rate, 1e-9)
        assertTrue(verlauf.last().restschuld < 0.01, "Restschuld ${verlauf.last().restschuld}")
    }

    @Test
    fun `Anschlussrate steigt bei hoeherem Zins`() {
        val d = Darlehen("Bank", null, 300_000.0, 0.04, 0.04, 120, 0,
            FinanzierungsAufbau.laufzeitMonate(300_000.0, 0.04 / 12, 1500.0)!!, Tilgungsart.AnfaenglicheTilgung(0.02))
        // Laufzeit ist auf ganze Monate aufgerundet, daher liegt die Anschlussrate beim selben Zins knapp unter 1.500 €.
        assertEquals(1500.0, d.anschlussRate(0.04), 10.0)
        assertTrue(d.anschlussRate(0.06) > 1500.0)
        val verlauf = d.simuliere(121, anschlusszins = 0.06)
        assertEquals(d.anschlussRate(0.06), verlauf[120].rate, 1e-6)
    }

    @Test
    fun `Laufzeit bei konstanter Rate`() {
        assertEquals(null, FinanzierungsAufbau.laufzeitMonate(100_000.0, 0.04 / 12, 300.0))
        val n = FinanzierungsAufbau.laufzeitMonate(100_000.0, 0.04 / 12, 500.0)!!
        assertTrue(n in 330..335, "n=$n")
    }
}
