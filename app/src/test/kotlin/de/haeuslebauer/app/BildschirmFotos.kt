package de.haeuslebauer.app

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.haeuslebauer.app.daten.AppViewModel
import de.haeuslebauer.app.ui.HaeuslebauerApp
import de.haeuslebauer.app.ui.HaeuslebauerTheme
import de.haeuslebauer.core.modell.AppDaten
import de.haeuslebauer.core.modell.EinkommensPhase
import de.haeuslebauer.core.modell.Energiestandard
import de.haeuslebauer.core.modell.Haushalt
import de.haeuslebauer.core.modell.Kind
import de.haeuslebauer.core.modell.Konto
import de.haeuslebauer.core.modell.Kontostand
import de.haeuslebauer.core.modell.Kontotyp
import de.haeuslebauer.core.modell.Objekt
import de.haeuslebauer.core.modell.Objektart
import de.haeuslebauer.core.modell.Person
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/**
 * Rendert die wichtigsten Bildschirme mit erfundenen Beispieldaten und legt PNGs unter build/bildschirmfotos ab.
 * Kein Vergleich mit Referenzbildern; die Bilder dienen zum Ansehen.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h2400dp-xhdpi")
class BildschirmFotos {
    @get:Rule val rule = createComposeRule()

    private fun beispiel(): AppDaten {
        val heute = LocalDate.now()
        return AppDaten(
            haushalt = Haushalt(
                personen = listOf(
                    Person("A", listOf(EinkommensPhase(YearMonth.of(2020, 1), 6454.0, 5535.0))),
                    Person("B", listOf(
                        EinkommensPhase(YearMonth.of(2024, 3), 0.0, 0.0, bezeichnung = "Elternzeit"),
                        EinkommensPhase(YearMonth.from(heute).plusMonths(21), 5900.0, 4300.0, bezeichnung = "Rückkehr"),
                    )),
                ),
                kinder = listOf(Kind("K1", LocalDate.of(2021, 5, 10)), Kind("K2", LocalDate.of(2024, 2, 20))),
                wohneigentumVorhanden = false, pkvMonat = 650.0, fahrzeuge = 1, mieteMonat = 1400.0,
            ),
            objekte = listOf(
                Objekt("b1", "Reihenhaus Bestand", Objektart.BESTAND, 520_000.0, 130.0, energieklasse = "G", baujahr = 1975, sanierungskosten = 80_000.0),
                Objekt("n1", "Neubau EH40", Objektart.NEUBAU, 620_000.0, 140.0, grundstueckspreis = 220_000.0, energiestandard = Energiestandard.EH40, makler = false),
            ),
            konten = listOf(
                Konto("t1", "Tagesgeld", Kontotyp.TAGESGELD, 800.0, 0.02, staende = listOf(Kontostand(heute.minusDays(3), 40_000.0))),
                Konto("d1", "Depot", Kontotyp.DEPOT, 500.0, 0.04, staende = listOf(Kontostand(heute.minusDays(3), 60_000.0, 45_000.0))),
            ),
            aktivesObjektId = "b1",
            zeitstrahlObjekte = listOf("b1", "n1"),
        )
    }

    private fun foto(name: String) {
        val bild = rule.onRoot().captureToImage().asAndroidBitmap()
        val ordner = File("build/bildschirmfotos").apply { mkdirs() }
        File(ordner, "$name.png").outputStream().use { bild.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun warteAufText(text: String) =
        rule.waitUntil(60_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun bildschirme() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        File(app.filesDir, "daten.json").writeText(beispiel().alsJson())
        val vm = AppViewModel(app)
        rule.setContent { HaeuslebauerTheme { HaeuslebauerApp(vm) } }

        warteAufText("Gewählte Finanzierung")
        foto("1_uebersicht")

        rule.onNodeWithText("Finanzierung im Detail").performScrollTo().performClick()
        warteAufText("Tilgungsplan")
        foto("2_finanzierung")

        rule.onNodeWithText("‹ Zurück").performClick()
        warteAufText("Zeitstrahl ansehen")
        rule.onNodeWithText("Zeitstrahl ansehen").performScrollTo().performClick()
        warteAufText("Frühester Kauf")
        warteAufText("Erspartes und Zielsparsumme")
        foto("3_zeitstrahl")
    }
}
