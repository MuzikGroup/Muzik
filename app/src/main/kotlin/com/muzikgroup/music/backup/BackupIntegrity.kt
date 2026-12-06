package com.muzikgroup.music.backup

import java.io.InputStream
import java.security.MessageDigest

const val CURRENT_BACKUP_FORMAT_VERSION = 2

object BackupIntegrity {
    const val MANIFEST_ENTRY = "muzik-backup-manifest.txt"
}

data class BackupEntryDigest(val name: String, val bytes: Long, val sha256: String)

data class BackupManifest(
    val formatVersion: Int = CURRENT_BACKUP_FORMAT_VERSION,
    val appVersion: String,
    val databaseVersion: Int,
    val entries: List<BackupEntryDigest>,
) {
    fun encode(): String = buildString {
        appendLine("formatVersion=$formatVersion")
        appendLine("appVersion=${appVersion.replace('\\n', ' ')}")
        appendLine("databaseVersion=$databaseVersion")
        entries.forEach { appendLine("entry=${it.name}\t${it.bytes}\t${it.sha256}") }
    }

    companion object {
        fun decode(value: String): BackupManifest {
            val lines = value.lineSequence().filter(String::isNotBlank).toList()
            val fields = lines.filter { !it.startsWith("entry=") }.associate {
                val (key, content) = it.split('=', limit = 2); key to content
            }
            val entries = lines.filter { it.startsWith("entry=") }.map {
                val parts = it.removePrefix("entry=").split('\t')
                require(parts.size == 3)
                BackupEntryDigest(parts[0], parts[1].toLong(), parts[2])
            }
            return BackupManifest(
                formatVersion = fields["formatVersion"]?.toInt() ?: error("Missing backup format version"),
                appVersion = fields["appVersion"] ?: error("Missing app version"),
                databaseVersion = fields["databaseVersion"]?.toInt() ?: error("Missing database version"),
                entries = entries,
            )
        }
    }
}

fun InputStream.sha256Digest(): Pair<Long, String> {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var count = 0L
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        if (read == 0) continue
        digest.update(buffer, 0, read)
        count += read
    }
    return count to digest.digest().joinToString("") { "%02x".format(it) }
}
