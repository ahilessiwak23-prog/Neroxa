package com.rook.chess.game

import com.github.bhlangonijr.chesslib.Board
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessRulesSmokeTest {
    @Test
    fun initialPositionHasTwentyLegalMoves() {
        val board = Board()
        assertEquals(20, board.legalMoves().size)
    }

    @Test
    fun e4ChangesSideAndKeepsTwentyBlackReplies() {
        val board = Board()
        assertTrue(board.doMove("e2e4"))
        assertEquals("BLACK", board.getSideToMove().toString())
        assertEquals(20, board.legalMoves().size)
    }

    @Test
    fun foolMateIsDetectedAsCheckmate() {
        val board = Board()
        listOf("f2f3", "e7e5", "g2g4", "d8h4").forEach { uci -> assertTrue("Move $uci should be accepted", board.doMove(uci)) }
        assertTrue(board.isMated)
        assertTrue(board.legalMoves().isEmpty())
    }

    @Test
    fun startingPositionIsNotCheckmateOrDraw() {
        val board = Board()
        assertFalse(board.isMated)
        assertFalse(board.isDraw)
    }
}