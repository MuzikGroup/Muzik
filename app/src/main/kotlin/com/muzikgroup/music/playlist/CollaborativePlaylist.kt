package com.muzikgroup.music.playlist

/** A deterministic operation that can be exchanged by a collaboration backend. */
sealed interface CollaborativePlaylistOperation {
    val operationId: String
    val actorId: String
    val lamport: Long
    val baseRevision: Long

    data class Add(
        override val operationId: String,
        override val actorId: String,
        override val lamport: Long,
        override val baseRevision: Long,
        val songId: String,
        val position: Int,
    ) : CollaborativePlaylistOperation

    data class Remove(
        override val operationId: String,
        override val actorId: String,
        override val lamport: Long,
        override val baseRevision: Long,
        val songId: String,
    ) : CollaborativePlaylistOperation

    data class Move(
        override val operationId: String,
        override val actorId: String,
        override val lamport: Long,
        override val baseRevision: Long,
        val songId: String,
        val position: Int,
    ) : CollaborativePlaylistOperation

    data class Rename(
        override val operationId: String,
        override val actorId: String,
        override val lamport: Long,
        override val baseRevision: Long,
        val name: String,
    ) : CollaborativePlaylistOperation
}

data class CollaborativePlaylistState(
    val playlistId: String,
    val name: String,
    val members: Set<String> = emptySet(),
    val songs: List<String> = emptyList(),
    val revision: Long = 0L,
    val appliedOperationIds: Set<String> = emptySet(),
)

data class CollaborativeConflict(
    val operationId: String,
    val expectedRevision: Long,
    val actualRevision: Long,
    val reason: String,
)

data class CollaborativeMergeResult(
    val state: CollaborativePlaylistState,
    val conflicts: List<CollaborativeConflict>,
)

/**
 * Applies operations in a stable order. The backend can persist the operation log and use the
 * same reducer on every client; duplicate operation IDs are ignored, making retries safe.
 */
object CollaborativePlaylistReducer {
    fun merge(
        initial: CollaborativePlaylistState,
        operations: Iterable<CollaborativePlaylistOperation>,
    ): CollaborativeMergeResult {
        var state = initial
        val conflicts = mutableListOf<CollaborativeConflict>()
        operations
            .filter { it.operationId !in state.appliedOperationIds }
            .sortedWith(compareBy<CollaborativePlaylistOperation> { it.lamport }.thenBy { it.actorId }.thenBy { it.operationId })
            .forEach { operation ->
                if (operation.baseRevision > state.revision) {
                    conflicts += CollaborativeConflict(
                        operation.operationId,
                        operation.baseRevision,
                        state.revision,
                        "Operation references a future revision",
                    )
                    return@forEach
                }
                val songs = state.songs.toMutableList()
                when (operation) {
                    is CollaborativePlaylistOperation.Add -> {
                        if (operation.songId !in songs) songs.add(operation.position.coerceIn(0, songs.size), operation.songId)
                    }
                    is CollaborativePlaylistOperation.Remove -> songs.removeAll { it == operation.songId }
                    is CollaborativePlaylistOperation.Move -> {
                        if (songs.remove(operation.songId)) songs.add(operation.position.coerceIn(0, songs.size), operation.songId)
                    }
                    is CollaborativePlaylistOperation.Rename -> if (operation.name.isNotBlank()) {
                        state = state.copy(name = operation.name.trim())
                    }
                }
                state = state.copy(
                    songs = songs,
                    revision = state.revision + 1,
                    appliedOperationIds = state.appliedOperationIds + operation.operationId,
                )
            }
        return CollaborativeMergeResult(state, conflicts)
    }
}
