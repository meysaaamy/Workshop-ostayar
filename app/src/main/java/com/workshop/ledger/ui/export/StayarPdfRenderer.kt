package com.workshop.ledger.ui.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.workshop.ledger.R
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainExporters
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.domain.StayarDerived
import com.workshop.ledger.domain.StayarEngine
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger

internal interface PdfDocumentSession : AutoCloseable {
    fun beginPage(width: Int, height: Int, pageNumber: Int): Canvas
    fun endPage()
    fun finishAndGetBytes(): ByteArray
}

private class AndroidPdfDocumentSession : PdfDocumentSession {
    private val doc = PdfDocument()
    private var activePage: PdfDocument.Page? = null

    override fun beginPage(width: Int, height: Int, pageNumber: Int): Canvas {
        val info = PdfDocument.PageInfo.Builder(width, height, pageNumber).create()
        val page = doc.startPage(info)
        activePage = page
        return page.canvas
    }

    override fun endPage() {
        activePage?.let { doc.finishPage(it) }
        activePage = null
    }

    override fun finishAndGetBytes(): ByteArray {
        endPage()
        val baos = ByteArrayOutputStream()
        doc.writeTo(baos)
        return baos.toByteArray()
    }

    override fun close() {
        activePage?.let { doc.finishPage(it) }
        activePage = null
        doc.close()
    }
}

private class BitmapListPdfSession(private val scale: Float = 1.6f) : PdfDocumentSession {
    val pages = mutableListOf<Bitmap>()
    private var activeBitmap: Bitmap? = null

    override fun beginPage(width: Int, height: Int, pageNumber: Int): Canvas {
        endPage()
        val w = (width * scale).toInt().coerceAtLeast(1)
        val h = (height * scale).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        activeBitmap = bmp
        return Canvas(bmp).apply {
            scale(scale, scale)
        }
    }

    override fun endPage() {
        activeBitmap?.let { pages.add(it) }
        activeBitmap = null
    }

    override fun finishAndGetBytes(): ByteArray {
        endPage()
        return ByteArray(0)
    }

    override fun close() {
        endPage()
    }
}

/**
 * Native Vector A4 PDF (595x842 pt) & High-DPI Statement PNG generator.
 * Styled to match Stayar's modern A4 visual sheets with Royal Navy brand mark,
 * vector charts, 3-column summary cards, clean horizontal-lined tables, and signature boxes.
 */
object StayarPdfRenderer {
    const val A4_WIDTH = 595
    const val A4_HEIGHT = 842
    private const val MARGIN = 26f
    private const val FOOTER_HEIGHT = 24f
    private const val CONTENT_WIDTH = A4_WIDTH - 2 * MARGIN

    private const val COLOR_NAVY = 0xFF1E3A8A.toInt()
    private const val COLOR_DARK_HEADER = 0xFF0F172A.toInt()
    private const val COLOR_AMBER = 0xFFB45309.toInt()
    private const val COLOR_TEAL = 0xFF0D9488.toInt()
    private const val COLOR_PURPLE = 0xFF7C3AED.toInt()
    private const val COLOR_TEXT = 0xFF0F172A.toInt()
    private const val COLOR_DIM = 0xFF475569.toInt()
    private const val COLOR_BORDER = 0xFFCBD5E1.toInt()
    private const val COLOR_RULE = 0xFFE2E8F0.toInt()
    private const val COLOR_SHADE = 0xFFF1F5F9.toInt()
    private const val COLOR_WARM_BG = 0xFFF8FAFC.toInt()
    private const val COLOR_SUCCESS = 0xFF16A34A.toInt()
    private const val COLOR_DANGER = 0xFFDC2626.toInt()

    private val DONUT_COLORS = intArrayOf(
        COLOR_NAVY,
        0xFFD97706.toInt(),
        COLOR_TEAL,
        0xFF0284C7.toInt(),
        COLOR_PURPLE,
        COLOR_SUCCESS
    )

    private data class Fonts(val regular: Typeface, val bold: Typeface, val mono: Typeface)

    private fun loadFonts(context: Context): Fonts {
        val base = runCatching { ResourcesCompat.getFont(context, R.font.vazirmatn) }.getOrNull() ?: Typeface.DEFAULT
        val bold = runCatching { Typeface.create(base, Typeface.BOLD) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val monoBase = runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull() ?: Typeface.MONOSPACE
        return Fonts(regular = base, bold = bold, mono = monoBase)
    }

    private fun rtlLayout(
        text: CharSequence,
        paint: TextPaint,
        widthPx: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(16))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, 1.12f)
            .setIncludePad(false)
            .build()

    private class PagedA4Writer(
        private val fonts: Fonts,
        private val session: PdfDocumentSession,
        private val isSandbox: Boolean = false,
        val inkSaver: Boolean = false,
        val docSerial: String = ""
    ) : AutoCloseable {
        var pageCount = 0
            private set
        var canvas: Canvas = Canvas()
            private set
        var y: Float = MARGIN
        val maxY: Float = A4_HEIGHT - MARGIN - FOOTER_HEIGHT

        val primaryColor: Int = if (inkSaver) Color.BLACK else COLOR_NAVY
        val headerFillColor: Int = if (inkSaver) Color.WHITE else COLOR_DARK_HEADER
        val headerTextColor: Int = if (inkSaver) Color.BLACK else Color.WHITE
        val dangerColor: Int = if (inkSaver) Color.BLACK else COLOR_DANGER
        val successColor: Int = if (inkSaver) Color.BLACK else COLOR_SUCCESS
        val shadeColor: Int = if (inkSaver) Color.WHITE else COLOR_SHADE

        init {
            startNewPage()
        }

        fun startNewPage() {
            if (pageCount > 0) {
                drawFooter(canvas)
                session.endPage()
            }
            pageCount++
            canvas = session.beginPage(A4_WIDTH, A4_HEIGHT, pageCount)
            canvas.drawColor(Color.WHITE)
            if (isSandbox) {
                drawSandboxWatermark(canvas, A4_WIDTH.toFloat(), A4_HEIGHT.toFloat(), fonts)
            }
            y = MARGIN
        }

        fun ensureSpace(neededHeight: Float): Boolean {
            if (y + neededHeight > maxY) {
                startNewPage()
                return true
            }
            return false
        }

        private fun drawFooter(c: Canvas) {
            val linePaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 0.7f }
            val footerY = A4_HEIGHT - MARGIN - 14f
            c.drawLine(MARGIN, footerY, A4_WIDTH - MARGIN, footerY, linePaint)
            val txtPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.regular
                textSize = 7.8f
                color = COLOR_DIM
            }
            val footBrand = if (docSerial.isNotBlank()) {
                "تولید شده با سامانه اوستاغلام • $docSerial"
            } else {
                "تولید شده با سامانه اوستاغلام (نسخه آفلاین)"
            }
            drawRtlText(c, footBrand, A4_WIDTH - MARGIN - 270f, footerY + 4f, 270f, txtPaint)
            val leftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.regular
                textSize = 7.8f
                color = COLOR_DIM
            }
            val pageStr = "صفحه ${ExactMath.toFaDigits(pageCount)}"
            val l = rtlLayout(pageStr, leftPaint, 120, Layout.Alignment.ALIGN_OPPOSITE)
            c.save()
            c.translate(MARGIN, footerY + 4f)
            l.draw(c)
            c.restore()
        }

        fun toBytes(): Pair<Int, ByteArray> {
            drawFooter(canvas)
            val bytes = session.finishAndGetBytes()
            return pageCount to bytes
        }

        override fun close() = session.close()
    }

    private fun drawRtlText(
        canvas: Canvas,
        text: String,
        left: Float,
        top: Float,
        width: Float,
        paint: TextPaint,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        val layout = rtlLayout(text, paint, width.toInt(), align)
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun drawSandboxWatermark(c: Canvas, w: Float, h: Float, fonts: Fonts) {
        val wmPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bold
            textSize = (w * 0.055f).coerceIn(22f, 52f)
            color = 0x1F171A21
            textAlign = Paint.Align.CENTER
        }
        c.save()
        c.rotate(-32f, w / 2f, h / 2f)
        val stepY = (h * 0.24f).coerceAtLeast(160f)
        var yy = -h * 0.1f
        while (yy < h * 1.15f) {
            c.drawText("محیط آزمایشی / غیرواقعی", w / 2f, yy, wmPaint)
            yy += stepY
        }
        c.restore()
    }

    private fun drawBrandMark(c: Canvas, left: Float, top: Float, sizePx: Float, monochrome: Boolean = false) {
        val s = sizePx / 40f
        val primary = if (monochrome) Color.BLACK else 0xFF1F5140.toInt()
        val gold = if (monochrome) Color.BLACK else 0xFFC98A17.toInt()
        val bgFill = if (monochrome) Color.WHITE else 0xFFF5EDDA.toInt()
        val diamondFill = if (monochrome) Color.WHITE else 0x2EC98A17

        val rect = RectF(left + 2f * s, top + 2f * s, left + 38f * s, top + 38f * s)
        c.drawRoundRect(rect, 8f * s, 8f * s, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgFill
            style = Paint.Style.FILL
        })
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primary
            style = Paint.Style.STROKE
            strokeWidth = 2f * s
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        c.drawRoundRect(rect, 8f * s, 8f * s, strokePaint)

        // Crossbar & vertical plumb line
        c.drawLine(left + 9f * s, top + 11f * s, left + 31f * s, top + 11f * s, strokePaint)
        c.drawLine(left + 20f * s, top + 11f * s, left + 20f * s, top + 17f * s, strokePaint)

        // Plumb diamond
        val diamond = Path().apply {
            moveTo(left + 20f * s, top + 17f * s)
            lineTo(left + 27f * s, top + 25f * s)
            lineTo(left + 20f * s, top + 33f * s)
            lineTo(left + 13f * s, top + 25f * s)
            close()
        }
        c.drawPath(diamond, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = diamondFill
            style = Paint.Style.FILL
        })
        c.drawPath(diamond, Paint(strokePaint).apply { color = gold })

        c.drawLine(left + 15f * s, top + 25f * s, left + 25f * s, top + 25f * s, Paint(strokePaint).apply { strokeWidth = 1.6f * s })
        c.drawCircle(left + 20f * s, top + 25f * s, 2f * s, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary })

        // Corner crop marks
        val cropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primary
            alpha = 140
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * s
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(left + 7f * s, top + 7f * s, left + 11f * s, top + 7f * s, cropPaint)
        c.drawLine(left + 7f * s, top + 7f * s, left + 7f * s, top + 11f * s, cropPaint)
        c.drawLine(left + 33f * s, top + 33f * s, left + 29f * s, top + 33f * s, cropPaint)
        c.drawLine(left + 33f * s, top + 33f * s, left + 33f * s, top + 29f * s, cropPaint)
    }

    internal fun buildDocumentSerial(
        refDateIso: String,
        isIndividual: Boolean,
        projectId: String,
        userId: String? = null
    ): String {
        val dateCode = refDateIso.replace("-", "").takeLast(6).ifBlank { "000000" }
        val seed = (projectId + "|" + (userId ?: "")).fold(17) { acc, ch -> acc * 31 + ch.code }
        val hex4 = ((seed and 0xFFFF) or 0x1000).toString(16).uppercase().takeLast(4)
        val tpl = if (isIndividual) "IND" else "CMP"
        return "STY-$dateCode-$tpl-$hex4"
    }

    private fun drawDocumentHeader(
        writer: PagedA4Writer,
        fonts: Fonts,
        docSubtitle: String,
        projectName: String,
        rangeLabel: String,
        printDate: String,
        extraMeta: String? = null
    ) {
        val c = writer.canvas
        val rightEdge = A4_WIDTH - MARGIN
        val logoSize = 30f
        drawBrandMark(c, rightEdge - logoSize, writer.y, logoSize, monochrome = writer.inkSaver)

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bold
            textSize = 13.5f
            color = COLOR_TEXT
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.regular
            textSize = 8.5f
            color = COLOR_DIM
        }
        val brandTextLeft = rightEdge - logoSize - 70f
        drawRtlText(c, "اوستاغلام", brandTextLeft, writer.y + 1f, 62f, brandPaint)

        if (writer.docSerial.isNotBlank()) {
            val serialPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.mono
                textSize = 7.0f
                color = writer.primaryColor
            }
            val textW = serialPaint.measureText(writer.docSerial)
            val pillW = textW + 10f
            val pillRight = brandTextLeft - 4f
            val pillLeft = pillRight - pillW
            val pillRect = RectF(pillLeft, writer.y + 3f, pillRight, writer.y + 15.5f)
            c.drawRoundRect(
                pillRect,
                3.5f,
                3.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (writer.inkSaver) Color.WHITE else COLOR_SHADE
                    style = Paint.Style.FILL
                }
            )
            c.drawRoundRect(
                pillRect,
                3.5f,
                3.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (writer.inkSaver) Color.BLACK else COLOR_BORDER
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                }
            )
            c.drawText(writer.docSerial, pillLeft + 5f, writer.y + 11.6f, serialPaint)
        }

        drawRtlText(c, docSubtitle, rightEdge - logoSize - 188f, writer.y + 17.5f, 180f, subPaint)

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.regular
            textSize = 7.8f
            color = COLOR_DIM
        }
        val metaLines = buildList {
            add("پروژه: $projectName")
            add("دوره: $rangeLabel")
            add("تاریخ صدور: $printDate")
            if (!extraMeta.isNullOrBlank()) add(extraMeta)
        }
        var metaY = writer.y
        metaLines.forEach { line ->
            val l = rtlLayout(line, metaPaint, 230, Layout.Alignment.ALIGN_OPPOSITE)
            c.save()
            c.translate(MARGIN, metaY)
            l.draw(c)
            c.restore()
            metaY += l.height + 1.5f
        }

        writer.y = maxOf(writer.y + logoSize + 6f, metaY + 4f)
        // Double Bauhaus document rule with accent nib
        c.drawLine(MARGIN, writer.y, A4_WIDTH - MARGIN, writer.y, Paint().apply {
            color = writer.primaryColor
            strokeWidth = 1.4f
        })
        c.drawLine(MARGIN, writer.y + 2.6f, A4_WIDTH - MARGIN, writer.y + 2.6f, Paint().apply {
            color = if (writer.inkSaver) Color.BLACK else 0xFFC98A17.toInt()
            strokeWidth = 0.8f
        })
        writer.y += 11f
    }

    private fun drawSignatureBoxes(writer: PagedA4Writer, fonts: Fonts, rightLabel: String, leftLabel: String) {
        writer.ensureSpace(74f)
        val c = writer.canvas
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bold
            textSize = 8f
            color = COLOR_TEXT
        }
        drawRtlText(c, "محل مهر و امضای اوستا / پرسنل", MARGIN, writer.y, CONTENT_WIDTH, titlePaint)
        writer.y += 13f

        val gap = 12f
        val boxW = (CONTENT_WIDTH - gap) / 2f
        val boxH = 50f
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DIM
            style = Paint.Style.STROKE
            strokeWidth = 0.85f
            pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
        }
        val sealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (writer.inkSaver) 0xFFD4D4D8.toInt() else 0xFFCBD5E1.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val lblPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.regular
            textSize = 7.8f
            color = COLOR_DIM
        }

        val rightBoxLeft = A4_WIDTH - MARGIN - boxW
        val leftBoxLeft = MARGIN

        fun drawSealGhost(boxLeft: Float, isDiamond: Boolean) {
            val cx = boxLeft + 28f
            val cy = writer.y + boxH * 0.56f
            c.drawCircle(cx, cy, 14f, Paint(sealPaint).apply {
                pathEffect = DashPathEffect(floatArrayOf(2.5f, 2f), 0f)
            })
            c.drawCircle(cx, cy, 9.5f, sealPaint)
            if (isDiamond) {
                val p = Path().apply {
                    moveTo(cx, cy - 6f); lineTo(cx + 4.5f, cy); lineTo(cx, cy + 6f); lineTo(cx - 4.5f, cy); close()
                }
                c.drawPath(p, sealPaint)
            } else {
                c.drawLine(cx - 5f, cy, cx + 5f, cy, sealPaint)
                c.drawLine(cx, cy - 5f, cx, cy + 5f, sealPaint)
            }
        }

        c.drawRoundRect(RectF(rightBoxLeft, writer.y, rightBoxLeft + boxW, writer.y + boxH), 6f, 6f, dashPaint)
        drawRtlText(c, rightLabel, rightBoxLeft + 8f, writer.y + 6f, boxW - 16f, lblPaint)
        drawSealGhost(rightBoxLeft, isDiamond = true)

        c.drawRoundRect(RectF(leftBoxLeft, writer.y, leftBoxLeft + boxW, writer.y + boxH), 6f, 6f, dashPaint)
        drawRtlText(c, leftLabel, leftBoxLeft + 8f, writer.y + 6f, boxW - 16f, lblPaint)
        drawSealGhost(leftBoxLeft, isDiamond = false)

        writer.y += boxH + 6f
    }

    internal fun renderOverallReportToSession(
        context: Context,
        agg: ProjectAggregate,
        r: StayarEngine.ComputeResult,
        session: PdfDocumentSession,
        inkSaver: Boolean = false
    ): Pair<Int, ByteArray> {
        val fonts = loadFonts(context)
        val rangeFa = if (r.range.from.isNotBlank() || r.range.to.isNotBlank()) {
            "${JalaliCalendar.formatJalaliDisplay(r.range.from)} تا ${JalaliCalendar.formatJalaliDisplay(r.range.to)}"
        } else "کل دوره"
        val basisLabel = if (r.profitBasis == "commitment") "تعهدی (تسویه نهایی)" else "نقدی"
        val todayIso = JalaliCalendar.todayGregIso()
        val printDateFa = JalaliCalendar.formatJalaliDisplay(todayIso)
        val docSerial = buildDocumentSerial(
            refDateIso = r.range.to.ifBlank { todayIso },
            isIndividual = false,
            projectId = agg.project.id
        )

        return PagedA4Writer(fonts, session, isSandbox = agg.project.isSandbox, inkSaver = inkSaver, docSerial = docSerial).use { writer ->
            drawDocumentHeader(
                writer = writer,
                fonts = fonts,
                docSubtitle = if (inkSaver) "گزارش جامع مالی کارگاه (کم‌جوهر)" else "گزارش جامع مالی کارگاه",
                projectName = agg.project.name,
                rangeLabel = rangeFa,
                printDate = printDateFa,
                extraMeta = "مبنای سود: $basisLabel"
            )

            // 1. Visual Charts Box (Right: Cashflow Bar Chart | Left: Expense Category Breakdown + Donut)
            drawOverallChartsRow(writer, fonts, r)

            // 2. 6-KPI Grid (2 rows x 3 cards)
            drawOverallSixKpiGrid(writer, fonts, r)

            // 3. Dark-Header Unified People Ledger Table ("تراز افراد")
            drawOverallUnifiedPeopleTable(writer, fonts, r)

            // 4. Dual Signature Boxes
            drawSignatureBoxes(
                writer = writer,
                fonts = fonts,
                rightLabel = "محل مهر و امضای اوستا / سرپرست کارگاه",
                leftLabel = "محل مهر و امضای کارفرما / حسابدار"
            )

            writer.toBytes()
        }
    }

    private fun drawOverallChartsRow(
        writer: PagedA4Writer,
        fonts: Fonts,
        r: StayarEngine.ComputeResult
    ) {
        val c = writer.canvas
        val boxH = 132f
        val gap = 10f
        val rightW = CONTENT_WIDTH * 0.51f
        val leftW = CONTENT_WIDTH - rightW - gap
        val rightLeft = A4_WIDTH - MARGIN - rightW
        val leftLeft = MARGIN
        val topY = writer.y

        val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BORDER; style = Paint.Style.STROKE; strokeWidth = 0.85f }
        val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val headPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 8.5f; color = COLOR_TEXT }
        val smallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 7.2f; color = COLOR_DIM }

        // Right box: Cashflow comparison bar chart
        c.drawRoundRect(RectF(rightLeft, topY, rightLeft + rightW, topY + boxH), 8f, 8f, boxFill)
        c.drawRoundRect(RectF(rightLeft, topY, rightLeft + rightW, topY + boxH), 8f, 8f, boxStroke)
        drawRtlText(c, "جریان نقدینگی (میلیون تومان)", rightLeft + 8f, topY + 7f, rightW - 16f, headPaint)

        val buckets = buildPdfCashflowBuckets(r)
        val maxAmt = buckets.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(1L) ?: 1L
        val maxBi = BigInteger.valueOf(maxAmt)
        val chartTop = topY + 26f
        val baseY = topY + boxH - 28f
        val chartH = (baseY - chartTop).coerceAtLeast(24f)

        c.drawLine(rightLeft + 10f, baseY, rightLeft + rightW - 10f, baseY, Paint().apply {
            color = COLOR_BORDER; strokeWidth = 0.8f
        })

        val solidPaint = if (writer.inkSaver) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 1.2f }
        } else {
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY; style = Paint.Style.FILL }
        }
        val hatchBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (writer.inkSaver) Color.TRANSPARENT else 0x1FD97706
            style = Paint.Style.FILL
        }
        val hatchBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (writer.inkSaver) Color.BLACK else COLOR_AMBER
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val hatchLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (writer.inkSaver) Color.DKGRAY else COLOR_AMBER
            strokeWidth = 0.9f
        }

        val bucketSlotW = (rightW - 24f) / buckets.size.coerceAtLeast(1)
        buckets.forEachIndexed { idx, (label, inflow, outflow) ->
            val cx = rightLeft + rightW - 12f - (idx + 0.5f) * bucketSlotW
            val barW = minOf(18f, bucketSlotW * 0.30f)

            val inH = if (inflow <= 0L) 2f else (BigInteger.valueOf(inflow).multiply(BigInteger.valueOf(1000L)).divide(maxBi).toInt().coerceIn(50, 1000) / 1000f) * chartH
            val outH = if (outflow <= 0L) 2f else (BigInteger.valueOf(outflow).multiply(BigInteger.valueOf(1000L)).divide(maxBi).toInt().coerceIn(50, 1000) / 1000f) * chartH

            // Solid inflow bar
            val inRect = RectF(cx + 2f, baseY - inH, cx + 2f + barW, baseY)
            c.drawRect(inRect, solidPaint)

            // Hatched outflow bar
            val outRect = RectF(cx - 2f - barW, baseY - outH, cx - 2f, baseY)
            c.drawRect(outRect, hatchBg)
            c.save()
            c.clipRect(outRect)
            var ox = -outH - barW
            while (ox < barW + outH) {
                c.drawLine(outRect.left + ox, outRect.bottom, outRect.left + ox + outH, outRect.top, hatchLine)
                ox += 4.5f
            }
            c.restore()
            c.drawRect(outRect, hatchBorder)

            val lblL = rtlLayout(label, smallPaint, bucketSlotW.toInt(), Layout.Alignment.ALIGN_CENTER)
            c.save(); c.translate(cx - bucketSlotW / 2f, baseY + 3f); lblL.draw(c); c.restore()
        }
        drawRtlText(c, "■ دریافتی   ▨ مخارج و پرداختی‌ها", rightLeft + 10f, topY + boxH - 13f, rightW - 20f, smallPaint)

        // Left box: Expense Category Donut + List
        c.drawRoundRect(RectF(leftLeft, topY, leftLeft + leftW, topY + boxH), 8f, 8f, boxFill)
        c.drawRoundRect(RectF(leftLeft, topY, leftLeft + leftW, topY + boxH), 8f, 8f, boxStroke)
        drawRtlText(c, "سهم دسته‌بندی مخارج", leftLeft + 8f, topY + 7f, leftW - 16f, headPaint)

        val cats = r.categoryTotals.filter { it.amount > 0L }.take(5)
        val catSum = cats.sumOf { it.amount }.coerceAtLeast(1L)
        val catSumBi = BigInteger.valueOf(catSum)

        val donutSize = 52f
        val donutLeft = leftLeft + 18f
        val donutTop = topY + 40f
        val donutRect = RectF(donutLeft, donutTop, donutLeft + donutSize, donutTop + donutSize)
        val donutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 18f
        }
        val sliceColors = if (writer.inkSaver) {
            intArrayOf(0xFF111827.toInt(), 0xFF374151.toInt(), 0xFF6B7280.toInt(), 0xFF9CA3AF.toInt(), 0xFFD1D5DB.toInt())
        } else {
            DONUT_COLORS
        }
        if (cats.isEmpty()) {
            donutPaint.color = COLOR_SHADE
            c.drawArc(donutRect, 0f, 360f, false, donutPaint)
        } else {
            var startA = -90f
            cats.forEachIndexed { idx, cat ->
                val pct = BigInteger.valueOf(cat.amount).multiply(BigInteger.valueOf(1000L)).divide(catSumBi).toInt()
                val sweep = (pct / 1000f) * 360f
                if (sweep > 0f) {
                    donutPaint.color = sliceColors[idx % sliceColors.size]
                    c.drawArc(donutRect, startA, (sweep - 2.5f).coerceAtLeast(1.2f), false, donutPaint)
                    startA += sweep
                }
            }
        }

        val listLeft = leftLeft + 88f
        val listW = leftW - 96f
        var ly = topY + 26f
        if (cats.isEmpty()) {
            drawRtlText(c, "هزینه‌ای ثبت نشده", listLeft, ly + 12f, listW, smallPaint)
        } else {
            val rowNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 7.4f; color = COLOR_TEXT }
            val rowPctPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 7.4f; color = COLOR_DIM }
            cats.forEachIndexed { idx, cat ->
                val pct = ((BigInteger.valueOf(cat.amount).multiply(BigInteger.valueOf(100L))).divide(catSumBi)).toInt()
                val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sliceColors[idx % sliceColors.size] }
                c.drawCircle(listLeft + listW - 3f, ly + 5f, 2.8f, dotP)
                drawRtlText(c, cat.name, listLeft + 44f, ly, (listW - 52f).coerceAtLeast(24f), rowNamePaint)
                val valStr = "${ExactMath.toFaDigits(pct)}٪"
                val vl = rtlLayout(valStr, rowPctPaint, 40, Layout.Alignment.ALIGN_OPPOSITE)
                c.save(); c.translate(listLeft, ly); vl.draw(c); c.restore()
                ly += 15f
                c.drawLine(listLeft, ly - 2f, listLeft + listW, ly - 2f, Paint().apply { color = COLOR_RULE; strokeWidth = 0.6f })
            }
        }

        writer.y += boxH + 10f
    }

    private fun buildPdfCashflowBuckets(r: StayarEngine.ComputeResult): List<Triple<String, Long, Long>> {
        val series = r.liquiditySeries
        if (series.isEmpty()) {
            return listOf(
                Triple(
                    "کل دوره",
                    r.totalReceipts,
                    r.totalExpensesAll + r.totalCashPayouts + r.staffAssistance + r.masterJobPayouts + r.masterSharePayouts
                )
            )
        }
        val buckets = series.chunked(((series.size + 2) / 3).coerceAtLeast(1)).take(3)
        return buckets.map { chunk ->
            val label = JalaliCalendar.formatJalaliDisplay(chunk.first().date).takeLast(5)
            val inf = chunk.sumOf { it.inflow }
            val out = chunk.sumOf { it.outflow }
            Triple(label, inf, out)
        }
    }

    private fun drawOverallSixKpiGrid(
        writer: PagedA4Writer,
        fonts: Fonts,
        r: StayarEngine.ComputeResult
    ) {
        val c = writer.canvas
        val gap = 8f
        val cardW = (CONTENT_WIDTH - 2 * gap) / 3f
        val cardH = 44f
        val cashFund = r.totalReceipts -
            r.sharedExpenses -
            r.totalCashPayouts -
            r.staffAssistance -
            r.masterJobSharedPayouts -
            r.masterShareSharedPayouts
        val totalPersonDays = r.masters.fold(Rational.ZERO) { acc, m -> acc + m.days } +
            r.staff.fold(Rational.ZERO) { acc, s -> acc + s.days }

        val rows = listOf(
            listOf(
                Triple("کل دریافتی‌ها", ExactMath.formatMoneyFa(r.totalReceipts), ExactMath.numToFaWord(r.totalReceipts)),
                Triple("کل مخارج", ExactMath.formatMoneyFa(r.totalExpensesAll), "مشترک + شخصی"),
                Triple("مانده صندوق", ExactMath.formatMoneyFa(cashFund, showPlus = true), if (cashFund >= 0L) "مثبت" else "منفی")
            ),
            listOf(
                Triple("بدهی به شاگردان و پرسنل", ExactMath.formatMoneyFa(r.unpaidWages), "${ExactMath.toFaDigits(r.staff.size)} نفر پرسنل"),
                Triple("مانده قابل تقسیم اوستا", ExactMath.formatMoneyFa(r.profit, showPlus = true), if (r.profitBasis == "commitment") "مبنای تعهدی" else "مبنای نقدی"),
                Triple("نفر-روز کارکرد", ExactMath.toFaDigits(totalPersonDays.toDecimalString(2)), "جمع روز کارکرد کل")
            )
        )

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BORDER; style = Paint.Style.STROKE; strokeWidth = 0.85f }
        val lblPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 7.5f; color = COLOR_DIM }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 6.8f; color = COLOR_DIM }

        rows.forEach { rowCards ->
            for (i in rowCards.indices) {
                val left = (A4_WIDTH - MARGIN) - cardW - i * (cardW + gap)
                val rect = RectF(left, writer.y, left + cardW, writer.y + cardH)
                c.drawRoundRect(rect, 7f, 7f, fillPaint)
                c.drawRoundRect(rect, 7f, 7f, strokePaint)
                val (lbl, valStr, subStr) = rowCards[i]
                drawRtlText(c, lbl, left + 8f, writer.y + 5f, cardW - 16f, lblPaint)
                val valCol = if (valStr.startsWith("−")) COLOR_DANGER else COLOR_TEXT
                val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 10.5f; color = valCol }
                drawRtlText(c, valStr, left + 8f, writer.y + 17f, cardW - 16f, valPaint)
                drawRtlText(c, subStr, left + 8f, writer.y + 32f, cardW - 16f, subPaint)
            }
            writer.y += cardH + 6f
        }
        writer.y += 4f
    }

    private data class LedgerCol(val title: String, val weight: Float, val boldVal: Boolean = false)

    private fun drawOverallUnifiedPeopleTable(
        writer: PagedA4Writer,
        fonts: Fonts,
        r: StayarEngine.ComputeResult
    ) {
        val barH = 20f
        writer.ensureSpace(56f)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = writer.headerFillColor
            style = Paint.Style.FILL
        }
        writer.canvas.drawRoundRect(RectF(MARGIN, writer.y, A4_WIDTH - MARGIN, writer.y + barH), 4f, 4f, barPaint)
        if (writer.inkSaver) {
            writer.canvas.drawRoundRect(
                RectF(MARGIN, writer.y, A4_WIDTH - MARGIN, writer.y + barH),
                4f,
                4f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 1.1f }
            )
        }
        val barTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bold
            textSize = 9f
            color = writer.headerTextColor
        }
        drawRtlText(writer.canvas, "تراز افراد", MARGIN + 8f, writer.y + 4f, CONTENT_WIDTH - 16f, barTextPaint)
        writer.y += barH + 2f

        val cols = listOf(
            LedgerCol("فرد", 1.7f),
            LedgerCol("نقش", 0.9f),
            LedgerCol("روز", 0.7f, true),
            LedgerCol("ناخالص / سهم", 1.3f, true),
            LedgerCol("پرداختی", 1.2f, true),
            LedgerCol("تعدیل / خالص", 1.2f, true),
            LedgerCol("مانده", 1.3f, true)
        )

        val peopleRows = buildList {
            r.masters.forEach { m ->
                val adjNet = (m.bonus + m.settle) - (m.penalty + m.assistance) + (m.reimburse - m.sharedPersonalExp) + (m.given - m.taken)
                add(
                    listOf(
                        m.user.name to COLOR_TEXT,
                        "اوستا" to COLOR_DIM,
                        ExactMath.toFaDigits(m.days.toDecimalString(2)) to COLOR_TEXT,
                        ExactMath.formatMoneyFa(m.share) to COLOR_TEXT,
                        ExactMath.formatMoneyFa(m.advance) to COLOR_TEXT,
                        ExactMath.formatMoneyFa(adjNet, showPlus = true) to COLOR_TEXT,
                        ExactMath.formatMoneyFa(m.finalBalance, showPlus = true) to (if (m.finalBalance < 0L) COLOR_DANGER else COLOR_SUCCESS)
                    )
                )
            }
            r.staff.forEach { s ->
                val adjNet = s.bonus - s.penalty
                add(
                    listOf(
                        s.user.name to COLOR_TEXT,
                        s.user.role.ifBlank { "شاگرد" } to COLOR_DIM,
                        ExactMath.toFaDigits(s.days.toDecimalString(2)) to COLOR_TEXT,
                        ExactMath.formatMoneyFa(s.baseWage) to COLOR_TEXT,
                        ExactMath.formatMoneyFa(s.totalPaid) to COLOR_TEXT,
                        ExactMath.formatMoneyFa(adjNet, showPlus = true) to COLOR_TEXT,
                        ExactMath.formatMoneyFa(s.debt, showPlus = true) to (if (s.debt < 0L) COLOR_DANGER else COLOR_SUCCESS)
                    )
                )
            }
        }

        val totalWeight = cols.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
        val colWidths = cols.map { (it.weight / totalWeight) * CONTENT_WIDTH }
        val colLefts = FloatArray(cols.size)
        var cursorRight = A4_WIDTH - MARGIN
        for (i in cols.indices) {
            cursorRight -= colWidths[i]
            colLefts[i] = cursorRight
        }

        val thPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 7.8f; color = COLOR_DIM }
        val rulePaint = Paint().apply { color = COLOR_RULE; strokeWidth = 0.7f }
        val boldRule = Paint().apply { color = COLOR_TEXT; strokeWidth = 1.1f }

        fun drawHeader() {
            val pad = 4f
            val hLayouts = cols.mapIndexed { idx, col -> rtlLayout(col.title, thPaint, (colWidths[idx] - 2 * pad).toInt()) }
            val rh = (hLayouts.maxOfOrNull { it.height } ?: 12) + 2 * pad
            for (i in cols.indices) {
                writer.canvas.save()
                writer.canvas.translate(colLefts[i] + pad, writer.y + pad)
                hLayouts[i].draw(writer.canvas)
                writer.canvas.restore()
            }
            writer.y += rh
            writer.canvas.drawLine(MARGIN, writer.y, A4_WIDTH - MARGIN, writer.y, boldRule)
        }

        drawHeader()

        peopleRows.forEach { cells ->
            val pad = 3.5f
            val layouts = cols.mapIndexed { colIdx, col ->
                val (txt, colInt) = cells.getOrElse(colIdx) { "" to COLOR_TEXT }
                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = if (col.boldVal) fonts.bold else fonts.regular
                    textSize = 7.8f
                    color = colInt
                }
                rtlLayout(txt, tp, (colWidths[colIdx] - 2 * pad).toInt())
            }
            val rh = (layouts.maxOfOrNull { it.height } ?: 12) + 2 * pad
            if (writer.ensureSpace(rh + 4f)) {
                drawHeader()
            }
            for (i in cols.indices) {
                writer.canvas.save()
                writer.canvas.translate(colLefts[i] + pad, writer.y + pad)
                layouts[i].draw(writer.canvas)
                writer.canvas.restore()
            }
            writer.y += rh
            writer.canvas.drawLine(MARGIN, writer.y, A4_WIDTH - MARGIN, writer.y, rulePaint)
        }
        writer.y += 12f
    }

    internal fun renderIndividualStatementToSession(
        context: Context,
        agg: ProjectAggregate,
        r: StayarEngine.ComputeResult,
        userId: String,
        session: PdfDocumentSession,
        inkSaver: Boolean = false
    ): Pair<Int, ByteArray> {
        val fonts = loadFonts(context)
        val user = agg.users.find { it.id == userId }
        val rangeFa = if (r.range.from.isNotBlank() || r.range.to.isNotBlank()) {
            "${JalaliCalendar.formatJalaliDisplay(r.range.from)} تا ${JalaliCalendar.formatJalaliDisplay(r.range.to)}"
        } else "کل دوره"
        val todayIso = JalaliCalendar.todayGregIso()
        val printDateFa = JalaliCalendar.formatJalaliDisplay(todayIso)
        val docSerial = buildDocumentSerial(
            refDateIso = r.range.to.ifBlank { todayIso },
            isIndividual = true,
            projectId = agg.project.id,
            userId = userId
        )

        val master = r.masters.find { it.user.id == userId }
        val staff = r.staff.find { it.user.id == userId }

        val attendanceInRange = StayarEngine.resolveAttendance(agg.attendance, r.range, filterRange = true)
            .resolved
            .filter { it.userId == userId }
            .sortedBy { it.date }

        val ot = Rational.fromDecimalString(agg.project.overtimeFactor.ifBlank { "1" }, Rational.ONE)
        val absPen = Rational.fromDecimalString(agg.project.absentPenalty.ifBlank { "0.5" }, Rational.HALF)

        val payoutsInRange = agg.payouts
            .filter { it.voidedAt == null && it.active && it.userId == userId && StayarEngine.isDateInRange(it.date, r.range) }
            .sortedBy { it.date }

        val adjustmentsInRange = agg.adjustments
            .filter { it.voidedAt == null && it.active && it.userId == userId && StayarEngine.isDateInRange(it.date, r.range) }
            .sortedBy { it.date }

        return PagedA4Writer(fonts, session, isSandbox = agg.project.isSandbox, inkSaver = inkSaver, docSerial = docSerial).use { writer ->
            drawDocumentHeader(
                writer = writer,
                fonts = fonts,
                docSubtitle = if (inkSaver) "صورت‌حساب انفرادی پرسنل (کم‌جوهر)" else "صورت‌حساب انفرادی پرسنل",
                projectName = agg.project.name,
                rangeLabel = rangeFa,
                printDate = printDateFa
            )

            // 3 Summary Cards (Right: مشخصات پرسنل | Center: کارکرد و ناخالص | Left: مانده نهایی)
            drawIndividualThreeCards(writer, fonts, user, master, staff)

            // Shaded Section Bar: ریز حضور و غیاب (auto-summarizes if > 36 rows so <= 3 pages)
            drawIndividualAttendanceSection(
                writer = writer,
                fonts = fonts,
                attendanceInRange = attendanceInRange,
                master = master,
                staff = staff,
                ot = ot,
                absPen = absPen,
                baseHalfHours = agg.project.baseHalfHours
            )

            // Side-by-side 2-column bottom tables: پرداختی‌ها و مساعده‌ها (Right) & تعدیلات (Left)
            drawIndividualBottomSplitTables(writer, fonts, payoutsInRange, adjustmentsInRange, master, staff)

            // 2 Dashed Signature Boxes
            drawSignatureBoxes(
                writer = writer,
                fonts = fonts,
                rightLabel = "محل مهر و امضای اوستا / سرپرست کارگاه",
                leftLabel = "محل مهر و امضای پرسنل / دریافت‌کننده"
            )

            writer.toBytes()
        }
    }

    private fun drawIndividualThreeCards(
        writer: PagedA4Writer,
        fonts: Fonts,
        user: com.workshop.ledger.domain.DomainUser?,
        master: StayarEngine.MasterAccountResult?,
        staff: StayarEngine.StaffAccountResult?
    ) {
        val c = writer.canvas
        val gap = 8f
        val cardW = (CONTENT_WIDTH - 2 * gap) / 3f
        val cardH = 56f
        val topY = writer.y

        val normalStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BORDER; style = Paint.Style.STROKE; strokeWidth = 0.9f }
        val boldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TEXT; style = Paint.Style.STROKE; strokeWidth = 1.4f }
        val lblPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 7.5f; color = COLOR_DIM }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 10f; color = COLOR_TEXT }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 7.2f; color = COLOR_DIM }

        // Card 1 (Right): مشخصات پرسنل
        val rLeft = A4_WIDTH - MARGIN - cardW
        c.drawRoundRect(RectF(rLeft, topY, rLeft + cardW, topY + cardH), 7f, 7f, normalStroke)
        val roleDesc = when {
            master != null -> "نقش: ${user?.role?.ifBlank { "اوستا" } ?: "اوستا"} • ضریب: ${ExactMath.toFaDigits(master.workFactor.toDecimalString(2))}"
            else -> "نقش: ${user?.role?.ifBlank { "شاگرد" } ?: "شاگرد"}"
        }
        drawRtlText(c, "مشخصات پرسنل", rLeft + 8f, topY + 6f, cardW - 16f, lblPaint)
        drawRtlText(c, user?.name ?: "کاربر", rLeft + 8f, topY + 19f, cardW - 16f, titlePaint)
        drawRtlText(c, roleDesc, rLeft + 8f, topY + 37f, cardW - 16f, subPaint)

        // Card 2 (Center): کارکرد و ناخالص
        val cLeft = rLeft - gap - cardW
        c.drawRoundRect(RectF(cLeft, topY, cLeft + cardW, topY + cardH), 7f, 7f, normalStroke)
        val daysVal = master?.days ?: staff?.days ?: Rational.ZERO
        val grossVal = master?.share ?: staff?.entitled ?: 0L
        val paidVal = master?.advance ?: staff?.totalPaid ?: 0L
        drawRtlText(c, "کارکرد و ناخالص", cLeft + 8f, topY + 6f, cardW - 16f, lblPaint)
        drawRtlText(c, "${ExactMath.toFaDigits(daysVal.toDecimalString(2))} روز کارکرد", cLeft + 8f, topY + 19f, cardW - 16f, titlePaint)
        drawRtlText(c, "ناخالص: ${ExactMath.formatMoneyFa(grossVal)} • پرداختی: ${ExactMath.formatMoneyFa(paidVal)}", cLeft + 8f, topY + 36f, cardW - 16f, subPaint)

        // Card 3 (Left): مانده نهایی
        val lLeft = MARGIN
        c.drawRoundRect(RectF(lLeft, topY, lLeft + cardW, topY + cardH), 7f, 7f, boldStroke)
        val finalBal = master?.finalBalance ?: staff?.debt ?: 0L
        val statusWord = if (finalBal >= 0L) "بستانکار" else "بدهکار"
        val balPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bold
            textSize = 11.5f
            color = if (finalBal < 0L) COLOR_DANGER else COLOR_TEXT
        }
        drawRtlText(c, "مانده نهایی ($statusWord)", lLeft + 8f, topY + 6f, cardW - 16f, lblPaint)
        drawRtlText(c, "${ExactMath.formatMoneyFa(finalBal, showPlus = true)} تومان", lLeft + 8f, topY + 18f, cardW - 16f, balPaint)
        drawRtlText(c, ExactMath.numToFaWord(finalBal), lLeft + 8f, topY + 36f, cardW - 16f, subPaint)

        writer.y += cardH + 10f
    }

    private fun drawIndividualAttendanceSection(
        writer: PagedA4Writer,
        fonts: Fonts,
        attendanceInRange: List<com.workshop.ledger.domain.DomainAttendance>,
        master: StayarEngine.MasterAccountResult?,
        staff: StayarEngine.StaffAccountResult?,
        ot: Rational,
        absPen: Rational,
        baseHalfHours: Int = DomainConstants.DEFAULT_BASE_HALF_HOURS
    ) {
        val barH = 19f
        val barFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = writer.shadeColor; style = Paint.Style.FILL }
        val barBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BORDER; style = Paint.Style.STROKE; strokeWidth = 0.7f }
        val summarizeWeekly = attendanceInRange.size > 36
        val sectionTitle = if (summarizeWeekly) {
            "خلاصه هفتگی کارکرد (${DomainStrings.PRINT_DAILY_SUMMARY_NOTE})"
        } else {
            "ریز کارکرد و حضور و غیاب"
        }

        writer.canvas.drawRect(MARGIN, writer.y, A4_WIDTH - MARGIN, writer.y + barH, barFill)
        writer.canvas.drawRect(MARGIN, writer.y, A4_WIDTH - MARGIN, writer.y + barH, barBorder)
        drawRtlText(
            writer.canvas,
            sectionTitle,
            MARGIN + 8f,
            writer.y + 4f,
            CONTENT_WIDTH - 16f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 8.2f; color = COLOR_TEXT }
        )
        writer.y += barH + 2f

        val cols = listOf(
            LedgerCol(if (summarizeWeekly) "بازه هفته" else "تاریخ", 1.1f),
            LedgerCol(if (summarizeWeekly) "روزهای ثبت‌شده" else "ساعت / نوع", 1.1f, true),
            LedgerCol("معادل روز", 0.9f, true),
            LedgerCol("وضعیت", 1.2f)
        )
        val totalWeight = cols.sumOf { it.weight.toDouble() }.toFloat()
        val colWidths = cols.map { (it.weight / totalWeight) * CONTENT_WIDTH }
        val colLefts = FloatArray(cols.size)
        var cr = A4_WIDTH - MARGIN
        for (i in cols.indices) { cr -= colWidths[i]; colLefts[i] = cr }

        val thPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 7.6f; color = COLOR_TEXT }
        val boldRule = Paint().apply { color = COLOR_TEXT; strokeWidth = 1f }
        val rulePaint = Paint().apply { color = COLOR_RULE; strokeWidth = 0.65f }

        fun drawAttHeader() {
            for (i in cols.indices) {
                drawRtlText(writer.canvas, cols[i].title, colLefts[i] + 4f, writer.y + 3f, colWidths[i] - 8f, thPaint)
            }
            writer.y += 16f
            writer.canvas.drawLine(MARGIN, writer.y, A4_WIDTH - MARGIN, writer.y, boldRule)
        }

        drawAttHeader()

        if (attendanceInRange.isEmpty()) {
            drawRtlText(
                writer.canvas,
                "رکورد حضور و غیابی در این بازه ثبت نشده است.",
                MARGIN + 8f,
                writer.y + 4f,
                CONTENT_WIDTH - 16f,
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 8f; color = COLOR_DIM }
            )
            writer.y += 18f
        } else if (summarizeWeekly) {
            val byWeek = attendanceInRange.groupBy { att ->
                val wd = JalaliCalendar.jalaliWeekday(att.date) ?: 0
                JalaliCalendar.addDaysGregIso(att.date, -wd)
            }.toSortedMap()

            byWeek.forEach { (weekStartIso, rows) ->
                val weekEndIso = JalaliCalendar.addDaysGregIso(weekStartIso, 6)
                var sumFrac = Rational.ZERO
                var absCount = 0
                rows.forEach { att ->
                    val f = StayarEngine.dayFraction(att.kind, att.halfHours, ot, absPen, baseHalfHours) ?: Rational.ZERO
                    sumFrac += f
                    if (att.kind == "ABSENT") absCount++
                }
                val rangeStr = "${JalaliCalendar.formatJalaliDisplay(weekStartIso).takeLast(5)} تا ${JalaliCalendar.formatJalaliDisplay(weekEndIso).takeLast(5)}"
                val daysStr = "${ExactMath.toFaDigits(rows.size)} روز ثبت"
                val statusStr = if (absCount > 0) "${ExactMath.toFaDigits(absCount)} غیبت" else "عادی"
                val cells = listOf(
                    rangeStr to COLOR_TEXT,
                    daysStr to COLOR_TEXT,
                    ExactMath.toFaDigits(sumFrac.toDecimalString(2)) to COLOR_TEXT,
                    statusStr to (if (absCount > 0) writer.dangerColor else COLOR_DIM)
                )
                if (writer.ensureSpace(19f)) drawAttHeader()
                for (i in cols.indices) {
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = if (cols[i].boldVal) fonts.bold else fonts.regular
                        textSize = 7.6f
                        color = cells[i].second
                    }
                    drawRtlText(writer.canvas, cells[i].first, colLefts[i] + 4f, writer.y + 3.5f, colWidths[i] - 8f, tp)
                }
                writer.y += 16.5f
                writer.canvas.drawLine(MARGIN, writer.y, A4_WIDTH - MARGIN, writer.y, rulePaint)
            }
        } else {
            attendanceInRange.forEach { att ->
                val f = StayarEngine.dayFraction(att.kind, att.halfHours, ot, absPen, baseHalfHours) ?: Rational.ZERO
                val typeLabel = when (att.kind) {
                    "FULL" -> DomainStrings.presentWithHoursLabel(baseHalfHours)
                    "HALF" -> "نیم‌روز"
                    "ABSENT" -> "غایب"
                    "HOURS" -> {
                        val hStr = ExactMath.toFaDigits(Rational.of(BigInteger.valueOf(att.halfHours.toLong()), ExactMath.B2).toDecimalString(1).trimEnd('0').trimEnd('.'))
                        "$hStr ساعت"
                    }
                    else -> att.kind
                }
                val statusLabel = when (att.kind) {
                    "FULL" -> "حاضر"
                    "HALF" -> "نیم‌روز"
                    "ABSENT" -> "غیبت"
                    "HOURS" -> if (att.halfHours > baseHalfHours) "اضافه‌کار" else "ساعتی"
                    else -> "معتبر"
                }
                val cells = listOf(
                    JalaliCalendar.formatJalaliDisplay(att.date) to COLOR_TEXT,
                    typeLabel to COLOR_TEXT,
                    ExactMath.toFaDigits(f.toDecimalString(2)) to (if (att.kind == "ABSENT") writer.dangerColor else COLOR_TEXT),
                    statusLabel to (if (att.kind == "ABSENT") writer.dangerColor else COLOR_DIM)
                )
                if (writer.ensureSpace(19f)) drawAttHeader()
                for (i in cols.indices) {
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = if (cols[i].boldVal) fonts.bold else fonts.regular
                        textSize = 7.6f
                        color = cells[i].second
                    }
                    drawRtlText(writer.canvas, cells[i].first, colLefts[i] + 4f, writer.y + 3.5f, colWidths[i] - 8f, tp)
                }
                writer.y += 16.5f
                writer.canvas.drawLine(MARGIN, writer.y, A4_WIDTH - MARGIN, writer.y, rulePaint)
            }
        }

        // Bold summary footer row
        writer.canvas.drawLine(MARGIN, writer.y, A4_WIDTH - MARGIN, writer.y, boldRule)
        val totalDays = master?.days ?: staff?.days ?: Rational.ZERO
        val gross = master?.share ?: staff?.entitled ?: 0L
        val sumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 8f; color = COLOR_TEXT }
        drawRtlText(writer.canvas, "جمع کل کارکرد", colLefts[0] + 4f, writer.y + 4f, colWidths[0] - 8f, sumPaint)
        drawRtlText(writer.canvas, "${ExactMath.toFaDigits(totalDays.toDecimalString(2))} روز", colLefts[2] + 4f, writer.y + 4f, colWidths[2] - 8f, sumPaint)
        drawRtlText(writer.canvas, "ناخالص: ${ExactMath.formatMoneyFa(gross)} تومان", colLefts[3] + 4f, writer.y + 4f, colWidths[3] - 8f, sumPaint)
        writer.y += 22f
    }

    private fun drawIndividualBottomSplitTables(
        writer: PagedA4Writer,
        fonts: Fonts,
        payouts: List<com.workshop.ledger.domain.DomainPayout>,
        adjustments: List<com.workshop.ledger.domain.DomainAdjustment>,
        master: StayarEngine.MasterAccountResult?,
        staff: StayarEngine.StaffAccountResult?
    ) {
        val gap = 12f
        val halfW = (CONTENT_WIDTH - gap) / 2f
        val rightX = A4_WIDTH - MARGIN - halfW
        val leftX = MARGIN

        val maxRows = maxOf(payouts.size, adjustments.size, 1)
        val needed = 42f + maxRows * 16f
        writer.ensureSpace(needed)

        val startY = writer.y
        val barH = 18f
        val barFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SHADE; style = Paint.Style.FILL }
        val barStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BORDER; style = Paint.Style.STROKE; strokeWidth = 0.7f }
        val barTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 8f; color = COLOR_TEXT }
        val rowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 7.4f; color = COLOR_TEXT }
        val boldRow = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 7.6f; color = COLOR_TEXT }
        val rulePaint = Paint().apply { color = COLOR_RULE; strokeWidth = 0.65f }
        val boldRule = Paint().apply { color = COLOR_TEXT; strokeWidth = 0.95f }

        // Right column: پرداختی‌ها و مساعده‌ها
        writer.canvas.drawRect(rightX, startY, rightX + halfW, startY + barH, barFill)
        writer.canvas.drawRect(rightX, startY, rightX + halfW, startY + barH, barStroke)
        drawRtlText(writer.canvas, "پرداختی‌ها و مساعده‌ها", rightX + 6f, startY + 4f, halfW - 12f, barTitle)

        var ry = startY + barH + 4f
        if (payouts.isEmpty() && (master?.advance ?: 0L) == 0L) {
            drawRtlText(writer.canvas, "موردی ثبت نشده", rightX + 6f, ry, halfW - 12f, rowPaint)
            ry += 16f
        } else {
            payouts.take(8).forEach { p ->
                val txt = "${JalaliCalendar.formatJalaliDisplay(p.date)} • ${p.description.ifBlank { "پرداخت نقدی" }}"
                drawRtlText(writer.canvas, txt, rightX + 78f, ry, halfW - 84f, rowPaint)
                drawRtlText(writer.canvas, ExactMath.formatMoneyFa(p.amount), rightX + 4f, ry, 72f, boldRow, Layout.Alignment.ALIGN_OPPOSITE)
                ry += 15f
                writer.canvas.drawLine(rightX, ry, rightX + halfW, ry, rulePaint)
                ry += 2f
            }
            val totalPaid = master?.advance ?: staff?.paid ?: payouts.sumOf { it.amount }
            writer.canvas.drawLine(rightX, ry, rightX + halfW, ry, boldRule)
            ry += 3f
            drawRtlText(writer.canvas, "جمع پرداختی‌ها", rightX + 78f, ry, halfW - 84f, boldRow)
            drawRtlText(writer.canvas, "${ExactMath.formatMoneyFa(totalPaid)} تومان", rightX + 4f, ry, 72f, boldRow, Layout.Alignment.ALIGN_OPPOSITE)
            ry += 16f
        }

        // Left column: تعدیلات
        writer.canvas.drawRect(leftX, startY, leftX + halfW, startY + barH, barFill)
        writer.canvas.drawRect(leftX, startY, leftX + halfW, startY + barH, barStroke)
        drawRtlText(writer.canvas, "تعدیلات", leftX + 6f, startY + 4f, halfW - 12f, barTitle)

        var ly = startY + barH + 4f
        if (adjustments.isEmpty()) {
            drawRtlText(writer.canvas, "موردی ثبت نشده", leftX + 6f, ly, halfW - 12f, rowPaint)
            ly += 16f
        } else {
            adjustments.take(8).forEach { adj ->
                val kindFa = when (adj.kind) {
                    "bonus" -> "پاداش"
                    "penalty" -> "جریمه"
                    "assistance" -> "مساعده"
                    else -> "تسویه"
                }
                val signedAmt = if (adj.kind == "penalty" || adj.kind == "assistance") -adj.amount else adj.amount
                val txt = "${JalaliCalendar.formatJalaliDisplay(adj.date)} • ${adj.description.ifBlank { kindFa }}"
                drawRtlText(writer.canvas, txt, leftX + 78f, ly, halfW - 84f, rowPaint)
                drawRtlText(writer.canvas, ExactMath.formatMoneyFa(signedAmt, showPlus = true), leftX + 4f, ly, 72f, boldRow, Layout.Alignment.ALIGN_OPPOSITE)
                ly += 15f
                writer.canvas.drawLine(leftX, ly, leftX + halfW, ly, rulePaint)
                ly += 2f
            }
            val netAdj = if (master != null) {
                (master.bonus + master.settle) - (master.penalty + master.assistance)
            } else if (staff != null) {
                staff.bonus - staff.penalty - staff.assistance
            } else 0L
            writer.canvas.drawLine(leftX, ly, leftX + halfW, ly, boldRule)
            ly += 3f
            drawRtlText(writer.canvas, "خالص تعدیلات", leftX + 78f, ly, halfW - 84f, boldRow)
            drawRtlText(writer.canvas, "${ExactMath.formatMoneyFa(netAdj, showPlus = true)} تومان", leftX + 4f, ly, 72f, boldRow, Layout.Alignment.ALIGN_OPPOSITE)
            ly += 16f
        }

        writer.y = maxOf(ry, ly) + 10f
    }

    fun generateOverallReportPdf(
        context: Context,
        agg: ProjectAggregate,
        r: StayarEngine.ComputeResult,
        inkSaver: Boolean = false
    ): File {
        val (_, bytes) = renderOverallReportToSession(context, agg, r, AndroidPdfDocumentSession(), inkSaver = inkSaver)
        return StayarExportShareHelper.writeCacheFile(context, "stayar-report-${agg.project.id}.pdf", bytes)
    }

    fun renderOverallReportPreviewBitmaps(
        context: Context,
        agg: ProjectAggregate,
        r: StayarEngine.ComputeResult,
        inkSaver: Boolean = false
    ): List<Bitmap> {
        val session = BitmapListPdfSession(scale = 1.6f)
        renderOverallReportToSession(context, agg, r, session, inkSaver = inkSaver)
        return session.pages
    }

    fun generateIndividualStatementPdf(
        context: Context,
        agg: ProjectAggregate,
        r: StayarEngine.ComputeResult,
        userId: String,
        inkSaver: Boolean = false
    ): File {
        val (_, bytes) = renderIndividualStatementToSession(context, agg, r, userId, AndroidPdfDocumentSession(), inkSaver = inkSaver)
        return StayarExportShareHelper.writeCacheFile(context, "stayar-statement-$userId.pdf", bytes)
    }

    fun renderIndividualStatementPreviewBitmaps(
        context: Context,
        agg: ProjectAggregate,
        r: StayarEngine.ComputeResult,
        userId: String,
        inkSaver: Boolean = false
    ): List<Bitmap> {
        val session = BitmapListPdfSession(scale = 1.6f)
        renderIndividualStatementToSession(context, agg, r, userId, session, inkSaver = inkSaver)
        return session.pages
    }

    fun generateIndividualStatementPng(context: Context, agg: ProjectAggregate, r: StayarEngine.ComputeResult, userId: String): File {
        val fonts = loadFonts(context)
        val userName = agg.users.find { it.id == userId }?.name ?: "کاربر"
        val printDateFa = JalaliCalendar.formatJalaliDisplay(JalaliCalendar.todayGregIso())
        val lines = DomainExporters.buildIndividualStatementText(agg, r, userId)
            .lines()
            .filter { it.isNotBlank() && !it.startsWith("────") }

        val width = 980
        val pad = 44f
        val innerW = width - 2 * pad
        val titleL = rtlLayout(
            "صورت‌حساب فردی — $userName",
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 30f; color = COLOR_NAVY },
            (innerW - 72f).toInt()
        )
        val subL = rtlLayout(
            "پروژه: ${agg.project.name}  •  $printDateFa",
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 19f; color = COLOR_DIM },
            (innerW - 72f).toInt()
        )
        val lineLayouts = lines.mapIndexed { idx, s ->
            val isFinal = idx == lines.lastIndex
            rtlLayout(
                s,
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = if (isFinal || idx == 0) fonts.bold else fonts.regular
                    textSize = if (isFinal) 23f else 20f
                    color = if (isFinal) COLOR_NAVY else COLOR_TEXT
                },
                (innerW - 28f).toInt()
            )
        }
        val totalHeight = (pad + titleL.height + 12 + subL.height + 40 + lineLayouts.sumOf { it.height + 24 } + pad)
            .toInt()
            .coerceAtLeast(520)
        val bmp = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(COLOR_WARM_BG)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BORDER; style = Paint.Style.STROKE; strokeWidth = 2f }
        c.drawRoundRect(RectF(20f, 20f, width - 20f, totalHeight - 20f), 22f, 22f, cardPaint)
        c.drawRoundRect(RectF(20f, 20f, width - 20f, totalHeight - 20f), 22f, 22f, cardBorder)

        drawBrandMark(c, width - pad - 56f, pad, 56f)

        var y = pad
        c.save(); c.translate(pad, y); titleL.draw(c); c.restore(); y += titleL.height + 6f
        c.save(); c.translate(pad, y); subL.draw(c); c.restore(); y += subL.height + 18f
        c.drawLine(pad, y, width - pad, y, Paint().apply { color = COLOR_NAVY; strokeWidth = 2.8f })
        y += 18f

        val rowFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val thinBorder = Paint().apply { color = COLOR_RULE; strokeWidth = 1.4f }
        lineLayouts.forEachIndexed { idx, l ->
            val isFinal = idx == lineLayouts.lastIndex
            val rh = l.height + 22f
            if (isFinal) {
                rowFill.color = COLOR_WARM_BG
                c.drawRoundRect(RectF(pad, y, width - pad, y + rh), 12f, 12f, rowFill)
                c.drawRoundRect(RectF(pad, y, width - pad, y + rh), 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_NAVY
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                })
            }
            c.save(); c.translate(pad + 14f, y + 11f); l.draw(c); c.restore()
            y += rh
            if (!isFinal) c.drawLine(pad, y, width - pad, y, thinBorder)
        }

        if (agg.project.isSandbox) {
            drawSandboxWatermark(c, width.toFloat(), totalHeight.toFloat(), fonts)
        }

        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        bmp.recycle()
        return StayarExportShareHelper.writeCacheFile(context, "stayar-statement-$userId.png", baos.toByteArray())
    }

    /**
     * Stayar v2 §7 RC — Crisp 1080×1920 B/W Receipt Card PNG for instant Telegram/WhatsApp sharing.
     * Supports confidential ("•••") masking and Sandbox diagonal watermark.
     */
    fun generateReceiptCardPng(
        context: Context,
        agg: ProjectAggregate,
        payout: DomainPayout,
        postBalance: Long,
        masked: Boolean = false
    ): File {
        val fonts = loadFonts(context)
        val width = 1080
        val height = 1920
        val pad = 64f
        val innerW = (width - 2f * pad).toInt()

        val receiver = agg.users.find { it.id == payout.userId }
        val receiverName = receiver?.name ?: payout.userId
        val receiverRole = receiver?.let { DomainStrings.USER_TYPE_LABEL[it.type] ?: it.role } ?: "پرسنل"
        val payerLabel = if (payout.payerId == DomainConstants.SHARED || payout.payerId == DomainConstants.FUND) {
            "صندوق مشترک کارگاه"
        } else {
            "اوستا ${agg.users.find { it.id == payout.payerId }?.name ?: payout.payerId}"
        }
        val modeLabel = when (payout.payoutMode) {
            "master_share" -> "پرداخت از روی سهم اوستا"
            "master_job" -> "پرداخت از روی کار اوستا"
            else -> "پرداختی دستمزد"
        }
        val methodLabel = DomainStrings.PAY_METHOD_LABEL[payout.method] ?: "نقد"
        val checkLabel = if (payout.method == "cheque" && !payout.checkStatus.isNullOrBlank()) {
            DomainStrings.CHECK_STATUS_LABEL[payout.checkStatus] ?: payout.checkStatus
        } else null
        val payDateFa = JalaliCalendar.formatJalaliVerbose(payout.date)
        val issueDateFa = JalaliCalendar.formatJalaliDisplay(JalaliCalendar.todayGregIso())

        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)

        // Outer crisp monochrome frame + architectural double header rule
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        c.drawRoundRect(RectF(32f, 32f, width - 32f, height - 32f), 28f, 28f, framePaint)

        // Header brand & title
        drawBrandMark(c, width - pad - 86f, pad, 86f, monochrome = true)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 44f; color = Color.BLACK }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 26f; color = Color.DKGRAY }
        drawRtlText(c, "رسید پرداخت اوستاغلام", pad, pad + 2f, innerW - 110f, titlePaint)
        drawRtlText(c, "پروژه: ${agg.project.name}", pad, pad + 56f, innerW - 110f, subPaint)

        var y = pad + 118f
        c.drawLine(pad, y, width - pad, y, Paint().apply { color = Color.BLACK; strokeWidth = 4f })
        c.drawLine(pad, y + 7f, width - pad, y + 7f, Paint().apply { color = Color.DKGRAY; strokeWidth = 2f })
        y += 42f

        // Hero amount card (crisp B/W border + centered bold typography)
        val heroRect = RectF(pad, y, width - pad, y + 290f)
        c.drawRoundRect(heroRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF4F4F5.toInt()
            style = Paint.Style.FILL
        })
        c.drawRoundRect(heroRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 3f
        })

        val heroLblPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 28f; color = Color.DKGRAY }
        val heroAmtPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 62f; color = Color.BLACK }
        val heroWordPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 24f; color = Color.DKGRAY }

        drawRtlText(c, "مبلغ پرداخت‌شده", pad + 24f, y + 32f, innerW - 48f, heroLblPaint, Layout.Alignment.ALIGN_CENTER)
        val amtText = if (masked) "•••" else "${ExactMath.formatMoneyFa(payout.amount)} تومان"
        drawRtlText(c, amtText, pad + 24f, y + 96f, innerW - 48f, heroAmtPaint, Layout.Alignment.ALIGN_CENTER)
        val wordText = if (masked) "حالت محرمانه فعال است" else ExactMath.numToFaWord(payout.amount, withUnit = true)
        drawRtlText(c, wordText, pad + 24f, y + 196f, innerW - 48f, heroWordPaint, Layout.Alignment.ALIGN_CENTER)
        y += 332f

        // Detail rows
        val rows = buildList {
            add("دریافت‌کننده" to "$receiverName ($receiverRole)")
            add("پرداخت‌کننده" to payerLabel)
            add("نوع پرداخت" to modeLabel)
            add("روش پرداخت" to methodLabel)
            if (!checkLabel.isNullOrBlank()) add("وضعیت چک" to checkLabel)
            add("تاریخ پرداخت" to payDateFa)
            add("شرح" to payout.description.ifBlank { "—" })
            add("شناسه سند" to payout.id)
        }
        val keyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 26f; color = Color.DKGRAY }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 28f; color = Color.BLACK }
        val rowRule = Paint().apply { color = Color.LTGRAY; strokeWidth = 2f }

        rows.forEach { (k, v) ->
            val vl = rtlLayout(v, valPaint, (innerW * 0.62f).toInt(), Layout.Alignment.ALIGN_OPPOSITE)
            val kl = rtlLayout(k, keyPaint, (innerW * 0.35f).toInt(), Layout.Alignment.ALIGN_NORMAL)
            val rowH = maxOf(vl.height, kl.height) + 34f
            c.save(); c.translate(width - pad - innerW * 0.35f, y + 14f); kl.draw(c); c.restore()
            c.save(); c.translate(pad, y + 14f); vl.draw(c); c.restore()
            y += rowH
            c.drawLine(pad, y, width - pad, y, rowRule)
        }

        y += 32f

        // Post-payment balance box
        val balRect = RectF(pad, y, width - pad, y + 165f)
        c.drawRoundRect(balRect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 3f
        })
        val statusWord = StayarDerived.personBalanceStatus(postBalance)
        drawRtlText(
            c,
            "مانده حساب پس از این پرداخت ($statusWord)",
            pad + 24f,
            y + 24f,
            innerW - 48f,
            heroLblPaint,
            Layout.Alignment.ALIGN_CENTER
        )
        val balText = if (masked) "•••" else "${ExactMath.formatMoneyFa(postBalance, showPlus = true)} تومان"
        drawRtlText(
            c,
            balText,
            pad + 24f,
            y + 82f,
            innerW - 48f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bold; textSize = 38f; color = Color.BLACK },
            Layout.Alignment.ALIGN_CENTER
        )

        // Signature Box at bottom
        val sigTop = height - 290f
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }
        c.drawRoundRect(RectF(pad, sigTop, width - pad, sigTop + 145f), 16f, 16f, dashPaint)
        drawRtlText(c, "مهر و امضای دریافت‌کننده", pad + 24f, sigTop + 18f, innerW - 48f, keyPaint)

        // Footer
        val footPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.regular; textSize = 22f; color = Color.DKGRAY }
        drawRtlText(
            c,
            "تولید شده با سامانه اوستاغلام (نسخه آفلاین) • صدور: $issueDateFa",
            pad,
            height - 108f,
            innerW.toFloat(),
            footPaint,
            Layout.Alignment.ALIGN_CENTER
        )

        if (agg.project.isSandbox) {
            drawSandboxWatermark(c, width.toFloat(), height.toFloat(), fonts)
        }

        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        bmp.recycle()
        return StayarExportShareHelper.writeCacheFile(context, "stayar-receipt-${payout.id}.png", baos.toByteArray())
    }
}
