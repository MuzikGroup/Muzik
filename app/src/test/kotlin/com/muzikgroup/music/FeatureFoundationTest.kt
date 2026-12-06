package com.muzikgroup.music

import com.muzikgroup.music.backup.BackupEntryDigest
import com.muzikgroup.music.backup.BackupManifest
import com.muzikgroup.music.listentogether.SocialChatMessage
import com.muzikgroup.music.listentogether.SocialMessageBuffer
import com.muzikgroup.music.playlist.BooleanField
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
}
