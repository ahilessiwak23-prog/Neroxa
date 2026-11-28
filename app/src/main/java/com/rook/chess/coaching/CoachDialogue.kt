package com.rook.chess.coaching

import com.rook.chess.CoachType
import com.rook.chess.analysis.GameLearningProfile
import com.rook.chess.analysis.MoveQuality
import com.rook.chess.analysis.MoveReview

data class CoachMessage(
    val coach: CoachType,
    val headline: String,
    val explanation: String,
    val exercise: String
)

/**
 * First offline dialogue layer for the coach NPCs.
 * It uses verified review data when available and never pretends that an engine ran.
 */
class CoachDialogue {
    fun review(coach: CoachType, review: MoveReview): CoachMessage {
        val headline = when (review.quality) {
            MoveQuality.BRILLIANT -> "Eine starke Idee!"
            MoveQuality.BEST -> "Genau der richtige Zug."
            MoveQuality.EXCELLENT -> "Sehr präzise gespielt."
            MoveQuality.GOOD -> "Solide Entscheidung."
            MoveQuality.INACCURACY -> "Hier lag noch etwas Potenzial."
            MoveQuality.MISTAKE -> "Dieser Zug verschenkt einen Vorteil."
            MoveQuality.BLUNDER -> "Achtung: Dieser Zug verändert die Stellung deutlich."
            MoveQuality.UNCLASSIFIED -> "Diesen Zug können wir noch nicht bewerten."
        }
        val context = when (coach) {
            CoachType.GRANDMASTER ->
                "Betrachte nicht nur den letzten Zug: Welche Figur ist schlecht platziert, und welcher langfristige Plan verbessert deine Stellung?"
            CoachType.TACTICIAN ->
                "Prüfe zuerst Schachs, Schlagzüge und direkte Drohungen. Suche nach ungedeckten Figuren und taktischen Motiven."
            CoachType.OPENING ->
                "Achte auf Entwicklung, Kontrolle des Zentrums und Königssicherheit. Vermeide unnötige Mehrfachzüge mit derselben Figur."
            CoachType.ENDGAME ->
                "Aktiviere den König, bilde einen klaren Bauernplan und prüfe, welche Bauernschwächen dauerhaft sind."
            CoachType.PERSONAL ->
                "Wir vergleichen diesen Zug mit deinen bisherigen Partien und suchen nach einem Muster, das du gezielt trainieren kannst."
        }
        val alternative = review.bestMoveSan?.let { " Eine stärkere Engine-Alternative wäre: $it." }.orEmpty()
        val exercise = when (review.quality) {
            MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER ->
                "Übung: Geh zur Stellung zurück, decke die Lösung ab und finde zwei Kandidatenzüge. Berechne die Antwort des Gegners."
            MoveQuality.UNCLASSIFIED ->
                "Übung: Beschreibe deinen Plan und notiere, welche gegnerische Antwort dir am meisten Sorgen macht."
            else ->
                "Übung: Finde einen zweiten sinnvollen Kandidatenzug und erkläre, warum du deinen gespielten Zug bevorzugst."
        }
        return CoachMessage(coach, headline, context + alternative, exercise)
    }

    fun trainingPlan(profile: GameLearningProfile): String =
        "Dein nächster Trainingsschwerpunkt: ${profile.strongestTrainingNeed()}. " +
            "Wir beginnen mit kurzen Stellungen und steigern die Schwierigkeit schrittweise."
}
