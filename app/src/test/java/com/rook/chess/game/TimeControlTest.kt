package com.rook.chess.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeControlTest {
    @Test
    fun blitzIncrementIsAddedAfterMoveAndClockChangesSide() {
        val control = TimeControl("Test 3+2", 180, 2)
        val start = ClockState.start(control)
        val afterThinking = start.tick(5_000)
        val afterMove = afterThinking.completeMove(control)

        assertEquals(177_000L, afterMove.whiteMillis)
        assertEquals(182_000L, afterMove.blackMillis)
        assertFalse(afterMove.activeWhite)
        assertTrue(afterMove.running)
    }

    @Test
    fun clockFlagsWhenActivePlayerRunsOutOfTime() {
        val control = TimeControl("Test 1+0", 60)
        val expired = ClockState.start(control).tick(60_000)

        assertTrue(expired.flagged)
        assertFalse(expired.running)
        assertEquals(0L, expired.whiteMillis)
        assertEquals(60_000L, expired.blackMillis)
    }

    @Test
    fun stoppedClockDoesNotLoseTimeOrReceiveIncrement() {
        val stopped = ClockState.start(TimeControl("Test", 60)).copy(running = false)
        val after = stopped.tick(20_000).completeMove(TimeControl("Test", 60, 5))

        assertEquals(stopped, after)
    }
}
