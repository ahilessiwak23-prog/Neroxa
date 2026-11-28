package com.rook.chess.analysis

/**
 * Engine-independent review model. Stockfish analysis can populate these values later.
 * Centipawns are measured from the side-to-move perspective before and after a move.
 */
enum class MoveQuality {
    BRILLIANT, BEST, EXCELLENT, GOOD, INACCURACY, MISTAKE, BLUNDER, UNCLASSIFIED
}

data class MoveReview(
    val san: String,
    val evaluationBeforeCp: Int?,
    val evaluationAfterCp: Int?,
    val bestMoveSan: String? = null,
    val principalVariation: List<String> = emptyList(),
    val quality: MoveQuality = classifyMove(evaluationBeforeCp, evaluationAfterCp)
) {
    val centipawnLoss: Int?
        get() = if (evaluationBeforeCp == null || evaluationAfterCp == null) null
        else (evaluationBeforeCp - evaluationAfterCp).coerceAtLeast(0)

    companion object {
        fun classifyMove(beforeCp: Int?, afterCp: Int?): MoveQuality {
            if (beforeCp == null || afterCp == null) return MoveQuality.UNCLASSIFIED
            val loss = (beforeCp - afterCp).coerceAtLeast(0)
            return when {
                loss <= 0 -> MoveQuality.BEST
                loss <= 10 -> MoveQuality.EXCELLENT
                loss <= 30 -> MoveQuality.GOOD
                loss <= 70 -> MoveQuality.INACCURACY
                loss <= 150 -> MoveQuality.MISTAKE
                else -> MoveQuality.BLUNDER
            }
        }
    }
}

data class GameLearningProfile(
    val inaccuracies: Int = 0,
    val mistakes: Int = 0,
    val blunders: Int = 0,
    val missedTactics: Int = 0,
    val weakEndgames: Int = 0,
    val openingIssues: Int = 0
) {
    fun strongestTrainingNeed(): String = listOf(
        "Taktik erkennen" to missedTactics,
        "Eröffnungsprinzipien" to openingIssues,
        "Endspieltechnik" to weakEndgames,
        "Züge sorgfältiger prüfen" to (inaccuracies + mistakes + blunders)
    ).maxByOrNull { it.second }?.takeIf { it.second > 0 }?.first ?: "Weiter abwechslungsreich trainieren"
}
