package de.haeuslebauer.core

import de.haeuslebauer.core.format.Zahlen
import de.haeuslebauer.core.rechnen.Besoldung
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

class HilfenTest {
    @Test
    fun `deutsche Zahlen einlesen`() {
        assertEquals(1234.56, Zahlen.lies("1.234,56"))
        assertEquals(1234.56, Zahlen.lies("1234,56"))
        assertEquals(1234.56, Zahlen.lies("1234.56"))
        assertEquals(1234.0, Zahlen.lies("1.234"))
        assertEquals(1234567.0, Zahlen.lies("1.234.567"))
        assertEquals(250.0, Zahlen.lies("250 €"))
        assertEquals(4.1, Zahlen.lies("4,1 %"))
        assertEquals(null, Zahlen.lies("abc"))
        assertEquals(null, Zahlen.lies(""))
    }

    @Test
    fun `Eingabeformat ist wieder einlesbar`() {
        listOf(0.0, 650.0, 1234.5, 5332.12, 0.041).forEach { assertEquals(it, Zahlen.lies(Zahlen.eingabe(it))!!, 1e-9) }
        assertEquals("1.235 €", Zahlen.euro(1234.6))
    }

    @Test
    fun `Monat und Datum`() {
        assertEquals(YearMonth.of(2028, 3), Zahlen.liesMonat("03.2028"))
        assertEquals(YearMonth.of(2028, 3), Zahlen.liesMonat("3/2028"))
        assertEquals(YearMonth.of(2028, 3), Zahlen.liesMonat("2028-03"))
        assertEquals(null, Zahlen.liesMonat("13.2028"))
        assertEquals("März 2028", Zahlen.monat(YearMonth.of(2028, 3)))
        assertEquals(LocalDate.of(2021, 3, 5), Zahlen.liesDatum("5.3.2021"))
        assertEquals(null, Zahlen.liesDatum("31.02.2021"))
    }

    @Test
    fun `A13-Brutto aus LBV-Tabellen`() {
        // Stufe 5, verheiratet (ein Bezieher), 2 Kinder: 5.783,02 + 118,60 + 552,65 = 6.454,27 (vgl. Recherche)
        assertEquals(6454.27, Besoldung.a13Brutto(Beispiel.ref, 5, verheiratet = true, ehebezogenTeilen = false, kinder = 2, kinderZuschlag = true), 0.005)
        // Zweiter Elternteil: halber Ehezuschlag, keine Kinderanteile
        assertEquals(5783.02 + 118.60 + 90.23, Besoldung.a13Brutto(Beispiel.ref, 5, true, true, 2, false), 0.005)
    }
}
