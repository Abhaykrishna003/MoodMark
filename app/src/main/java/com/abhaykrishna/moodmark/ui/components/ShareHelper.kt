package com.abhaykrishna.moodmark.ui.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.abhaykrishna.moodmark.data.model.Song
import java.io.File

object ShareHelper {
    fun shareSong(context: Context, song: Song) {
        try {
            val file = File(song.uri.path ?: return)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Music"))
        } catch (e: Exception) {
            try {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "audio/*"
                    putExtra(Intent.EXTRA_STREAM, song.uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share Music"))
            } catch (ex: Exception) {
                Toast.makeText(context, "Unable to share song", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
