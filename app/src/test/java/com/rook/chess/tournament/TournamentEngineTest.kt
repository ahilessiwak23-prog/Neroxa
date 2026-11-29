package com.rook.chess.tournament

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentEngineTest {
    private fun tournament(format: TournamentFormat, playerNames: List<String>, rounds: Int = 5): LocalTournament {
        var state = TournamentEngine.create("Testarena", format, rounds)
        playerNames.forEach { state = TournamentEngine.addPlayer(state, it) }
        return state
    }

    @Test
    fun swissTournamentPairsPlayersAndUpdatesStandings() {
        var state = tournament(TournamentFormat.SWISS, listOf("Anna", "Ben", "Cem", "Dana"), 2)
        state = TournamentEngine.pairNextRound(state)
        assertEquals(2, state.pairings.count { it.round == 1 })
        state.pairings.filter { it.round == 1 && it.blackId != null }.forEach {
            state = TournamentEngine.recordResult(state, it.id, MatchResult.WHITE_WIN)
        }
        assertTrue(state.isRoundComplete)
        state = TournamentEngine.pairNextRound(state)
        assertEquals(2, state.pairings.count { it.round == 2 })
        assertEquals(4, TournamentEngine.standings(state).size)
    }

    @Test
    fun oddSwissFieldAwardsAutomaticBye() {
        val state = TournamentEngine.pairNextRound(
            tournament(TournamentFormat.SWISS, listOf("Anna", "Ben", "Cem"), 3)
        )
        val bye = state.pairings.single { it.result == MatchResult.BYE }
        val player = state.players.single { it.id == bye.whiteId }
        assertEquals(2, player.points)
        assertEquals(1, player.byes)
        assertTrue(state.isRoundComplete.not())
    }

    @Test
    fun roundRobinSchedulesEveryPairOnce() {
        var state = tournament(TournamentFormat.ROUND_ROBIN, listOf("Anna", "Ben", "Cem", "Dana"))
        val seenPairs = mutableSetOf<Set<String>>()
        repeat(3) {
            state = TournamentEngine.pairNextRound(state)
            val roundPairs = state.pairings.filter { it.round == state.currentRound }
            assertEquals(2, roundPairs.size)
            roundPairs.filter { it.blackId != null }.forEach { pairing ->
                seenPairs += setOf(pairing.whiteId, pairing.blackId!!)
                state = TournamentEngine.recordResult(state, pairing.id, MatchResult.DRAW)
            }
        }
        assertEquals(6, seenPairs.size)
        assertTrue(state.isFinished)
    }

    @Test
    fun swissStandingsUseBuchholzAsFirstTieBreak() {
        var state = tournament(TournamentFormat.SWISS, listOf("Anna", "Ben", "Cem", "Dana"), 2)
        state = TournamentEngine.pairNextRound(state)
        val firstPair = state.pairings.first()
        val secondPair = state.pairings.last()
        state = TournamentEngine.recordResult(state, firstPair.id, MatchResult.WHITE_WIN)
        state = TournamentEngine.recordResult(state, secondPair.id, MatchResult.WHITE_WIN)

        // All winners have two points. Anna's opponent Ben scores more than
        // Dana, so Anna wins the Buchholz tie-break.
        val anna = state.players.first { it.name == "Anna" }
        val ben = state.players.first { it.name == "Ben" }
        val cem = state.players.first { it.name == "Cem" }
        val dana = state.players.first { it.name == "Dana" }
        val annaPair = state.pairings.first { it.whiteId == anna.id || it.blackId == anna.id }
        val danaPair = state.pairings.first { it.whiteId == dana.id || it.blackId == dana.id }
        val annaOpponent = state.players.first { it.id == (if (annaPair.whiteId == anna.id) annaPair.blackId else annaPair.whiteId) }
        val danaOpponent = state.players.first { it.id == (if (danaPair.whiteId == dana.id) danaPair.blackId else danaPair.whiteId) }
        // Force a distinct opponent score while retaining the same winner points.
        val adjusted = state.copy(players = state.players.map {
            when (it.id) {
                annaOpponent.id -> it.copy(points = 2)
                danaOpponent.id -> it.copy(points = 0)
                else -> it
            }
        })
        assertTrue(TournamentEngine.buchholzScore(adjusted, anna.id) > TournamentEngine.buchholzScore(adjusted, dana.id))
        assertEquals(anna.id, TournamentEngine.standings(adjusted).first().id)
    }

    @Test
    fun knockoutTournamentProducesChampion() {
        var state = tournament(TournamentFormat.KNOCKOUT, listOf("Anna", "Ben", "Cem", "Dana"), 5)
        state = TournamentEngine.pairNextRound(state)
        state.pairings.filter { it.round == 1 }.forEach {
            state = TournamentEngine.recordResult(state, it.id, MatchResult.WHITE_WIN)
        }
        state = TournamentEngine.pairNextRound(state)
        val final = state.pairings.single { it.round == 2 }
        state = TournamentEngine.recordResult(state, final.id, MatchResult.WHITE_WIN)
        assertNotNull(state.championId)
        assertTrue(state.isFinished)
    }
}
