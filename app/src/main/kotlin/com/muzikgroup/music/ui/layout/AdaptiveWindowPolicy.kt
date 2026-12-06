package com.muzikgroup.music.ui.layout

import kotlin.math.max

/** Material-style width policy based on the actual available window, not physical screen size. */
enum class WindowWidthClass { COMPACT, MEDIUM, EXPANDED }

data class AdaptiveWindowPolicy(
    val widthClass: WindowWidthClass,
    val isLandscape: Boolean,
    val showNavigationRail: Boolean,
    val columns: Int,
) {
    val isLargeScreen: Boolean get() = widthClass != WindowWidthClass.COMPACT

    companion object {
        fun fromWindow(widthDp: Int, heightDp: Int): AdaptiveWindowPolicy {
            val safeWidth = max(0, widthDp)
            val safeHeight = max(0, heightDp)
            val widthClass = when {
                safeWidth >= 840 -> WindowWidthClass.EXPANDED
                safeWidth >= 600 -> WindowWidthClass.MEDIUM
                else -> WindowWidthClass.COMPACT
            }
            return AdaptiveWindowPolicy(
                widthClass = widthClass,
                isLandscape = safeWidth > safeHeight,
                showNavigationRail = widthClass != WindowWidthClass.COMPACT,
                columns = when (widthClass) {
                    WindowWidthClass.COMPACT -> 2
                    WindowWidthClass.MEDIUM -> 4
                    WindowWidthClass.EXPANDED -> 6
                },
            )
        }
    }
}
