package com.rook.chess.training

data class WeeklyTrainingPlan(
    val minutesPerDay: Int = 20,
    val tacticsDays: Set<Int> = setOf(1, 2, 4, 6),
    val strategyDays: Set<Int> = setOf(3),
    val endgameDays: Set<Int> = setOf(5),
    val reviewDay: Int = 7
) {
    init {
        require(minutesPerDay in 5..180)
        require((tacticsDays + strategyDays + endgameDays).all { it in 1..7 })
        require(reviewDay in 1..7)
    }

    fun sessionsFor(dayOfWeek: Int): List<String> {
        require(dayOfWeek in 1..7)
        return buildList {
            if (dayOfWeek in tacticsDays) add("Taktiktraining · 8 min")
            if (dayOfWeek in strategyDays) add("Strategie · 8 min")
            if (dayOfWeek in endgameDays) add("Endspiel · 8 min")
            if (dayOfWeek == reviewDay) add("Partien überprüfen · 10 min")
            add("Eigene Partie oder Wiederholung · ${minutesPerDay} min")
        }
    }
}
