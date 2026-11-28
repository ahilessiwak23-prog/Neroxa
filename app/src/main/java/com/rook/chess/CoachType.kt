package com.rook.chess

enum class CoachType(val title: String, val description: String, val focus: String) {
    GRANDMASTER("Grandmaster", "Strategie, Positionsspiel und langfristige Pläne", "Denkt in Plänen, Schwächen und aktiven Figuren."),
    TACTICIAN("Taktik-Meister", "Kombinationen, Motive und Berechnung", "Sucht nach Gabeln, Fesselungen und taktischen Wendungen."),
    OPENING("Eröffnungscoach", "Eröffnungsprinzipien und Repertoire", "Erklärt Entwicklung, Zentrum und Königssicherheit."),
    ENDGAME("Endspielcoach", "Bauernendspiele und technische Verwertung", "Trainiert Opposition, Aktivität und präzise Königszüge."),
    PERSONAL("Persönlicher Coach", "Deine Muster, Fehler und passende Übungen", "Soll aus deinen gespeicherten Partien Lernschwerpunkte ableiten.")
}
