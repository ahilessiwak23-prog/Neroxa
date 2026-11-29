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
