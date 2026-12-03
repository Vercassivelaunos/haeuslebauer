package de.haeuslebauer.core.format

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Formatieren und Einlesen von Zahlen, Monaten und Daten in deutscher Schreibweise. */
object Zahlen {
    private val de = Locale.GERMANY

    fun euro(betrag: Double): String = "%,.0f €".format(de, betrag)
    fun euroGenau(betrag: Double): String = "%,.2f €".format(de, betrag)
    fun prozent(anteil: Double, stellen: Int = 2): String = "%,.${stellen}f %%".format(de, anteil * 100)

    /** Zahl für ein Eingabefeld, ohne Tausenderpunkte. */
    fun eingabe(wert: Double): String =
        if (wert == Math.rint(wert)) "%.0f".format(de, wert) else "%.4f".format(de, wert).trimEnd('0').trimEnd(',')

    /**
     * Liest „1.234,56“, „1234,56“, „1234.56“, „1.234“ (Tausenderpunkt) und „250 €“.
     * Gibt null zurück, wenn der Text keine Zahl ist.
     */
    fun lies(text: String): Double? {
        var t = text.replace("€", "").replace("%", "").replace(" ", "").replace(" ", "").trim()
        if (t.isEmpty()) return null
        t = when {
            t.contains(',') -> t.replace(".", "").replace(',', '.')
            t.count { it == '.' } > 1 -> t.replace(".", "")
            Regex("""^-?\d{1,3}\.\d{3}$""").matches(t) -> t.replace(".", "")
            else -> t
        }
        return t.toDoubleOrNull()
    }

    fun monat(m: YearMonth): String = "${m.month.getDisplayName(TextStyle.FULL, de)} ${m.year}"
    fun monatKurz(m: YearMonth): String = "%02d.%d".format(m.monthValue, m.year)

    /** Liest „03.2028“, „3/2028“ oder „2028-03“. */
    fun liesMonat(text: String): YearMonth? {
        val t = text.trim()
        Regex("""^(\d{1,2})[./-](\d{4})$""").matchEntire(t)?.let { m ->
            val monat = m.groupValues[1].toInt()
            if (monat in 1..12) return YearMonth.of(m.groupValues[2].toInt(), monat)
        }
        Regex("""^(\d{4})-(\d{1,2})$""").matchEntire(t)?.let { m ->
            val monat = m.groupValues[2].toInt()
            if (monat in 1..12) return YearMonth.of(m.groupValues[1].toInt(), monat)
        }
        return null
    }

    private val datumFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    fun datum(d: LocalDate): String = d.format(datumFormat)

    /** Liest „05.03.2021“ oder „5.3.2021“. */
    fun liesDatum(text: String): LocalDate? {
        val m = Regex("""^(\d{1,2})\.(\d{1,2})\.(\d{4})$""").matchEntire(text.trim()) ?: return null
        return runCatching { LocalDate.of(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt()) }.getOrNull()
    }
}
