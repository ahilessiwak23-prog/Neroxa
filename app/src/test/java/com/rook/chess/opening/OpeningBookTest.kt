package com.rook.chess.opening

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpeningBookTest {
    @Test
    fun recognizesItalianGameFromPgnWithHeadersAndMoveNumbers() {
        val pgn = """
            [Event "Training"]
            [White "Player"]
            [Black "Engine"]

            1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 1-0
        """.trimIndent()
        assertEquals("Italienische Partie", OpeningBook.identify(pgn)?.name)
        assertEquals("C50", OpeningBook.identify(pgn)?.eco)
    }

    @Test
    fun prefersLongerSpecificOpeningLine() {
        val pgn = "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6"
        assertEquals("Ruy Lopez", OpeningBook.identify(pgn)?.name)
    }

    @Test
    fun recognizesSicilianDefense() {
        assertEquals("Sizilianische Verteidigung", OpeningBook.identify("1. e4 c5 2. Nf3 d6")?.name)
    }

    @Test
    fun returnsNullForUnknownOrIncompleteLine() {
        assertNull(OpeningBook.identify("1. a3 a6 2. h3 h6"))
        assertNull(OpeningBook.identify(""))
    }
}
