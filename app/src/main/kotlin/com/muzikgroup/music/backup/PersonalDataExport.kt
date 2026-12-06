package com.muzikgroup.music.backup

/** Export sections are intentionally allowlisted so new private tables are not leaked by default. */
enum class PersonalExportSection {
    PROFILE,
    SETTINGS,
    SONGS,
    ARTISTS,
    ALBUMS,
    PLAYLISTS,
    PLAYLIST_SONGS,
    LISTEN_HISTORY,
    SEARCH_HISTORY,
    PLAY_COUNTS,
    RECOGNITION_HISTORY,
}

data class PersonalExportRow(
    val values: Map<String, String?>,
)

data class PersonalExportDocument(
    val formatVersion: Int = 1,
    val generatedAtEpochMs: Long,
    val sections: Map<PersonalExportSection, List<PersonalExportRow>>,
) {
    fun renderJson(): String = buildString {
        append("{\"formatVersion\":").append(formatVersion)
        append(",\"generatedAtEpochMs\":").append(generatedAtEpochMs)
        append(",\"sections\":{")
        sections.entries.sortedBy { it.key.name }.forEachIndexed { index, (section, rows) ->
            if (index > 0) append(',')
            append(quote(section.name)).append(':').append('[')
            rows.forEachIndexed { rowIndex, row ->
                if (rowIndex > 0) append(',')
                append('{')
                row.values.entries.sortedBy { it.key }.forEachIndexed { valueIndex, (key, value) ->
                    if (valueIndex > 0) append(',')
                    append(quote(key)).append(':').append(value?.let(::quote) ?: "null")
                }
                append('}')
            }
            append(']')
        }
        append("}}")
    }

    companion object {
        private val secretKeys = setOf(
            "cookie", "access_token", "refresh_token", "password", "app_lock_verifier", "session_token",
        )

        fun redactSettings(settings: Map<String, String?>): Map<String, String?> =
            settings.mapValues { (key, value) -> if (key.lowercase() in secretKeys) null else value }

        private fun quote(value: String): String = buildString {
            append('"')
            value.forEach { char ->
                when (char) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(char)
                }
            }
            append('"')
        }
    }
}
