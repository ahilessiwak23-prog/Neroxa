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
        assertTrue(board.doMove("e4"))
        assertEquals("BLACK", board.getSideToMove().toString())
        assertEquals(20, board.legalMoves().size)
    }

    @Test
    fun foolMateIsDetectedAsCheckmate() {
        val board = Board()
        listOf("f3", "e5", "g4", "Qh4#").forEach { san -> assertTrue("Move $san should be accepted", board.doMove(san)) }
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