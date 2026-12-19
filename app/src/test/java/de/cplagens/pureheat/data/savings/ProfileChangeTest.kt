/*
 * PureHeat – Copyright 2026 Christian Plagens
 * Licensed under the Apache License, Version 2.0 (see LICENSE.md).
 * SPDX-License-Identifier: Apache-2.0
 */
package de.cplagens.pureheat.data.savings

import de.cplagens.pureheat.data.comfort.ComfortDay
import de.cplagens.pureheat.data.comfort.ComfortReview
import de.cplagens.pureheat.data.comfort.ComfortWindow
import de.cplagens.pureheat.data.history.RoomSample
import de.cplagens.pureheat.data.history.WeatherSample
import de.cplagens.pureheat.data.model.SimParams
import de.cplagens.pureheat.hmip.HeatingPeriod
import de.cplagens.pureheat.hmip.ProfileDay
import de.cplagens.pureheat.hmip.Weekday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class ProfileChangeTest {
    private val params = SimParams(k = 0.04, power = 1.5, deadTimeHours = 1.0)
    private val zone = ZoneOffset.UTC
    private val now = ZonedDateTime.of(2026, 12, 19, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val weather = (0..7 * 24).map { WeatherSample(now - it * 3_600_000L, 5.0) }.reversed()
    private val room = listOf(RoomSample("r", now - ComfortReview.WEEK_MS, 20.0, 17.0, 0.0))
    private fun week(from: Int, to: Int, t: Double = 21.0) =
        Weekday.entries.associateWith { ProfileDay(17.0, listOf(HeatingPeriod(from * 60, to * 60, t))) }

    @Test
    fun shorterComfortTimeSavesHeatingAndLowersTheMean() {
        val r = ProfileChange.lastWeek(week(5, 23), week(6, 22), emptyMap(), params, weather, room, now, zone)!!
        assertTrue("${r.before.valveHours} → ${r.after.valveHours}", r.after.valveHours < r.before.valveHours)
        assertTrue(r.after.meanTemperature < r.before.meanTemperature)
        assertTrue(r.valveChange!! < 0)
        assertFalse(r.hasComfort)
        assertFalse(r.outsideEstimated)
        // Both start from the measured temperature.
        assertEquals(20.0, r.before.curve.first().temperature, 0.01)
        assertEquals(20.0, r.after.curve.first().temperature, 0.01)
    }

    @Test
    fun unchangedProfileGivesNothing() {
        assertNull(ProfileChange.lastWeek(week(6, 22), week(6, 22), emptyMap(), params, weather, room, now, zone))
        assertNull(ProfileChange.lastWeek(emptyMap(), week(6, 22), emptyMap(), params, weather, room, now, zone))
    }

    @Test
    fun daysMissingInTheBackupCountAsUnchanged() {
        val after = week(6, 22)
        val before = mapOf(Weekday.MONDAY to after.getValue(Weekday.MONDAY))
        assertNull(ProfileChange.lastWeek(before, after, emptyMap(), params, weather, room, now, zone))
    }

    @Test
    fun comfortWindowsAreScored() {
        val comfort = Weekday.entries.associateWith { ComfortDay(17.0, listOf(ComfortWindow(6 * 60, 22 * 60, 21.0))) }
        val r = ProfileChange.lastWeek(week(4, 22), week(6, 22), comfort, params, weather, room, now, zone)!!
        assertTrue(r.hasComfort)
        // Switching on exactly at the window start makes the room late every morning.
        assertTrue("${r.before.comfortKept} → ${r.after.comfortKept}", r.after.comfortKept < r.before.comfortKept)
    }

    @Test
    fun noWeatherFallsBackToTheEstimate() {
        val r = ProfileChange.lastWeek(week(5, 23), week(6, 22), emptyMap(), params, emptyList(), room, now, zone)!!
        assertTrue(r.outsideEstimated)
    }

    @Test
    fun valveChangeNeedsHeatingBefore() {
        // 30 °C outside and a warm room: the valve never opens.
        val hot = weather.map { it.copy(outsideTemperature = 30.0) }
        val warm = listOf(RoomSample("r", now - ComfortReview.WEEK_MS, 25.0, 17.0, 0.0))
        val r = ProfileChange.lastWeek(week(5, 23), week(6, 22), emptyMap(), params, hot, warm, now, zone)!!
        assertNull(r.valveChange)
    }
}
