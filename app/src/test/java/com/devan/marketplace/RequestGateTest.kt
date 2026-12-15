package com.devan.marketplace

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestGateTest {

    @Test
    fun latestRequestWins() {
        val gate = RequestGate()
        val first = gate.begin()
        val second = gate.begin()

        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(second))
    }

    @Test
    fun lateResponseFromOldRequestIsIgnored() {
        val gate = RequestGate()
        val oldRequest = gate.begin()

        // User changes location while the old request is still in flight.
        gate.begin()

        // The old response arrives late.
        assertFalse(gate.isCurrent(oldRequest))
    }

    @Test
    fun invalidateMakesEveryInflightRequestStale() {
        val gate = RequestGate()
        val request = gate.begin()

        gate.invalidate()

        assertFalse(gate.isCurrent(request))
    }

    @Test
    fun favoriteApplicationCanBeCancelledByUserChange() {
        val favoriteGate = RequestGate()
        val favoriteRequest = favoriteGate.begin()

        // User touches the province spinner and changes the location.
        favoriteGate.invalidate()

        assertFalse(favoriteGate.isCurrent(favoriteRequest))
    }
}
