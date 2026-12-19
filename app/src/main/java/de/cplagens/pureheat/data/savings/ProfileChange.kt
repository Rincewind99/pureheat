/*
 * PureHeat – Copyright 2026 Christian Plagens
 * Licensed under the Apache License, Version 2.0 (see LICENSE.md).
 * SPDX-License-Identifier: Apache-2.0
 */
package de.cplagens.pureheat.data.savings

import de.cplagens.pureheat.data.comfort.ComfortDay
import de.cplagens.pureheat.data.comfort.ComfortEvaluation
import de.cplagens.pureheat.data.comfort.ComfortReview
import de.cplagens.pureheat.data.comfort.ProfileScore
import de.cplagens.pureheat.data.history.RoomSample
import de.cplagens.pureheat.data.history.WeatherSample
import de.cplagens.pureheat.data.model.SimParams
import de.cplagens.pureheat.hmip.ProfileDay
import de.cplagens.pureheat.hmip.Weekday
import java.time.ZoneId

/** The profile before the last save and the current one, both simulated over the last week. */
data class ProfileChangeResult(
    val before: ProfileScore,
    val after: ProfileScore,
    /** Comfort windows are set for the room, so [ProfileScore.comfortKept] means something. */
    val hasComfort: Boolean,
    /** True if no outdoor temperature was recorded in the week ([ComfortReview.FALLBACK_OUTSIDE] was used). */
    val outsideEstimated: Boolean,
) {
    /** Relative change of the valve hours (after vs. before), null if the old profile hardly heated. */
    val valveChange: Double? get() = if (before.valveHours < MIN_VALVE_HOURS) null else after.valveHours / before.valveHours - 1

    companion object {
        const val MIN_VALVE_HOURS = 1.0
    }
}

/**
 * Step 7: "what did the last profile change bring?" Simulates the version before the last save
 * and the current one with the room model over the same week (measured outdoor temperature, the
 * room's measured temperature at the start). Model against model, so the weather and the model
 * error cancel out; only the profile differs. Pure Kotlin; nothing is written anywhere.
 */
object ProfileChange {
    fun lastWeek(
        before: Map<Weekday, ProfileDay>,
        after: Map<Weekday, ProfileDay>,
        comfort: Map<Weekday, ComfortDay>,
        params: SimParams,
        weather: List<WeatherSample>,
        roomSamples: List<RoomSample>,
        now: Long,
        zone: ZoneId,
    ): ProfileChangeResult? {
        if (before.isEmpty() || after.isEmpty()) return null
        // Days the backup couldn't be read for count as unchanged.
        val old = after + before
        if (old == after) return null
        val start = now - ComfortReview.WEEK_MS
        val outside = ComfortReview.Outside.of(weather, start, now)
        val startTemperature = ComfortReview.startTemperature(roomSamples, old, start, zone)
        val score = { p: Map<Weekday, ProfileDay> ->
            ComfortEvaluation.score(p, comfort, params, startTemperature, start, now, outside::at, zone)
        }
        return ProfileChangeResult(
            before = score(old),
            after = score(after),
            hasComfort = comfort.values.any { d -> d.windows.any { it.end > it.start } },
            outsideEstimated = outside.empty,
        )
    }
}
