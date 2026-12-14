/*
 * PureHeat – Copyright 2026 Christian Plagens
 * Licensed under the Apache License, Version 2.0 (see LICENSE.md).
 * SPDX-License-Identifier: Apache-2.0
 */
package de.cplagens.pureheat.data.history

import kotlin.math.abs
import kotlin.math.exp

/**
 * A stretch in which a window was most likely open, detected from the temperature curve
 * (there are no window contacts). [end] is null while the window still seems to be open.
 */
data class WindowEvent(
    val start: Long,
    val end: Long?,
    val startTemperature: Double,
    /** Lowest temperature reached while open. */
    val minTemperature: Double,
    /** Humidity drop at the opening in %rH, if humidity was recorded. */
    val humidityDrop: Int?,
    /**
     * True if the closing was actually seen (temperature rose again). Otherwise [end] is only
     * the last moment we know it was still open (gap in the data, time limit).
     */
    val closeDetected: Boolean = false,
    /** How long the valve was open while the window was open (heat lost to the outside), in ms. */
    val heatingMs: Long = 0,
) {
    val drop: Double get() = startTemperature - minTemperature

    /** Heating minutes worth a hint, else null (a few minutes are only the valve settling). */
    val heatingMinutesWorthAHint: Int? get() = (heatingMs / 60_000L).toInt().takeIf { it >= MIN_HEATING_HINT_MINUTES }

    companion object {
        const val MIN_HEATING_HINT_MINUTES = 15
    }
}

/**
 * Heuristic window detection for floor-heated rooms, where the temperature otherwise changes
 * only slowly:
 * - **opened:** valve closed and the room falls by ≥ 0.3 K at ≥ 0.6 K/h (or by ≥ 0.5 K between two
 *   samples). With humidity, the *absolute* humidity must also fall by ≥ 0.3 g/m³ – outside air in
 *   the heating season is drier – and a fall of ≥ 0.6 g/m³ already counts at ≥ 0.2 K. Relative
 *   humidity alone misleads: it rises when the air cools, even with a window open. The humidity
 *   only counts while the outside air is known to be clearly drier ([DRY_OUTSIDE]; or unknown) –
 *   on mild, wet days airing barely changes it, then only the temperature rules apply;
 * - **closed:** the temperature rises again by ≥ 0.2 K above the lowest point with the valve still
 *   closed (the air warms up from walls and floor). While heating – the morning heating often
 *   starts with the window still open – only a rise of ≥ 0.5 K that is still going on at ≥ 0.5 K/h
 *   (against an open window the heating only creeps up), or the absolute humidity coming back
 *   (≥ 0.6 g/m³ between two samples) counts. Otherwise the event ends at a long gap / > 16 h;
 * - **not closed after all:** a tilted window at night lets the temperature wobble by 0.2 K; if it
 *   falls below the lowest point again within 3 h, the window was still open and the event goes on;
 * - **faster than the model:** once the room's heat loss k is known, a fall of ≥ 0.3 K at
 *   ≥ [MODEL_FACTOR]× the rate the model expects (k·(T − Tₐ), at least [MIN_MODEL_RATE]) also counts
 *   as opened – airing on a mild day or a tilted window cools slower than 0.6 K/h but still far
 *   faster than walls and floor let the heat out;
 * - **in several small steps:** the sensor may report an opening as 0.2 + 0.2 K. Over a falling
 *   stretch (valve closed, at most [FALL_WINDOW_MS]) the total drop counts if it is ≥ 0.4 K, the
 *   room keeps falling *after* the first step by ≥ [MIN_FOLLOW_DROP] at ≥ [MIN_STEPS_RATE] (or the
 *   model rate) and the whole fall, timed from the last sample before it, is that fast too. The
 *   first step alone is ambiguous (see below), the following ones are not;
 * - **while heating:** with the valve open (or just opening) only a clear drop of ≥ [HEATING_DROP] at
 *   ≥ [HEATING_DROP_RATE] that takes the room below its lowest value of the hour before counts – not
 *   the air of a shower or the sun cooling back down.
 *
 * Some sensors only report changes of ~0.3–0.4 K, so after hours of the same value a slow cooling
 * shows up as one sudden step. The rate is therefore taken since the value *first appeared*, not
 * since the previous sample – this also makes it independent of how often we poll.
 * Pure Kotlin so it can move to a JVM module later.
 */
object WindowDetector {
    const val MIN_DROP = 0.3
    const val MIN_DROP_RATE = 0.6
    /** g/m³; humidity comes in whole %rH, so 1 % ≈ 0.2 g/m³ is the noise. */
    const val MIN_ABS_HUMIDITY_DROP = 0.3
    const val ABS_HUMIDITY_DROP = 0.6
    const val HUMIDITY_MIN_TEMP_DROP = 0.2
    /** g/m³ the outside air must be drier than the room for the humidity to tell anything. */
    const val DRY_OUTSIDE = 1.5
    /** Outside values further away than this from a room sample are not used. */
    private const val OUTSIDE_MAX_AGE_MS = 2 * 3_600_000L
    /** A drop this large between two samples counts even right after a long stretch of the same value. */
    const val STRONG_DROP = 0.5
    /** Cooling this many times faster than the room model expects means an open window. */
    const val MODEL_FACTOR = 3.0
    /** K/h; below this the model criterion never fires (small indoor/outdoor difference, sensor steps). */
    const val MIN_MODEL_RATE = 0.3
    const val RECOVERY_RISE = 0.2
    /** With the valve open the room warms even with the window open: it takes a clearer rise. */
    const val HEATING_RECOVERY_RISE = 0.5
    /** K/h in the last step: against an open window the heating only creeps up slowly. */
    const val HEATING_RECOVERY_RATE = 0.5
    /** A "closed" followed this soon by a fall below the lowest point was only a wobble. */
    const val REOPEN_MS = 3 * 3_600_000L
    const val MAX_STEP_MS = 75 * 60_000L
    const val MAX_OPEN_MS = 16 * 3_600_000L
    /** How far back a fall in several small steps may start. */
    const val FALL_WINDOW_MS = 3 * 3_600_000L
    /** After the first step of a fall in small steps the room must fall at least this much more. */
    const val MIN_FOLLOW_DROP = 0.2
    /** Total drop over several small steps; 0.3 K in 0.1 K steps is still within normal cooling noise. */
    const val MIN_STEPS_DROP = 0.4
    /**
     * K/h for a fall in small steps: a room right after the heating stops can fall steadily at
     * ~0.6 K/h, which in 0.1–0.2 K steps looks the same; an opening is faster.
     */
    const val MIN_STEPS_RATE = 0.8
    /** Drop with the valve open that counts as opened (floor heating can't hold the room, but rarely fails this fast). */
    const val HEATING_DROP = 0.5
    /** K/h for [HEATING_DROP]. */
    const val HEATING_DROP_RATE = 1.0
    /** With the valve open the room must also fall this far below its lowest value of the last [RECENT_MS]. */
    const val HEATING_BELOW_RECENT = 0.3
    private const val RECENT_MS = 3_600_000L
    private const val CLOSED = 0.05

    /** Temperature differences rounded to 0.01 K, so 21.4 − 21.2 (0.1999… in Double) counts as 0.2. */
    private fun diff(a: Double, b: Double) = Math.round((a - b) * 100) / 100.0

    /** Water vapour in g/m³ from °C and %rH (Magnus formula). */
    fun absoluteHumidity(temperature: Double, relativeHumidity: Int): Double {
        val saturation = 6.112 * exp(17.67 * temperature / (temperature + 243.5)) // hPa
        return saturation * relativeHumidity * 2.1674 / (273.15 + temperature)
    }

    /**
     * Lookup of the outside water vapour (g/m³) at a time: the nearest of [weather] (any order)
     * within 2 h, otherwise null.
     */
    fun outsideHumidity(weather: List<WeatherSample>): (Long) -> Double? = nearest(weather) { it.outsideAbsHumidity }

    /**
     * Cooling rate in K/h the room model expects with the valve closed at a time and room
     * temperature: k·(T − Tₐ) with the outside temperature of [weather] (nearest within 2 h).
     * Without [k] (model still learning) it always gives null, so only the fixed rules apply.
     */
    fun expectedCooling(k: Double?, weather: List<WeatherSample>): (Long, Double) -> Double? {
        if (k == null) return { _, _ -> null }
        val outside = nearest(weather) { it.outsideTemperature }
        return { t, temperature -> outside(t)?.let { k * (temperature - it) } }
    }

    private fun nearest(weather: List<WeatherSample>, value: (WeatherSample) -> Double?): (Long) -> Double? {
        val known = weather.filter { value(it) != null }.sortedBy { it.timestamp }
        val times = LongArray(known.size) { known[it].timestamp }
        return lookup@{ t ->
            if (known.isEmpty()) return@lookup null
            val i = times.binarySearch(t).let { if (it >= 0) it else -it - 1 }
            val nearest = listOfNotNull(known.getOrNull(i - 1), known.getOrNull(i)).minBy { abs(it.timestamp - t) }
            value(nearest)?.takeIf { abs(nearest.timestamp - t) <= OUTSIDE_MAX_AGE_MS }
        }
    }

    /**
     * [samples] of one room, sorted by time. [outsideHumidity] gives the outside water vapour in
     * g/m³ at a time (see [outsideHumidity]); null = unknown. [expectedCooling] gives the cooling
     * rate the room model expects (see [expectedCooling]); null = no model yet.
     */
    fun detect(
        samples: List<RoomSample>,
        outsideHumidity: (Long) -> Double? = { null },
        expectedCooling: (Long, Double) -> Double? = { _, _ -> null },
    ): List<WindowEvent> {
        val events = mutableListOf<WindowEvent>()
        var open: WindowEvent? = null
        // Since when the temperature of `a` has been reported unchanged.
        var runTemperature: Double? = null
        var runStart = 0L
        // Last event closed by a rise, while it may still turn out to be a wobble.
        var lastClosed: WindowEvent? = null
        // First sample of the current stretch with the valve closed and the temperature not rising.
        var fallStart = 0

        for (i in 1 until samples.size) {
            val a = samples[i - 1]
            val b = samples[i]
            val ta0 = a.actualTemperature
            val tb0 = b.actualTemperature
            if (ta0 == null || tb0 == null || b.timestamp - a.timestamp > MAX_STEP_MS ||
                valveOpen(a) || valveOpen(b) || diff(tb0, ta0) > 0
            ) fallStart = i
            if (a.actualTemperature != runTemperature) {
                runTemperature = a.actualTemperature
                runStart = a.timestamp
            }
            val ta = a.actualTemperature ?: continue
            val tb = b.actualTemperature ?: continue
            val step = b.timestamp - a.timestamp
            val current = open

            if (current != null) {
                val heating = (b.valvePosition ?: 0.0) > CLOSED
                val tooLong = b.timestamp - current.start > MAX_OPEN_MS
                // Measured from the lowest point, so a slow rise over several samples counts too.
                val rise = diff(tb, minOf(current.minTemperature, ta))
                val closed = if (heating) {
                    // Since the value first appeared, as for the opening: 0.1 K in 10 min is no rate.
                    val rate = diff(tb, ta) / ((b.timestamp - runStart) / 3_600_000.0)
                    (rise >= HEATING_RECOVERY_RISE && rate >= HEATING_RECOVERY_RATE) ||
                        (humidityRise(a, ta, b, tb) ?: 0.0) >= ABS_HUMIDITY_DROP
                } else {
                    rise >= RECOVERY_RISE
                }
                when {
                    step > 2 * MAX_STEP_MS || tooLong -> {
                        // We can't tell when it was closed; end at the last sample we trust.
                        events += current.copy(end = a.timestamp)
                        open = null
                    }
                    closed -> {
                        val event = current.copy(
                            end = b.timestamp,
                            minTemperature = minOf(current.minTemperature, ta),
                            closeDetected = true,
                        )
                        events += event
                        lastClosed = event
                        open = null
                    }
                    else -> open = current.copy(
                        minTemperature = minOf(current.minTemperature, tb),
                        heatingMs = current.heatingMs + if (heating) step else 0L,
                    )
                }
                continue
            }

            val closed = lastClosed
            if (closed != null) {
                if (step > MAX_STEP_MS || b.timestamp - closed.end!! > REOPEN_MS) {
                    lastClosed = null
                } else if (diff(closed.minTemperature, tb) > 0) {
                    // Below the lowest point again: the window was never closed.
                    events.removeAt(events.lastIndex)
                    open = closed.copy(end = null, closeDetected = false, minTemperature = tb)
                    lastClosed = null
                    continue
                }
            }
            if (step > MAX_STEP_MS) continue
            val start = if (valveOpen(a) || valveOpen(b)) {
                a.takeIf { opensWhileHeating(samples, i, ta, runStart, tb, outsideHumidity) }
            } else if (opensInOneStep(a, ta, runStart, b, tb, outsideHumidity, expectedCooling)) a
            else opensInSmallSteps(samples, fallStart, i, tb, outsideHumidity, expectedCooling)
            if (start != null) {
                val humidityDrop = if (start.humidity != null && b.humidity != null) start.humidity - b.humidity else null
                lastClosed = null
                open = WindowEvent(
                    start = start.timestamp,
                    end = null,
                    startTemperature = start.actualTemperature!!,
                    minTemperature = tb,
                    humidityDrop = humidityDrop?.takeIf { it > 0 },
                )
            }
        }
        open?.let { events += it }
        return events
    }

    private fun valveOpen(s: RoomSample) = (s.valvePosition ?: 1.0) > CLOSED

    /**
     * Absolute humidity drop from [a] to [b] in g/m³ if it tells something (the outside air is
     * clearly drier than the room, or unknown); null otherwise or without humidity.
     */
    private fun usableAbsDrop(a: RoomSample, ta: Double, b: RoomSample, tb: Double, outsideHumidity: (Long) -> Double?): Double? {
        val inside = a.humidity?.let { absoluteHumidity(ta, it) } ?: return null
        val hb = b.humidity ?: return null
        val outside = outsideHumidity(a.timestamp)
        if (outside != null && inside - outside < DRY_OUTSIDE) return null
        return inside - absoluteHumidity(tb, hb)
    }

    /** True if the room fell fast enough to count as opened at [rate] K/h (fixed or model rule). */
    private fun fastEnough(
        rate: Double,
        t: Long,
        temperature: Double,
        expectedCooling: (Long, Double) -> Double?,
        fixedRate: Double = MIN_DROP_RATE,
    ) = rate >= fixedRate - 1e-9 || expectedCooling(t, temperature)?.let { expected ->
            rate >= maxOf(MODEL_FACTOR * expected, MIN_MODEL_RATE)
        } == true

    /** Opening between two neighbouring samples; [since] = when the value of [a] first appeared. */
    private fun opensInOneStep(
        a: RoomSample,
        ta: Double,
        since: Long,
        b: RoomSample,
        tb: Double,
        outsideHumidity: (Long) -> Double?,
        expectedCooling: (Long, Double) -> Double?,
    ): Boolean {
        val drop = diff(ta, tb)
        val absDrop = usableAbsDrop(a, ta, b, tb, outsideHumidity)
        // No drier outside air came in: cooling without a window (or a sensor step).
        if (absDrop != null && absDrop < MIN_ABS_HUMIDITY_DROP) return false
        val rateSinceChange = drop / ((b.timestamp - since) / 3_600_000.0)
        val byRate = drop >= MIN_DROP && fastEnough(rateSinceChange, a.timestamp, ta, expectedCooling)
        val byHumidity = absDrop != null && absDrop >= ABS_HUMIDITY_DROP && drop >= HUMIDITY_MIN_TEMP_DROP
        val byStrongDrop = drop >= STRONG_DROP && drop / ((b.timestamp - a.timestamp) / 3_600_000.0) >= MIN_DROP_RATE
        return byRate || byHumidity || byStrongDrop
    }

    /**
     * Opening between [samples] i−1 and [i] with the valve open (or opening – the thermostat often
     * reacts to the cold air): floor heating warms far too slowly to stop the fall, but it may also
     * be the air from a shower or the sun cooling back down. So only a clear, fast drop counts
     * ([HEATING_DROP] at [HEATING_DROP_RATE], rate since the value first appeared) that also takes the
     * room ≥ [HEATING_BELOW_RECENT] below its lowest value of the hour before; humidity veto as usual.
     */
    private fun opensWhileHeating(
        samples: List<RoomSample>,
        i: Int,
        ta: Double,
        since: Long,
        tb: Double,
        outsideHumidity: (Long) -> Double?,
    ): Boolean {
        val a = samples[i - 1]
        val b = samples[i]
        val drop = diff(ta, tb)
        if (drop < HEATING_DROP) return false
        if (drop / ((b.timestamp - since) / 3_600_000.0) < HEATING_DROP_RATE - 1e-9) return false
        val absDrop = usableAbsDrop(a, ta, b, tb, outsideHumidity)
        if (absDrop != null && absDrop < MIN_ABS_HUMIDITY_DROP) return false
        var recentMin = ta
        for (j in i - 2 downTo 0) {
            val s = samples[j]
            if (a.timestamp - s.timestamp > RECENT_MS) break
            s.actualTemperature?.let { recentMin = minOf(recentMin, it) }
        }
        return diff(recentMin, tb) >= HEATING_BELOW_RECENT
    }

    /**
     * Opening spread over several small steps within the falling stretch [fallStart]..[i]: the
     * latest sample before a step down from which the room fell ≥ [MIN_STEPS_DROP] in total and, after
     * that first step, by ≥ [MIN_FOLLOW_DROP], both at an opening rate. Null if there is none.
     */
    private fun opensInSmallSteps(
        samples: List<RoomSample>,
        fallStart: Int,
        i: Int,
        tb: Double,
        outsideHumidity: (Long) -> Double?,
        expectedCooling: (Long, Double) -> Double?,
    ): RoomSample? {
        val b = samples[i]
        for (j in i - 2 downTo fallStart) {
            val anchor = samples[j]
            if (b.timestamp - anchor.timestamp > FALL_WINDOW_MS) return null
            val t0 = anchor.actualTemperature ?: return null
            val next = samples[j + 1]
            val t1 = next.actualTemperature ?: return null
            if (diff(t0, t1) <= 0) continue // no step down right after this sample
            val total = diff(t0, tb)
            if (total < MIN_STEPS_DROP) continue
            val follow = diff(t1, tb)
            if (follow < MIN_FOLLOW_DROP) continue
            val absDrop = usableAbsDrop(anchor, t0, b, tb, outsideHumidity)
            if (absDrop != null && absDrop < MIN_ABS_HUMIDITY_DROP) continue
            // The first step may be a slow cooling the sensor reports late, so the rest must be fast
            // on its own; and the whole fall too, measured from the last sample before it (with
            // fine sensor steps a single step timed from its first sample looks too fast).
            val followRate = follow / ((b.timestamp - next.timestamp) / 3_600_000.0)
            val totalRate = total / ((b.timestamp - anchor.timestamp) / 3_600_000.0)
            if (fastEnough(followRate, next.timestamp, t1, expectedCooling, MIN_STEPS_RATE) &&
                fastEnough(totalRate, anchor.timestamp, t0, expectedCooling, MIN_STEPS_RATE)
            ) return anchor
        }
        return null
    }

    /** Rise of the absolute humidity from [a] to [b] in g/m³; null without humidity. */
    private fun humidityRise(a: RoomSample, ta: Double, b: RoomSample, tb: Double): Double? {
        val ha = a.humidity ?: return null
        val hb = b.humidity ?: return null
        return absoluteHumidity(tb, hb) - absoluteHumidity(ta, ha)
    }

    /**
     * The same samples with the valve blanked out inside [events], so [HistoryAnalysis.phases]
     * doesn't treat an open window as normal heat loss.
     */
    fun withoutWindowTimes(samples: List<RoomSample>, events: List<WindowEvent>): List<RoomSample> =
        if (events.isEmpty()) samples else samples.map { s ->
            val inside = events.any { e -> s.timestamp >= e.start && s.timestamp <= (e.end ?: Long.MAX_VALUE) }
            if (inside) s.copy(valvePosition = null) else s
        }
}
