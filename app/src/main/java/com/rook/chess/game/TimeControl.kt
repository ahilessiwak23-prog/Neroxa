package com.rook.chess.game

data class TimeControl(
    val name: String,
    val initialSeconds: Int,
    val incrementSeconds: Int = 0
) {
    init {
        require(name.isNotBlank())
        require(initialSeconds > 0)
        require(incrementSeconds >= 0)
    }

    companion object {
        val BULLET = TimeControl("Bullet 1+0", 60)
        val BLITZ_3_2 = TimeControl("Blitz 3+2", 180, 2)
        val BLITZ_5_0 = TimeControl("Blitz 5+0", 300)
        val RAPID_10_0 = TimeControl("Rapid 10+0", 600)
        val RAPID_15_10 = TimeControl("Rapid 15+10", 900, 10)
        val CLASSICAL_30_0 = TimeControl("Klassisch 30+0", 1800)
        val presets = listOf(BULLET, BLITZ_3_2, BLITZ_5_0, RAPID_10_0, RAPID_15_10, CLASSICAL_30_0)
    }
}

data class ClockState(
    val whiteMillis: Long,
    val blackMillis: Long,
    val activeWhite: Boolean,
    val running: Boolean,
    val flagged: Boolean = false
) {
    fun tick(elapsedMillis: Long): ClockState {
        if (!running || flagged || elapsedMillis <= 0) return this
        return if (activeWhite) {
            val remaining = (whiteMillis - elapsedMillis).coerceAtLeast(0)
            copy(whiteMillis = remaining, running = remaining > 0, flagged = remaining == 0L)
        } else {
            val remaining = (blackMillis - elapsedMillis).coerceAtLeast(0)
            copy(blackMillis = remaining, running = remaining > 0, flagged = remaining == 0L)
        }
    }

    fun completeMove(control: TimeControl): ClockState {
        if (!running || flagged) return this
        return if (activeWhite) copy(
            whiteMillis = whiteMillis + control.incrementSeconds * 1000L,
            activeWhite = false
        ) else copy(
            blackMillis = blackMillis + control.incrementSeconds * 1000L,
            activeWhite = true
        )
    }

    companion object {
        fun start(control: TimeControl, whiteToMove: Boolean = true) = ClockState(
            whiteMillis = control.initialSeconds * 1000L,
            blackMillis = control.initialSeconds * 1000L,
            activeWhite = whiteToMove,
            running = true
        )
    }
}
