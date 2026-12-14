/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.ui.component.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.muzikgroup.music.R

/**
 * Heart icon with a spring "pop" and a haptic tick whenever the like state
 * flips. Used by the player, mini-player and any other bare like toggle so
 * every heart in the app reacts the same way.
 *
 * The first composition is skipped on purpose: a song that opens already
 * liked must not pulse the heart.
 */
@Composable
fun PopLikeIcon(
    isFavorite: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    val haptic = LocalHapticFeedback.current
    val scale = remember { Animatable(1f) }
    var observedOnce by remember { mutableStateOf(false) }

    LaunchedEffect(isFavorite) {
        if (!observedOnce) {
            observedOnce = true
            return@LaunchedEffect
        }
        if (isFavorite) {
            haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
            scale.snapTo(0.55f)
            scale.animateTo(
                1f,
                spring(dampingRatio = 0.4f, stiffness = 320f),
            )
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
        }
    }

    Icon(
        painter = painterResource(if (isFavorite) R.drawable.favorite else R.drawable.favorite_border),
        contentDescription = null,
        tint = tint,
        modifier =
            modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
    )
}
