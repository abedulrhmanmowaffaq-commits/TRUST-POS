package com.example

import com.example.model.PosCalculators
import com.example.model.StoreConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionExpirationTest {

    @Test
    fun `active subscription with future expiry remains active`() {
        val now = 1_700_000_000_000L
        val config = StoreConfig(
            subActive = true,
            subDays = 7L,
            subExpiresAt = now + 3L * 86_400_000L,
            subPlan = "trial",
            trialUsed = true
        )
        val status = PosCalculators.getSubscriptionStatus(config, now)
        assertTrue(status.active)
        assertFalse(status.expired)
        assertEquals(3L, status.days)
    }

    @Test
    fun `subscription reaching exact expiry millisecond stops and marks expired`() {
        val now = 1_700_000_000_000L
        val config = StoreConfig(
            subActive = true,
            subDays = 30L,
            subExpiresAt = now,
            subPlan = "monthly",
            trialUsed = true
        )
        val status = PosCalculators.getSubscriptionStatus(config, now)
        assertFalse(status.active)
        assertTrue(status.expired)
        assertEquals(0L, status.days)
    }

    @Test
    fun `permanently stopped expired subscription stays locked even if clock changes`() {
        val now = 1_000L
        val config = StoreConfig(
            subActive = false,
            subDays = 0L,
            subExpiresAt = 0L,
            subPlan = "",
            trialUsed = true,
            subNote = "Subscription expired"
        )
        val status = PosCalculators.getSubscriptionStatus(config, now)
        assertFalse(status.active)
        assertTrue(status.expired)
        assertEquals(0L, status.days)
    }

    @Test
    fun `active flag without expiry or days stays inactive`() {
        val config = StoreConfig(
            subActive = true,
            subDays = 0L,
            subExpiresAt = 0L
        )
        val status = PosCalculators.getSubscriptionStatus(config, 1_700_000_000_000L)
        assertFalse(status.active)
    }
}
