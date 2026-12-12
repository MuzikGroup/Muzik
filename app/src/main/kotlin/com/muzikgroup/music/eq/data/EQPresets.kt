/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.eq.data

import androidx.annotation.StringRes
import com.muzikgroup.music.R

/**
 * Built-in one-tap EQ presets, rendered as quick-pick chips at the top of the
 * equalizer screen so people who never touch parametric sliders get value in a
 * single tap (Spotify has no EQ at all on most platforms).
 *
 * Each preset maps to a DETERMINISTIC [SavedEQProfile.id] (`preset_*`), so
 * re-applying a preset updates the same profile instead of piling up copies.
 * Presets are stored as regular custom profiles, which means they also appear
 * in the profile list and can be deleted like any other profile.
 */
enum class EQPreset(
    val id: String,
    @StringRes val labelRes: Int,
    val preamp: Double,
    val bands: List<ParametricEQBand>,
) {
    BASS_BOOST(
        id = "preset_bass_boost",
        labelRes = R.string.eq_preset_bass_boost,
        preamp = -1.5,
        bands = listOf(
            ParametricEQBand(frequency = 60.0, gain = 8.0, q = 0.7, filterType = FilterType.LSC),
            ParametricEQBand(frequency = 250.0, gain = 2.5, q = 1.0),
        ),
    ),
    VOCAL_CLARITY(
        id = "preset_vocal_clarity",
        labelRes = R.string.eq_preset_vocal,
        preamp = 0.0,
        bands = listOf(
            ParametricEQBand(frequency = 180.0, gain = -2.5, q = 1.0),
            ParametricEQBand(frequency = 2500.0, gain = 3.0, q = 1.2),
            ParametricEQBand(frequency = 5000.0, gain = 2.0, q = 1.5),
        ),
    ),
    ROCK(
        id = "preset_rock",
        labelRes = R.string.eq_preset_rock,
        preamp = -1.0,
        bands = listOf(
            ParametricEQBand(frequency = 80.0, gain = 4.5, q = 0.8, filterType = FilterType.LSC),
            ParametricEQBand(frequency = 450.0, gain = -1.5, q = 1.2),
            ParametricEQBand(frequency = 3500.0, gain = 3.0, q = 1.2),
            ParametricEQBand(frequency = 8000.0, gain = 2.0, q = 1.5),
        ),
    ),
    ELECTRONIC(
        id = "preset_electronic",
        labelRes = R.string.eq_preset_electronic,
        preamp = -1.5,
        bands = listOf(
            ParametricEQBand(frequency = 55.0, gain = 6.5, q = 0.7, filterType = FilterType.LSC),
            ParametricEQBand(frequency = 1000.0, gain = -2.0, q = 1.2),
            ParametricEQBand(frequency = 12000.0, gain = 4.0, q = 1.0, filterType = FilterType.HSC),
        ),
    ),
    ACOUSTIC(
        id = "preset_acoustic",
        labelRes = R.string.eq_preset_acoustic,
        preamp = 0.0,
        bands = listOf(
            ParametricEQBand(frequency = 300.0, gain = -1.5, q = 1.2),
            ParametricEQBand(frequency = 4000.0, gain = 2.5, q = 1.3),
            ParametricEQBand(frequency = 10000.0, gain = 2.0, q = 1.2, filterType = FilterType.HSC),
        ),
    ),
    PODCAST_VOICE(
        id = "preset_podcast_voice",
        labelRes = R.string.eq_preset_loudness,
        preamp = 0.0,
        bands = listOf(
            ParametricEQBand(frequency = 100.0, gain = 0.0, q = 0.7, filterType = FilterType.HPQ),
            ParametricEQBand(frequency = 2000.0, gain = 2.5, q = 1.0),
            ParametricEQBand(frequency = 8000.0, gain = 2.0, q = 1.2),
        ),
    ),
    ;

    /** Snapshot of the preset as a savable/activatable profile. Display names are filled by the caller. */
    fun toSavedProfile(displayName: String): SavedEQProfile = SavedEQProfile(
        id = id,
        name = displayName,
        deviceModel = displayName,
        bands = bands,
        preamp = preamp,
        source = "built-in preset",
        rig = "Muzik",
        isCustom = true,
        isActive = false,
    )
}
