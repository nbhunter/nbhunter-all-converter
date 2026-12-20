package com.nbhunter.allconverter

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Matrix
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Xml
import androidx.exifinterface.media.ExifInterface
import android.graphics.pdf.PdfRenderer
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Offline conversion routines. Inputs and outputs are streams granted by Android's document picker. */
object ConversionEngine {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MAX_IMAGE_DIMENSION = 2400
    private const val MAX_IMAGE_COUNT = 100
    private const val MAX_DOCUMENT_CHARACTERS = 2_000_000

    fun imagesToPdf(
        resolver: ContentResolver,
        inputs: List<Uri>,
        output: Uri,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
    ) {
        require(inputs.isNotEmpty()) { "Choose at least one image." }
        require(inputs.size <= MAX_IMAGE_COUNT) { "Choose up to $MAX_IMAGE_COUNT images per PDF." }
        val document = PdfDocument()
        try {
            inputs.forEachIndexed { index, uri ->
                val bitmap = decodeBitmap(resolver, uri)
                try {
                    val landscape = bitmap.width > bitmap.height
                    val pageWidth = if (landscape) PAGE_HEIGHT else PAGE_WIDTH
                    val pageHeight = if (landscape) PAGE_WIDTH else PAGE_HEIGHT
                    val page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create())
                    page.canvas.drawColor(Color.WHITE)
                    val margin = 28f
                    val scale = minOf((pageWidth - margin * 2) / bitmap.width, (pageHeight - margin * 2) / bitmap.height)
                    val width = bitmap.width * scale
                    val height = bitmap.height * scale
                    val left = (pageWidth - width) / 2f
                    val top = (pageHeight - height) / 2f
                    page.canvas.drawBitmap(bitmap, null, RectF(left, top, left + width, top + height), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    document.finishPage(page)
                    onProgress(index + 1, inputs.size)
                } finally {
                    bitmap.recycle()
                }
            }
            resolver.openOutputStream(output, "w").use { stream ->
                requireNotNull(stream) { "Could not open the destination file." }
                document.writeTo(stream)
            }
        } finally {
            document.close()
        }
    }

    fun imageToFormat(resolver: ContentResolver, input: Uri, output: Uri, format: ImageFormat) {
        val bitmap = decodeBitmap(resolver, input)
        try {
            resolver.openOutputStream(output, "w").use { stream ->
                requireNotNull(stream) { "Could not open the destination file." }
                if (format == ImageFormat.JPEG && bitmap.hasAlpha()) {
                    val flattened = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                    try {
                        Canvas(flattened).apply {
                            drawColor(Color.WHITE)
                            drawBitmap(bitmap, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                        }
                        check(flattened.compress(format.compressFormat, 92, stream)) {
                            "This image format could not be encoded on this device."
                        }
                    } finally {
                        flattened.recycle()
                    }
                } else {
                    check(bitmap.compress(format.compressFormat, 92, stream)) {
                        "This image format could not be encoded on this device."
                    }
                }
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun documentToPdf(resolver: ContentResolver, input: Uri, output: Uri, docx: Boolean) {
        val text = if (docx) extractDocxText(resolver, input) else {
            resolver.openInputStream(input).use { stream ->
                requireNotNull(stream) { "Could not read the selected file." }
                readLimitedText(stream)
            }
        }
        require(text.isNotBlank()) { "No readable text was found in this file." }
        writeTextPdf(resolver, output, text)
    }

    /** Converts the text layer of a DOCX. This intentionally does not claim to preserve Word layout. */
    private fun extractDocxText(resolver: ContentResolver, input: Uri): String {
        val stream = resolver.openInputStream(input)
        requireNotNull(stream) { "Could not read the selected document." }
        stream.use { raw ->
            ZipInputStream(raw).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val parser = Xml.newPullParser()
                        parser.setInput(zip, "UTF-8")
                        val result = StringBuilder()
                        var event = parser.eventType
                        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                            if (event == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "t") {
                                appendDocumentText(result, parser.nextText())
                            } else if (event == org.xmlpull.v1.XmlPullParser.END_TAG && parser.name == "p") {
                                appendDocumentText(result, "\n")
                            }
                            event = parser.next()
                        }
                        return result.toString()
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        throw IllegalArgumentException("This does not look like a valid DOCX file.")
    }

    private fun readLimitedText(input: InputStream): String {
        val text = StringBuilder()
        val buffer = CharArray(8_192)
        input.reader(Charsets.UTF_8).buffered().use { reader ->
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                require(text.length + count <= MAX_DOCUMENT_CHARACTERS) {
                    "This converter accepts up to $MAX_DOCUMENT_CHARACTERS text characters per document."
                }
                text.append(buffer, 0, count)
            }
        }
        return text.toString()
    }

    private fun appendDocumentText(target: StringBuilder, value: String) {
        require(target.length + value.length <= MAX_DOCUMENT_CHARACTERS) {
            "This converter accepts up to $MAX_DOCUMENT_CHARACTERS text characters per document."
        }
        target.append(value)
    }

    private fun writeTextPdf(resolver: ContentResolver, output: Uri, text: String) {
        val pdf = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(35, 39, 51)
            textSize = 11f
        }
        val margin = 48f
        val lineHeight = 16f
        val maxWidth = PAGE_WIDTH - margin * 2
        val lines = ArrayList<String>()
        text.replace("\r\n", "\n").replace('\r', '\n').split('\n').forEach { paragraph ->
            if (paragraph.isEmpty()) {
                lines.add("")
            } else {
                var line = StringBuilder()
                paragraph.split(Regex("\\s+")).forEach { word ->
                    val candidate = if (line.isEmpty()) word else "${line} $word"
                    if (paint.measureText(candidate) <= maxWidth) {
                        line = StringBuilder(candidate)
                    } else {
                        if (line.isNotEmpty()) lines.add(line.toString())
                        // Split unusually long words so even URLs and unbroken text fit the page.
                        var remainder = word
                        while (paint.measureText(remainder) > maxWidth) {
                            var cut = remainder.length
                            while (cut > 1 && paint.measureText(remainder.substring(0, cut)) > maxWidth) cut--
                            lines.add(remainder.substring(0, cut))
                            remainder = remainder.substring(cut)
                        }
                        line = StringBuilder(remainder)
                    }
                }
                if (line.isNotEmpty()) lines.add(line.toString())
            }
        }

        try {
            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var y = margin + paint.textSize
            lines.forEach { line ->
                if (y > PAGE_HEIGHT - margin) {
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    y = margin + paint.textSize
                }
                if (line.isNotEmpty()) page.canvas.drawText(line, margin, y, paint)
                y += lineHeight
            }
            pdf.finishPage(page)
            resolver.openOutputStream(output, "w").use { stream ->
                requireNotNull(stream) { "Could not open the destination file." }
                pdf.writeTo(stream)
            }
        } finally {
            pdf.close()
        }
    }

    fun pdfPagesToPngZip(
        resolver: ContentResolver,
        input: Uri,
        output: Uri,
        cacheDir: File,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
    ) {
        val temp = File.createTempFile("all-converter-", ".pdf", cacheDir)
        try {
            resolver.openInputStream(input).use { source ->
                requireNotNull(source) { "Could not read the selected PDF." }
                FileOutputStream(temp).use { destination -> source.copyTo(destination) }
            }
            val descriptor = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                PdfRenderer(descriptor).use { renderer ->
                    require(renderer.pageCount in 1..500) { "This PDF must contain between 1 and 500 pages." }
                    val totalPages = renderer.pageCount
                    resolver.openOutputStream(output, "w").use { rawOutput ->
                        requireNotNull(rawOutput) { "Could not open the destination file." }
                        ZipOutputStream(rawOutput).use { zip ->
                            for (index in 0 until totalPages) {
                                renderer.openPage(index).use { page ->
                                    val scale = minOf(1f, MAX_IMAGE_DIMENSION.toFloat() / maxOf(page.width, page.height))
                                    val width = maxOf(1, (page.width * scale).toInt())
                                    val height = maxOf(1, (page.height * scale).toInt())
                                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                    try {
                                        Canvas(bitmap).drawColor(Color.WHITE)
                                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        zip.putNextEntry(ZipEntry(String.format(Locale.US, "page-%03d.png", index + 1)))
                                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, zip)) { "Could not encode PDF page ${index + 1}." }
                                        zip.closeEntry()
                                        onProgress(index + 1, totalPages)
                                    } finally {
                                        bitmap.recycle()
                                    }
                                }
                            }
                        }
                    }
                }
            } finally {
                runCatching { descriptor.close() }
            }
        } finally {
            temp.delete()
        }
    }

    private fun decodeBitmap(resolver: ContentResolver, uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Could not read the selected image." }
            BitmapFactory.decodeStream(input, null, bounds)
        }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The selected file is not a supported image." }
        var sample = 1
        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_IMAGE_DIMENSION) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Could not read the selected image." }
            BitmapFactory.decodeStream(input, null, options)
        } ?: throw IllegalArgumentException("The selected image could not be decoded.")

        val orientation = runCatching {
            resolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Could not read image metadata." }
                ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val transform = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> transform.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> transform.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> transform.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> transform.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> transform.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { transform.postRotate(90f); transform.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { transform.postRotate(270f); transform.postScale(-1f, 1f) }
        }
        if (transform.isIdentity) return decoded
        return try {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, transform, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } catch (error: Exception) {
            decoded.recycle()
            throw IllegalArgumentException("The image orientation could not be corrected.", error)
        }
    }

    @Suppress("DEPRECATION") // The legacy WEBP encoder is required on API 26–29.
    enum class ImageFormat(val label: String, val mimeType: String, val extension: String, val compressFormat: Bitmap.CompressFormat) {
        JPEG("JPEG", "image/jpeg", "jpg", Bitmap.CompressFormat.JPEG),
        PNG("PNG", "image/png", "png", Bitmap.CompressFormat.PNG),
        WEBP("WebP", "image/webp", "webp", Bitmap.CompressFormat.WEBP)
    }
}
