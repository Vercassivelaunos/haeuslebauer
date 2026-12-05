package de.haeuslebauer.app.daten

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.haeuslebauer.core.modell.AppDaten
import de.haeuslebauer.core.modell.Objekt
import de.haeuslebauer.core.rechnen.Sparprognose
import de.haeuslebauer.core.rechnen.Vermoegen
import de.haeuslebauer.core.rechnen.Zeitstrahl
import de.haeuslebauer.core.rechnen.ZeitstrahlPunkt
import de.haeuslebauer.core.referenz.Referenz
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.YearMonth

/** Ergebnis der Berechnung für die Übersicht. */
data class Uebersicht(
    val objekt: Objekt,
    /** Auswertung für den gewählten Kaufmonat. */
    val punkt: ZeitstrahlPunkt,
    /** Frühester machbarer Kaufmonat innerhalb des Suchzeitraums; null = keiner. */
    val fruehester: ZeitstrahlPunkt?,
    val kaufmonatGewaehlt: Boolean,
    val vermoegenHeute: Vermoegen,
    val suchzeitraumMonate: Int,
)

/** Zeitstrahl eines Objekts: ein Punkt je Monat ab [ZeitstrahlDaten.von]. */
data class ObjektVerlauf(val objekt: Objekt, val punkte: List<ZeitstrahlPunkt>) {
    val fruehester: ZeitstrahlPunkt? get() = punkte.firstOrNull { it.status == de.haeuslebauer.core.rechnen.Machbarkeit.MACHBAR }
}

data class ZeitstrahlDaten(
    val von: YearMonth,
    val monate: List<YearMonth>,
    val verlaeufe: List<ObjektVerlauf>,
    /** Kaltmiete von heute bis zum jeweiligen Monat. */
    val mieteBis: List<Double>,
    val mieteMonat: Double,
)

sealed interface ZeitstrahlZustand {
    data object Laeuft : ZeitstrahlZustand
    data object Fehlende : ZeitstrahlZustand
    data class Fertig(val daten: ZeitstrahlDaten) : ZeitstrahlZustand
    data class Fehler(val meldung: String) : ZeitstrahlZustand
}

sealed interface Berechnung {
    data object Laeuft : Berechnung
    data class Fehlende(val was: String) : Berechnung
    data class Fertig(val uebersicht: Uebersicht) : Berechnung
    data class Fehler(val meldung: String) : Berechnung
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val speicher = Speicher(app.filesDir)
    private val speicherSperre = Mutex()

    val referenz: Referenz = Referenz.eingebettet()

    private val _daten = MutableStateFlow(speicher.laden())
    val daten: StateFlow<AppDaten> = _daten.asStateFlow()

    /** Ändert den Datenbestand und speichert ihn im Hintergrund. */
    fun aendern(aenderung: (AppDaten) -> AppDaten) {
        _daten.update(aenderung)
        viewModelScope.launch(Dispatchers.IO) {
            speicherSperre.withLock { speicher.speichern(_daten.value) }
        }
    }

    val berechnung: StateFlow<Berechnung> = _daten
        .debounce(300)
        .mapLatest { berechne(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Berechnung.Laeuft)

    /** Zeitstrahl über den Suchzeitraum; wird nur berechnet, solange der Bildschirm ihn anzeigt. */
    val zeitstrahl: StateFlow<ZeitstrahlZustand> = _daten
        .debounce(300)
        .mapLatest { berechneZeitstrahl(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ZeitstrahlZustand.Laeuft)

    private fun berechneZeitstrahl(d: AppDaten): ZeitstrahlZustand {
        if (!d.eingerichtet || d.objekte.isEmpty()) return ZeitstrahlZustand.Fehlende
        return try {
            val heute = LocalDate.now()
            val zs = Zeitstrahl(d.haushalt, d.konten, referenz, d.annahmen, heute)
            val von = YearMonth.from(heute).plusMonths(d.annahmen.antragVorlaufMonate.toLong())
            val monate = (0 until SUCHZEITRAUM_MONATE).map { von.plusMonths(it.toLong()) }
            val verlaeufe = d.zeitstrahlAuswahl.map { o -> ObjektVerlauf(o, monate.map { zs.punkt(o, it) }) }
            ZeitstrahlZustand.Fertig(ZeitstrahlDaten(von, monate, verlaeufe, monate.map { zs.mieteBis(it) }, d.haushalt.mieteMonat))
        } catch (e: Exception) {
            ZeitstrahlZustand.Fehler(e.message ?: e.toString())
        }
    }

    private fun berechne(d: AppDaten): Berechnung {
        if (!d.eingerichtet) return Berechnung.Fehlende("Haushalt")
        val objekt = d.aktivesObjekt ?: return Berechnung.Fehlende("Objekt")
        return try {
            val heute = LocalDate.now()
            val zs = Zeitstrahl(d.haushalt, d.konten, referenz, d.annahmen, heute)
            // Der Förderantrag muss vor dem Kauf gestellt werden; frühester Kauf daher nach dem Antragsvorlauf.
            val start = YearMonth.from(heute).plusMonths(d.annahmen.antragVorlaufMonate.toLong())
            val fruehester = zs.fruehesterKauf(objekt, start, SUCHZEITRAUM_MONATE)
            val ziel = d.zielKaufmonat ?: fruehester?.kaufmonat ?: start.plusMonths(12)
            val punkt = if (fruehester != null && fruehester.kaufmonat == ziel) fruehester else zs.punkt(objekt, ziel)
            val vermoegenHeute = Sparprognose(d.konten, referenz, d.annahmen, heute).am(heute)
            Berechnung.Fertig(Uebersicht(objekt, punkt, fruehester, d.zielKaufmonat != null, vermoegenHeute, SUCHZEITRAUM_MONATE))
        } catch (e: Exception) {
            Berechnung.Fehler(e.message ?: e.toString())
        }
    }

    companion object {
        const val SUCHZEITRAUM_MONATE = 72
    }
}
