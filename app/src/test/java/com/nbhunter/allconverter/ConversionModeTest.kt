package com.nbhunter.allconverter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversionModeTest {
    @Test
    fun multiImagePdfUsesImagePickerAndPdfDestination() {
        val mode = ConversionMode.IMAGES_TO_PDF

        assertEquals("image/*", mode.inputMimeType)
        assertTrue(mode.allowMultiple)
        assertEquals("application/pdf", mode.outputMimeType)
        assertTrue(mode.outputFileName.endsWith(".pdf"))
    }

    @Test
    fun documentAndPdfToolsHaveCorrectOutputs() {
        assertEquals("application/pdf", ConversionMode.DOCX_TO_PDF.outputMimeType)
        assertEquals("application/zip", ConversionMode.PDF_TO_PNG_ZIP.outputMimeType)
        assertFalse(ConversionMode.PDF_TO_PNG_ZIP.allowMultiple)
    }

    @Test
    fun imageFormatChoicesAreSeparateSingleFileJobs() {
        val imageModes = listOf(
            ConversionMode.IMAGE_TO_JPEG,
            ConversionMode.IMAGE_TO_PNG,
            ConversionMode.IMAGE_TO_WEBP,
        )

        assertEquals(listOf("image/jpeg", "image/png", "image/webp"), imageModes.map { it.outputMimeType })
        assertTrue(imageModes.all { !it.allowMultiple && it.inputMimeType == "image/*" })
    }
}
