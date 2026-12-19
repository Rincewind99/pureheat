/*
 * PureHeat – Copyright 2026 Christian Plagens
 * Licensed under the Apache License, Version 2.0 (see LICENSE.md).
 * SPDX-License-Identifier: Apache-2.0
 */
package de.cplagens.pureheat.data.history

/**
 * Does airing help against a humid room right now? Compares the water vapour (g/m³) in the room
 * with the outside air: air coming in keeps its absolute humidity, so airing only dries the room
 * when the outside air holds clearly less water – cold air almost always does, a mild wet day not.
 */
object AiringAdvice {
    enum class Advice { HELPS, NOT_NOW }

    /** Below this the room is not humid enough for a hint. */
    const val HUMID_RH = 60

    /** g/m³ the outside air must be drier than the room for airing to help noticeably (≈ 5 %rH at 20 °C). */
    const val MIN_DIFFERENCE = 1.0

    /**
     * Advice for a room at [roomTemperature] °C and [roomHumidity] %rH with [outsideVapour] g/m³
     * outside; null when the room is not humid or a value is missing.
     */
    fun advise(roomTemperature: Double?, roomHumidity: Int?, outsideVapour: Double?): Advice? {
        if (roomTemperature == null || roomHumidity == null || outsideVapour == null) return null
        if (roomHumidity < HUMID_RH) return null
        val inside = WindowDetector.absoluteHumidity(roomTemperature, roomHumidity)
        return if (inside - outsideVapour >= MIN_DIFFERENCE) Advice.HELPS else Advice.NOT_NOW
    }

    /** Outside water vapour in g/m³: the reported value, else from temperature and %rH. */
    fun outsideVapour(vapour: Double?, temperature: Double?, relativeHumidity: Int?): Double? =
        vapour ?: if (temperature != null && relativeHumidity != null) {
            WindowDetector.absoluteHumidity(temperature, relativeHumidity)
        } else null
}
