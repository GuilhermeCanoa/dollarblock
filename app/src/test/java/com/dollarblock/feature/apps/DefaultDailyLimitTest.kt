package com.dollarblock.feature.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultDailyLimitTest {

    @Test
    fun `sem uso hoje o limite padrao e 10 minutos`() {
        assertEquals(10, defaultDailyLimitMinutes(0L))
    }

    @Test
    fun `uso de hoje mais 10 minutos, contando so minutos cheios`() {
        assertEquals(47, defaultDailyLimitMinutes(37 * 60_000L + 59_000L))
    }

    @Test
    fun `nunca passa do maximo do seletor`() {
        assertEquals(MAX_DAILY_LIMIT_MINUTES, defaultDailyLimitMinutes(1_439 * 60_000L))
    }

    @Test
    fun `uso negativo vira zero`() {
        assertEquals(10, defaultDailyLimitMinutes(-5L))
    }
}
