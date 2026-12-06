package com.muzikgroup.music.playlist

/** A small, versioned rule language for deterministic local smart playlists. */
sealed interface SmartPlaylistRule {
    fun matches(song: SmartPlaylistSong): Boolean

    data object All : SmartPlaylistRule {
        override fun matches(song: SmartPlaylistSong) = true
    }

    data class And(val rules: List<SmartPlaylistRule>) : SmartPlaylistRule {
        override fun matches(song: SmartPlaylistSong) = rules.all { it.matches(song) }
    }

    data class Or(val rules: List<SmartPlaylistRule>) : SmartPlaylistRule {
        override fun matches(song: SmartPlaylistSong) = rules.any { it.matches(song) }
    }

    data class Not(val rule: SmartPlaylistRule) : SmartPlaylistRule {
        override fun matches(song: SmartPlaylistSong) = !rule.matches(song)
    }

    data class TextContains(val field: TextField, val value: String) : SmartPlaylistRule {
        override fun matches(song: SmartPlaylistSong): Boolean = field.read(song).contains(value, ignoreCase = true)
    }

    data class BooleanIs(val field: BooleanField, val value: Boolean) : SmartPlaylistRule {
        override fun matches(song: SmartPlaylistSong): Boolean = field.read(song) == value
    }

    data class NumberAtLeast(val field: NumberField, val value: Long) : SmartPlaylistRule {
        override fun matches(song: SmartPlaylistSong): Boolean = field.read(song) >= value
    }
}

enum class TextField(private val reader: (SmartPlaylistSong) -> String) {
    TITLE({ it.title }), ARTIST({ it.artist }), ALBUM({ it.album })
    ;
    fun read(song: SmartPlaylistSong) = reader(song)
}

enum class BooleanField(private val reader: (SmartPlaylistSong) -> Boolean) {
    LIKED({ it.liked }), DOWNLOADED({ it.downloaded }), IN_LIBRARY({ it.inLibrary }), EXPLICIT({ it.explicit })
    ;
    fun read(song: SmartPlaylistSong) = reader(song)
}

enum class NumberField(private val reader: (SmartPlaylistSong) -> Long) {
    PLAY_TIME_MS({ it.playTimeMs }), YEAR({ it.year?.toLong() ?: 0L })
    ;
    fun read(song: SmartPlaylistSong) = reader(song)
}

data class SmartPlaylistSong(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val year: Int? = null,
    val liked: Boolean = false,
    val downloaded: Boolean = false,
    val inLibrary: Boolean = false,
    val explicit: Boolean = false,
    val playTimeMs: Long = 0L,
)

data class SmartPlaylistDefinition(
    val id: String,
    val name: String,
    val rule: SmartPlaylistRule,
    val limit: Int = 100,
    val version: Int = 1,
) {
    init {
        require(id.isNotBlank()) { "Smart playlist id cannot be blank" }
        require(name.isNotBlank()) { "Smart playlist name cannot be blank" }
        require(version == 1) { "Unsupported smart playlist rule version: $version" }
        require(limit in 1..1000) { "Smart playlist limit must be between 1 and 1000" }
    }

    fun evaluate(songs: Iterable<SmartPlaylistSong>): List<SmartPlaylistSong> =
        songs.asSequence().filter(rule::matches).take(limit).toList()
}
