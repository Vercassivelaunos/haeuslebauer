package de.haeuslebauer.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReferenzTest {
    private val ref = Beispiel.ref

    @Test
    fun `alle Quellenverweise sind aufloesbar`() {
        val verweise = buildList {
            addAll(ref.kaufnebenkosten.quellen); addAll(ref.bauzinsen.quellen)
            with(ref.haushaltsrechnung) {
                addAll(vermittler.quellen); addAll(vorsichtig.quellen); addAll(einkommensabhaengig.quellen)
                addAll(bewirtschaftungProQmMonat.quellen); addAll(reserveQuellen); addAll(kindergeldQuellen)
            }
            addAll(ref.steuer.quellen)
            with(ref.kfw) { addAll(p300.quellen); addAll(p308.quellen); addAll(p297.quellen); addAll(p124.quellen) }
            with(ref.lbank) { addAll(z15.quellen); addAll(z20.quellen); addAll(wohnenMitKind.quellen); addAll(belastung.quellen) }
            addAll(ref.besoldungA13.quellen)
        }
        val fehlend = verweise.filterNot { it in ref.quellen }
        assertTrue(fehlend.isEmpty(), "Unbekannte Quellen: $fehlend")
        assertTrue(ref.quellen.values.all { it.url.startsWith("https://") })
    }

    @Test
    fun `Zinstabelle ist vollstaendig und steigt mit der Beleihung`() {
        val stufen = ref.bauzinsen.beleihungsStufen.size
        ref.bauzinsen.zinsbindungen.forEach { z ->
            assertEquals(stufen, z.effektivzins.size)
            assertTrue(z.effektivzins.zipWithNext().all { (a, b) -> b >= a }, "Zinsbindung ${z.jahre} nicht monoton")
        }
    }

    @Test
    fun `Belastungstabelle entspricht dem Original`() {
        val t = ref.lbank.belastung.tabelle
        assertEquals(51, t.bruttoBis.size)
        assertEquals(1000.0, t.bruttoBis.first()); assertEquals(6000.0, t.bruttoBis.last())
        assertEquals(listOf(2370.0, 2010.0, 1750.0, 1300.0, 880.0, 470.0), t.werte.last())
        assertEquals(880.0, t.werte[t.bruttoBis.indexOf(5000.0)][3])
    }
}
