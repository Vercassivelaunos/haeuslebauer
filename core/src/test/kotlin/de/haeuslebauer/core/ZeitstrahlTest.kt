package de.haeuslebauer.core

import de.haeuslebauer.core.modell.Annahmen
import de.haeuslebauer.core.rechnen.Planer
import de.haeuslebauer.core.rechnen.Tilgungsplan
import de.haeuslebauer.core.rechnen.Zeitstrahl
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ZeitstrahlTest {
    private val ref = Beispiel.ref

    @Test
    fun `Tilgungsplan tilgt alle Darlehen vollstaendig`() {
        val v = Planer(Beispiel.haushalt(), ref, Beispiel.annahmen).werte(Beispiel.bestand, YearMonth.of(2027, 3), null).waehle(1e9)!!
        val darlehen = v.finanzierung!!.darlehen
        val plan = Tilgungsplan.jahre(darlehen, Beispiel.annahmen.anschlusszins, maxJahre = 60)
        assertEquals(darlehen.sumOf { it.betrag }, plan.sumOf { it.tilgung }, 1.0)
        assertEquals(0.0, plan.last().restschuld, 1.0)
        // Zinsen der ersten 10 Jahre stimmen mit der Variante überein
        assertEquals(v.zinskosten, plan.take(10).sumOf { it.zinsen }, 1.0)
        assertTrue(plan.any { it.bindungsende.isNotEmpty() })
    }

    @Test
    fun `Miete bis zum Kauf`() {
        val h = Beispiel.haushalt().copy(mieteMonat = 1500.0)
        val zs = Zeitstrahl(h, Beispiel.konten(), ref, Beispiel.annahmen, Beispiel.heute)
        assertEquals(1500.0 * 12, zs.mieteBis(YearMonth.of(2027, 12)), 1e-6)
        assertEquals(0.0, zs.mieteBis(YearMonth.of(2026, 10)), 1e-6)
    }

    @Test
    fun `Preissteigerung verteuert spaetere Kaeufe`() {
        val heute = YearMonth.of(2026, 12)
        val p = Planer(Beispiel.haushalt(), ref, Annahmen(preissteigerungJahr = 0.03), heute)
        val o = p.objektIm(Beispiel.bestand, heute.plusMonths(24))
        assertEquals(Beispiel.bestand.kaufpreis * 1.03 * 1.03, o.kaufpreis, 1e-6)
        assertEquals(Beispiel.bestand.kaufpreis, p.objektIm(Beispiel.bestand, heute).kaufpreis, 1e-6)
        val a = p.werte(Beispiel.bestand, heute.plusMonths(24), null)
        assertEquals(o.kaufpreis, a.kosten.kaufpreis, 1e-6)
    }
}
