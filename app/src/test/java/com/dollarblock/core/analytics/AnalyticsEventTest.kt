package com.dollarblock.core.analytics

import com.dollarblock.data.permissions.AppPermission
import com.dollarblock.domain.model.BlockExit
import com.dollarblock.domain.model.LedgerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AnalyticsEventTest {

    @Test
    fun `troca de limite vira so a direcao`() {
        fun change(old: String?, new: String?) =
            (analyticsEventFor(LedgerType.LIMIT_SET, old, new) as? AnalyticsEvent.LimitChanged)?.change
        assertEquals(LimitChange.SET, change(null, "47"))
        assertEquals(LimitChange.INCREASED, change("47", "93"))
        assertEquals(LimitChange.REDUCED, change("93", "47"))
        assertEquals(LimitChange.REMOVED, change("47", null))
        assertNull(change("47", "47"))
    }

    @Test
    fun `nenhum valor livre do livro-razao chega ao evento`() {
        val secret = "987654"
        LedgerType.entries.forEach { type ->
            listOf(secret to null, null to secret, "1" to secret).forEach { (old, new) ->
                val event = analyticsEventFor(type, old, new)
                assertFalse("$type vazou", event?.params.orEmpty().values.any { secret in it })
            }
        }
    }

    @Test
    fun `saida do bloqueio e permissao desconhecidas sao ignoradas`() {
        assertEquals(
            mapOf("exit" to "keep_money"),
            analyticsEventFor(LedgerType.BLOCK_LEFT, null, BlockExit.KEEP_MONEY.name)?.params,
        )
        assertNull(analyticsEventFor(LedgerType.BLOCK_LEFT, null, "com.instagram.android"))
        assertNull(analyticsEventFor(LedgerType.GUARD_OFF, null, "OUTRA"))
        assertEquals(
            AnalyticsEvent.PermissionState(AppPermission.ACCESSIBILITY, on = false),
            analyticsEventFor(LedgerType.GUARD_OFF, null, AppPermission.ACCESSIBILITY.name),
        )
    }

    @Test
    fun `quantidade de apps sai em faixa`() {
        assertEquals(listOf("0", "1", "2", "3-5", "3-5", "6+"), listOf(0, 1, 2, 3, 5, 6).map(::appCountBucket))
    }
}
