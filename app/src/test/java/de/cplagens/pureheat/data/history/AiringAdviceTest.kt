/*
 * PureHeat – Copyright 2026 Christian Plagens
 * Licensed under the Apache License, Version 2.0 (see LICENSE.md).
 * SPDX-License-Identifier: Apache-2.0
 */
package de.cplagens.pureheat.data.history

import de.cplagens.pureheat.data.history.AiringAdvice.Advice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiringAdviceTest {
    @Test
    fun `cold dry outside air helps a humid bathroom`() {
        // 23 °C / 70 % ≈ 14.4 g/m³; 2 °C / 85 % outside ≈ 4.7 g/m³.
        val outside = AiringAdvice.outsideVapour(null, 2.0, 85)
        assertEquals(Advice.HELPS, AiringAdvice.advise(23.0, 70, outside))
    }

    @Test
    fun `mild wet outside air does not help`() {
        // 20 °C / 62 % ≈ 10.7 g/m³; 15 °C / 95 % outside ≈ 12.2 g/m³.
        val outside = AiringAdvice.outsideVapour(null, 15.0, 95)
        assertEquals(Advice.NOT_NOW, AiringAdvice.advise(20.0, 62, outside))
    }

    @Test
    fun `small difference is not enough`() {
        val inside = WindowDetector.absoluteHumidity(21.0, 65)
        assertEquals(Advice.NOT_NOW, AiringAdvice.advise(21.0, 65, inside - 0.5))
        assertEquals(Advice.HELPS, AiringAdvice.advise(21.0, 65, inside - 1.2))
    }

    @Test
    fun `no hint for a dry room or missing values`() {
        assertNull(AiringAdvice.advise(21.0, 55, 3.0))
        assertNull(AiringAdvice.advise(21.0, null, 3.0))
        assertNull(AiringAdvice.advise(null, 70, 3.0))
        assertNull(AiringAdvice.advise(21.0, 70, null))
    }

    @Test
    fun `reported vapour wins over the computed one`() {
        assertEquals(4.2, AiringAdvice.outsideVapour(4.2, 10.0, 80)!!, 1e-9)
        assertNull(AiringAdvice.outsideVapour(null, null, 80))
    }
}
