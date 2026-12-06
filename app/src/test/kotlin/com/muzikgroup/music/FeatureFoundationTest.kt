package com.muzikgroup.music

import com.muzikgroup.music.analytics.ListeningIntelligence
import com.muzikgroup.music.analytics.ListeningSample
import com.muzikgroup.music.backup.BackupEntryDigest
import com.muzikgroup.music.backup.BackupManifest
import com.muzikgroup.music.backup.EncryptedBackupArchive
import com.muzikgroup.music.backup.PersonalDataExportDocument
import com.muzikgroup.music.backup.PersonalExportRow
import com.muzikgroup.music.backup.PersonalExportSection
import com.muzikgroup.music.listentogether.SocialChatMessage
import com.muzikgroup.music.listentogether.SocialMessageBuffer
import com.muzikgroup.music.playlist.BooleanField
import com.muzikgroup.music.playlist.CollaborativePlaylistOperation
import com.muzikgroup.music.playlist.CollaborativePlaylistReducer
import com.muzikgroup.music.playlist.CollaborativePlaylistState
import com.muzikgroup.music.playlist.NumberField
import com.muzikgroup.music.playlist.SmartPlaylistDefinition
import com.muzikgroup.music.playlist.SmartPlaylistRule
import com.muzikgroup.music.playlist.SmartPlaylistSong
import com.muzikgroup.music.playlist.TextField
import com.muzikgroup.music.security.AppLockVerifier
import com.muzikgroup.music.ui.layout.AdaptiveWindowPolicy
import com.muzikgroup.music.ui.layout.WindowWidthClass
import com.muzikgroup.music.utils.LocalOnlyPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureFoundationTest {
    @Test fun smartPlaylistRulesFilterAndLimitDeterministically() {
        val songs = listOf(
            SmartPlaylistSong("1", "Night Drive", "Pipo", "Blue", liked = true, playTimeMs = 20_000),
            SmartPlaylistSong("2", "Morning", "Other", "Gold", liked = false, playTimeMs = 40_000),
            SmartPlaylistSong("3", "Night Rain", "Pipo", "Blue", liked = true, playTimeMs = 60_000),
        )
        val rule = SmartPlaylistRule.And(listOf(
            SmartPlaylistRule.TextContains(TextField.ARTIST, "pipo"),
            SmartPlaylistRule.BooleanIs(BooleanField.LIKED, true),
            SmartPlaylistRule.NumberAtLeast(NumberField.PLAY_TIME_MS, 20_000),
        ))
        val definition = SmartPlaylistDefinition("night", "Night favorites", rule, limit = 1)
        assertEquals(listOf("1"), definition.evaluate(songs).map { it.id })
    }

    @Test fun localOnlyPolicyBlocksAllRemoteOperations() {
        val policy = LocalOnlyPolicy { true }
        assertFalse(policy.allowsNetwork())
        assertFalse(policy.allowsOnlineSearch())
        assertFalse(policy.allowsRemotePlayback())
        assertFalse(policy.allowsBackgroundSync())
        assertFalse(policy.allowsRemoteMetadata())
    }

    @Test fun adaptivePolicyUsesAvailableWindowBoundaries() {
        assertEquals(WindowWidthClass.COMPACT, AdaptiveWindowPolicy.fromWindow(599, 900).widthClass)
        assertEquals(WindowWidthClass.MEDIUM, AdaptiveWindowPolicy.fromWindow(600, 900).widthClass)
        assertEquals(WindowWidthClass.EXPANDED, AdaptiveWindowPolicy.fromWindow(840, 900).widthClass)
        assertTrue(AdaptiveWindowPolicy.fromWindow(900, 600).isLandscape)
        assertEquals(2, AdaptiveWindowPolicy.fromWindow(599, 900).columns)
        assertEquals(6, AdaptiveWindowPolicy.fromWindow(1200, 900).columns)
    }

    @Test fun appLockVerifierNeverAcceptsWrongPin() {
        val encoded = AppLockVerifier.create("1234".toCharArray(), java.security.SecureRandom(byteArrayOf(1, 2, 3)))
        assertTrue(AppLockVerifier.verify("1234".toCharArray(), encoded))
        assertFalse(AppLockVerifier.verify("4321".toCharArray(), encoded))
        assertTrue(encoded.startsWith("v1:"))
    }

    @Test fun backupManifestRoundTripsDigests() {
        val original = BackupManifest(
            appVersion = "8.2.7",
            databaseVersion = 38,
            entries = listOf(BackupEntryDigest("song.db", 12, "abc")),
        )
        assertEquals(original, BackupManifest.decode(original.encode()))
    }

    @Test fun socialBufferDeduplicatesOrdersAndBoundsMessages() {
        val buffer = SocialMessageBuffer(2)
        buffer.add(SocialChatMessage("b", "u", "User", "later", 20))
        buffer.add(SocialChatMessage("a", "u", "User", "first", 10))
        buffer.add(SocialChatMessage("a", "u", "User", "duplicate", 1))
        assertEquals(listOf("a", "b"), buffer.snapshot().map { it.id })
        buffer.add(SocialChatMessage("c", "u", "User", "last", 30))
        assertEquals(listOf("b", "c"), buffer.snapshot().map { it.id })
    }

    @Test fun collaborativeReducerIsIdempotentAndReportsFutureRevision() {
        val initial = CollaborativePlaylistState("p", "Shared")
        val add = CollaborativePlaylistOperation.Add("a", "alice", 1, 0, "song-a", 0)
        val future = CollaborativePlaylistOperation.Remove("f", "bob", 2, 99, "song-a")
        val once = CollaborativePlaylistReducer.merge(initial, listOf(add, future))
        val twice = CollaborativePlaylistReducer.merge(once.state, listOf(add, future))
        assertEquals(listOf("song-a"), once.state.songs)
        assertEquals(once.state, twice.state)
        assertEquals(1, once.conflicts.size)
    }

    @Test fun encryptedBackupRoundTripsAndRejectsWrongPassword() {
        val encrypted = EncryptedBackupArchive.encrypt("private backup".toByteArray(), "correct horse".toCharArray())
        assertEquals("private backup", String(EncryptedBackupArchive.decrypt(encrypted, "correct horse".toCharArray())))
        assertFalse(runCatching { EncryptedBackupArchive.decrypt(encrypted, "wrong pass".toCharArray()) }.isSuccess)
    }

    @Test fun personalExportRedactsSecretsAndIsDeterministic() {
        val redacted = PersonalDataExportDocument.redactSettings(
            mapOf("theme" to "blue", "cookie" to "secret", "app_lock_verifier" to "hash"),
        )
        assertEquals("blue", redacted["theme"])
        assertEquals(null, redacted["cookie"])
        val document = PersonalDataExportDocument(
            generatedAtEpochMs = 1,
            sections = mapOf(PersonalExportSection.SETTINGS to listOf(PersonalExportRow(redacted))),
        )
        assertTrue(document.renderJson().contains("\"formatVersion\":1"))
        assertFalse(document.renderJson().contains("secret"))
    }

    @Test fun listeningIntelligenceRanksArtistsByMinutesAndTracksCompletion() {
        val insights = ListeningIntelligence.artists(
            listOf(
                ListeningSample("s1", "a", "Artist", null, null, 1, 120_000, 120_000, true),
                ListeningSample("s2", "a", "Artist", null, null, 2, 60_000, 120_000, false),
            ),
        )
        assertEquals("a", insights.single().id)
        assertEquals(3, insights.single().minutes)
        assertEquals(50, insights.single().completionRate)
    }
}
