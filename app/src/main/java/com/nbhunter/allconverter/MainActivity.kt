package com.nbhunter.allconverter

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var statusText: TextView
    private lateinit var progress: ProgressBar
    private var mode: Mode? = null
    private var inputUris: List<Uri> = emptyList()
    private var imageFormat = ConversionEngine.ImageFormat.JPEG

    private val ink = Color.rgb(26, 31, 48)
    private val muted = Color.rgb(104, 112, 132)
    private val purple = Color.rgb(108, 92, 231)
    private val bg = Color.rgb(246, 247, 251)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        buildScreen()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            clipToPadding = false
            setPadding(dp(20), dp(12), dp(20), dp(28))
            isFillViewport = true
        }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        setContentView(scroll)
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            scroll.setOnApplyWindowInsetsListener { view, insets ->
                view.setPadding(dp(20), dp(12) + insets.systemWindowInsetTop, dp(20), dp(28) + insets.systemWindowInsetBottom)
                insets
            }
            scroll.requestApplyInsets()
        }

        val brand = TextView(this).apply {
            text = "✦  ALL-CONVERTER"
            textSize = 13f
            setTextColor(purple)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = .06f
            setPadding(dp(2), dp(5), 0, dp(13))
        }
        content.addView(brand)

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(23), dp(22), dp(22))
            background = rounded(Color.rgb(35, 37, 67), 26)
        }
        content.addView(hero, marginParams(bottom = 22))
        val eyebrow = TextView(this).apply {
            text = "YOUR FILE TOOLKIT"
            textSize = 10f
            letterSpacing = .15f
            setTextColor(Color.rgb(190, 184, 255))
            typeface = Typeface.DEFAULT_BOLD
        }
        hero.addView(eyebrow)
        hero.addView(TextView(this).apply {
            text = "Make files\nwork for you."
            textSize = 30f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setLineSpacing(dp(1).toFloat(), 1f)
            setPadding(0, dp(10), 0, dp(8))
        })
        hero.addView(TextView(this).apply {
            text = "Fast, private conversions — everything happens right on your device."
            textSize = 14f
            setTextColor(Color.rgb(213, 215, 231))
            setLineSpacing(dp(3).toFloat(), 1f)
        })
        val privacy = TextView(this).apply {
            text = "●  OFFLINE & PRIVATE"
            textSize = 10f
            letterSpacing = .08f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(194, 247, 220))
            background = rounded(Color.rgb(58, 62, 100), 30)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val badgeRow = LinearLayout(this).apply { addView(privacy) }
        hero.addView(badgeRow, marginParams(top = 17))

        content.addView(sectionTitle("Choose a conversion", "Select a tool to get started"))
        addToolCard(content, "▧", "Images to PDF", "Combine photos into one shareable PDF", Color.rgb(242, 237, 255)) { startImagePdf() }
        addToolCard(content, "▤", "PDF pages to images", "Export every page as a PNG image ZIP", Color.rgb(232, 244, 255)) { startPdfImages() }
        addToolCard(content, "W", "Word DOCX to PDF", "Create a clean PDF from document text", Color.rgb(232, 241, 255)) { startDocxPdf() }
        addToolCard(content, "⇄", "Convert an image", "Save an image as JPEG, PNG or WebP", Color.rgb(231, 248, 242)) { chooseImageFormat() }
        addToolCard(content, "T", "Text to PDF", "Turn a TXT or Markdown file into a PDF", Color.rgb(255, 244, 229)) { startTextPdf() }

        val supported = TextView(this).apply {
            text = "SUPPORTED FORMATS\nImages: JPEG, PNG, WebP and Android-decodable image files\nDocuments: DOCX text and TXT / Markdown\nPDF: render pages to a PNG ZIP"
            textSize = 12f
            setTextColor(muted)
            setLineSpacing(dp(5).toFloat(), 1f)
            setPadding(dp(3), dp(11), dp(3), dp(16))
        }
        content.addView(supported, marginParams(top = 8))

        val activityBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.WHITE, 18)
            setPadding(dp(15), dp(13), dp(15), dp(13))
        }
        progress = ProgressBar(this).apply { visibility = View.GONE }
        activityBox.addView(progress, LinearLayout.LayoutParams(dp(22), dp(22)))
        statusText = TextView(this).apply {
            text = "Ready when you are."
            textSize = 13f
            setTextColor(ink)
            setPadding(dp(11), 0, 0, 0)
        }
        activityBox.addView(statusText, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(activityBox, marginParams(top = 7, bottom = 8))

        content.addView(TextView(this).apply {
            text = "No uploads. No account. Your files stay yours."
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(muted)
            setPadding(0, dp(8), 0, dp(5))
        })
    }

    private fun sectionTitle(title: String, subtitle: String): View {
        val group = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        group.addView(TextView(this).apply {
            text = title
            textSize = 19f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(ink)
        })
        group.addView(TextView(this).apply {
            text = subtitle
            textSize = 13f
            setTextColor(muted)
            setPadding(0, dp(4), 0, dp(13))
        })
        return group
    }

    private fun addToolCard(parent: LinearLayout, icon: String, title: String, description: String, iconBg: Int, action: () -> Unit) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.WHITE, 18)
            setPadding(dp(14), dp(13), dp(13), dp(13))
            isClickable = true
            isFocusable = true
            foreground = selectableForeground()
            setOnClickListener { action() }
        }
        val iconView = TextView(this).apply {
            text = icon
            textSize = 21f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(purple)
            background = rounded(iconBg, 14)
        }
        card.addView(iconView, LinearLayout.LayoutParams(dp(48), dp(48)))
        val labels = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), 0, dp(4), 0)
        }
        labels.addView(TextView(this).apply {
            text = title
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(ink)
        })
        labels.addView(TextView(this).apply {
            text = description
            textSize = 11.5f
            setTextColor(muted)
            setPadding(0, dp(4), 0, 0)
        })
        card.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(TextView(this).apply { text = "›"; textSize = 24f; setTextColor(Color.rgb(174, 178, 192)) })
        parent.addView(card, marginParams(bottom = 9))
    }

    private fun startImagePdf() = pickInput(Mode.IMAGES_TO_PDF, "image/*", true)
    private fun startPdfImages() = pickInput(Mode.PDF_TO_IMAGES, "application/pdf", false)
    private fun startDocxPdf() = pickInput(Mode.DOCX_TO_PDF, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", false)
    private fun startTextPdf() = pickInput(Mode.TEXT_TO_PDF, "text/*", false)

    private fun chooseImageFormat() {
        val formats = ConversionEngine.ImageFormat.values()
        AlertDialog.Builder(this)
            .setTitle("Convert image to")
            .setItems(formats.map { it.label }.toTypedArray()) { _, which ->
                imageFormat = formats[which]
                pickInput(Mode.IMAGE_FORMAT, "image/*", false)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun pickInput(selectedMode: Mode, mimeType: String, multiple: Boolean) {
        mode = selectedMode
        inputUris = emptyList()
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mimeType
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, multiple)
            putExtra(Intent.EXTRA_TITLE, if (multiple) "Choose images" else "Choose a file")
        }
        try {
            startActivityForResult(intent, REQUEST_INPUT)
        } catch (_: Exception) {
            updateStatus("No compatible file picker is available.", false)
        }
    }

    @Deprecated("Uses document picker activity results for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != Activity.RESULT_OK || data?.data == null && data?.clipData == null) {
            updateStatus("Nothing selected. Ready when you are.", false)
            return
        }
        if (requestCode == REQUEST_INPUT) {
            val selected = ArrayList<Uri>()
            data?.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) selected.add(clip.getItemAt(i).uri)
            }
            data?.data?.let { if (selected.isEmpty()) selected.add(it) }
            if (selected.isEmpty()) {
                updateStatus("No file was selected.", false)
                return
            }
            inputUris = selected
            requestOutput()
        } else if (requestCode == REQUEST_OUTPUT) {
            val output = data?.data ?: return
            convert(output)
        }
    }

    private fun requestOutput() {
        val current = mode ?: return
        val mime: String
        val title: String
        when (current) {
            Mode.IMAGES_TO_PDF -> { mime = "application/pdf"; title = "images.pdf" }
            Mode.PDF_TO_IMAGES -> { mime = "application/zip"; title = "pdf-pages.zip" }
            Mode.DOCX_TO_PDF, Mode.TEXT_TO_PDF -> { mime = "application/pdf"; title = "converted.pdf" }
            Mode.IMAGE_FORMAT -> { mime = imageFormat.mimeType; title = "converted.${imageFormat.extension}" }
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_TITLE, title)
        }
        try {
            startActivityForResult(intent, REQUEST_OUTPUT)
        } catch (_: Exception) {
            updateStatus("Could not open a destination picker.", false)
        }
    }

    private fun convert(output: Uri) {
        val current = mode ?: return
        val inputs = inputUris
        updateStatus("Converting… keep the app open for a moment.", true)
        executor.execute {
            try {
                when (current) {
                    Mode.IMAGES_TO_PDF -> ConversionEngine.imagesToPdf(contentResolver, inputs, output)
                    Mode.PDF_TO_IMAGES -> ConversionEngine.pdfPagesToPngZip(contentResolver, inputs.first(), output, cacheDir)
                    Mode.DOCX_TO_PDF -> ConversionEngine.documentToPdf(contentResolver, inputs.first(), output, true)
                    Mode.TEXT_TO_PDF -> ConversionEngine.documentToPdf(contentResolver, inputs.first(), output, false)
                    Mode.IMAGE_FORMAT -> ConversionEngine.imageToFormat(contentResolver, inputs.first(), output, imageFormat)
                }
                runOnUiThread { updateStatus("Done — your converted file is ready.", false) }
            } catch (error: Exception) {
                runOnUiThread {
                    updateStatus("Conversion failed: ${error.message ?: "unsupported or damaged file"}", false)
                }
            }
        }
    }

    private fun updateStatus(message: String, busy: Boolean) {
        if (!::statusText.isInitialized || isFinishing) return
        statusText.text = message
        progress.visibility = if (busy) View.VISIBLE else View.GONE
    }

    private fun rounded(color: Int, radiusDp: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    @Suppress("DEPRECATION")
    private fun selectableForeground(): android.graphics.drawable.Drawable? =
        if (android.os.Build.VERSION.SDK_INT >= 23) android.util.TypedValue().let { value ->
            theme.resolveAttribute(android.R.attr.selectableItemBackground, value, true)
            getDrawable(value.resourceId)
        } else null

    private fun marginParams(top: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top); bottomMargin = dp(bottom) }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private enum class Mode { IMAGES_TO_PDF, PDF_TO_IMAGES, DOCX_TO_PDF, TEXT_TO_PDF, IMAGE_FORMAT }

    companion object {
        private const val REQUEST_INPUT = 10
        private const val REQUEST_OUTPUT = 11
    }
}
