package de.haeuslebauer.core

import de.haeuslebauer.core.modell.Annahmen
import de.haeuslebauer.core.modell.EinkommensPhase
import de.haeuslebauer.core.modell.Foerderprogramm
import de.haeuslebauer.core.modell.Optimierung
import de.haeuslebauer.core.modell.Person
import de.haeuslebauer.core.modell.Rangfolge
import de.haeuslebauer.core.modell.Konto
import de.haeuslebauer.core.modell.Kontostand
import de.haeuslebauer.core.modell.Kontotyp
import de.haeuslebauer.core.rechnen.Kosten
import de.haeuslebauer.core.rechnen.Machbarkeit
import de.haeuslebauer.core.rechnen.PlanIst
import de.haeuslebauer.core.rechnen.Planer
import de.haeuslebauer.core.rechnen.Sparplan
import de.haeuslebauer.core.rechnen.Sparprognose
import de.haeuslebauer.core.rechnen.Zeitstrahl
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PlanerTest {
    private val ref = Beispiel.ref
    private val annahmen = Beispiel.annahmen

    @Test
    fun `minimales Eigenkapital ist knapp machbar`() {
        val haushalt = Beispiel.haushalt(rueckkehr = YearMonth.of(2028, 1))
        val planer = Planer(haushalt, ref, annahmen)
        val kauf = YearMonth.of(2027, 9)
        val a = planer.werte(Beispiel.bestand, kauf, vermoegen = null)
        val kosten = Kosten.berechne(Beispiel.bestand, ref)
        a.varianten.filter { it.machbar }.forEach { v ->
            assertTrue(v.eigenkapital >= kosten.nebenkosten - 0.5, "Nebenkosten nicht gedeckt: $v")
            if (v.eigenkapital >= 100) {
                val weniger = planer.minimalesEigenkapital(Beispiel.bestand, kosten, kauf, v.programme, a.foerderung, 0.0, v.rang)
                assertEquals(v.eigenkapital, weniger.eigenkapital, 1e-6, "Suche nicht reproduzierbar")
            }
        }
        assertNotNull(a.besteMitVorbehalt)
    }

    @Test
    fun `Z15 senkt die Zinskosten deutlich`() {
        val haushalt = Beispiel.haushalt(rueckkehr = YearMonth.of(2029, 6))
        val a = Planer(haushalt, ref, annahmen).werte(Beispiel.bestand, YearMonth.of(2027, 9), vermoegen = null)
        val ohne = a.varianten.first { it.programme.isEmpty() }
        val mitZ15 = a.varianten.first { it.programme == setOf(Foerderprogramm.LBANK_Z15) }
        assertTrue(ohne.machbar && mitZ15.machbar, mitZ15.gruende.toString())
        assertTrue(mitZ15.finanzierung!!.darlehen.any { it.programm == Foerderprogramm.LBANK_Z15 })
        // Z15 verlangt mind. 15 % Eigenkapital, spart aber Zinsen.
        assertTrue(mitZ15.eigenkapital >= 0.15 * a.kosten.summe - 1)
        assertTrue(mitZ15.zinskosten < ohne.zinskosten - 50_000, "Z15 ${mitZ15.zinskosten} vs. ohne ${ohne.zinskosten}")
    }

    @Test
    fun `Unterdeckung bis zur Rueckkehr wird als Ruecklage eingeplant`() {
        val haushalt = Beispiel.haushalt(rueckkehr = YearMonth.of(2029, 6))
        val planer = Planer(haushalt, ref, annahmen)
        assertEquals(27, planer.ueberbrueckbareMonate(YearMonth.of(2027, 3)))
        assertEquals(0, planer.ueberbrueckbareMonate(YearMonth.of(2029, 6)))
        val frueh = planer.werte(Beispiel.bestand, YearMonth.of(2027, 3), null).varianten.first { it.programme.isEmpty() }
        val spaeter = planer.werte(Beispiel.bestand, YearMonth.of(2027, 9), null).varianten.first { it.programme.isEmpty() }
        assertTrue(frueh.machbar && frueh.ueberbrueckung > spaeter.ueberbrueckung)
        // Kein Sprung: Das frühere Datum kostet nur die längere Überbrückung.
        assertEquals(frueh.eigenkapital, spaeter.eigenkapital, 1.0)
    }

    @Test
    fun `Optimierung waehlt nach Kriterium, Standard sind geringste Zinskosten`() {
        assertEquals(de.haeuslebauer.core.modell.Optimierung.MIN_ZINSKOSTEN, de.haeuslebauer.core.modell.Annahmen().optimierung)
        val haushalt = Beispiel.haushalt(rueckkehr = YearMonth.of(2029, 6))
        val kauf = YearMonth.of(2027, 9)
        val minEk = Planer(haushalt, ref, annahmen.copy(optimierung = de.haeuslebauer.core.modell.Optimierung.MIN_EIGENKAPITAL)).werte(Beispiel.bestand, kauf, null)
        val minZins = Planer(haushalt, ref, annahmen.copy(optimierung = de.haeuslebauer.core.modell.Optimierung.MIN_ZINSKOSTEN)).werte(Beispiel.bestand, kauf, null)
        val machbar = minEk.varianten.filter { it.machbar && !it.unterVorbehalt }
        assertEquals(machbar.minOf { it.benoetigt }, minEk.beste!!.benoetigt)
        assertEquals(machbar.minOf { it.zinskosten }, minZins.beste!!.zinskosten, 1e-6)
    }

    @Test
    fun `Depotgewinne werden versteuert`() {
        val depot = Konto("d", "Depot", Kontotyp.DEPOT, staende = listOf(Kontostand(LocalDate.of(2026, 1, 1), 30_000.0, einstandswert = 10_000.0)))
        val v = Sparprognose(listOf(depot), ref, annahmen, Beispiel.heute).am(LocalDate.of(2026, 1, 1))
        // 20.000 × 70 % − 2.000 = 12.000; × 25 % × 1,055 = 3.165
        assertEquals(3_165.0, v.steuerAufGewinne, 1e-6)
        assertEquals(26_835.0, v.netto, 1e-6)
    }

    @Test
    fun `Sparprognose mit Sparrate ohne Rendite`() {
        val k = Konto("t", "TG", Kontotyp.TAGESGELD, sparrateMonat = 1000.0, staende = listOf(Kontostand(LocalDate.of(2026, 11, 30), 5_000.0)))
        val v = Sparprognose(listOf(k), ref, annahmen, Beispiel.heute).am(LocalDate.of(2027, 11, 30))
        assertEquals(17_000.0, v.brutto, 1e-6)
    }

    @Test
    fun `Plan-Ist-Verlauf`() {
        val k = Konto("t", "TG", Kontotyp.TAGESGELD, sparrateMonat = 1000.0, staende = listOf(Kontostand(LocalDate.of(2026, 6, 30), 5_000.0)))
        val plan = Sparplan(LocalDate.of(2026, 6, 30), listOf(k))
        val ist = k.copy(staende = k.staende + Kontostand(LocalDate.of(2026, 10, 15), 8_000.0))
        val verlauf = PlanIst.verlauf(plan, listOf(ist), ref, annahmen, bis = YearMonth.of(2027, 2), heute = Beispiel.heute)
        val okt = verlauf.first { it.monat == YearMonth.of(2026, 10) }
        assertEquals(9_000.0, okt.plan, 1e-6)
        assertEquals(8_000.0, okt.ist)
        assertEquals(null, verlauf.last().ist)
    }

    @Test
    fun `Zeitstrahl und Umkehrrechnung sind konsistent`() {
        val zs = Zeitstrahl(Beispiel.haushalt(rueckkehr = YearMonth.of(2028, 9)), Beispiel.konten(), ref, annahmen, Beispiel.heute)
        val punkte = zs.berechne(Beispiel.bestand, YearMonth.of(2027, 1), monate = 36, schritt = 6)
        assertEquals(6, punkte.size)
        assertTrue(punkte.zipWithNext().all { (a, b) -> b.vermoegen.netto >= a.vermoegen.netto })
        punkte.forEach { assertTrue(it.status != Machbarkeit.UNMOEGLICH, "${it.kaufmonat}: keine Variante") }

        val kauf = YearMonth.of(2028, 1)
        val preis = zs.hoechsterKaufpreis(Beispiel.bestand, kauf)
        assertNotNull(preis)
        val f = preis / Beispiel.bestand.kaufpreis
        val obj = Beispiel.bestand.copy(kaufpreis = preis, sanierungskosten = Beispiel.bestand.sanierungskosten * f)
        assertEquals(Machbarkeit.MACHBAR, zs.punkt(obj, kauf).status)
        val teurer = Beispiel.bestand.copy(kaufpreis = preis + 10_000, sanierungskosten = Beispiel.bestand.sanierungskosten * (preis + 10_000) / Beispiel.bestand.kaufpreis)
        assertTrue(zs.punkt(teurer, kauf).status != Machbarkeit.MACHBAR)
    }

    @Test
    fun `Mehrere Objekte auf einem Zeitstrahl`() {
        val zs = Zeitstrahl(Beispiel.haushalt(), Beispiel.konten(), ref, annahmen, Beispiel.heute)
        val m = zs.berechneMehrere(listOf(Beispiel.bestand, Beispiel.neubau), YearMonth.of(2027, 1), 12, schritt = 6)
        assertEquals(setOf(Beispiel.bestand, Beispiel.neubau), m.keys)
        assertTrue(m.values.all { it.size == 2 })
    }

    @Test
    fun `Zinsoptimierung verschiebt den Kauf nicht`() {
        val kauf = YearMonth.of(2027, 3)
        val a = Planer(Beispiel.haushalt(), ref, Annahmen(optimierung = Optimierung.MIN_ZINSKOSTEN)).werte(Beispiel.bestand, kauf, vermoegen = null)
        val machbar = a.varianten.filter { it.machbar && !it.unterVorbehalt }
        val billigste = machbar.minBy { it.benoetigt }
        val guenstigste = machbar.minBy { it.zinskosten }
        assertTrue(guenstigste.benoetigt > billigste.benoetigt, "Testfall braucht eine Variante mit mehr Eigenkapital und weniger Zinsen")
        // Reicht das Geld nur für die Variante mit wenig Eigenkapital, wird diese gewählt.
        assertEquals(billigste, a.waehle(billigste.benoetigt))
        // Reicht es für alles, gewinnen die geringsten Zinsen.
        assertEquals(guenstigste, a.waehle(1e9))
        // Reicht es für nichts, gilt die kleinste Zielsparsumme.
        assertEquals(billigste, a.waehle(0.0))

        val frueh = { o: Optimierung -> Zeitstrahl(Beispiel.haushalt(), Beispiel.konten(), ref, Annahmen(optimierung = o), Beispiel.heute).fruehesterKauf(Beispiel.bestand, kauf, 36)?.kaufmonat }
        assertEquals(frueh(Optimierung.MIN_EIGENKAPITAL), frueh(Optimierung.MIN_ZINSKOSTEN))
    }

    @Test
    fun `fehlendes Netto wird als Engpass benannt`() {
        val haushalt = Beispiel.haushalt().let { h ->
            h.copy(personen = h.personen.map { p -> Person(p.name, p.einkommen.map { it.copy(nettoMonat = 0.0) }) })
        }
        val a = Planer(haushalt, ref, annahmen).werte(Beispiel.bestand, YearMonth.of(2027, 3), vermoegen = null)
        val v = a.waehle(0.0)!!
        assertTrue(v.finanzierung!!.darlehen.isEmpty())
        assertTrue(v.engpass.any { "nichts für eine Kreditrate" in it }, v.engpass.toString())
    }

    @Test
    fun `Rangfolge bei L-Bank`() {
        val kauf = YearMonth.of(2027, 3)
        val a = Planer(Beispiel.haushalt(), ref, annahmen).werte(Beispiel.bestand, kauf, vermoegen = null)
        val kosten = Kosten.berechne(Beispiel.bestand, ref)
        val z15 = a.varianten.filter { it.programme == setOf(Foerderprogramm.LBANK_Z15) && it.machbar }
        assertEquals(setOf(Rangfolge.LBANK_VOR_BANK, Rangfolge.LBANK_ERGAENZUNG, Rangfolge.BANK_VOR_LBANK), z15.map { it.rang }.toSet())
        val vor = z15.single { it.rang == Rangfolge.LBANK_VOR_BANK }
        val nach = z15.single { it.rang == Rangfolge.BANK_VOR_LBANK }
        val erg = z15.single { it.rang == Rangfolge.LBANK_ERGAENZUNG }
        // 15 % im ersten Rang, 25 % wenn die Bank vorgeht
        assertTrue(vor.eigenkapital >= 0.15 * kosten.summe - 1 && vor.eigenkapital < 0.25 * kosten.summe)
        assertTrue(nach.eigenkapital >= 0.25 * kosten.summe - 1)
        // Bank hinter der L-Bank zahlt den Aufschlag
        val bankVor = vor.finanzierung!!.darlehen.single { it.name == "Bankdarlehen" }
        val aufbau = de.haeuslebauer.core.rechnen.FinanzierungsAufbau(Beispiel.haushalt(), ref, annahmen)
        val obj = kosten.kaufpreis + kosten.sanierung
        val ohneAufschlag = aufbau.bankzins(annahmen.bankZinsbindungJahre, (kosten.summe - vor.eigenkapital) / obj)
        assertEquals(ohneAufschlag + annahmen.nachrangAufschlag, bankVor.sollzins, 1e-9)
        // Ergänzungsfinanzierung statt Bank
        val e = erg.finanzierung!!.darlehen.single { it.name == "L-Bank Ergänzungsfinanzierung" }
        assertEquals(0.0455, e.sollzins, 1e-9)
        assertTrue(erg.finanzierung!!.darlehen.none { it.name == "Bankdarlehen" })
    }

    @Test
    fun `Bank im ersten Rang rechnet die L-Bank nicht in ihren Beleihungsauslauf`() {
        val kosten = Kosten.berechne(Beispiel.bestand, ref)
        val aufbau = de.haeuslebauer.core.rechnen.FinanzierungsAufbau(Beispiel.haushalt(), ref, annahmen)
        val ek = 0.25 * kosten.summe
        val hoechst = mapOf(Foerderprogramm.LBANK_Z15 to 344_500.0)
        val f = aufbau.baue(Beispiel.bestand, kosten, ek, setOf(Foerderprogramm.LBANK_Z15), hoechst, 0.0, Rangfolge.BANK_VOR_LBANK)
        val bank = f.darlehen.single { it.name == "Bankdarlehen" }
        val obj = kosten.kaufpreis + kosten.sanierung
        assertEquals(aufbau.bankzins(annahmen.bankZinsbindungJahre, bank.betrag / obj), bank.sollzins, 1e-9)
    }

    @Test
    fun `L-Bank braucht zwoelf Monate Vorlauf`() {
        val heute = YearMonth.of(2026, 12)
        val planer = Planer(Beispiel.haushalt(), ref, annahmen, heute)
        val frueh = planer.werte(Beispiel.bestand, heute.plusMonths(6), vermoegen = null)
        assertEquals(de.haeuslebauer.core.rechnen.Pruefstatus.NICHT_ZULAESSIG, frueh.foerderung.getValue(Foerderprogramm.LBANK_Z15).status)
        assertTrue(frueh.varianten.none { Foerderprogramm.LBANK_Z15 in it.programme })
        assertTrue(frueh.foerderung.getValue(Foerderprogramm.KFW_308).punkte.first().erfuellt == true)
        val spaet = planer.werte(Beispiel.bestand, heute.plusMonths(12), vermoegen = null)
        assertEquals(heute, spaet.foerderung.getValue(Foerderprogramm.LBANK_Z15).antragsmonat)
        assertTrue(spaet.foerderung.getValue(Foerderprogramm.LBANK_Z15).punkte.first().erfuellt == true)
    }
}
