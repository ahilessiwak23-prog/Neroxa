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
        assertEquals(180_000L, afterMove.blackMillis)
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
    fun allMasterPlanTimeControlsAreAvailableAndValid() {
        assertEquals(13, TimeControl.presets.size)
        assertEquals(60, TimeControl.BULLET.initialSeconds)
        assertEquals(1, TimeControl.BULLET_1_1.incrementSeconds)
        assertEquals(120, TimeControl.BULLET_2_1.initialSeconds)
        assertEquals(180, TimeControl.BLITZ_3_0.initialSeconds)
        assertEquals(300, TimeControl.BLITZ_5_3.initialSeconds)
        assertEquals(600, TimeControl.RAPID_10_5.initialSeconds)
        assertEquals(5, TimeControl.RAPID_10_5.incrementSeconds)
        assertEquals(3600, TimeControl.CLASSICAL_60_0.initialSeconds)
        assertEquals(5400, TimeControl.CLASSICAL_90_30.initialSeconds)
        assertTrue(TimeControl.presets.all { it.initialSeconds > 0 && it.incrementSeconds >= 0 })
    }

    @Test
    fun stoppedClockDoesNotLoseTimeOrReceiveIncrement() {
        val stopped = ClockState.start(TimeControl("Test", 60)).copy(running = false)
        val after = stopped.tick(20_000).completeMove(TimeControl("Test", 60, 5))

        assertEquals(stopped, after)
    }
}
