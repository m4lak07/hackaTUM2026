package com.veila.journal.pdf

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.MetricAffectingSpan
import java.io.OutputStream

/** What the header says on every page. */
data class PdfHeader(val exportedAt: String, val period: String, val entryCount: Int, val chainStatus: String)

/**
 * Lays out [PdfEntry]s on A4 pages and writes the PDF. Automatic and plain: per entry the bold
 * date, the title and details, then text and pictures in order. Header (app, export date, period,
 * chain check) and footer ("Page x of y") on every page.
 *
 * Two passes: the first measures and paginates (so the footer knows the page count), the second
 * draws. Pictures are decoded only to read their size in the first pass and drawn in the second.
 */
class JournalPdfBuilder(private val regular: Typeface, private val bold: Typeface) {

    private val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regular; textSize = 11f; color = Color.BLACK }
    private val small = TextPaint(body).apply { textSize = 8f; color = Color.GRAY }
    private val header = TextPaint(body).apply { textSize = 9f }
    private val rule = Paint().apply { color = Color.GRAY; strokeWidth = 0.5f }

    private sealed class Item {
        /** Lines [from] until [to] of [layout]; long text is split across pages this way. */
        class Text(val layout: StaticLayout, val from: Int, val to: Int) : Item()
        class Picture(val load: () -> ByteArray?, val w: Float, val h: Float) : Item()
    }

    private class Placed(val item: Item, val y: Float)

    /**
     * Writes the PDF to [out]. [progress] gets (done, total, writingPages); [checkCancelled]
     * is called between steps and should throw to stop.
     */
    fun write(
        entries: List<PdfEntry>,
        head: PdfHeader,
        out: OutputStream,
        progress: (done: Int, total: Int, writingPages: Boolean) -> Unit,
        checkCancelled: () -> Unit,
    ) {
        val pages = paginate(entries, progress, checkCancelled)
        val doc = PdfDocument()
        try {
            pages.forEachIndexed { i, placed ->
                checkCancelled()
                progress(i + 1, pages.size, true)
                val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, i + 1).create())
                val c = page.canvas
                drawHeader(c, head)
                placed.forEach { drawItem(c, it) }
                drawFooter(c, i + 1, pages.size)
                doc.finishPage(page)
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private fun paginate(
        entries: List<PdfEntry>,
        progress: (Int, Int, Boolean) -> Unit,
        checkCancelled: () -> Unit,
    ): List<List<Placed>> {
        val pages = mutableListOf<MutableList<Placed>>(mutableListOf())
        var y = TOP

        fun newPage() { pages.add(mutableListOf()); y = TOP }
        fun place(item: Item, h: Float) {
            if (y + h > BOTTOM && y > TOP) newPage()
            pages.last().add(Placed(item, y)); y += h
        }
        fun placeText(layout: StaticLayout) {
            var line = 0
            while (line < layout.lineCount) {
                if (y + lineHeight(layout, line) > BOTTOM && y > TOP) newPage()
                var end = line
                while (end < layout.lineCount && y + (layout.getLineBottom(end) - layout.getLineTop(line)) <= BOTTOM) end++
                if (end == line) end = line + 1 // a single line taller than a page: place it anyway
                pages.last().add(Placed(Item.Text(layout, line, end), y))
                y += layout.getLineBottom(end - 1) - layout.getLineTop(line)
                line = end
            }
        }

        placeText(textLayout(PdfText.FIRST_PAGE_NOTE, small))
        y += ENTRY_GAP
        entries.forEachIndexed { i, e ->
            checkCancelled()
            progress(i + 1, entries.size, false)
            if (y > TOP) y += ENTRY_GAP
            // Keep the date line with at least the start of the entry.
            if (y + 3 * body.textSize * 1.3f > BOTTOM) newPage()
            placeText(textLayout(dateLine(e), body))
            placeText(textLayout(e.title, body))
            e.details.forEach { placeText(textLayout(it, body)) }
            e.blocks.forEach { b ->
                y += BLOCK_GAP
                when (b) {
                    is PdfBlock.Text -> placeText(textLayout(b.text, body))
                    is PdfBlock.Note -> placeText(textLayout(b.text, body))
                    is PdfBlock.Image -> {
                        b.label?.let { placeText(textLayout(it, body)) }
                        val bytes = b.load()
                        val size = bytes?.let { imageSize(it) }
                        if (size == null) {
                            placeText(textLayout("[Picture could not be read]", body))
                        } else {
                            val (w, h) = fitImage(size.first, size.second, TEXT_W, BOTTOM - TOP)
                            place(Item.Picture(b.load, w, h), h)
                        }
                    }
                }
            }
            e.proof?.let { y += BLOCK_GAP; placeText(textLayout(it, small)) }
        }
        return pages
    }

    private fun dateLine(e: PdfEntry): CharSequence = SpannableStringBuilder().apply {
        append(PDF_DATE_TIME.format(e.time))
        setSpan(FontSpan(bold), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (e.timeConfirmed) append(PdfText.TIME_CONFIRMED)
    }

    private fun textLayout(text: CharSequence, paint: TextPaint): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, TEXT_W.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.15f)
            .setIncludePad(false)
            .build()

    private fun lineHeight(l: StaticLayout, line: Int) = (l.getLineBottom(line) - l.getLineTop(line)).toFloat()

    private fun drawItem(c: Canvas, p: Placed) {
        when (val item = p.item) {
            is Item.Text -> {
                val top = item.layout.getLineTop(item.from).toFloat()
                val bottom = item.layout.getLineBottom(item.to - 1).toFloat()
                c.save()
                c.translate(MARGIN, p.y - top)
                c.clipRect(0f, top, TEXT_W, bottom)
                item.layout.draw(c)
                c.restore()
            }
            is Item.Picture -> {
                val bytes = item.load() ?: return
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize(bytes, item.w, item.h) }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return
                c.drawBitmap(bmp, null, RectF(MARGIN, p.y, MARGIN + item.w, p.y + item.h), Paint(Paint.FILTER_BITMAP_FLAG))
                bmp.recycle()
            }
        }
    }

    private fun drawHeader(c: Canvas, h: PdfHeader) {
        val right = "Exported ${h.exportedAt}"
        c.drawText(PdfText.HEADER_TITLE, MARGIN, 30f, TextPaint(header).apply { typeface = bold })
        c.drawText(right, PAGE_W - MARGIN - header.measureText(right), 30f, header)
        c.drawText("Period ${h.period} · ${h.entryCount} entries · ${h.chainStatus}", MARGIN, 43f, header)
        c.drawLine(MARGIN, 49f, PAGE_W - MARGIN, 49f, rule)
    }

    private fun drawFooter(c: Canvas, page: Int, total: Int) {
        val text = "Page $page of $total"
        c.drawText(text, (PAGE_W - header.measureText(text)) / 2f, PAGE_H - 28f, header)
    }

    private fun imageSize(bytes: ByteArray): Pair<Int, Int>? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        return if (o.outWidth > 0 && o.outHeight > 0) o.outWidth to o.outHeight else null
    }

    /** Decode at most about twice the drawn size, to keep memory low for big photos. */
    private fun sampleSize(bytes: ByteArray, w: Float, h: Float): Int {
        val (iw, ih) = imageSize(bytes) ?: return 1
        var s = 1
        while (iw / (s * 2) >= w * 2 && ih / (s * 2) >= h * 2) s *= 2
        return s
    }

    /** Switches to the bold font file (TypefaceSpan(Typeface) needs API 28; minSdk is 26). */
    private class FontSpan(private val face: Typeface) : MetricAffectingSpan() {
        override fun updateDrawState(tp: TextPaint) { tp.typeface = face }
        override fun updateMeasureState(tp: TextPaint) { tp.typeface = face }
    }

    companion object {
        const val PAGE_W = 595 // A4 in points
        const val PAGE_H = 842
        const val MARGIN = 56f
        const val TEXT_W = PAGE_W - 2 * MARGIN
        const val TOP = 64f
        const val BOTTOM = PAGE_H - 56f
        const val ENTRY_GAP = 18f
        const val BLOCK_GAP = 4f
    }
}
