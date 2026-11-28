package com.rook.chess.training

enum class TrainingTrack(val label: String, val subtitle: String) {
    FOUNDATIONS("Grundlagen", "Muster sehen und gute Entscheidungen treffen"),
    TACTICS("Taktik", "Kombinationen erkennen und berechnen"),
    OPENINGS("Eröffnungen", "Pläne statt Zugfolgen auswendig lernen"),
    ENDGAMES("Endspiele", "Technik, König und Bauern verstehen"),
    STRATEGY("Strategie", "Felder, Figuren und langfristige Pläne")
}

data class TrainingLesson(
    val id: String,
    val title: String,
    val track: TrainingTrack,
    val level: Int,
    val durationMinutes: Int,
    val objective: String,
    val explanation: String,
    val challenge: String,
    val coachTip: String
) {
    init {
        require(id.isNotBlank())
        require(level in 1..5)
        require(durationMinutes > 0)
    }
}

object TrainingCatalog {
    val lessons = listOf(
        TrainingLesson("center-01", "Das Zentrum kontrollieren", TrainingTrack.FOUNDATIONS, 1, 6,
            "Verstehe, warum zentrale Felder wichtig sind.",
            "Zentrale Bauern und Figuren geben dir Raum und erleichtern den Wechsel zwischen den Flügeln.",
            "Finde in einer Startstellung zwei sinnvolle Züge, die Einfluss auf e4 oder d4 nehmen.",
            "Frage dich nach jedem Zug: Welche zentralen Felder kontrolliere ich jetzt?"),
        TrainingLesson("develop-01", "Figuren entwickeln", TrainingTrack.FOUNDATIONS, 1, 7,
            "Bringe Leichtfiguren aktiv ins Spiel.",
            "Entwicklung bedeutet, Figuren auf wirksame Felder zu bringen und den König rechtzeitig zu sichern.",
            "Entwickle beide Springer und mindestens einen Läufer, ohne dieselbe Figur grundlos mehrfach zu ziehen.",
            "Entwicklung ist kein Wettrennen um Material. Aktivität zählt."),
        TrainingLesson("king-01", "Königssicherheit", TrainingTrack.FOUNDATIONS, 1, 5,
            "Erkenne offene Linien und Gefahren rund um den König.",
            "Ein König im Zentrum kann bei geöffneten Linien schnell unter Druck geraten. Rochade verbindet Sicherheit und Turmentwicklung.",
            "Prüfe vor jedem Bauernzug vor dem König: Welche Felder werden dadurch schwächer?",
            "Sicherheit ist Teil deines Plans, nicht nur eine Regel."),
        TrainingLesson("fork-01", "Die Gabel", TrainingTrack.TACTICS, 2, 8,
            "Greife zwei Ziele gleichzeitig an.",
            "Eine Gabel ist ein Doppelangriff. Besonders Springer können mehrere Figuren gleichzeitig bedrohen.",
            "Suche nach einem Zug, der König und Dame oder zwei wertvolle Figuren gleichzeitig angreift.",
            "Prüfe zuerst Schachs: Sie schränken die Antwortmöglichkeiten des Gegners ein."),
        TrainingLesson("pin-01", "Fesselung und Abzug", TrainingTrack.TACTICS, 2, 9,
            "Nutze Linien zwischen einer Figur und einem wertvollen Ziel.",
            "Bei einer absoluten Fesselung darf eine Figur nicht ziehen, wenn dadurch der König im Schach stünde. Bei einer relativen Fesselung droht dahinter ein wertvolleres Ziel.",
            "Markiere Angreifer, gefesselte Figur und das Ziel dahinter.",
            "Zähle nicht nur Angreifer. Prüfe, ob die gefesselte Figur überhaupt ziehen darf."),
        TrainingLesson("italian-01", "Italienisch: der Entwicklungsplan", TrainingTrack.OPENINGS, 2, 10,
            "Verstehe typische Pläne der Italienischen Partie.",
            "Nach 1.e4 e5 2.Sf3 Sc6 3.Lc4 entsteht Druck auf f7. Weiß kann ruhig entwickeln, rochieren und später d4 vorbereiten.",
            "Erkläre, warum Entwicklung und Königssicherheit vor einem frühen Bauernraub stehen.",
            "Lerne die Idee hinter dem Zug. Die Stellung entscheidet, ob der Zug passt."),
        TrainingLesson("opposition-01", "Opposition im Bauernendspiel", TrainingTrack.ENDGAMES, 3, 10,
            "Verstehe, wie Könige wichtige Felder kontrollieren.",
            "Bei direkter Opposition stehen die Könige auf derselben Linie oder Reihe mit einem Feld dazwischen. Der Spieler am Zug muss häufig ausweichen.",
            "Bestimme, welcher König den Zugang zu einem Schlüsselfeld erzwingen kann.",
            "Im Bauernendspiel ist der König eine aktive Figur."),
        TrainingLesson("weak-square-01", "Schwache Felder erkennen", TrainingTrack.STRATEGY, 3, 9,
            "Finde Felder, die nicht mehr von Bauern verteidigt werden können.",
            "Ein dauerhaft schwaches Feld kann ein ideales Vorpostenfeld für einen Springer sein.",
            "Suche ein Feld, das gegnerische Bauern nicht mehr vertreiben können.",
            "Ein guter Plan verbessert oft deine schlechteste Figur.")
    )

    fun byTrack(track: TrainingTrack) = lessons.filter { it.track == track }
    fun find(id: String) = lessons.firstOrNull { it.id == id }
}

data class LessonProgress(
    val completedLessonIds: Set<String> = emptySet(),
    val bestScores: Map<String, Int> = emptyMap(),
    val totalXp: Int = 0,
    val currentStreak: Int = 0
) {
    fun isComplete(lessonId: String) = lessonId in completedLessonIds
    fun scoreFor(lessonId: String) = bestScores[lessonId] ?: 0
    val completedCount get() = completedLessonIds.size
    val percentComplete get() =
        if (TrainingCatalog.lessons.isEmpty()) 0
        else (completedCount * 100 / TrainingCatalog.lessons.size).coerceIn(0, 100)

    fun record(lessonId: String, score: Int): LessonProgress {
        require(TrainingCatalog.find(lessonId) != null) { "Unknown lesson: $lessonId" }
        val safeScore = score.coerceIn(0, 100)
        val oldScore = scoreFor(lessonId)
        val firstCompletion = !isComplete(lessonId)
        val gainedXp = if (firstCompletion) 20 + safeScore / 5 else 0
        return copy(
            completedLessonIds = completedLessonIds + lessonId,
            bestScores = bestScores + (lessonId to maxOf(oldScore, safeScore)),
            totalXp = totalXp + gainedXp
        )
    }
}
