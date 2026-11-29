package com.rook.chess.tournament

import org.json.JSONArray
import org.json.JSONObject

enum class TournamentFormat {
    SWISS, KNOCKOUT, ROUND_ROBIN;

    companion object {
        fun fromLabel(value: String): TournamentFormat = when (value.lowercase()) {
            "k.-o.-system", "ko", "knockout" -> KNOCKOUT
            "rundenturnier", "round robin" -> ROUND_ROBIN
            else -> SWISS
        }

        fun fromStored(value: String): TournamentFormat =
            entries.firstOrNull { it.name == value } ?: SWISS
    }
}

enum class MatchResult {
    WHITE_WIN, BLACK_WIN, DRAW, BYE
}

data class TournamentPlayer(
    val id: String,
    val name: String,
    val points: Int = 0,
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0,
    val byes: Int = 0,
    val opponents: Set<String> = emptySet(),
    val eliminated: Boolean = false
)

data class TournamentPairing(
    val id: String,
    val round: Int,
    val whiteId: String,
    val blackId: String?,
    val result: MatchResult? = null
)

data class LocalTournament(
    val name: String,
    val format: TournamentFormat,
    val targetRounds: Int,
    val currentRound: Int = 0,
    val players: List<TournamentPlayer> = emptyList(),
    val pairings: List<TournamentPairing> = emptyList(),
    val championId: String? = null
) {
    val isRoundComplete: Boolean
        get() = currentRound == 0 || pairings.filter { it.round == currentRound }.all { it.result != null }

    val isFinished: Boolean
        get() = championId != null || currentRound >= effectiveRoundLimit()

    fun effectiveRoundLimit(): Int = when (format) {
        TournamentFormat.SWISS -> targetRounds
        TournamentFormat.ROUND_ROBIN -> {
            val count = players.size
            if (count < 2) 0 else if (count % 2 == 0) count - 1 else count
        }
        TournamentFormat.KNOCKOUT -> targetRounds
    }
}

object TournamentEngine {
    fun create(name: String, format: TournamentFormat, rounds: Int): LocalTournament {
        require(name.isNotBlank()) { "Bitte gib einen Turniernamen ein." }
        return LocalTournament(name.trim(), format, rounds.coerceIn(1, 25))
    }

    fun addPlayer(state: LocalTournament, name: String): LocalTournament {
        require(state.currentRound == 0) { "Teilnehmer können nach der ersten Runde nicht mehr geändert werden." }
        val clean = name.trim()
        require(clean.length in 2..24) { "Der Name muss zwischen 2 und 24 Zeichen lang sein." }
        require(state.players.none { it.name.equals(clean, ignoreCase = true) }) { "Dieser Teilnehmer ist bereits eingetragen." }
        require(state.players.size < 128) { "Ein lokales Turnier kann höchstens 128 Teilnehmer haben." }
        val nextId = "p" + (state.players.size + 1)
        return state.copy(players = state.players + TournamentPlayer(nextId, clean))
    }

    fun pairNextRound(state: LocalTournament): LocalTournament {
        require(state.players.size >= 2) { "Für ein Turnier brauchst du mindestens zwei Teilnehmer." }
        require(state.isRoundComplete) { "Bitte trage erst alle Ergebnisse der laufenden Runde ein." }
        require(!state.isFinished) { "Dieses Turnier ist bereits beendet." }

        val nextRound = state.currentRound + 1
        require(nextRound <= state.effectiveRoundLimit()) { "Die geplante Rundenzahl ist erreicht." }
        val newPairings = when (state.format) {
            TournamentFormat.SWISS -> swissPairings(state, nextRound)
            TournamentFormat.ROUND_ROBIN -> roundRobinPairings(state, nextRound)
            TournamentFormat.KNOCKOUT -> knockoutPairings(state, nextRound)
        }
        require(newPairings.isNotEmpty()) { "Für diese Runde konnten keine Paarungen gebildet werden." }
        var updatedPlayers = state.players
        newPairings.filter { it.result == MatchResult.BYE }.forEach { bye ->
            updatedPlayers = updatedPlayers.map {
                if (it.id == bye.whiteId) it.copy(points = it.points + 2, byes = it.byes + 1) else it
            }
        }
        val activePlayers = updatedPlayers.filterNot { it.eliminated }
        val champion = if (state.format == TournamentFormat.KNOCKOUT && activePlayers.size == 1) activePlayers.first().id else state.championId
        return state.copy(
            currentRound = nextRound,
            players = updatedPlayers,
            pairings = state.pairings + newPairings,
            championId = champion
        )
    }

    fun recordResult(state: LocalTournament, pairingId: String, result: MatchResult): LocalTournament {
        require(result != MatchResult.BYE) { "Ein Freilos wird automatisch gewertet." }
        val pairing = state.pairings.firstOrNull { it.id == pairingId }
            ?: throw IllegalArgumentException("Paarung nicht gefunden.")
        require(pairing.round == state.currentRound) { "Nur die aktuelle Runde kann gewertet werden." }
        require(pairing.result == null) { "Dieses Ergebnis wurde bereits gespeichert." }
        val blackId = pairing.blackId ?: throw IllegalArgumentException("Das Freilos benötigt kein Ergebnis.")
        require(!(state.format == TournamentFormat.KNOCKOUT && result == MatchResult.DRAW)) {
            "Im K.-o.-System muss ein Sieger feststehen. Entscheide die Partie mit einer Blitz- oder Schnellschach-Entscheidung."
        }

        val white = state.players.first { it.id == pairing.whiteId }
        val black = state.players.first { it.id == blackId }
        val updatedPlayers = state.players.map { player ->
            when (player.id) {
                white.id -> when (result) {
                    MatchResult.WHITE_WIN -> player.copy(points = player.points + 2, wins = player.wins + 1, opponents = player.opponents + black.id)
                    MatchResult.BLACK_WIN -> player.copy(losses = player.losses + 1, opponents = player.opponents + black.id, eliminated = state.format == TournamentFormat.KNOCKOUT)
                    MatchResult.DRAW -> player.copy(points = player.points + 1, draws = player.draws + 1, opponents = player.opponents + black.id)
                    MatchResult.BYE -> player
                }
                black.id -> when (result) {
                    MatchResult.WHITE_WIN -> player.copy(losses = player.losses + 1, opponents = player.opponents + white.id, eliminated = state.format == TournamentFormat.KNOCKOUT)
                    MatchResult.BLACK_WIN -> player.copy(points = player.points + 2, wins = player.wins + 1, opponents = player.opponents + white.id)
                    MatchResult.DRAW -> player.copy(points = player.points + 1, draws = player.draws + 1, opponents = player.opponents + white.id)
                    MatchResult.BYE -> player
                }
                else -> player
            }
        }
        val updatedPairings = state.pairings.map {
            if (it.id == pairingId) it.copy(result = result) else it
        }
        val active = updatedPlayers.filterNot { it.eliminated }
        val champion = if (state.format == TournamentFormat.KNOCKOUT &&
            updatedPairings.filter { it.round == state.currentRound }.all { it.result != null } &&
            active.size == 1
        ) active.first().id else state.championId
        return state.copy(players = updatedPlayers, pairings = updatedPairings, championId = champion)
    }

    /**
     * Buchholz tie-break: sum of the current tournament points scored by
     * every opponent this player has faced. Byes are not opponents.
     */
    fun buchholzScore(state: LocalTournament, playerId: String): Int {
        val player = state.players.firstOrNull { it.id == playerId } ?: return 0
        return player.opponents.sumOf { opponentId ->
            state.players.firstOrNull { it.id == opponentId }?.points ?: 0
        }
    }

    fun standings(state: LocalTournament): List<TournamentPlayer> =
        state.players.sortedWith(
            compareByDescending<TournamentPlayer> { it.points }
                .thenByDescending { buchholzScore(state, it.id) }
                .thenByDescending { it.wins }
                .thenByDescending { it.draws }
                .thenBy { it.name.lowercase() }
        )

    fun playerName(state: LocalTournament, id: String?): String =
        if (id == null) "Freilos" else state.players.firstOrNull { it.id == id }?.name ?: "Unbekannt"

    fun serialize(state: LocalTournament): String {
        val root = JSONObject()
            .put("name", state.name)
            .put("format", state.format.name)
            .put("targetRounds", state.targetRounds)
            .put("currentRound", state.currentRound)
            .put("championId", state.championId)
        val players = JSONArray()
        state.players.forEach { player ->
            val opponents = JSONArray()
            player.opponents.forEach { opponents.put(it) }
            players.put(
                JSONObject()
                    .put("id", player.id)
                    .put("name", player.name)
                    .put("points", player.points)
                    .put("wins", player.wins)
                    .put("draws", player.draws)
                    .put("losses", player.losses)
                    .put("byes", player.byes)
                    .put("opponents", opponents)
                    .put("eliminated", player.eliminated)
            )
        }
        val pairings = JSONArray()
        state.pairings.forEach { pairing ->
            pairings.put(
                JSONObject()
                    .put("id", pairing.id)
                    .put("round", pairing.round)
                    .put("whiteId", pairing.whiteId)
                    .put("blackId", pairing.blackId)
                    .put("result", pairing.result?.name)
            )
        }
        root.put("players", players).put("pairings", pairings)
        return root.toString()
    }

    fun deserialize(json: String?): LocalTournament? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(json)
            val playerArray = root.getJSONArray("players")
            val players = (0 until playerArray.length()).map { index ->
                val item = playerArray.getJSONObject(index)
                val opponentArray = item.optJSONArray("opponents") ?: JSONArray()
                val opponents = (0 until opponentArray.length()).map { opponentArray.getString(it) }.toSet()
                TournamentPlayer(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    points = item.optInt("points"),
                    wins = item.optInt("wins"),
                    draws = item.optInt("draws"),
                    losses = item.optInt("losses"),
                    byes = item.optInt("byes"),
                    opponents = opponents,
                    eliminated = item.optBoolean("eliminated")
                )
            }
            val pairingArray = root.optJSONArray("pairings") ?: JSONArray()
            val pairings = (0 until pairingArray.length()).map { index ->
                val item = pairingArray.getJSONObject(index)
                val black = item.optString("blackId").takeIf { it.isNotBlank() && it != "null" }
                val result = item.optString("result").takeIf { it.isNotBlank() && it != "null" }
                    ?.let { MatchResult.entries.firstOrNull { entry -> entry.name == it } }
                TournamentPairing(
                    id = item.getString("id"),
                    round = item.getInt("round"),
                    whiteId = item.getString("whiteId"),
                    blackId = black,
                    result = result
                )
            }
            LocalTournament(
                name = root.getString("name"),
                format = TournamentFormat.fromStored(root.optString("format")),
                targetRounds = root.optInt("targetRounds", 5),
                currentRound = root.optInt("currentRound"),
                players = players,
                pairings = pairings,
                championId = root.optString("championId").takeIf { it.isNotBlank() && it != "null" }
            )
        }.getOrNull()
    }

    private fun swissPairings(state: LocalTournament, round: Int): List<TournamentPairing> {
        val waiting = standings(state).filterNot { it.eliminated }.toMutableList()
        val pairings = mutableListOf<TournamentPairing>()
        var matchNumber = 1
        while (waiting.size >= 2) {
            val white = waiting.removeAt(0)
            var opponentIndex = waiting.indexOfFirst { it.id !in white.opponents }
            if (opponentIndex < 0) opponentIndex = 0
            val black = waiting.removeAt(opponentIndex)
            pairings += TournamentPairing("r" + round + "m" + matchNumber++, round, white.id, black.id)
        }
        if (waiting.size == 1) {
            val candidate = waiting.firstOrNull { it.byes == 0 } ?: waiting.first()
            pairings += TournamentPairing("r" + round + "m" + matchNumber, round, candidate.id, null, MatchResult.BYE)
        }
        return pairings
    }

    private fun roundRobinPairings(state: LocalTournament, round: Int): List<TournamentPairing> {
        val order = state.players.map { it.id as String? }.toMutableList()
        if (order.size % 2 != 0) order.add(null)
        repeat(round - 1) {
            val last = order.removeAt(order.lastIndex)
            order.add(1, last)
        }
        val result = mutableListOf<TournamentPairing>()
        val half = order.size / 2
        for (index in 0 until half) {
            val first = order[index]
            val second = order[order.lastIndex - index]
            if (first != null && second != null) {
                val white = if (round % 2 == 0) second else first
                val black = if (round % 2 == 0) first else second
                result += TournamentPairing("r" + round + "m" + (index + 1), round, white, black)
            } else {
                val byePlayer = first ?: second
                if (byePlayer != null) result += TournamentPairing("r" + round + "m" + (index + 1), round, byePlayer, null, MatchResult.BYE)
            }
        }
        return result
    }

    private fun knockoutPairings(state: LocalTournament, round: Int): List<TournamentPairing> {
        val active = standings(state).filterNot { it.eliminated }.toMutableList()
        val pairings = mutableListOf<TournamentPairing>()
        var matchNumber = 1
        while (active.size >= 2) {
            val white = active.removeAt(0)
            val black = active.removeAt(active.lastIndex)
            pairings += TournamentPairing("r" + round + "m" + matchNumber++, round, white.id, black.id)
        }
        if (active.size == 1) {
            val player = active.first()
            pairings += TournamentPairing("r" + round + "m" + matchNumber, round, player.id, null, MatchResult.BYE)
        }
        return pairings
    }
}
