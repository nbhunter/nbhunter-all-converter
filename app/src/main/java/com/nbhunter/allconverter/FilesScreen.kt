package com.nbhunter.allconverter

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class BrowserEntry(val uri: String, val name: String, val isDirectory: Boolean, val size: Long, val mime: String?)

@Composable
internal fun FilesScreen(
    rootUri: String?,
    mode: ConversionMode?,
    onModeSelected: (ConversionMode) -> Unit,
    onChooseFolder: () -> Unit,
    onChangeFolder: () -> Unit,
    onFilesSelected: (List<Uri>) -> Unit,
) {
    val context = LocalContext.current
    var pathStack by rememberSaveable(rootUri) { mutableStateOf(rootUri?.let { arrayListOf(it) } ?: arrayListOf()) }
    var entries by remember { mutableStateOf<List<BrowserEntry>>(emptyList()) }
    var query by rememberSaveable { mutableStateOf("") }
    val selected = remember(rootUri, mode) { mutableStateListOf<String>() }
    var loadError by remember { mutableStateOf<String?>(null) }
    val folderUri = pathStack.lastOrNull()

    LaunchedEffect(rootUri, folderUri) {
        entries = emptyList()
        loadError = null
        if (rootUri != null && folderUri != null) {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val folder = DocumentFile.fromTreeUri(context, Uri.parse(folderUri))
                        ?: error("This folder permission is no longer available. Choose it again.")
                    require(folder.exists() && folder.isDirectory) { "This folder is unavailable. Choose a new folder." }
                    folder.listFiles().map { file ->
                        BrowserEntry(file.uri.toString(), file.name ?: "Unnamed file", file.isDirectory, file.length(), file.type)
                    }.sortedWith(compareByDescending<BrowserEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
                }
            }
            result.onSuccess { entries = it }.onFailure { loadError = it.message ?: "Could not read this folder." }
        }
    }

    val visibleEntries = remember(entries, query, mode) {
        entries.filter { entry ->
            val nameMatches = query.isBlank() || entry.name.contains(query, ignoreCase = true)
            val typeMatches = entry.isDirectory || mode == null || isCompatible(entry, mode)
            nameMatches && typeMatches
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (pathStack.size > 1) pathStack = ArrayList(pathStack.dropLast(1)) else onChangeFolder() }) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text(if (mode == null) "Browse files" else "Choose ${mode.title.lowercase()} files", style = MaterialTheme.typography.titleLarge)
                Text(entries.firstOrNull()?.let { folderName(folderUri, it) } ?: "On-device folder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onChangeFolder) { Icon(Icons.Outlined.FolderOpen, contentDescription = "Change folder") }
        }

        if (mode == null) {
            Text("Pick a tool, then select files here. Your chosen folder stays available on this device.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(ConversionMode.entries.toList(), key = { it.name }) { option ->
                    Surface(
                        onClick = { onModeSelected(option) }, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .76f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f)),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(option.title, style = MaterialTheme.typography.titleSmall)
                            Text(option.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            return@Column
        }

        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Search this folder") }, leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            shape = RoundedCornerShape(18.dp),
        )
        if (rootUri == null) {
            EmptyFolder(onChooseFolder)
        } else if (loadError != null) {
            EmptyFolder(onChangeFolder, loadError!!)
        } else if (visibleEntries.isEmpty()) {
            EmptyFolder(onChangeFolder, if (entries.isEmpty()) "This folder is empty." else "No matching files here. Open a folder or choose another location.")
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visibleEntries, key = { it.uri }) { entry ->
                    val selectable = !entry.isDirectory && isCompatible(entry, mode)
                    val checked = entry.uri in selected
                    Surface(
                        onClick = {
                            when {
                                entry.isDirectory -> { pathStack = ArrayList(pathStack + entry.uri); query = "" }
                                !selectable -> Unit
                                mode.allowMultiple -> if (checked) selected.remove(entry.uri) else selected.add(entry.uri)
                                else -> onFilesSelected(listOf(Uri.parse(entry.uri)))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(), enabled = entry.isDirectory || selectable,
                        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .76f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .38f)),
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (entry.isDirectory) Icons.Outlined.Folder else Icons.AutoMirrored.Outlined.InsertDriveFile,
                                contentDescription = null, tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (entry.isDirectory) "Folder" else sizeText(entry.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (mode.allowMultiple && selectable) Checkbox(checked = checked, onCheckedChange = { isChecked -> if (isChecked) selected.add(entry.uri) else selected.remove(entry.uri) })
                        }
                    }
                }
            }
        }
        if (mode.allowMultiple) {
            Button(
                onClick = { if (selected.isNotEmpty()) onFilesSelected(selected.map(Uri::parse)) },
                enabled = selected.isNotEmpty(), modifier = Modifier.fillMaxWidth(),
            ) { Text(if (selected.isEmpty()) "Select images" else "Preview ${selected.size} selected") }
        }
    }
}

@Composable
private fun ColumnScope.EmptyFolder(onChoose: () -> Unit, message: String = "Choose a folder to browse its files in the app.") {
    Spacer(Modifier.weight(1f))
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = onChoose) { Text("Choose folder") }
    }
    Spacer(Modifier.weight(1f))
}

private fun isCompatible(entry: BrowserEntry, mode: ConversionMode): Boolean {
    if (entry.isDirectory) return true
    val mime = entry.mime.orEmpty().lowercase()
    val extension = entry.name.substringAfterLast('.', "").lowercase()
    return when {
        mode.inputMimeType == "image/*" -> mime.startsWith("image/") || extension in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
        mode == ConversionMode.DOCX_TO_PDF -> extension == "docx" || mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        mode == ConversionMode.TEXT_TO_PDF -> extension in setOf("txt", "md", "markdown") || mime.startsWith("text/")
        else -> mime == mode.inputMimeType || extension == "pdf"
    }
}

private fun folderName(uri: String?, entry: BrowserEntry): String = uri?.let { Uri.parse(it).lastPathSegment?.substringAfterLast('/') }?.takeIf(String::isNotBlank) ?: entry.name
private fun sizeText(bytes: Long) = when {
    bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
    bytes >= 1_000 -> "%.0f KB".format(bytes / 1_000.0)
    else -> "$bytes bytes"
}
