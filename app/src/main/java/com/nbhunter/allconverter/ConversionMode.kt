package com.nbhunter.allconverter

/** Conversion choices surfaced by the home screen and the native document pickers. */
enum class ConversionMode(
    val title: String,
    val description: String,
    val category: ToolCategory,
    val inputMimeType: String,
    val allowMultiple: Boolean,
    val outputMimeType: String,
    val outputFileName: String,
    val historyLabel: String = title,
) {
    IMAGES_TO_PDF(
        "Images to PDF", "Turn photos into one polished PDF", ToolCategory.IMAGES,
        "image/*", true, "application/pdf", "all-converter-images.pdf",
    ),
    PDF_TO_PNG_ZIP(
        "PDF to images", "Export pages as crisp PNGs", ToolCategory.PDF,
        "application/pdf", false, "application/zip", "all-converter-pages.zip",
    ),
    DOCX_TO_PDF(
        "Word to PDF", "Keep common Word formatting, tables and pictures", ToolCategory.DOCUMENTS,
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", false,
        "application/pdf", "all-converter-document.pdf",
    ),
    IMAGE_TO_JPEG(
        "Image to JPEG", "Compress and share anywhere", ToolCategory.IMAGES,
        "image/*", false, "image/jpeg", "all-converter-image.jpg", "Image → JPEG",
    ),
    IMAGE_TO_PNG(
        "Image to PNG", "Keep transparency and detail", ToolCategory.IMAGES,
        "image/*", false, "image/png", "all-converter-image.png", "Image → PNG",
    ),
    IMAGE_TO_WEBP(
        "Image to WebP", "A modern, compact image format", ToolCategory.IMAGES,
        "image/*", false, "image/webp", "all-converter-image.webp", "Image → WebP",
    ),
    TEXT_TO_PDF(
        "Text to PDF", "Create a tidy PDF from TXT or MD", ToolCategory.DOCUMENTS,
        "text/*", false, "application/pdf", "all-converter-text.pdf",
    ),
}

enum class ToolCategory(val label: String) {
    ALL("All tools"),
    IMAGES("Images"),
    PDF("PDF"),
    DOCUMENTS("Documents"),
}

data class RecentConversion(
    val id: Long,
    val tool: String,
    val fileName: String,
    val timestamp: Long,
)

data class ConverterUiState(
    val isDarkTheme: Boolean = false,
    val isWorking: Boolean = false,
    val progress: Float? = null,
    val progressLabel: String = "",
    val history: List<RecentConversion> = emptyList(),
    val message: String? = null,
    val messageIsError: Boolean = false,
    val outputUri: String? = null,
    val outputMimeType: String? = null,
    val browserTreeUri: String? = null,
)
