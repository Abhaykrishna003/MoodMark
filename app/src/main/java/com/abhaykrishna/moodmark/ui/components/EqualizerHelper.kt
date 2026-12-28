package com.abhaykrishna.moodmark.ui.components

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.widget.Toast

object EqualizerHelper {
    fun openEqualizer(context: Context, audioSessionId: Int) {
        try {
            val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                Toast.makeText(context, "No audio equalizer controller found on this device", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Equalizer not supported on this device", Toast.LENGTH_SHORT).show()
        }
    }
}
