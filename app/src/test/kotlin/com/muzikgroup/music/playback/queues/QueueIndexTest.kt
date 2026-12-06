package com.muzikgroup.music.playback.queues

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueIndexTest {
    @Test
    fun negativeIndexRestoresToFirstItem() {
        assertEquals(0, normalizeMediaItemIndex(-1, 3))
    }

    @Test
    fun staleIndexRestoresToLastAvailableItem() {
        assertEquals(2, normalizeMediaItemIndex(99, 3))
    }

    @Test
    fun emptyQueueAlwaysReturnsZero() {
        assertEquals(0, normalizeMediaItemIndex(4, 0))
    }

    @Test
    fun validIndexIsUnchanged() {
        assertEquals(1, normalizeMediaItemIndex(1, 3))
    }
}
