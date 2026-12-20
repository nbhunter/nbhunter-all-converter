package com.nbhunter.allconverter

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.zip.ZipInputStream

private data class PreviewContent(
    val names: List<String> = emptyList(),
    val sizeLabel: String = "",
    val description: String = "",
    val text: String? = null,
    val bitmap: Bitmap? = null,
    val pageCount: Int? = null,
    val zipEntries: List<String> = emptyList(),
    val error: String? = null,
)

@Composable
internal fun InputPreviewScreen(
    mode: ConversionMode,
    uriStrings: List<String>,
    busy: Boolean,
    onCancel: () -> Unit,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    var preview by remember(uriStrings, mode) { mutableStateOf<PreviewContent?>(null) }
    LaunchedEffect(uriStrings, mode) {
        preview = withContext(Dispatchers.IO) {
            loadPreview(context.contentResolver, uriStrings.map(Uri::parse), mode.inputMimeType, mode)
        }
    }
    preview?.bitmap?.let { bitmap ->
        DisposableEffect(bitmap) { onDispose { if (!bitmap.isRecycled) bitmap.recycle() } }
    }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header(title = "Preview files", subtitle = "Check your selection before converting", onBack = onCancel)
        Text(mode.title, style = MaterialTheme.typography.headlineSmall)
        preview?.let { content ->
            FileSummary(content)
            if (content.bitmap != null) {
                Image(
                    bitmap = content.bitmap.asImageBitmap(), contentDescription = "Selected file preview",
                    modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(26.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Fit,
                )
            } else if (content.text != null) {
                Surface(
                    modifier = Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .72f),
                ) {
                    LazyColumn(Modifier.padding(18.dp)) {
                        item { Text(content.text, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .72f),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(38.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(content.description, style = MaterialTheme.typography.bodyMedium)
                        content.zipEntries.take(8).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            content.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        } ?: Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCancel, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(onClick = onContinue, enabled = !busy && preview?.error == null, modifier = Modifier.weight(1f)) { Text("Choose output") }
        }
    }
}

@Composable
internal fun OutputPreviewScreen(
    uriString: String,
    mimeType: String,
    onDone: () -> Unit,
    onShare: () -> Unit,
) {
    val context = LocalContext.current
    var preview by remember(uriString) { mutableStateOf<PreviewContent?>(null) }
    LaunchedEffect(uriString, mimeType) {
        preview = withContext(Dispatchers.IO) {
            loadPreview(context.contentResolver, listOf(Uri.parse(uriString)), mimeType, null)
        }
    }
    preview?.bitmap?.let { bitmap ->
        DisposableEffect(bitmap) { onDispose { if (!bitmap.isRecycled) bitmap.recycle() } }
    }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header(title = "File ready", subtitle = "Your conversion is complete", onBack = onDone)
        preview?.let { content ->
            FileSummary(content)
            if (content.bitmap != null) {
                Image(
                    bitmap = content.bitmap.asImageBitmap(), contentDescription = "Converted output preview",
                    modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(26.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Surface(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .72f)) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            if (mimeType == "application/zip") Icons.Outlined.FolderZip else Icons.Outlined.PictureAsPdf,
                            contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(content.description, style = MaterialTheme.typography.titleMedium)
                        content.zipEntries.take(18).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            content.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        } ?: Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) { Text("Share") }
            Button(onClick = onDone, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp)); Text("Done")
            }
        }
    }
}

@Composable
private fun Header(title: String, subtitle: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = onBack, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FileSummary(content: PreviewContent) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .78f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content.names.forEach { name ->
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                listOf(content.sizeLabel, content.description, content.pageCount?.let { "$it pages" }).filterNotNull().filter(String::isNotBlank).joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun loadPreview(resolver: ContentResolver, uris: List<Uri>, mimeType: String, mode: ConversionMode?): PreviewContent {
    return runCatching {
        val names = uris.map { uri ->
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file"
        }
        val bytes = uris.sumOf { uri ->
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0).coerceAtLeast(0) else 0L
            } ?: 0L
        }
        val size = when {
            bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
            bytes >= 1_000 -> "%.0f KB".format(bytes / 1_000.0)
            else -> "$bytes bytes"
        }
        val firstUri = uris.firstOrNull()
        var bitmap: Bitmap? = null
        var text: String? = null
        var pageCount: Int? = null
        var zipEntries = emptyList<String>()
        var description = when {
            uris.size > 1 -> "${uris.size} images selected. Each photo will become its own PDF page."
            mimeType == "application/pdf" -> "PDF document preview"
            mimeType == "application/zip" -> "Compressed image archive"
            mimeType.startsWith("image/") -> "Image preview"
            else -> "Document preview"
        }
        if (firstUri != null && (mimeType.startsWith("image/") || (mode == null && mimeType.startsWith("image/")))) {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(firstUri).use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (maxOf(opts.outWidth / sample, opts.outHeight / sample) > 1500) sample *= 2
            val decode = BitmapFactory.Options().apply { inSampleSize = sample }
            bitmap = resolver.openInputStream(firstUri).use { BitmapFactory.decodeStream(it, null, decode) }
            description = "${opts.outWidth} × ${opts.outHeight} px"
        } else if (firstUri != null && mimeType == "application/pdf") {
            resolver.openFileDescriptor(firstUri, "r")?.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    pageCount = renderer.pageCount
                    if (renderer.pageCount > 0) renderer.openPage(0).use { page ->
                        val scale = minOf(1100f / page.width, 1400f / page.height)
                        bitmap = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1), (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        Canvas(bitmap!!).drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
            description = "First page preview"
        } else if (firstUri != null && mode == ConversionMode.DOCX_TO_PDF) {
            text = ConversionEngine.documentPreview(resolver, firstUri, docx = true)
            description = "Text preview · document formatting and layout will be carried into the PDF where supported."
        } else if (firstUri != null && mode == ConversionMode.TEXT_TO_PDF) {
            text = ConversionEngine.documentPreview(resolver, firstUri, docx = false)
            description = "Text preview · ${mode.inputMimeType.substringBefore('/').uppercase()}"
        } else if (firstUri != null && mimeType == "application/zip") {
            zipEntries = resolver.openInputStream(firstUri).use { stream ->
                requireNotNull(stream).buffered().let { buffered ->
                    val names = mutableListOf<String>()
                    java.util.zip.ZipInputStream(buffered).use { zip ->
                        while (names.size < 50) {
                            val entry = zip.nextEntry ?: break
                            if (!entry.isDirectory) names.add(entry.name)
                            zip.closeEntry()
                        }
                    }
                    names
                }
            }
        }
        PreviewContent(names, size, description, text, bitmap, pageCount, zipEntries)
    }.getOrElse { error -> PreviewContent(names = uris.map { it.lastPathSegment ?: "Selected file" }, description = "Could not create preview", error = error.message ?: "File preview failed.") }
}
