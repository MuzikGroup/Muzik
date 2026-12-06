package com.muzikgroup.music.utils

/** Central decision point for explicit offline-first/local-only behavior. */
class LocalOnlyPolicy(private val enabled: () -> Boolean) {
    fun isEnabled(): Boolean = enabled()

    fun allowsNetwork(): Boolean = !isEnabled()

    fun allowsOnlineSearch(): Boolean = allowsNetwork()

    fun allowsRemotePlayback(): Boolean = allowsNetwork()

    fun allowsBackgroundSync(): Boolean = allowsNetwork()

    fun allowsRemoteMetadata(): Boolean = allowsNetwork()
}
