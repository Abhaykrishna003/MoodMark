package com.abhaykrishna.moodmark.data.repository

object MusicClassifier {

    fun isGenuineMusic(
        title: String,
        artist: String,
        album: String,
        displayName: String,
        mimeType: String,
        relativePath: String,
        dataUriPath: String,
        isMusicFlag: Boolean,
        duration: Long,
        manualOverride: Boolean?
    ): Boolean {
        // 1. Manual override takes precedence above all rules
        if (manualOverride != null) {
            return manualOverride
        }

        val lowerName = displayName.lowercase()
        val lowerTitle = title.lowercase()
        val lowerPath = (relativePath + " " + dataUriPath).lowercase()

        // 2. WhatsApp voice note / audio naming patterns with or without extension (AUD-...-WA..., PTT-...)
        val waAudioPattern = Regex("^(aud|ptt)-\\d{8}-wa\\d+.*", RegexOption.IGNORE_CASE)
        if (waAudioPattern.matches(lowerName) || waAudioPattern.matches(lowerTitle)) {
            return false
        }

        // 3. Recording keywords in filename or title
        val recordingKeywords = listOf(
            "voice note", "voice-note", "voicenote", "voice recording", "voice_recording",
            "voice memo", "voicememo", "audio recording", "audiorecord", "call recording",
            "call_recording", "whatsapp audio", "whatsapp voice", "ptt-", "aud-"
        )
        if (recordingKeywords.any { lowerName.contains(it) || lowerTitle.contains(it) }) {
            // Allow only if duration is exceptionally long (> 15 minutes)
            if (duration < 15 * 60 * 1000L) {
                return false
            }
        }

        // 4. Non-music directory paths (WhatsApp Media Audio/Voice notes, Voice Recorders, Call Recordings)
        val nonMusicPaths = listOf(
            "whatsapp/media/whatsapp audio",
            "whatsapp/media/whatsapp voice notes",
            "voice recorder",
            "voice notes",
            "voice memos",
            "call recording",
            "call_recording",
            "sound recorder"
        )
        if (nonMusicPaths.any { lowerPath.contains(it) }) {
            return false
        }

        // 5. Fallback to MediaStore IS_MUSIC flag
        if (!isMusicFlag) {
            return false
        }

        return true
    }
}
