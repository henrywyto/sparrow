package com.mahjongscores.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.mahjongscores.R
import com.mahjongscores.core.*
import java.io.File
import java.io.OutputStream

/** The optional parts of a shared or exported result. */
data class Parts(val rounds: Boolean = false, val graph: Boolean = false)

private const val W = 1080f
private const val M = 60f
private const val INK = 0xFF12211C.toInt()
private const val SOFT = 0xFF52645C.toInt()
private const val UP = 0xFF0B6B50.toInt()
private const val DOWN = 0xFFB9202C.toInt()
private const val RULE = 0xFFD0DCD5.toInt()

/** Lays the result out down a page [W] units wide. With a [pageHeight] it starts a new page when something won't fit. */
private class Sheet(var c: Canvas, val pageHeight: Float?, val newPage: (() -> Canvas)?) {
    var y = 0f
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    fun fits(h: Float) = pageHeight == null || y + h <= pageHeight - M
    fun turn() { c = newPage!!(); y = M }
    fun room(h: Float) { if (!fits(h)) turn() }

    private fun style(size: Float, color: Int, bold: Boolean, font: Typeface? = null) = paint.apply {
        textSize = size; this.color = color
        typeface = font ?: Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    /** With [shrink] the text gets smaller to fit [max]; otherwise it is cut with an ellipsis. */
    fun text(s: String, x: Float, at: Float, size: Float, color: Int, bold: Boolean = false, right: Boolean = false, max: Float = 9999f, shrink: Boolean = false, font: Typeface? = null) {
        val p = style(size, color, bold, font)
        if (shrink) { val w = p.measureText(s); if (w > max) p.textSize = size * max / w }
        val out = if (shrink) s else TextUtils.ellipsize(s, p, max, TextUtils.TruncateAt.END).toString()
        c.drawText(out, if (right) x - p.measureText(out) else x, at, p)
    }

    fun layout(s: String, width: Float, size: Float, color: Int): StaticLayout =
        StaticLayout.Builder.obtain(s, 0, s.length, TextPaint(style(size, color, false)), width.toInt()).setMaxLines(4).setEllipsize(TextUtils.TruncateAt.END).build()

    fun put(l: StaticLayout, x: Float, at: Float) { c.save(); c.translate(x, at); l.draw(c); c.restore() }
    fun box(x: Float, top: Float, r: Float, b: Float, rad: Float, color: Int) { fill.color = color; c.drawRoundRect(x, top, r, b, rad, rad, fill) }
    fun line(at: Float) { fill.color = RULE; c.drawRect(M, at, W - M, at + 2, fill) }
    fun heading(s: String) { text(s, M, y + 40, 42f, INK, true); y += 72 }
}

private fun Sheet.result(ctx: Context, g: Game, t: Tr, parts: Parts) {
    val r = g.rules
    val s = replay(g)
    val net = payouts(r, s)
    val pointed = r.set == RuleSet.RIICHI || r.set == RuleSet.MCR
    fun tone(n: Long) = if (n > 0) UP else if (n < 0) DOWN else SOFT

    box(0f, 0f, W, 270f, 0f, 0xFF0B4A3A.toInt())
    box(M, 56f, M + 116, 206f, 20f, 0xFF1F8A66.toInt()); box(M, 56f, M + 116, 194f, 20f, 0xFFFBFBF4.toInt())
    text(ruleTile(r.set), M + 14, 157f, 88f, 0xFFC5202E.toInt(), font = ResourcesCompat.getFont(ctx, R.font.tile))
    text(t.title(g), M + 150, 118f, 56f, Color.WHITE, true, max = W - 2 * M - 150)
    text(t.under(g) + t(", ${g.hands.size} hands", "，共${g.hands.size}鋪", "，共${g.hands.size}把"), M + 150, 178f, 36f, 0xFFCFE6DC.toInt(), max = W - 2 * M - 150)
    y = 310f

    ranking(net).forEachIndexed { i, p ->
        text("${i + 1}", M, y + 50, 44f, SOFT)
        text(g.players[p], M + 64, y + 50, 48f, INK, true, max = 470f)
        if (pointed) text(t("${points(s.scores[p])} points", "${points(s.scores[p])}分", "${points(s.scores[p])}分"), M + 64, y + 90, 30f, SOFT)
        text(money(net[p], r.currency, true), W - M, y + 50, 50f, tone(net[p]), true, true)
        y += if (pointed) 112 else 86
    }
    y += 14; line(y); y += 34
    heading(t("Who pays whom", "誰找數給誰", "谁付给谁"))
    val pays = settle(net)
    if (pays.isEmpty()) { text(t("Everyone is even", "打和", "打平"), M, y + 34, 40f, INK); y += 64 }
    pays.forEach {
        text(t("${g.players[it.from]} pays ${g.players[it.to]}", "${g.players[it.from]} 付給 ${g.players[it.to]}", "${g.players[it.from]} 付给 ${g.players[it.to]}"), M, y + 34, 40f, INK, max = 640f)
        text(money(it.amount, r.currency), W - M, y + 34, 42f, INK, true, true)
        y += 64
    }

    if (parts.graph && (g.hands.isNotEmpty())) {
        val d = trackGame(g) { "$it" }
        // On a page, a slightly shorter graph is better than leaving half of it empty.
        val space = if (pageHeight == null) 560f else pageHeight - M - y - 230
        val h = if (space >= 300f) minOf(560f, space) else 560f
        room(h + 230)
        y += 20; line(y); y += 34
        heading(t("Net win or loss after each hand", "每鋪後的輸贏", "每把后的输赢"))
        c.save(); c.translate(M, y)
        drawGraph(c, W - 2 * M, h, 2.5f, d, GraphInk(INK, SOFT, RULE, Color.WHITE, false), { native(r, it, false) })
        c.restore(); y += h + 16
        // Colour key: names at the line ends can sit close together
        d.names.forEachIndexed { n, name ->
            val x = M + n * (W - 2 * M) / 4
            box(x, y + 6, x + 22, y + 28, 11f, slotColour(d.slots[n], false)); text(name, x + 32, y + 28, 28f, INK, max = 196f)
        }
        y += 46
        t.graphNote(g)?.let { text(it, M, y + 26, 28f, SOFT); y += 40 }
    }

    if (parts.rounds && (g.hands.isNotEmpty() || g.opening != null)) {
        val col = 130f
        val said = W - 2 * M - 4 * col - 100
        fun right(p: Int) = W - M - (3 - p) * col
        fun names() {
            for (p in 0..3) text(g.players[p], right(p), y + 28, 28f, SOFT, true, true, max = col - 12)
            y += 42; line(y); y += 14
        }
        fun row(label: String, what: String, values: List<Long>, signed: Boolean = true, bold: Boolean = false) {
            val l = layout(what, said, 28f, INK)
            val h = maxOf(l.height.toFloat(), 38f) + 22
            if (!fits(h)) { turn(); names() }
            text(label, M, y + 28, 26f, SOFT, max = 88f, shrink = true)
            put(l, M + 96, y)
            for (p in 0..3) text(native(r, values[p], signed), right(p), y + 28, 28f, if (signed) tone(values[p]) else INK, bold, true, max = col - 12, shrink = true)
            y += h
        }
        room(320f)
        y += 20; line(y); y += 34
        heading(t("Round breakdown", "各鋪詳情", "每把详情"))
        names()
        g.opening?.let { row(t.short(it.turn / 4 % 4, it.turn % 4), t("Scores before using the app", "使用程式前的分數", "使用本应用前的分数"), it.scores, r.set != RuleSet.RIICHI) }
        g.hands.forEachIndexed { i, h -> val st = s.steps[i]; row(t.short(st.wind, st.dealer), t.describe(g, h, st.values), st.deltas) }
        room(70f); line(y); y += 16
        row("", if (r.set == RuleSet.RIICHI) t("Final points", "最終點數", "最终点数") else t("Total", "合計", "合计"), s.scores, r.set != RuleSet.RIICHI, true)
    }
    y += M - 20
}

fun resultImage(ctx: Context, g: Game, t: Tr, parts: Parts = Parts()): Bitmap {
    // Once to measure, once for real.
    val h = Sheet(Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)), null, null).run { result(ctx, g, t, parts); y }
    val k = minOf(1f, 12000f / h) // a very long night still makes a picture phones can open
    val b = Bitmap.createBitmap((W * k).toInt(), (h * k).toInt(), Bitmap.Config.ARGB_8888)
    val c = Canvas(b); c.drawColor(Color.WHITE); c.scale(k, k)
    Sheet(c, null, null).result(ctx, g, t, parts)
    return b
}

const val A4W = 595
const val A4H = 842

/** Draws the result over as many A4 pages as it needs, asking [page] for each one. */
fun resultPages(ctx: Context, g: Game, t: Tr, parts: Parts, page: () -> Canvas) {
    val k = A4W / W
    val next = { page().apply { scale(k, k) } }
    Sheet(next(), A4H / k, next).result(ctx, g, t, parts)
}

fun resultPdf(ctx: Context, g: Game, t: Tr, parts: Parts, out: OutputStream) {
    val doc = PdfDocument()
    var n = 0
    var page: PdfDocument.Page? = null
    resultPages(ctx, g, t, parts) {
        page?.let { doc.finishPage(it) }
        doc.startPage(PdfDocument.PageInfo.Builder(A4W, A4H, ++n).create()).also { page = it }.canvas
    }
    doc.finishPage(page)
    doc.writeTo(out); doc.close()
}

fun fileName(g: Game) = (g.name.ifEmpty { "mahjong" }.replace(Regex("[^\\p{L}\\p{N} ._-]"), "").trim().ifEmpty { "mahjong" }) + " " + g.sortDay

fun shareResult(ctx: Context, g: Game, t: Tr, parts: Parts) {
    val dir = File(ctx.cacheDir, "share").apply { deleteRecursively(); mkdirs() }
    val file = File(dir, fileName(g) + ".png")
    file.outputStream().use { resultImage(ctx, g, t, parts).compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    ctx.startActivity(Intent.createChooser(send, t("Share result", "分享結果", "分享结果")))
}
