/*
 * PureHeat – Copyright 2026 Christian Plagens
 * Licensed under the Apache License, Version 2.0 (see LICENSE.md).
 * SPDX-License-Identifier: Apache-2.0
 */
package de.cplagens.pureheat.data.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowDetectorTest {
    private val quarter = 15 * 60_000L

    private fun s(i: Int, t: Double, valve: Double = 0.0, rh: Int? = null) = RoomSample("r", i * quarter, t, 15.0, valve, rh)

    @Test
    fun detectsOpeningAndClosing() {
        // Stable, window opened (−0.5 K in 15 min), keeps cooling, closed (air warms up again).
        val temps = listOf(23.2, 23.2, 23.2, 22.7, 22.3, 22.0, 21.8, 21.6, 21.5, 21.8, 22.0)
        val events = WindowDetector.detect(temps.mapIndexed { i, t -> s(i, t) })
        val e = events.single()
        assertEquals(2 * quarter, e.start)
        assertEquals(9 * quarter, e.end)
        assertEquals(1.7, e.drop, 1e-9)
        assertTrue(e.closeDetected)
    }

    @Test
    fun slowCoolingIsNoWindow() {
        // Normal night cooling with the window closed: ~0.2 K/h.
        val samples = (0..32).map { s(it, 23.0 - it * 0.05) }
        assertTrue(WindowDetector.detect(samples).isEmpty())
    }

    @Test
    fun stillOpenAtTheEnd() {
        val temps = listOf(22.0, 22.0, 21.4, 21.1, 20.9)
        val e = WindowDetector.detect(temps.mapIndexed { i, t -> s(i, t) }).single()
        assertNull(e.end)
    }

    @Test
    fun humidityDropHelpsWithSmallTemperatureDrop() {
        val samples = listOf(s(0, 22.0, rh = 55), s(1, 21.75, rh = 48), s(2, 21.6, rh = 47))
        val e = WindowDetector.detect(samples).single()
        assertEquals(7, e.humidityDrop)
    }

    @Test
    fun slowFallWhileHeatingIsNoWindow() {
        // Valve open, floor still warming up: the room falls a bit further, slowly.
        val temps = listOf(21.0, 20.9, 20.8, 20.7, 20.6, 20.5)
        assertTrue(WindowDetector.detect(temps.mapIndexed { i, t -> s(i, t, valve = 1.0) }).isEmpty())
    }

    @Test
    fun fastDropWhileHeatingIsAWindow() {
        val samples = listOf(s(0, 22.0, valve = 0.6), s(1, 22.0, valve = 0.6), s(2, 21.4, valve = 0.6), s(3, 21.1, valve = 0.8))
        val e = WindowDetector.detect(samples).single()
        assertEquals(quarter, e.start)
        assertEquals(0.9, e.drop, 1e-9)
    }

    @Test
    fun valveOpeningBecauseOfTheColdAirIsAWindow() {
        // The thermostat opens the valve in reaction to the falling temperature.
        val samples = listOf(s(0, 22.0), s(1, 22.0), s(2, 21.4, valve = 1.0), s(3, 21.2, valve = 1.0))
        assertEquals(quarter, WindowDetector.detect(samples).single().start)
    }

    @Test
    fun showerAirCoolingBackWhileHeatingIsNoWindow() {
        // Shower warms the air by 0.8 K, then it falls back to where it was: no opening.
        val temps = listOf(22.0, 22.0, 22.8, 22.2, 22.0)
        assertTrue(WindowDetector.detect(temps.mapIndexed { i, t -> s(i, t, valve = 1.0) }).isEmpty())
    }

    @Test
    fun heatingStartDoesNotEndEvent() {
        // Morning heating starts with the window still open: the room keeps falling.
        val samples = listOf(s(0, 22.0), s(1, 21.4), s(2, 21.0), s(3, 20.8, valve = 1.0), s(4, 20.6, valve = 1.0))
        val e = WindowDetector.detect(samples).single()
        assertNull(e.end)
        assertEquals(20.6, e.minTemperature, 1e-9)
    }

    @Test
    fun whileHeatingOnlyAClearRiseCloses() {
        // Real morning (2026-11-09, room 1): heating from 04:40, window closed after 07:00.
        val temps = listOf(22.0, 21.4, 21.0, 20.6, 20.0, 20.0, 20.3, 20.3, 20.6)
        val samples = temps.mapIndexed { i, t -> s(i, t, valve = if (i >= 3) 1.0 else 0.0) }
        val e = WindowDetector.detect(samples).single()
        assertEquals(8 * quarter, e.end)
        assertTrue(e.closeDetected)
        // Valve open in samples 3–7; the closing step itself doesn't count: 5 quarters.
        assertEquals(5 * quarter, e.heatingMs)
        assertEquals(75, e.heatingMinutesWorthAHint)
    }

    @Test
    fun noHeatingHintWithoutHeating() {
        val temps = listOf(23.2, 23.2, 23.2, 22.7, 22.3, 22.0, 21.8, 21.6, 21.5, 21.8, 22.0)
        val e = WindowDetector.detect(temps.mapIndexed { i, t -> s(i, t) }).single()
        assertEquals(0L, e.heatingMs)
        assertNull(e.heatingMinutesWorthAHint)
    }

    @Test
    fun whileHeatingASlowCreepIsNoClosing() {
        // Real morning (2026-11-09, room 2): the heating creeps up 0.5 K in 80 min against the open window.
        val samples = listOf(
            m(0, 21.0), m(30, 20.4), m(100, 19.4).copy(valvePosition = 1.0), m(120, 19.8).copy(valvePosition = 1.0),
            m(160, 19.8).copy(valvePosition = 1.0), m(176, 19.9).copy(valvePosition = 1.0),
            m(206, 20.6).copy(valvePosition = 1.0),
        )
        assertEquals(206 * 60_000L, WindowDetector.detect(samples).single().end)
    }

    @Test
    fun whileHeatingReturningHumidityCloses() {
        val samples = listOf(
            s(0, 22.0, rh = 45), s(1, 21.4, rh = 40), s(2, 20.0, 1.0, rh = 38),
            s(3, 20.1, 1.0, rh = 38), s(4, 20.2, 1.0, rh = 43),
        )
        val e = WindowDetector.detect(samples).single()
        assertEquals(4 * quarter, e.end)
        assertTrue(e.closeDetected)
    }

    @Test
    fun smallWobbleAtNightIsNoClosing() {
        // Real night (2026-11-08, room 2): tilted window, +0.2 K wobble, then it keeps falling.
        val samples = listOf(
            m(0, 23.0), m(30, 22.7), m(45, 22.3), m(75, 21.4), m(90, 21.1), m(150, 21.1),
            m(210, 21.3), m(240, 21.1), m(300, 21.1), m(360, 20.8), m(420, 20.4),
        )
        val e = WindowDetector.detect(samples).single()
        assertNull(e.end)
        assertEquals(20.4, e.minTemperature, 1e-9)
    }

    @Test
    fun closingStaysWhenTheRoomDoesNotFallBelowItsLowAgain() {
        val temps = listOf(23.2, 23.2, 22.7, 22.3, 22.0, 22.2, 22.1, 22.0, 22.0)
        val e = WindowDetector.detect(temps.mapIndexed { i, t -> s(i, t) }).single()
        assertEquals(5 * quarter, e.end)
        assertTrue(e.closeDetected)
    }

    private fun m(minute: Int, t: Double, rh: Int? = null) = RoomSample("r", minute * 60_000L, t, 15.0, 0.0, rh)

    @Test
    fun sensorStepAfterLongFlatStretchIsNoWindow() {
        // Real evening (2026-11-06): the sensor reported 23.9 for ~4 h, then 23.5 at once with rising
        // humidity (slow cooling, no window). The window was really opened around minute 320.
        val samples = listOf(
            m(11, 23.9, 45), m(35, 23.9, 45), m(41, 23.9, 45), m(58, 23.9, 45), m(88, 23.9, 45),
            m(120, 23.9, 45), m(154, 23.9, 45), m(185, 23.9, 45), m(201, 23.9, 45), m(216, 23.9, 45),
            m(232, 23.9, 45), m(251, 23.5, 47), m(267, 23.5, 47), m(282, 23.5, 47), m(313, 23.5, 47),
            m(331, 23.2, 43), m(337, 23.2, 43),
        )
        val e = WindowDetector.detect(samples).single()
        assertEquals(313 * 60_000L, e.start)
        assertEquals(4, e.humidityDrop)
        assertNull(e.end)
    }

    @Test
    fun stepAfterFlatStretchWithoutHumidityIsNoWindow() {
        val samples = listOf(m(0, 22.0), m(60, 22.0), m(120, 22.0), m(135, 21.6))
        assertTrue(WindowDetector.detect(samples).isEmpty())
    }

    @Test
    fun strongDropAfterFlatStretchIsStillAWindow() {
        val samples = listOf(m(0, 22.0), m(60, 22.0), m(120, 22.0), m(135, 21.4))
        assertEquals(120 * 60_000L, WindowDetector.detect(samples).single().start)
    }

    @Test
    fun risingHumidityIsNoWindow() {
        val samples = listOf(s(0, 22.0, rh = 50), s(1, 21.4, rh = 55))
        assertTrue(WindowDetector.detect(samples).isEmpty())
    }

    @Test
    fun coolingWithoutDrierAirIsNoWindow() {
        // −0.6 K, %rH rises only because the air cooled: the absolute humidity stays the same.
        val samples = listOf(s(0, 22.0, rh = 50), s(1, 21.4, rh = 52))
        assertTrue(WindowDetector.detect(samples).isEmpty())
    }

    @Test
    fun drierAirCountsEvenIfRelativeHumidityRises() {
        // −1.2 K with 50 → 51 %rH is still ~0.5 g/m³ less water: outside air came in.
        val samples = listOf(s(0, 22.0, rh = 50), s(1, 20.8, rh = 51))
        assertEquals(0L, WindowDetector.detect(samples).single().start)
    }

    @Test
    fun humidOutsideAirFallsBackToTemperatureRules() {
        // Same samples as coolingWithoutDrierAirIsNoWindow, but outside 9 g/m³ vs. ~9.7 inside:
        // airing can't lower the humidity, so the fast temperature drop alone counts.
        val samples = listOf(s(0, 22.0, rh = 50), s(1, 21.4, rh = 52))
        assertEquals(0L, WindowDetector.detect(samples, outsideHumidity = { 9.0 }).single().start)
    }

    @Test
    fun dryOutsideAirKeepsTheHumidityRule() {
        val samples = listOf(s(0, 22.0, rh = 50), s(1, 21.4, rh = 52))
        assertTrue(WindowDetector.detect(samples, outsideHumidity = { 4.0 }).isEmpty())
    }

    @Test
    fun outsideHumidityLookupUsesTheNearestSampleWithinTwoHours() {
        val hour = 3_600_000L
        val weather = listOf(WeatherSample(0, 2.0, 4.0), WeatherSample(3 * hour, 3.0, 5.0), WeatherSample(4 * hour, 3.0, null))
        val at = WindowDetector.outsideHumidity(weather)
        assertEquals(4.0, at(hour)!!, 0.0)
        assertEquals(5.0, at(2 * hour)!!, 0.0)
        assertEquals(5.0, at(5 * hour)!!, 0.0)
        assertNull(at(6 * hour))
        assertNull(WindowDetector.outsideHumidity(emptyList())(0))
    }

    @Test
    fun absoluteHumidity() {
        assertEquals(8.65, WindowDetector.absoluteHumidity(20.0, 50), 0.05)
    }

    @Test
    fun closingSeenOverSeveralSmallRises() {
        // Dense sampling: the air warms up by 0.1 K per sample after closing.
        val temps = listOf(22.0, 22.0, 21.4, 21.2, 21.3, 21.4, 21.5)
        val e = WindowDetector.detect(temps.mapIndexed { i, t -> s(i, t) }).single()
        assertEquals(5 * quarter, e.end)
        assertTrue(e.closeDetected)
    }

    @Test
    fun windowTimesAreExcludedFromPhases() {
        val temps = listOf(23.2, 23.2, 22.7, 22.3, 22.0, 21.8, 21.9, 22.1)
        val samples = temps.mapIndexed { i, t -> s(i, t) }
        val cleaned = WindowDetector.withoutWindowTimes(samples, WindowDetector.detect(samples))
        assertEquals(null, cleaned[3].valvePosition)
        assertEquals(0.0, cleaned[0].valvePosition!!, 0.0)
    }

    // k·(T − Tₐ) = 0.008 · (22 − 7) ≈ 0.12 K/h expected; 3× ≈ 0.36 K/h.
    private val weather = listOf(WeatherSample(0, 7.0), WeatherSample(4 * 3_600_000L, 7.0))
    private val model: (Long, Double) -> Double? = WindowDetector.expectedCooling(0.008, weather)

    @Test
    fun coolingFarFasterThanTheModelIsAWindow() {
        // −0.3 K in 45 min = 0.4 K/h: below the fixed 0.6 K/h, but > 3× what the room normally loses.
        val samples = listOf(22.0, 22.0, 22.0, 21.7, 21.6).mapIndexed { i, t -> s(i, t) }
        assertTrue(WindowDetector.detect(samples).isEmpty())
        val e = WindowDetector.detect(samples, expectedCooling = model).single()
        assertEquals(2 * quarter, e.start)
    }

    @Test
    fun normalCoolingWithModelIsNoWindow() {
        // −0.3 K in 2 h (0.15 K/h): about what the model expects.
        val samples = (0..8).map { s(it, if (it < 8) 22.0 else 21.7) }
        assertTrue(WindowDetector.detect(samples, expectedCooling = model).isEmpty())
    }

    @Test
    fun openingInSmallStepsIsAWindow() {
        // Long flat stretch, then 0.2 + 0.2 K in 30 min: no single step counts, together they do.
        val samples = listOf(m(0, 22.0), m(60, 22.0), m(120, 22.0), m(135, 21.8), m(150, 21.6))
        val e = WindowDetector.detect(samples).single()
        assertEquals(120 * 60_000L, e.start)
        assertEquals(0.4, e.drop, 1e-9)
    }

    @Test
    fun slowStepsAfterTheFirstAreNoWindow() {
        // Sensor steps of 0.2 K every hour: 0.2 K/h after the first step is normal cooling.
        val samples = listOf(m(0, 22.0), m(60, 22.0), m(120, 21.8), m(150, 21.8), m(180, 21.6), m(240, 21.4))
        assertTrue(WindowDetector.detect(samples).isEmpty())
    }

    @Test
    fun smallStepsWithoutDrierAirAreNoWindow() {
        val samples = listOf(m(0, 22.0, 45), m(120, 22.0, 45), m(135, 21.8, 46), m(150, 21.6, 47))
        assertTrue(WindowDetector.detect(samples).isEmpty())
    }

    @Test
    fun smallStepsWithHeatingInBetweenAreNoWindow() {
        val samples = listOf(s(0, 22.0), s(1, 21.8, valve = 0.4), s(2, 21.6))
        assertTrue(WindowDetector.detect(samples).isEmpty())
    }

    @Test
    fun smallStepsFasterThanTheModelAreAWindow() {
        // 0.2 + 0.2 K, the second in 30 min (0.4 K/h): below the fixed 0.6 K/h.
        val samples = listOf(m(0, 22.0), m(60, 22.0), m(75, 21.8), m(105, 21.6))
        assertTrue(WindowDetector.detect(samples).isEmpty())
        // Leaky room on a frosty day: 3 × 0.008 · 21.8 ≈ 0.52 K/h, so 0.4 K/h is normal.
        val leaky = WindowDetector.expectedCooling(0.008, listOf(WeatherSample(0, 0.0)))
        assertTrue(WindowDetector.detect(samples, expectedCooling = leaky).isEmpty())
        // Well insulated room: 3 × 0.004 · 14.8 ≈ 0.18 K/h (floor 0.3 K/h), 0.4 K/h is a window.
        val tight = WindowDetector.expectedCooling(0.004, listOf(WeatherSample(0, 7.0)))
        assertEquals(60 * 60_000L, WindowDetector.detect(samples, expectedCooling = tight).single().start)
    }

    @Test
    fun modelCriterionNeedsKAndOutsideTemperature() {
        assertNull(WindowDetector.expectedCooling(null, weather)(0, 22.0))
        assertNull(WindowDetector.expectedCooling(0.008, emptyList())(0, 22.0))
        assertEquals(0.12, model(0, 22.0)!!, 1e-9)
        // Mild day, small indoor/outdoor difference: the floor keeps it from firing on sensor steps.
        val mild = WindowDetector.expectedCooling(0.008, listOf(WeatherSample(0, 20.0)))
        val samples = listOf(22.0, 22.0, 22.0, 22.0, 22.0, 22.0, 21.7).mapIndexed { i, t -> s(i, t) }
        assertTrue(WindowDetector.detect(samples, expectedCooling = mild).isEmpty())
    }
}
