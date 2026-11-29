package com.rook.chess.opening

data class OpeningMatch(
    val name: String,
    val moves: List<String>,
    val eco: String
)

/**
 * Small offline opening recognizer for common main lines.
 * It identifies a known prefix; it is not a complete opening database.
 */
object OpeningBook {
    private val lines = listOf(
        OpeningMatch("Ruy Lopez", listOf("e4", "e5", "Nf3", "Nc6", "Bb5"), "C60"),
        OpeningMatch("Italienische Partie", listOf("e4", "e5", "Nf3", "Nc6", "Bc4"), "C50"),
        OpeningMatch("Schottische Partie", listOf("e4", "e5", "Nf3", "Nc6", "d4"), "C45"),
        OpeningMatch("Vierspringerspiel", listOf("e4", "e5", "Nf3", "Nc6", "Nc3", "Nf6"), "C47"),
        OpeningMatch("Sizilianische Verteidigung", listOf("e4", "c5"), "B20"),
        OpeningMatch("Französische Verteidigung", listOf("e4", "e6"), "C00"),
        OpeningMatch("Caro-Kann-Verteidigung", listOf("e4", "c6"), "B10"),
        OpeningMatch("Pirc-Verteidigung", listOf("e4", "d6"), "B prefix"),
        OpeningMatch("Damengambit", listOf("d4", "d5", "c4"), "D06"),
        OpeningMatch("Slawische Verteidigung", listOf("d4", "d5", "c4", "c6"), "D10"),
        OpeningMatch("Königsindische Verteidigung", listOf("d4", "Nf6", "c4", "g6"), "E60"),
        OpeningMatch("Englische Eröffnung", listOf("c4"), "A10"),
        OpeningMatch("Réti-Eröffnung", listOf("Nf3", "d5"), "A04"),
        OpeningMatch("Londoner System", listOf("d4", "d5", "Bf4"), "D00")
    ).sortedByDescending { it.moves.size }

    fun identify(pgn: String): OpeningMatch? {
        val moves = parseSanMoves(pgn)
        return lines.firstOrNull { line ->
            moves.size >= line.moves.size && moves.take(line.moves.size) == line.moves
        }
    }

    internal fun parseSanMoves(pgn: String): List<String> {
        val body = pgn
            .replace(Regex("""(?m)^\s*\[[^\]]*]\s*$"""), " ")
            .replace(Regex("""\{[^}]*}"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""(?m);.*$"""), " ")
            .replace(Regex("""\$\d+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return body.split(" ").mapNotNull { raw ->
            var token = raw.replace(Regex("""^\d+\.(?:\.\.)?"""), "")
            if (token.isBlank() || token.matches(Regex("""\d+\.{1,3}"""))) return@mapNotNull null
            token = token.trim().trimEnd('!', '?', '+', '#')
            token = token.replace("0-0-0", "O-O-O").replace("0-0", "O-O")
            if (token in setOf("1-0", "0-1", "1/2-1/2", "*", "e.p.")) null else token
        }
    }
}
