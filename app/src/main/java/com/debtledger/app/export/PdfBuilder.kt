package com.debtledger.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import java.io.File
import java.io.FileOutputStream

class PdfCell(val text: String, val color: Int = DARK, val bg: Int? = null) {
    companion object {
        const val DARK = 0xFF0F172A.toInt()
    }
}

class PdfBuilder(
    ctx: Context,
    private val shop: String,
    private val logo: Bitmap?,
    private val title: String,
    private val dateText: String,
) {
    private val doc = PdfDocument()
    private var page: PdfDocument.Page? = null
    private var canvas: Canvas? = null
    private var y = 0f
    private var pageNo = 0
    private val width = 595
    private val height = 842
    private val margin = 32f
    private val gray = 0xFF64748B.toInt()

    private val regular: Typeface = runCatching { Typeface.createFromAsset(ctx.assets, "fonts/Cairo-Regular.ttf") }.getOrDefault(Typeface.DEFAULT)
    private val bold: Typeface = runCatching { Typeface.createFromAsset(ctx.assets, "fonts/Cairo-Bold.ttf") }.getOrDefault(Typeface.DEFAULT_BOLD)

    private fun paint(size: Float, color: Int, isBold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = if (isBold) bold else regular
        textSize = size
        this.color = color
    }

    private val pBody = paint(10f, PdfCell.DARK)
    private val pHead = paint(16f, PdfCell.DARK, true)
    private val pSection = paint(12f, PdfCell.DARK, true)
    private val pSub = paint(11f, gray)
    private val pSmall = paint(9f, gray)
    private val line = Paint().apply { color = 0xFFE2E8F0.toInt(); strokeWidth = 0.8f }
    private val headFill = Paint().apply { color = 0xFFF1F5F9.toInt() }

    private fun drawRight(c: Canvas, text: String, right: Float, baseline: Float, p: TextPaint) {
        c.drawText(text, right - p.measureText(text), baseline, p)
    }

    private fun drawHeader(c: Canvas): Float {
        var right = width - margin
        if (logo != null) {
            c.drawBitmap(logo, null, RectF(right - 36f, margin - 8f, right, margin + 28f), null)
            right -= 44f
        }
        drawRight(c, shop, right, margin + 10f, pHead)
        drawRight(c, title, right, margin + 28f, pSub)
        c.drawText(dateText, margin, margin + 10f, pSmall)
        c.drawLine(margin, margin + 40f, width - margin, margin + 40f, line)
        return margin + 58f
    }

    private fun closePage() {
        val p = page ?: return
        val c = canvas ?: return
        val label = pageNo.toString()
        c.drawText(label, width / 2f - pSmall.measureText(label) / 2f, height - 16f, pSmall)
        doc.finishPage(p)
        page = null
        canvas = null
    }

    private fun newPage() {
        closePage()
        pageNo++
        val p = doc.startPage(PdfDocument.PageInfo.Builder(width, height, pageNo).create())
        page = p
        canvas = p.canvas
        y = drawHeader(p.canvas)
    }

    private fun ensure(h: Float) {
        if (page == null || y + h > height - margin - 12f) newPage()
    }

    fun heading(text: String) {
        ensure(34f)
        drawRight(canvas!!, text, width - margin, y + 12f, pSection)
        y += 26f
    }

    fun keyValue(label: String, value: String, color: Int = PdfCell.DARK) {
        ensure(20f)
        val c = canvas!!
        drawRight(c, label, width - margin, y + 10f, pBody)
        val vp = TextPaint(pBody).apply { this.color = color; typeface = bold }
        drawRight(c, value, width - margin - 170f, y + 10f, vp)
        y += 18f
    }

    fun table(headers: List<String>, rows: List<List<PdfCell>>, weights: List<Float>) {
        val avail = width - 2 * margin
        val total = weights.sum()
        val widths = weights.map { it / total * avail }

        fun drawRow(cells: List<PdfCell>, h: Float, header: Boolean) {
            val c = canvas!!
            var right = width - margin
            cells.forEachIndexed { i, cell ->
                val w = widths[i]
                val left = right - w
                if (header) {
                    c.drawRect(left, y, right, y + h, headFill)
                } else if (cell.bg != null) {
                    c.drawRect(left + 1f, y + 1f, right - 1f, y + h - 1f, Paint().apply { color = cell.bg })
                }
                val p = TextPaint(if (header) pSub else pBody).apply {
                    if (header) typeface = bold else color = cell.color
                }
                val t = TextUtils.ellipsize(cell.text.replace("\n", " "), p, w - 8f, TextUtils.TruncateAt.END).toString()
                c.drawText(t, left + (w - p.measureText(t)) / 2f, y + h / 2f + 3.5f, p)
                right = left
            }
            c.drawLine(margin, y + h, width - margin, y + h, line)
            y += h
        }

        val headerCells = headers.map { PdfCell(it) }
        ensure(60f)
        drawRow(headerCells, 26f, true)
        rows.forEach { r ->
            if (y + 24f > height - margin - 12f) {
                newPage()
                drawRow(headerCells, 26f, true)
            }
            drawRow(r, 24f, false)
        }
        y += 12f
    }

    fun save(file: File) {
        if (pageNo == 0) newPage()
        closePage()
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
    }
}
