package com.mahjongscores.ui

import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahjongscores.core.Look
import com.mahjongscores.core.Track
import com.mahjongscores.core.ticks

// Checked for colour-blind separation on the light and dark card colours.
private val slotsLight = listOf(0xFF257DE0, 0xFFF47230, 0xFF00B894, 0xFFF2A600, 0xFFEE7FAC, 0xFF008A17).map { it.toInt() }
private val slotsDark = listOf(0xFF338CED, 0xFFE76624, 0xFF00A888, 0xFFD28E05, 0xFFE24D8B, 0xFF0AAC23).map { it.toInt() }
fun slotColour(slot: Int, dark: Boolean) = (if (dark) slotsDark else slotsLight)[slot]

class GraphInk(val ink: Int, val soft: Int, val grid: Int, val surface: Int, val dark: Boolean)

/** Where the plot sits inside the graph, so touches can be matched to a hand. */
class PlotArea(val left: Float, val right: Float, val points: Int) {
    fun x(i: Int) = if (points < 2) left else left + (right - left) * i / (points - 1)
    fun at(x: Float) = if (points < 2) 0 else Math.round((x - left) / (right - left) * (points - 1)).coerceIn(0, points - 1)
}

/** Draws the graph on any Android canvas: the screen, a picture or a PDF. [u] is the size of one dp. */
fun drawGraph(c: Canvas, w: Float, h: Float, u: Float, d: Track, k: GraphInk, money: (Long) -> String, pick: Int? = null): PlotArea {
    val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11.5f * u }
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val marks = ticks(d.lines.minOf { it.min() }, d.lines.maxOf { it.max() })
    val named = d.names.size <= 4
    val nameW = if (named) minOf(76 * u, d.names.maxOf { text.measureText(it) } + 2 * u) else 0f
    val top = 8 * u; val bottom = h - 22 * u
    val points = d.lines[0].size
    val area = PlotArea(marks.maxOf { text.measureText(money(it)) } + 8 * u, w - nameW - 12 * u, points)
    fun y(v: Long) = bottom - (bottom - top) * (v - marks.first()) / (marks.last() - marks.first()).toFloat()

    for (m in marks) {
        line.color = if (m == 0L) k.soft else k.grid; line.strokeWidth = u
        c.drawLine(area.left, y(m), area.right, y(m), line)
        text.color = k.soft; val s = money(m)
        c.drawText(s, area.left - 6 * u - text.measureText(s), y(m) + 4 * u, text)
    }
    // Labels along the bottom: as many as fit without touching.
    val widest = d.labels.maxOf { text.measureText(it) } + 14 * u
    val every = maxOf(1, Math.ceil((points - 1) * widest / (area.right - area.left).toDouble()).toInt())
    for (i in 0 until points step every) {
        val s = d.labels[i]; val half = text.measureText(s) / 2
        c.drawText(s, (area.x(i) - half).coerceIn(0f, w - 2 * half), h - 5 * u, text)
    }
    if (pick != null) { line.color = k.soft; line.strokeWidth = u; c.drawLine(area.x(pick), top, area.x(pick), bottom, line) }
    d.lines.forEachIndexed { n, v ->
        val path = Path(); v.forEachIndexed { i, a -> if (i == 0) path.moveTo(area.x(i), y(a)) else path.lineTo(area.x(i), y(a)) }
        line.color = slotColour(d.slots[n], k.dark); line.strokeWidth = 2 * u; c.drawPath(path, line)
    }
    d.lines.forEachIndexed { n, v ->
        val i = pick ?: (points - 1)
        fill.color = k.surface; c.drawCircle(area.x(i), y(v[i]), 6 * u, fill)
        fill.color = slotColour(d.slots[n], k.dark); c.drawCircle(area.x(i), y(v[i]), 4 * u, fill)
    }
    if (named) { // names at the line ends, nudged apart when lines finish close together
        val gap = 14 * u
        val order = d.names.indices.sortedBy { y(d.lines[it].last()) }
        val at = FloatArray(order.size); order.forEachIndexed { i, n -> at[i] = maxOf(y(d.lines[n].last()), if (i == 0) top else at[i - 1] + gap) }
        for (i in at.indices.reversed()) at[i] = minOf(at[i], if (i == at.lastIndex) bottom else at[i + 1] - gap)
        text.color = k.ink
        order.forEachIndexed { i, n -> c.drawText(TextUtils.ellipsize(d.names[n], text, nameW, TextUtils.TruncateAt.END).toString(), area.right + 10 * u, at[i] + 4 * u, text) }
    }
    return area
}

/** [heading] describes a point, such as "After hand 5". */
@Composable
fun GraphCard(title: String, d: Track, money: (Long) -> String, axis: (Long) -> String, note: String? = null, heading: (Int) -> String) {
    val t = LocalTr.current
    val p = LocalPalette.current
    val glass = LocalLook.current == Look.GLASS
    val last = d.lines[0].lastIndex
    var pick by remember(d) { mutableStateOf<Int?>(null) }
    val u = LocalDensity.current.density
    var area by remember { mutableStateOf<PlotArea?>(null) }
    val plate = if (glass) Color(0xFF0A2422) else p.surface
    val ink = GraphInk(p.ink.toArgb(), (if (glass) Color(0xFFB9CCC8) else p.soft).toArgb(), (if (glass) Color(0xFF2A4644) else p.line).toArgb(), plate.toArgb(), p.dark)
    val said = title + ". " + d.names.indices.joinToString(", ") { d.names[it] + " " + money(d.lines[it].last()) }
    Card(title, tall = true) {
        Canvas(
            Modifier.fillMaxWidth().height(230.dp)
                .then(if (glass) Modifier.clip(RoundedCornerShape(12.dp)).background(plate.copy(alpha = .92f)).padding(8.dp) else Modifier)
                .semantics { contentDescription = said }
                .pointerInput(d) { detectTapGestures { o -> val i = area?.at(o.x); pick = if (i == pick) null else i } }
                .pointerInput(d) { detectHorizontalDragGestures { e, _ -> pick = area?.at(e.position.x) } },
        ) {
            drawIntoCanvas { area = drawGraph(it.nativeCanvas, size.width, size.height, u, d, ink, axis, pick) }
        }
        Note(heading(pick ?: last) + if (pick == null && last > 0) t(". Tap or drag the graph to look back.", "。點按或拖動圖表可查看之前。", "。点按或拖动图表可查看之前。") else "")
        for (row in d.names.indices.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for (n in row) Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(slotColour(d.slots[n], p.dark))))
                Text(d.names[n], Modifier.weight(1f).padding(horizontal = 6.dp), fontSize = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(money(d.lines[n][pick ?: last]), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, style = figures, maxLines = 1)
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
        if (note != null) Note(note)
    }
}

@Composable
fun GameGraph(g: com.mahjongscores.core.Game) {
    val t = LocalTr.current
    val d = remember(g) { com.mahjongscores.core.trackGame(g) { "$it" } }
    GraphCard(t("Net win or loss", "輸贏走勢", "输赢走势"), d, { native(g.rules, it) }, { native(g.rules, it, false) }, t.graphNote(g)) {
        if (it == 0) (if (g.opening != null) t("Scores before using the app", "使用程式前的分數", "使用本应用前的分数") else t("Start", "開始", "开始")) else t("After hand $it", "第${it}鋪後", "第${it}把后")
    }
}

fun Tr.graphNote(g: com.mahjongscores.core.Game) =
    if (g.rules.set == com.mahjongscores.core.RuleSet.RIICHI) this("Points won or lost, before the placement bonus.", "以點數計算，未計順位馬。", "按点数计算，未计顺位马。") else null
