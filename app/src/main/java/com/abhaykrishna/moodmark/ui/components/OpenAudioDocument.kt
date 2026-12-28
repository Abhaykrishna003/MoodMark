package com.abhaykrishna.moodmark.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract

class OpenAudioDocument : ActivityResultContract<Unit, Pair<Uri?, Int>>() {
    override fun createIntent(context: Context, input: Unit): Intent {
        return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Pair<Uri?, Int> {
        val uri = intent?.data
        val flags = intent?.flags ?: 0
        return Pair(uri, flags)
    }
}
