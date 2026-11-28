package com.rook.chess.coaching

import com.rook.chess.CoachType
import com.rook.chess.analysis.GameLearningProfile
import com.rook.chess.analysis.MoveQuality

enum class ThinkingPhase { BEFORE_MOVE, AFTER_MOVE, GAME_REVIEW }

data class CoachAdvice(
    val title: String,
    val message: String,
    val questions: List<String>,
    val nextDrill: String
)

/**
 * Rule-based offline coach. It gives learning prompts, not engine evaluations.
 * A Stockfish adapter can later provide position-specific candidate moves and scores.
 */
class CoachEngine {
    fun prompt(coach: CoachType, phase: ThinkingPhase): CoachAdvice {
        val questions = when (coach) {
            CoachType.GRANDMASTER -> listOf(
                "Was ist die schlechteste Figur in deiner Stellung?",
                "Welcher Bauernhebel verändert die Stellung zu deinen Gunsten?",
                "Was möchte dein Gegner als Nächstes erreichen?"
            )
            CoachType.TACTICIAN -> listOf(
                "Welche Schachs sind möglich?",
                "Welche Schlagzüge verändern die Materialbilanz?",
                "Welche direkte Drohung hat dein Gegner?"
            )
            CoachType.OPENING -> listOf(
                "Wer kontrolliert das Zentrum?",
                "Welche Figuren sind noch nicht entwickelt?",
                "Ist dein König sicher?"
            )
            CoachType.ENDGAME -> listOf(
                "Kann dein König aktiver werden?",
                "Welches Feld muss dein König erreichen?",
                "Welche Bauernschwäche kann der Gegner angreifen?"
            )
            CoachType.PERSONAL -> listOf(
                "Welche Entscheidung war in deinen letzten Partien schwierig?",
                "Hast du die gegnerische Antwort vor deinem Zug geprüft?",
                "Welches Muster möchtest du heute verbessern?"
            )
        }
        val title = when (phase) {
            ThinkingPhase.BEFORE_MOVE -> "Denk wie ein Trainer"
            ThinkingPhase.AFTER_MOVE -> "Lerne aus dem Zug"
            ThinkingPhase.GAME_REVIEW -> "Dein Partie-Check"
        }
        val message = when (phase) {
            ThinkingPhase.BEFORE_MOVE -> "Nimm dir einen Moment. Erstelle Kandidatenzüge und prüfe die beste Antwort deines Gegners."
            ThinkingPhase.AFTER_MOVE -> "Bewerte zuerst deine Idee. Danach prüfe, ob die gegnerische Antwort deinen Plan verändert."
            ThinkingPhase.GAME_REVIEW -> "Suche nicht nur nach Fehlern. Finde auch gute Entscheidungen, die du wiederholen möchtest."
        }
        return CoachAdvice(title, message, questions, drillFor(coach))
    }

    fun reviewSummary(profile: GameLearningProfile): CoachAdvice {
        val priorities = listOf(
            "Taktik" to profile.missedTactics,
            "Eröffnungen" to profile.openingIssues,
            "Endspiele" to profile.weakEndgames,
            "Zugkontrolle" to (profile.inaccuracies + profile.mistakes + profile.blunders)
        )
        val priority = priorities.maxByOrNull { it.second }?.takeIf { it.second > 0 }?.first
            ?: "Abwechslungsreiches Training"
        return CoachAdvice(
            "Dein Trainingsfokus: $priority",
            "Wir wählen Übungen passend zu deinen analysierten Partien. Eine Engine-Auswertung ist nötig, bevor konkrete Zugfehler behauptet werden.",
            listOf("Welcher Kandidatenzug war am besten?", "Welche gegnerische Ressource hast du übersehen?"),
            "Starte mit drei kurzen Aufgaben zum Schwerpunkt $priority."
        )
    }

    fun explainQuality(quality: MoveQuality): String = when (quality) {
        MoveQuality.BRILLIANT -> "Eine außergewöhnliche Idee – prüfe trotzdem die gegnerischen Antworten."
        MoveQuality.BEST -> "Die stärkste bekannte Fortsetzung in der aktuellen Analyse."
        MoveQuality.EXCELLENT -> "Sehr nahe an der besten Fortsetzung."
        MoveQuality.GOOD -> "Ein solider Zug, der die Stellung nicht wesentlich verschlechtert."
        MoveQuality.INACCURACY -> "Ein kleiner Nachteil entsteht. Vergleiche deine Kandidatenzüge."
        MoveQuality.MISTAKE -> "Ein wichtiger Teil der Stellung geht verloren. Suche die gegnerische Drohung."
        MoveQuality.BLUNDER -> "Ein schwerer Fehler. Rekonstruiere, welche Antwort du übersehen hast."
        MoveQuality.UNCLASSIFIED -> "Noch keine Engine-Auswertung vorhanden."
    }

    private fun drillFor(coach: CoachType): String = when (coach) {
        CoachType.GRANDMASTER -> "Wähle deine schlechteste Figur und finde einen Plan, sie zu verbessern."
        CoachType.TACTICIAN -> "Löse fünf Stellungen mit dem Ablauf Schach, Schlagzug, Drohung."
        CoachType.OPENING -> "Spiele die ersten zehn Züge und erkläre bei jedem Zug seine Aufgabe."
        CoachType.ENDGAME -> "Übe ein König-und-Bauer-Endspiel und notiere die Schlüsselfelder."
        CoachType.PERSONAL -> "Wiederhole drei Stellungen aus deinen letzten Partien."
    }
}
