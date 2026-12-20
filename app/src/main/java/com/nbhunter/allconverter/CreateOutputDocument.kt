package com.nbhunter.allconverter

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract

data class OutputDocumentRequest(val mimeType: String, val fileName: String)

/** Lets the user choose a destination in Android's system picker without broad storage access. */
class CreateOutputDocument : ActivityResultContract<OutputDocumentRequest, Uri?>() {
    override fun createIntent(context: Context, input: OutputDocumentRequest): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = input.mimeType
            putExtra(Intent.EXTRA_TITLE, input.fileName)
        }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == android.app.Activity.RESULT_OK) intent?.data else null
}
