package de.haeuslebauer.core.rechnen

import de.haeuslebauer.core.referenz.Referenz

/** Hilfe beim Erfassen: Monatsbrutto A13 in Baden-Württemberg laut LBV-Tabellen der Referenzdaten. */
object Besoldung {
    val stufen: List<Int> get() = (3..10).toList()

    /**
     * Grundgehalt + Strukturzulage + Familienzuschlag.
     * [ehebezogenTeilen]: beide Ehegatten im öffentlichen Dienst → ehebezogener Teil je zur Hälfte.
     * [kinderZuschlag]: Kinderanteile erhält nur ein Elternteil.
     */
    fun a13Brutto(
        ref: Referenz,
        stufe: Int,
        verheiratet: Boolean,
        ehebezogenTeilen: Boolean,
        kinder: Int,
        kinderZuschlag: Boolean,
        strukturzulage: Boolean = true,
    ): Double {
        val b = ref.besoldungA13
        val grund = b.grundgehalt[stufe.toString()] ?: error("Stufe $stufe nicht in der Tabelle")
        var summe = grund + if (strukturzulage) b.strukturzulage else 0.0
        if (verheiratet) summe += if (ehebezogenTeilen) b.familienzuschlagVerheiratet / 2 else b.familienzuschlagVerheiratet
        if (kinderZuschlag && kinder >= 1) {
            summe += b.familienzuschlagJeKind + b.erhoehungErstesKind
            if (kinder >= 2) summe += b.familienzuschlagJeKind + (b.erhoehungZweitesKindNachStufe[stufe.toString()] ?: 0.0)
            if (kinder >= 3) error("Ab dem 3. Kind gelten eigene Beträge; bitte Brutto direkt eingeben")
        }
        return summe
    }
}
