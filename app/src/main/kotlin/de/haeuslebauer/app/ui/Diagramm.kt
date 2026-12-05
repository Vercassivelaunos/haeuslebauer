package de.haeuslebauer.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.YearMonth
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Kategoriale Reihenfarben in fester Reihenfolge (validierte Referenzpalette), je für hell und dunkel. */
@Composable
fun reihenFarbe(slot: Int): Color {
    val hell = listOf(0xFF257DE0, 0xFFF47230, 0xFF00B894, 0xFFF2A600)
    val dunkel = listOf(0xFF338CED, 0xFFE76624, 0xFF00A888, 0xFFD28E05)
    return Color((if (isSystemInDarkTheme()) dunkel else hell)[slot.coerceIn(0, 3)])
}

data class Reihe(val name: String, val farbe: Color, val werte: List<Double?>, val gestrichelt: Boolean = false)

/** Markierung eines Punktes auf einer Reihe, z. B. frühester Kauf. */
data class Markierung(val index: Int, val wert: Double, val farbe: Color)

/**
 * Liniendiagramm über Monate mit einer Y-Achse in Euro. Tippen oder seitliches Wischen wählt einen Monat
 * (Fadenkreuz); die Werte dazu zeigt der Aufrufer über [onAuswahl] an.
 */
@Composable
fun LinienDiagramm(
    monate: List<YearMonth>,
    reihen: List<Reihe>,
    auswahl: Int?,
    onAuswahl: (Int) -> Unit,
    modifier: Modifier = Modifier,
    markierungen: List<Markierung> = emptyList(),
) {
    val messer = rememberTextMeasurer()
    val textFarbe = MaterialTheme.colorScheme.onSurfaceVariant
    val gitter = MaterialTheme.colorScheme.outlineVariant
    val flaeche = MaterialTheme.colorScheme.surface
    val schrift = TextStyle(fontSize = 11.sp, color = textFarbe)
    val alle = reihen.flatMap { it.werte.filterNotNull() } + markierungen.map { it.wert }
    if (monate.size < 2 || alle.isEmpty()) return
    val (yMin, yMax, schritt) = achse(min(0.0, alle.min()), alle.max())

    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(240.dp)
                .pointerInput(monate.size) {
                    val links = 52.dp.toPx()
                    fun index(x: Float) = (((x - links) / (size.width - links - 8.dp.toPx())) * (monate.size - 1)).toInt().coerceIn(0, monate.size - 1)
                    detectTapGestures { onAuswahl(index(it.x)) }
                }
                .pointerInput(monate.size) {
                    val links = 52.dp.toPx()
                    fun index(x: Float) = (((x - links) / (size.width - links - 8.dp.toPx())) * (monate.size - 1)).toInt().coerceIn(0, monate.size - 1)
                    detectHorizontalDragGestures { change, _ -> onAuswahl(index(change.position.x)) }
                },
        ) {
            val links = 52.dp.toPx()
            val rechts = size.width - 8.dp.toPx()
            val oben = 8.dp.toPx()
            val unten = size.height - 22.dp.toPx()
            fun x(i: Int) = links + (rechts - links) * i / (monate.size - 1)
            fun y(v: Double) = (unten - (unten - oben) * ((v - yMin) / (yMax - yMin))).toFloat()

            // Gitter und Y-Beschriftung
            var v = yMin
            while (v <= yMax + 1e-6) {
                drawLine(gitter, Offset(links, y(v)), Offset(rechts, y(v)), strokeWidth = 1.dp.toPx())
                val t = messer.measure(kurzEuro(v), schrift)
                drawText(t, topLeft = Offset(links - t.size.width - 6.dp.toPx(), y(v) - t.size.height / 2))
                v += schritt
            }
            // X-Beschriftung: Jahreswechsel; Beschriftungen, die sich überlappen würden, entfallen
            var frei = Float.NEGATIVE_INFINITY
            monate.forEachIndexed { i, m ->
                if (m.monthValue == 1) {
                    val t = messer.measure(m.year.toString(), schrift)
                    val px = (x(i) - t.size.width / 2).coerceIn(links, rechts - t.size.width)
                    drawLine(gitter, Offset(x(i), unten), Offset(x(i), unten + 3.dp.toPx()), strokeWidth = 1.dp.toPx())
                    if (px >= frei) {
                        drawText(t, topLeft = Offset(px, unten + 4.dp.toPx()))
                        frei = px + t.size.width + 6.dp.toPx()
                    }
                }
            }
            // Fadenkreuz
            if (auswahl != null && auswahl in monate.indices) {
                drawLine(textFarbe, Offset(x(auswahl), oben), Offset(x(auswahl), unten), strokeWidth = 1.dp.toPx())
            }
            // Linien
            reihen.forEach { r ->
                val pfad = Path()
                var offen = false
                r.werte.forEachIndexed { i, w ->
                    if (w == null) { offen = false; return@forEachIndexed }
                    if (!offen) pfad.moveTo(x(i), y(w)) else pfad.lineTo(x(i), y(w))
                    offen = true
                }
                drawPath(
                    pfad, r.farbe,
                    style = Stroke(
                        width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round,
                        pathEffect = if (r.gestrichelt) PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx())) else null,
                    ),
                )
            }
            // Markierungen und Punkte am Fadenkreuz, jeweils mit Ring in Flächenfarbe
            fun punkt(i: Int, w: Double, farbe: Color, r: Float) {
                drawCircle(flaeche, radius = r + 2.dp.toPx(), center = Offset(x(i), y(w)))
                drawCircle(farbe, radius = r, center = Offset(x(i), y(w)))
            }
            markierungen.forEach { punkt(it.index, it.wert, it.farbe, 5.dp.toPx()) }
            if (auswahl != null) reihen.forEach { r -> r.werte.getOrNull(auswahl)?.let { punkt(auswahl, it, r.farbe, 4.dp.toPx()) } }
        }
        Legende(reihen)
    }
}

@Composable
private fun Legende(reihen: List<Reihe>) {
    FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        reihen.forEach { r ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 14.dp, height = 3.dp).background(r.farbe, RoundedCornerShape(2.dp)))
                Text(" ${r.name}${if (r.gestrichelt) " (gestrichelt)" else ""}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Achse mit runden Schritten: (Minimum, Maximum, Schritt). */
private fun achse(min: Double, max: Double): Triple<Double, Double, Double> {
    val spanne = max(max - min, 1.0)
    val roh = spanne / 4
    val basis = 10.0.pow(floor(log10(roh)))
    val schritt = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * basis }.first { it >= roh }
    return Triple(floor(min / schritt) * schritt, ceil(max / schritt) * schritt, schritt)
}

private fun kurzEuro(v: Double): String = when {
    kotlin.math.abs(v) >= 10_000 -> "%,.0f T€".format(java.util.Locale.GERMANY, v / 1000)
    else -> "%,.0f €".format(java.util.Locale.GERMANY, v)
}
