package com.nbhunter.allconverter

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val PREFERENCES_NAME = "all_converter_preferences"
private val Context.converterPreferences by preferencesDataStore(
    name = "all_converter_settings",
    produceMigrations = { context ->
        listOf(SharedPreferencesMigration(context, PREFERENCES_NAME))
    },
)
private val DarkThemeKey = booleanPreferencesKey("dark_theme")
private val HistoryKey = stringPreferencesKey("conversion_history")
private val BrowserTreeKey = stringPreferencesKey("browser_tree_uri")

class ConverterViewModel(application: Application) : AndroidViewModel(application) {
    private val store = application.converterPreferences
    private val _uiState = MutableStateFlow(ConverterUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            store.data
                .catch { emit(emptyPreferences()) }
                .collect { preferences ->
                    _uiState.update {
                        it.copy(
                            isDarkTheme = preferences[DarkThemeKey] ?: false,
                            history = decodeHistory(preferences[HistoryKey]),
                            browserTreeUri = preferences[BrowserTreeKey],
                        )
                    }
                }
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        _uiState.update { it.copy(isDarkTheme = enabled) }
        viewModelScope.launch {
            store.edit { preferences -> preferences[DarkThemeKey] = enabled }
        }
    }

    fun saveBrowserFolder(uri: String) {
        _uiState.update { it.copy(browserTreeUri = uri) }
        viewModelScope.launch { store.edit { it[BrowserTreeKey] = uri } }
    }

    fun clearHistory() {
        _uiState.update { it.copy(history = emptyList()) }
        viewModelScope.launch {
            store.edit { preferences -> preferences.remove(HistoryKey) }
        }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(message = null, messageIsError = false) }
    }

    fun dismissOutputPreview() {
        _uiState.update { it.copy(outputUri = null, outputMimeType = null) }
    }

    fun convert(mode: ConversionMode, inputs: List<Uri>, output: Uri) {
        if (inputs.isEmpty() || _uiState.value.isWorking) return
        _uiState.update {
            it.copy(
                isWorking = true,
                progress = if (mode.allowMultiple || mode == ConversionMode.PDF_TO_PNG_ZIP) 0f else null,
                progressLabel = "Preparing ${mode.title.lowercase()}…",
                message = null,
            )
        }
        viewModelScope.launch {
            try {
                val outputName = withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    when (mode) {
                        ConversionMode.IMAGES_TO_PDF -> ConversionEngine.imagesToPdf(resolver, inputs, output) { completed, total ->
                            updateProgress("Adding image $completed of $total", completed, total)
                        }

                        ConversionMode.PDF_TO_PNG_ZIP -> ConversionEngine.pdfPagesToPngZip(
                            resolver,
                            inputs.first(),
                            output,
                            getApplication<Application>().cacheDir,
                        ) { completed, total ->
                            updateProgress("Rendering page $completed of $total", completed, total)
                        }

                        ConversionMode.DOCX_TO_PDF -> ConversionEngine.documentToPdf(resolver, inputs.first(), output, docx = true)
                        ConversionMode.TEXT_TO_PDF -> ConversionEngine.documentToPdf(resolver, inputs.first(), output, docx = false)
                        ConversionMode.IMAGE_TO_JPEG -> ConversionEngine.imageToFormat(resolver, inputs.first(), output, ConversionEngine.ImageFormat.JPEG)
                        ConversionMode.IMAGE_TO_PNG -> ConversionEngine.imageToFormat(resolver, inputs.first(), output, ConversionEngine.ImageFormat.PNG)
                        ConversionMode.IMAGE_TO_WEBP -> ConversionEngine.imageToFormat(resolver, inputs.first(), output, ConversionEngine.ImageFormat.WEBP)
                    }
                    queryDisplayName(output) ?: mode.outputFileName
                }

                val item = RecentConversion(
                    id = System.currentTimeMillis(),
                    tool = mode.historyLabel,
                    fileName = outputName,
                    timestamp = System.currentTimeMillis(),
                )
                val updatedHistory = (_uiState.value.history + item).takeLast(MAX_HISTORY)
                store.edit { preferences -> preferences[HistoryKey] = encodeHistory(updatedHistory) }
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        progress = null,
                        progressLabel = "",
                        history = updatedHistory,
                        message = "Your file is ready: $outputName",
                        messageIsError = false,
                        outputUri = output.toString(),
                        outputMimeType = mode.outputMimeType,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        progress = null,
                        progressLabel = "",
                        message = error.message?.takeIf(String::isNotBlank) ?: "Couldn't convert that file. Try another file.",
                        messageIsError = true,
                    )
                }
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        getApplication<Application>().contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun updateProgress(label: String, completed: Int, total: Int) {
        _uiState.update {
            it.copy(progress = if (total > 0) completed.toFloat() / total else null, progressLabel = label)
        }
    }

    private fun decodeHistory(serialized: String?): List<RecentConversion> {
        if (serialized.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(serialized)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                RecentConversion(
                    id = item.optLong("id"),
                    tool = item.optString("tool"),
                    fileName = item.optString("fileName"),
                    timestamp = item.optLong("timestamp"),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeHistory(items: List<RecentConversion>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("tool", item.tool)
                    .put("fileName", item.fileName)
                    .put("timestamp", item.timestamp),
            )
        }
        return array.toString()
    }

    companion object {
        private const val MAX_HISTORY = 30
    }
}
