package com.nbhunter.allconverter

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream

/** A small offline OOXML layout renderer. It preserves common paragraph/run formatting, tables and pictures. */
internal object DocxLayoutPdf {
    private const val MAX_ARCHIVE_BYTES = 48 * 1024 * 1024
    private const val MAX_ENTRY_BYTES = 16 * 1024 * 1024
    private const val DEFAULT_WIDTH = 595
    private const val DEFAULT_HEIGHT = 842

    private data class RunStyle(
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val size: Float = 11f,
        val color: Int = Color.rgb(35, 39, 51),
    )
    private data class Run(val text: String, val style: RunStyle)
    private data class Paragraph(
        val runs: List<Run>,
        val align: String = "left",
        val before: Float = 0f,
        val after: Float = 5f,
        val indent: Float = 0f,
        val firstIndent: Float = 0f,
        val lineSpacing: Float = 1.15f,
        val pageBreak: Boolean = false,
        val listItem: Boolean = false,
    )
    private sealed interface Block {
        data class Text(val paragraph: Paragraph) : Block
        data class Table(val rows: List<List<Paragraph>>) : Block
        data class Picture(val bytes: ByteArray) : Block
    }
    private data class Doc(val blocks: List<Block>, val width: Int, val height: Int, val margins: FloatArray)
    private class ParagraphBuilder {
        val runs = mutableListOf<Run>()
        val pictures = mutableListOf<ByteArray>()
        var align = "left"
        var before = 0f
        var after = 5f
        var indent = 0f
        var firstIndent = 0f
        var lineSpacing = 1.15f
        var pageBreak = false
        var listItem = false
        var paragraphStyle = RunStyle()
        fun add(text: String, style: RunStyle?) {
            if (text.isEmpty()) return
            val resolvedStyle = style ?: paragraphStyle
            val last = runs.lastOrNull()
            if (last != null && last.style == resolvedStyle) runs[runs.lastIndex] = last.copy(text = last.text + text)
            else runs += Run(text, resolvedStyle)
        }
        fun build() = Paragraph(runs.toList(), align, before, after, indent, firstIndent, lineSpacing, pageBreak, listItem)
    }
    private class RunBuilder(base: RunStyle = RunStyle()) {
        var bold = base.bold
        var italic = base.italic
        var underline = base.underline
        var size = base.size
        var color = base.color
        fun style() = RunStyle(bold, italic, underline, size.coerceIn(5f, 72f), color)
    }

    fun render(resolver: ContentResolver, source: Uri, destination: Uri) {
        val files = readArchive(resolver, source)
        val xml = files["word/document.xml"] ?: error("This is not a valid Word document (document.xml is missing).")
        val relationships = files["word/_rels/document.xml.rels"]?.let(::readRelationships).orEmpty()
        val document = parseDocument(xml, relationships, files)
        require(document.blocks.isNotEmpty()) { "This Word document has no printable content." }
        val pdf = PdfDocument()
        val layout = PageLayout(pdf, document.width, document.height, document.margins)
        try {
            document.blocks.forEach { block ->
                when (block) {
                    is Block.Text -> layout.drawParagraph(block.paragraph)
                    is Block.Table -> layout.drawTable(block.rows)
                    is Block.Picture -> layout.drawPicture(block.bytes)
                }
            }
            layout.finish()
            resolver.openOutputStream(destination, "w").use { output ->
                requireNotNull(output) { "Could not open the destination PDF." }
                pdf.writeTo(output)
            }
        } finally {
            pdf.close()
        }
    }

    fun textPreview(resolver: ContentResolver, source: Uri, maxChars: Int = 1200): String {
        val xml = readArchive(resolver, source)["word/document.xml"] ?: return "Word document preview is unavailable."
        val parser = Xml.newPullParser().apply { setInput(ByteArrayInputStream(xml), "UTF-8") }
        val text = StringBuilder()
        while (parser.next() != XmlPullParser.END_DOCUMENT && text.length < maxChars) {
            if (parser.eventType == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "t" -> text.append(parser.nextText())
                    "p" -> if (text.isNotEmpty()) text.append('\n')
                }
            }
        }
        return text.toString().trim().take(maxChars).ifBlank { "No text content was found. Tables and pictures will be included in the PDF where supported." }
    }

    private fun readArchive(resolver: ContentResolver, uri: Uri): Map<String, ByteArray> {
        val files = LinkedHashMap<String, ByteArray>()
        var total = 0
        resolver.openInputStream(uri).use { raw ->
            requireNotNull(raw) { "Could not read the selected Word document." }
            ZipInputStream(raw).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name
                    require(!name.startsWith("/") && !name.split('/').contains("..")) { "The Word archive contains an invalid path." }
                    if (!entry.isDirectory && (name == "word/document.xml" || name == "word/_rels/document.xml.rels" || name.startsWith("word/media/"))) {
                        val buffer = ByteArrayOutputStream()
                        val chunk = ByteArray(8192)
                        var entryBytes = 0
                        while (true) {
                            val count = zip.read(chunk)
                            if (count < 0) break
                            entryBytes += count
                            total += count
                            require(entryBytes <= MAX_ENTRY_BYTES && total <= MAX_ARCHIVE_BYTES) {
                                "This Word document is too large to process safely (48 MB limit)."
                            }
                            buffer.write(chunk, 0, count)
                        }
                        files[name] = buffer.toByteArray()
                    }
                    zip.closeEntry()
                }
            }
        }
        return files
    }

    private fun readRelationships(xml: ByteArray): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val parser = Xml.newPullParser().apply { setInput(ByteArrayInputStream(xml), "UTF-8") }
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG || parser.name != "Relationship") continue
            val id = parser.getAttributeValue(null, "Id") ?: continue
            val target = parser.getAttributeValue(null, "Target") ?: continue
            if (parser.getAttributeValue(null, "TargetMode") == "External") continue
            val normalized = when {
                target.startsWith("/") -> target.removePrefix("/")
                target.startsWith("word/") -> target
                else -> "word/$target"
            }
            result[id] = normalized
        }
        return result
    }

    private fun parseDocument(xml: ByteArray, rels: Map<String, String>, files: Map<String, ByteArray>): Doc {
        val parser = Xml.newPullParser().apply { setInput(ByteArrayInputStream(xml), "UTF-8") }
        val blocks = mutableListOf<Block>()
        var paragraph: ParagraphBuilder? = null
        var run: RunBuilder? = null
        var table: MutableList<List<Paragraph>>? = null
        val tablePictures = mutableListOf<ByteArray>()
        var row: MutableList<Paragraph>? = null
        var cell: MutableList<Paragraph>? = null
        var pageWidth = DEFAULT_WIDTH
        var pageHeight = DEFAULT_HEIGHT
        var margins = floatArrayOf(48f, 48f, 48f, 48f)
        var inParagraphProperties = false
        var inRunProperties = false
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name ?: continue
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (tag) {
                    "tbl" -> table = mutableListOf()
                    "tr" -> row = mutableListOf()
                    "tc" -> cell = mutableListOf()
                    "p" -> paragraph = ParagraphBuilder()
                    "r" -> run = RunBuilder(paragraph?.paragraphStyle ?: RunStyle())
                    "pStyle" -> if (inParagraphProperties) {
                        val styleName = parser.value("val").orEmpty()
                        paragraph?.paragraphStyle = when {
                            styleName.contains("title", true) -> RunStyle(bold = true, size = 25f, color = Color.rgb(30, 55, 72))
                            styleName.contains("heading1", true) -> RunStyle(bold = true, size = 20f, color = Color.rgb(31, 75, 92))
                            styleName.contains("heading2", true) -> RunStyle(bold = true, size = 16f, color = Color.rgb(31, 91, 101))
                            styleName.contains("heading3", true) -> RunStyle(bold = true, size = 13f)
                            styleName.contains("subtitle", true) -> RunStyle(italic = true, size = 14f, color = Color.rgb(89, 108, 120))
                            else -> RunStyle()
                        }
                    }
                    "pPr" -> inParagraphProperties = true
                    "rPr" -> inRunProperties = true
                    "jc" -> if (inParagraphProperties) paragraph?.align = parser.value("val") ?: "left"
                    "ind" -> if (inParagraphProperties) {
                        paragraph?.indent = parser.value("left")?.toFloatOrNull()?.div(20f) ?: 0f
                        paragraph?.firstIndent = parser.value("firstLine")?.toFloatOrNull()?.div(20f)
                            ?: parser.value("hanging")?.toFloatOrNull()?.div(-20f) ?: 0f
                    }
                    "spacing" -> if (inParagraphProperties) {
                        paragraph?.before = parser.value("before")?.toFloatOrNull()?.div(20f) ?: 0f
                        paragraph?.after = parser.value("after")?.toFloatOrNull()?.div(20f) ?: 5f
                        paragraph?.lineSpacing = parser.value("line")?.toFloatOrNull()?.let { (it / 240f).coerceIn(0.8f, 3f) } ?: 1.15f
                    }
                    "pageBreakBefore" -> if (inParagraphProperties) paragraph?.pageBreak = true
                    "numPr" -> if (inParagraphProperties) paragraph?.listItem = true
                    "b" -> if (inRunProperties) run?.bold = parser.value("val") != "0"
                    "i" -> if (inRunProperties) run?.italic = parser.value("val") != "0"
                    "u" -> if (inRunProperties) run?.underline = parser.value("val") != "none"
                    "sz" -> if (inRunProperties) run?.size = (parser.value("val")?.toFloatOrNull() ?: 22f) / 2f
                    "color" -> if (inRunProperties) run?.color = parseColor(parser.value("val"))
                    "t" -> paragraph?.add(parser.nextText(), run?.style() ?: RunStyle())
                    "tab" -> paragraph?.add("    ", run?.style() ?: RunStyle())
                    "br", "cr" -> paragraph?.add("\n", run?.style() ?: RunStyle())
                    "blip" -> {
                        val id = (0 until parser.attributeCount).firstNotNullOfOrNull { index ->
                            if (parser.getAttributeName(index).endsWith("embed")) parser.getAttributeValue(index) else null
                        }
                        val path = id?.let(rels::get)
                        path?.let(files::get)?.let { bytes ->
                            if (paragraph != null) paragraph?.pictures?.add(bytes) else blocks += Block.Picture(bytes)
                        }
                    }
                    "pgSz" -> {
                        val w = parser.value("w")?.toFloatOrNull()?.div(20f)
                        val h = parser.value("h")?.toFloatOrNull()?.div(20f)
                        if (w != null && h != null && w in 200f..2000f && h in 200f..2000f) {
                            pageWidth = w.toInt(); pageHeight = h.toInt()
                        }
                    }
                    "pgMar" -> {
                        margins = floatArrayOf(
                            parser.value("left")?.toFloatOrNull()?.div(20f) ?: 48f,
                            parser.value("top")?.toFloatOrNull()?.div(20f) ?: 48f,
                            parser.value("right")?.toFloatOrNull()?.div(20f) ?: 48f,
                            parser.value("bottom")?.toFloatOrNull()?.div(20f) ?: 48f,
                        ).map { it.coerceIn(18f, 144f) }.toFloatArray()
                    }
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "pPr" -> inParagraphProperties = false
                    "rPr" -> inRunProperties = false
                    "r" -> run = null
                    "p" -> paragraph?.let { builder ->
                        val built = builder.build()
                        when {
                            cell != null -> cell?.add(built)
                            table != null && row != null -> row?.add(built)
                            else -> blocks += Block.Text(built)
                        }
                        if (table == null) builder.pictures.forEach { blocks += Block.Picture(it) }
                        else tablePictures.addAll(builder.pictures)
                    }.also { paragraph = null }
                    "tc" -> {
                        val cellText = cell.orEmpty()
                        row?.add(Paragraph(listOf(Run(cellText.joinToString(" · ") { p -> p.runs.joinToString("") { it.text } }, RunStyle())), after = 0f))
                        cell = null
                    }
                    "tr" -> { row?.let { table?.add(it.toList()) }; row = null }
                    "tbl" -> {
                        table?.let { blocks += Block.Table(it.toList()) }
                        table = null
                        tablePictures.forEach { blocks += Block.Picture(it) }
                        tablePictures.clear()
                    }
                }
            }
        }
        return Doc(blocks, pageWidth, pageHeight, margins)
    }

    private fun XmlPullParser.value(name: String): String? = (0 until attributeCount).firstNotNullOfOrNull { index ->
        if (getAttributeName(index).substringAfter(':') == name) getAttributeValue(index) else null
    }

    private fun parseColor(raw: String?): Int {
        if (raw.isNullOrBlank() || raw.equals("auto", true)) return Color.rgb(35, 39, 51)
        return runCatching { Color.parseColor(if (raw.startsWith("#")) raw else "#$raw") }.getOrDefault(Color.rgb(35, 39, 51))
    }

    private data class Piece(val text: String, val style: RunStyle)
    private class PageLayout(private val pdf: PdfDocument, private val width: Int, private val height: Int, private val margins: FloatArray) {
        private val left = margins[0]
        private val top = margins[1]
        private val right = width - margins[2]
        private val bottom = height - margins[3]
        private var pageNumber = 0
        private var page: PdfDocument.Page? = null
        private var y = top

        private fun ensurePage() {
            if (page != null) return
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(width, height, pageNumber).create())
            y = top
        }
        private fun newPage() {
            page?.let(pdf::finishPage)
            page = null
            ensurePage()
        }
        fun drawParagraph(paragraph: Paragraph) {
            if (paragraph.pageBreak && page != null) newPage()
            ensurePage()
            y += paragraph.before
            val pieces = buildPieces(paragraph)
            val lines = wrap(pieces, right - left - paragraph.indent - paragraph.firstIndent)
            val maxSize = pieces.maxOfOrNull { it.style.size } ?: 11f
            val lineHeight = maxSize * paragraph.lineSpacing
            lines.forEachIndexed { index, line ->
                if (y + lineHeight > bottom) newPage()
                val indent = paragraph.indent + if (index == 0) paragraph.firstIndent else 0f
                val textWidth = line.sumOf { measure(it).toDouble() }.toFloat()
                val x = when (paragraph.align.lowercase(Locale.US)) {
                    "center" -> left + (right - left - textWidth) / 2f
                    "right" -> right - textWidth - indent
                    else -> left + indent
                }
                var cursor = x
                line.forEach { piece ->
                    val paint = paint(piece.style)
                    page!!.canvas.drawText(piece.text, cursor, y + paint.textSize, paint)
                    if (piece.style.underline) page!!.canvas.drawLine(cursor, y + paint.textSize + 1.5f, cursor + paint.measureText(piece.text), y + paint.textSize + 1.5f, paint)
                    cursor += paint.measureText(piece.text)
                }
                y += lineHeight
            }
            y += paragraph.after
        }
        fun drawTable(rows: List<List<Paragraph>>) {
            ensurePage()
            val tableWidth = right - left
            val columns = (rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
            val colWidth = tableWidth / columns
            rows.forEachIndexed { rowIndex, cells ->
                val cellContent = cells.map { cell -> wrap(buildPieces(cell), colWidth - 12f) }
                val lineCount = cellContent.maxOfOrNull { it.size } ?: 1
                val rowHeight = maxOf(24f, lineCount * 14f + 12f)
                if (y + rowHeight > bottom) newPage()
                val canvas = page!!.canvas
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF879492.toInt(); style = Paint.Style.STROKE; strokeWidth = .6f }
                for (column in 0 until columns) {
                    val x = left + column * colWidth
                    canvas.drawRect(RectF(x, y, x + colWidth, y + rowHeight), border)
                    cellContent.getOrNull(column).orEmpty().forEachIndexed { lineIndex, line ->
                        var cursor = x + 6f
                        line.forEach { piece ->
                            val textPaint = paint(piece.style)
                            textPaint.textSize = minOf(10f, textPaint.textSize)
                            canvas.drawText(piece.text, cursor, y + 8f + (lineIndex + 1) * 13f, textPaint)
                            cursor += textPaint.measureText(piece.text)
                        }
                    }
                }
                y += rowHeight
            }
            y += 8f
        }
        fun drawPicture(bytes: ByteArray) {
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return
            try {
                val maxWidth = right - left
                val ratio = minOf(maxWidth / bitmap.width, 300f / bitmap.height, 1f)
                val targetWidth = bitmap.width * ratio
                val targetHeight = bitmap.height * ratio
                if (y + targetHeight > bottom) newPage()
                page!!.canvas.drawBitmap(bitmap, null, RectF(left, y, left + targetWidth, y + targetHeight), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                y += targetHeight + 10f
            } finally {
                bitmap.recycle()
            }
        }
        fun finish() { page?.let(pdf::finishPage); page = null }

        private fun buildPieces(paragraph: Paragraph): List<Piece> {
            val pieces = mutableListOf<Piece>()
            if (paragraph.listItem) pieces += Piece("• ", RunStyle(bold = true, size = 11f))
            paragraph.runs.forEach { run ->
                val tokens = run.text.split(Regex("(?<=\\s)|(?=\\s)"))
                tokens.forEach { token ->
                    if (token == "\n") pieces += Piece("\n", run.style)
                    else if (token.isNotEmpty()) pieces += Piece(token, run.style)
                }
            }
            return pieces
        }
        private fun wrap(pieces: List<Piece>, availableWidth: Float): List<List<Piece>> {
            val result = mutableListOf<MutableList<Piece>>()
            var line = mutableListOf<Piece>()
            var lineWidth = 0f
            fun finishLine() { result += line; line = mutableListOf(); lineWidth = 0f }
            pieces.forEach { original ->
                if (original.text == "\n") { finishLine(); return@forEach }
                var piece = original
                if (piece.text.isNotBlank() && line.isEmpty()) piece = piece.copy(text = piece.text.trimStart())
                if (piece.text.isEmpty()) return@forEach
                val width = measure(piece)
                if (line.isNotEmpty() && lineWidth + width > availableWidth) {
                    finishLine()
                    piece = piece.copy(text = piece.text.trimStart())
                }
                if (piece.text.isNotEmpty()) { line += piece; lineWidth += measure(piece) }
            }
            if (line.isNotEmpty() || result.isEmpty()) result += line
            return result
        }
        private fun measure(piece: Piece): Float = paint(piece.style).measureText(piece.text)
        private fun paint(style: RunStyle) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.color
            textSize = style.size
            val faceStyle = when {
                style.bold && style.italic -> android.graphics.Typeface.BOLD_ITALIC
                style.bold -> android.graphics.Typeface.BOLD
                style.italic -> android.graphics.Typeface.ITALIC
                else -> android.graphics.Typeface.NORMAL
            }
            typeface = android.graphics.Typeface.create("sans-serif", faceStyle)
        }
    }
}
