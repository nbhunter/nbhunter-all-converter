package com.nbhunter.allconverter

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nbhunter.allconverter.ui.theme.AllConverterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AllConverterApp() }
    }
}

private enum class AppTab(val title: String) {
    HOME("Home"), FILES("Files"), ACTIVITY("Activity"), SETTINGS("Settings"),
}

private data class ToolCardSpec(
    val key: String,
    val title: String,
    val description: String,
    val caption: String,
    val category: ToolCategory,
    val icon: ImageVector,
    val accent: Color,
    val mode: ConversionMode? = null,
    val imageFormatPicker: Boolean = false,
)

private val ToolCards = listOf(
    ToolCardSpec(
        key = "images-pdf", title = "Images to PDF", description = "Combine photos into one file",
        caption = "MULTI-SELECT", category = ToolCategory.IMAGES, icon = Icons.Outlined.Collections,
        accent = Color(0xFF5D65D8), mode = ConversionMode.IMAGES_TO_PDF,
    ),
    ToolCardSpec(
        key = "pdf-images", title = "PDF to images", description = "Get every page as PNG",
        caption = "PNG ZIP", category = ToolCategory.PDF, icon = Icons.Outlined.PictureAsPdf,
        accent = Color(0xFFE66F5B), mode = ConversionMode.PDF_TO_PNG_ZIP,
    ),
    ToolCardSpec(
        key = "word-pdf", title = "Word to PDF", description = "Keep common layout and formatting",
        caption = "DOCX", category = ToolCategory.DOCUMENTS, icon = Icons.Outlined.Description,
        accent = Color(0xFF4386C6), mode = ConversionMode.DOCX_TO_PDF,
    ),
    ToolCardSpec(
        key = "image-format", title = "Image converter", description = "JPEG, PNG or WebP",
        caption = "3 FORMATS", category = ToolCategory.IMAGES, icon = Icons.Outlined.SwapHoriz,
        accent = Color(0xFF179A79), imageFormatPicker = true,
    ),
    ToolCardSpec(
        key = "text-pdf", title = "Text to PDF", description = "Make a tidy document",
        caption = "TXT · MD", category = ToolCategory.DOCUMENTS, icon = Icons.AutoMirrored.Outlined.TextSnippet,
        accent = Color(0xFFC27A35), mode = ConversionMode.TEXT_TO_PDF,
    ),
)

@Composable
private fun AllConverterApp(viewModel: ConverterViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val rootView = LocalView.current
    SideEffect {
        (rootView.context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, rootView).apply {
                isAppearanceLightStatusBars = !state.isDarkTheme
                isAppearanceLightNavigationBars = !state.isDarkTheme
            }
        }
    }
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var activeMode by rememberSaveable { mutableStateOf<ConversionMode?>(null) }
    var previewMode by rememberSaveable { mutableStateOf<ConversionMode?>(null) }
    var browserMode by rememberSaveable { mutableStateOf<ConversionMode?>(null) }
    var selectedUriStrings by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var showImageFormatDialog by rememberSaveable { mutableStateOf(false) }
    var showClearHistoryDialog by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = state.outputUri != null || previewMode != null) {
        if (state.outputUri != null) viewModel.dismissOutputPreview()
        else { previewMode = null; activeMode = null; selectedUriStrings = arrayListOf() }
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHost.showSnackbar(message)
        viewModel.dismissMessage()
    }

    val outputPicker = rememberLauncherForActivityResult(CreateOutputDocument()) { outputUri ->
        val mode = activeMode
        val inputs = selectedUriStrings.map { Uri.parse(it) }
        if (outputUri != null && mode != null && inputs.isNotEmpty()) {
            viewModel.convert(mode, inputs, outputUri)
        }
        activeMode = null
        previewMode = null
        selectedUriStrings = arrayListOf()
    }

    val onInputsPicked: (List<Uri>) -> Unit = { uris ->
        val mode = activeMode
        if (mode != null && uris.isNotEmpty()) {
            selectedUriStrings = ArrayList(uris.map { it.toString() })
            previewMode = mode
        } else {
            activeMode = null
            previewMode = null
            selectedUriStrings = arrayListOf()
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                rootView.context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.saveBrowserFolder(uri.toString())
        }
    }

    fun launchConversion(mode: ConversionMode) {
        if (state.isWorking) return
        activeMode = mode
        previewMode = null
        selectedUriStrings = arrayListOf()
        browserMode = mode
        selectedTab = AppTab.FILES
    }

    AllConverterTheme(darkTheme = state.isDarkTheme) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(snackbarHost) { snackbarData ->
                    Snackbar(
                        snackbarData = snackbarData,
                        containerColor = if (state.messageIsError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.inverseSurface,
                        contentColor = if (state.messageIsError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.inverseOnSurface,
                    )
                }
            },
            bottomBar = {
                if (previewMode == null && state.outputUri == null) {
                    AppBottomBar(selectedTab = selectedTab, onSelect = { selectedTab = it })
                }
            },
        ) { contentPadding ->
            Column(
                Modifier.fillMaxSize()
                    .background(Brush.linearGradient(if (state.isDarkTheme) listOf(Color(0xFF071416), Color(0xFF15252B), Color(0xFF101522)) else listOf(Color(0xFFE8F7F3), Color(0xFFF1F5FF), Color(0xFFF8F9FC))))
                    .padding(contentPadding),
            ) {
                if (state.isWorking) {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                state.progressLabel.ifBlank { "Converting on your device…" },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                state.progress?.let { "${(it * 100).toInt()}%" } ?: "",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        val progressValue = state.progress
                        if (progressValue == null) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape))
                        } else {
                            LinearProgressIndicator(
                                progress = { progressValue.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                            )
                        }
                    }
                }
                val readyUri = state.outputUri
                val readyMimeType = state.outputMimeType
                when {
                    readyUri != null && readyMimeType != null -> OutputPreviewScreen(
                        uriString = readyUri,
                        mimeType = readyMimeType,
                        onDone = { viewModel.dismissOutputPreview(); selectedTab = AppTab.HOME },
                        onShare = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = readyMimeType
                                putExtra(Intent.EXTRA_STREAM, Uri.parse(readyUri))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { rootView.context.startActivity(Intent.createChooser(share, "Share converted file")) }
                        },
                    )
                    previewMode != null -> InputPreviewScreen(
                        mode = previewMode!!,
                        uriStrings = selectedUriStrings,
                        busy = state.isWorking,
                        onCancel = { previewMode = null; activeMode = null; selectedUriStrings = arrayListOf() },
                        onContinue = {
                            val mode = previewMode ?: return@InputPreviewScreen
                            activeMode = mode
                            outputPicker.launch(OutputDocumentRequest(mode.outputMimeType, mode.outputFileName))
                            previewMode = null
                        },
                    )
                    else -> Crossfade(targetState = selectedTab, label = "main-screen", modifier = Modifier.weight(1f)) {
                        when (it) {
                            AppTab.HOME -> HomeScreen(
                                busy = state.isWorking,
                                onSelectMode = ::launchConversion,
                                onImageFormatClick = { showImageFormatDialog = true },
                                onBrowseFiles = { browserMode = null; selectedTab = AppTab.FILES },
                            )
                            AppTab.FILES -> FilesScreen(
                                rootUri = state.browserTreeUri,
                                mode = browserMode,
                                onModeSelected = { activeMode = it; browserMode = it },
                                onChooseFolder = { folderPicker.launch(state.browserTreeUri?.let(Uri::parse)) },
                                onChangeFolder = { folderPicker.launch(state.browserTreeUri?.let(Uri::parse)) },
                                onFilesSelected = onInputsPicked,
                            )
                            AppTab.ACTIVITY -> ActivityScreen(
                                items = state.history,
                                onClear = { showClearHistoryDialog = true },
                            )
                            AppTab.SETTINGS -> SettingsScreen(
                                darkTheme = state.isDarkTheme,
                                onDarkThemeChange = viewModel::setDarkTheme,
                                onClearHistory = { showClearHistoryDialog = true },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showImageFormatDialog) {
        ImageFormatDialog(
            onDismiss = { showImageFormatDialog = false },
            onSelect = { mode ->
                showImageFormatDialog = false
                launchConversion(mode)
            },
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            icon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
            title = { Text("Clear recent activity?") },
            text = { Text("This only clears the conversion list on this device. Your converted files are not deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    showClearHistoryDialog = false
                }) { Text("Clear history") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) { Text("Keep it") }
            },
        )
    }
}

@Composable
private fun AppBottomBar(selectedTab: AppTab, onSelect: (AppTab) -> Unit) {
    NavigationBar(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(26.dp)),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .76f),
        tonalElevation = 0.dp,
    ) {
        AppTab.entries.forEach { tab ->
            val icon = when (tab) {
                AppTab.HOME -> Icons.Outlined.AutoAwesome
                AppTab.FILES -> Icons.Outlined.FolderOpen
                AppTab.ACTIVITY -> Icons.Outlined.History
                AppTab.SETTINGS -> Icons.Outlined.Settings
            }
            NavigationBarItem(
                selected = selectedTab == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(icon, contentDescription = null) },
                label = { Text(tab.title) },
            )
        }
    }
}

@Composable
private fun HomeScreen(
    busy: Boolean,
    onSelectMode: (ConversionMode) -> Unit,
    onImageFormatClick: () -> Unit,
    onBrowseFiles: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(ToolCategory.ALL) }
    val filteredTools = remember(query, category) {
        ToolCards.filter { tool ->
            val matchesCategory = category == ToolCategory.ALL || tool.category == category
            val matchesQuery = query.isBlank() ||
                tool.title.contains(query, ignoreCase = true) ||
                tool.description.contains(query, ignoreCase = true) ||
                tool.caption.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { BrandHeader() }
        item { HeroCard(enabled = !busy, onImagesToPdf = { onSelectMode(ConversionMode.IMAGES_TO_PDF) }) }
        item { BrowseFilesCard(enabled = !busy, onClick = onBrowseFiles) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Text("Find your conversion", style = MaterialTheme.typography.titleLarge)
                SearchField(query = query, onQueryChange = { query = it })
            }
        }
        item { CategoryFilters(selected = category, onSelect = { category = it }) }
        item {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Made for your files", style = MaterialTheme.typography.titleLarge)
                    Text("Five focused tools. Zero clutter.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("${filteredTools.size} tools", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (filteredTools.isEmpty()) {
            item { EmptyState(title = "No matches yet", detail = "Try another search or category.", icon = Icons.Outlined.Search) }
        } else {
            itemsIndexed(filteredTools.chunked(2), key = { _, row -> row.first().key }) { _, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { tool ->
                        ToolCard(
                            spec = tool,
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (tool.imageFormatPicker) onImageFormatClick()
                                else tool.mode?.let(onSelectMode)
                            },
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        item { PrivacyNote() }
    }
}

@Composable
private fun BrandHeader() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(15.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF84EBD9), MaterialTheme.colorScheme.primary, Color(0xFF223E68)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("ALL CONVERTER", style = MaterialTheme.typography.labelLarge, letterSpacing = 1.2.sp)
            Text("FILE STUDIO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.8.sp)
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface.copy(alpha = .7f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = .58f)),
        ) {
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Text("ON DEVICE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun HeroCard(enabled: Boolean, onImagesToPdf: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().height(206.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF075B58), Color(0xFF123B53), Color(0xFF283052)),
                ),
            ),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color(0xFF54DCC2).copy(alpha = 0.11f), radius = size.width * 0.46f, center = Offset(size.width * 0.92f, size.height * 0.12f))
            drawCircle(Color(0xFFB6FFF1).copy(alpha = 0.08f), radius = size.width * 0.28f, center = Offset(size.width * 0.94f, size.height * 0.92f))
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 19.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("YOUR FILES, IN FLOW", color = Color(0xFFA9F4E7), style = MaterialTheme.typography.labelSmall, letterSpacing = 1.6.sp)
                Text("Convert.\nKeep moving.", color = Color.White, style = MaterialTheme.typography.headlineMedium, lineHeight = 31.sp)
                Text("Private, quick and ready offline.", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = onImagesToPdf,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB8F2E5).copy(alpha = .88f), contentColor = Color(0xFF00201B)),
                contentPadding = PaddingValues(horizontal = 15.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Outlined.Collections, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("Photos to PDF", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(7.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
        Box(
            modifier = Modifier.align(Alignment.TopEnd).padding(20.dp).size(45.dp)
                .clip(CircleShape).background(Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color(0xFFB8F2E5), modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(20.dp),
        placeholder = { Text("Search images, PDF, Word…") },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search tools") },
        trailingIcon = if (query.isNotEmpty()) {
            { IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Outlined.Close, contentDescription = "Clear search") } }
        } else null,
    )
}

@Composable
private fun CategoryFilters(selected: ToolCategory, onSelect: (ToolCategory) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ToolCategory.entries.forEach { category ->
            FilterChip(
                selected = selected == category,
                onClick = { onSelect(category) },
                label = { Text(category.label) },
                leadingIcon = if (selected == category) {
                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null,
            )
        }
    }
}

@Composable
private fun ToolCard(spec: ToolCardSpec, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 160.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .74f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (MaterialTheme.colorScheme.background.red < .2f) .12f else .74f)),
        shadowElevation = 7.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(43.dp).clip(RoundedCornerShape(15.dp))
                        .background(spec.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(spec.icon, contentDescription = null, tint = spec.accent, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
            }
            Text(spec.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(spec.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, minLines = 2, maxLines = 2)
            Text(spec.caption, style = MaterialTheme.typography.labelSmall, color = spec.accent, letterSpacing = 0.7.sp)
        }
    }
}

@Composable
private fun PrivacyNote() {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = .45f)),
        modifier = Modifier.fillMaxWidth(),
        shadowElevation = 4.dp,
    ) {
        Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            Icon(Icons.Outlined.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Private by design", style = MaterialTheme.typography.titleSmall)
                Text("Your files are processed on this device. Nothing is uploaded.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ActivityScreen(items: List<RecentConversion>, onClear: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Your activity", style = MaterialTheme.typography.headlineMedium)
                    Text("Recent conversions on this device", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (items.isNotEmpty()) {
                    IconButton(onClick = onClear) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear recent conversions")
                    }
                }
            }
        }
        if (items.isEmpty()) {
            item { EmptyState("Nothing converted yet", "Your recent files will show up here.", Icons.Outlined.History) }
        } else {
            itemsIndexed(items.asReversed(), key = { _, item -> item.id }) { _, item ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = .72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = .55f)),
                    modifier = Modifier.fillMaxWidth(),
                    shadowElevation = 5.dp,
                ) {
                    Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        Box(
                            Modifier.size(45.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = "Completed", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(item.tool, style = MaterialTheme.typography.titleSmall)
                            Text(item.fileName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            DateUtils.getRelativeTimeSpanString(item.timestamp, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item { Text("Activity is stored only on this device.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp)) }
    }
}

@Composable
private fun SettingsScreen(darkTheme: Boolean, onDarkThemeChange: (Boolean) -> Unit, onClearHistory: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Text("Make the studio yours", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SettingsIcon(Icons.Outlined.DarkMode)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Dark appearance", style = MaterialTheme.typography.titleSmall)
                        Text("Easy on the eyes, day or night", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = darkTheme, onCheckedChange = onDarkThemeChange)
                }
            }
        }
        item {
            SettingsCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        SettingsIcon(Icons.Outlined.Security)
                        Column {
                            Text("Privacy & storage", style = MaterialTheme.typography.titleSmall)
                            Text("No account. No upload. No broad storage access.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        "You grant access only to a folder you choose. Files stay on-device; no broad storage permission is requested.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            SettingsCard {
                Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Text("Supported formats", style = MaterialTheme.typography.titleSmall)
                    FormatLine("Images", "JPEG · PNG · WebP · device-supported formats")
                    FormatLine("PDF", "PDF pages → PNG images in a ZIP")
                    FormatLine("Documents", "DOCX layout · tables · images · TXT · Markdown")
                }
            }
        }
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SettingsIcon(Icons.Outlined.DeleteOutline)
                    Column(Modifier.weight(1f)) {
                        Text("Recent activity", style = MaterialTheme.typography.titleSmall)
                        Text("Clear the on-device conversion list", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onClearHistory) { Text("Clear") }
                }
            }
        }
        item {
            Text("ALL CONVERTER  ·  VERSION 2.0.0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (MaterialTheme.colorScheme.background.red < .2f) .12f else .72f)),
        modifier = Modifier.fillMaxWidth(),
        shadowElevation = 5.dp,
    ) {
        Column(Modifier.padding(17.dp)) { content() }
    }
}

@Composable
private fun SettingsIcon(icon: ImageVector) {
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun FormatLine(title: String, value: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(90.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyState(title: String, detail: String, icon: ImageVector) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .7f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = .6f)),
        shadowElevation = 5.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingsIcon(icon)
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ImageFormatDialog(onDismiss: () -> Unit, onSelect: (ConversionMode) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Image, contentDescription = null) },
        title = { Text("Choose an image format") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FormatOption("JPEG", "Smaller files for sharing", ConversionMode.IMAGE_TO_JPEG, onSelect)
                FormatOption("PNG", "Lossless with transparency", ConversionMode.IMAGE_TO_PNG, onSelect)
                FormatOption("WebP", "Modern format, compact size", ConversionMode.IMAGE_TO_WEBP, onSelect)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FormatOption(title: String, subtitle: String, mode: ConversionMode, onSelect: (ConversionMode) -> Unit) {
    Surface(
        onClick = { onSelect(mode) },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = .6f)),
        shadowElevation = 4.dp,
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}
