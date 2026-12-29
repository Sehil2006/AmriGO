package dev.aums.blink.data.sites

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.ByteArrayOutputStream

/**
 * Converts a staged DOCX or PPTX attachment into a simple, text-focused PDF.
 * The conversion runs on-device and keeps document order, paragraph breaks,
 * and (for presentations) one PDF page per slide.
 */
object OfficeToPdfConverter {

    private enum class OfficeKind { DOCX, PPTX }

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2f
    private const val BLANK_PARAGRAPH_GAP = 8f
    private const val PARAGRAPH_GAP = 5f

    fun canConvert(fileName: String, mimeType: String? = null): Boolean =
        officeKind(fileName, mimeType) != null

    fun convert(fileName: String, mimeType: String?, bytes: ByteArray): ByteArray =
        when (officeKind(fileName, mimeType)) {
            OfficeKind.DOCX -> renderWord(OfficeDocumentText.extractDocx(bytes))
            OfficeKind.PPTX -> renderSlides(OfficeDocumentText.extractPptx(bytes))
            null -> throw IllegalArgumentException(
                "Only DOCX and PPTX files can be converted to PDF.",
            )
        }

    /** Replaces a .docx/.pptx suffix (or bare name) with .pdf. */
    fun pdfName(fileName: String): String {
        val trimmed = fileName.trim().ifBlank { "document" }
        val dot = trimmed.lastIndexOf('.')
        val base = if (dot > 0) trimmed.substring(0, dot) else trimmed
        return "${base.ifBlank { "document" }}.pdf"
    }

    private fun officeKind(fileName: String, mimeType: String?): OfficeKind? {
        val extension = fileName.substringAfterLast('.', "").trim().lowercase()
        when (extension) {
            "docx" -> return OfficeKind.DOCX
            "pptx" -> return OfficeKind.PPTX
        }
        val mime = mimeType?.trim()?.lowercase().orEmpty()
        return when {
            mime.contains("wordprocessingml.document") || mime.contains("msword") ->
                OfficeKind.DOCX

            mime.contains("presentationml.presentation") || mime.contains("ms-powerpoint") ->
                OfficeKind.PPTX

            else -> null
        }
    }

    private fun renderWord(paragraphs: List<String>): ByteArray {
        val writer = PdfPageWriter()
        try {
            writer.ensurePage()
            val body = textPaint(11.5f, bold = false)
            paragraphs.forEach { paragraph ->
                if (paragraph.isBlank()) {
                    writer.addBlankLine(BLANK_PARAGRAPH_GAP)
                } else {
                    writer.addParagraph(paragraph, body, PARAGRAPH_GAP)
                }
            }
            return writer.finish()
        } catch (throwable: Throwable) {
            writer.abort()
            throw throwable
        }
    }

    private fun renderSlides(slides: List<List<String>>): ByteArray {
        val writer = PdfPageWriter()
        try {
            if (slides.isEmpty()) {
                writer.ensurePage()
            } else {
                val title = textPaint(19f, bold = true)
                val body = textPaint(12f, bold = false)
                slides.forEach { paragraphs ->
                    writer.newPage()
                    var titleUsed = false
                    paragraphs.forEach { paragraph ->
                        if (!titleUsed && paragraph.isNotBlank()) {
                            titleUsed = true
                            writer.addParagraph(paragraph, title, 8f)
                        } else if (paragraph.isBlank()) {
                            writer.addBlankLine(6f)
                        } else {
                            writer.addParagraph(paragraph, body, PARAGRAPH_GAP)
                        }
                    }
                }
            }
            return writer.finish()
        } catch (throwable: Throwable) {
            writer.abort()
            throw throwable
        }
    }

    private fun textPaint(size: Float, bold: Boolean): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = size
            typeface = Typeface.create(
                Typeface.SANS_SERIF,
                if (bold) Typeface.BOLD else Typeface.NORMAL,
            )
        }

    private class PdfPageWriter {
        private val document = PdfDocument()
        private var page: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var pageNumber = 0
        private var y = MARGIN
        private val bottom = PAGE_HEIGHT - MARGIN

        fun ensurePage() {
            if (page == null) startPage()
        }

        fun newPage() {
            startPage()
        }

        fun addBlankLine(gap: Float) {
            ensurePage()
            if (y > MARGIN + 0.5f) {
                y = (y + gap).coerceAtMost(bottom)
            }
        }

        fun addParagraph(text: String, paint: TextPaint, paragraphGap: Float) {
            ensurePage()
            val layout = StaticLayout.Builder.obtain(
                text,
                0,
                text.length,
                paint,
                CONTENT_WIDTH.toInt(),
            )
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1f)
                .setIncludePad(false)
                .build()
            val lineCount = layout.lineCount
            var line = 0
            while (line < lineCount) {
                ensurePage()
                val available = bottom - y
                var endLine = line
                while (endLine < lineCount) {
                    val blockHeight =
                        layout.getLineBottom(endLine) - layout.getLineTop(line)
                    if (blockHeight <= available + 0.5f) endLine++ else break
                }
                if (endLine == line) {
                    if (y <= MARGIN + 0.5f) {
                        endLine = line + 1
                    } else {
                        startPage()
                        continue
                    }
                }
                val top = layout.getLineTop(line)
                val blockBottom = layout.getLineBottom(endLine - 1)
                val blockHeight = blockBottom - top
                val target = requireNotNull(canvas)
                target.save()
                target.clipRect(MARGIN, y, MARGIN + CONTENT_WIDTH, y + blockHeight)
                target.translate(MARGIN, y - top)
                layout.draw(target)
                target.restore()
                y += blockHeight
                line = endLine
                if (line < lineCount) startPage()
            }
            y = (y + paragraphGap).coerceAtMost(bottom)
        }

        fun finish(): ByteArray {
            if (page == null && pageNumber == 0) startPage()
            finishCurrentPage()
            val out = ByteArrayOutputStream()
            try {
                document.writeTo(out)
            } finally {
                document.close()
            }
            return out.toByteArray()
        }

        fun abort() {
            runCatching { finishCurrentPage() }
            runCatching { document.close() }
        }

        private fun startPage() {
            finishCurrentPage()
            pageNumber += 1
            val next = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create(),
            )
            page = next
            canvas = next.canvas
            next.canvas.drawColor(Color.WHITE)
            y = MARGIN
        }

        private fun finishCurrentPage() {
            page?.let { current -> document.finishPage(current) }
            page = null
            canvas = null
        }
    }
}
