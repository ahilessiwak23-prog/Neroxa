package com.rook.chess

import android.content.Context
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveList
import com.rook.chess.analysis.MoveReview
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import kotlin.concurrent.thread
import kotlin.math.abs

data class StockfishInfo(
    val depth: Int,
    val scoreText: String,
    val pv: String
)

data class GameAnalysisResult(
    val reviews: List<MoveReview>,
    val engineDepth: Int
)

private data class PositionEvaluation(
    val scoreCp: Int?,
    val bestMove: String?
)

object StockfishRunner {
    fun analyze(
        context: Context,
        fen: String,
        depth: Int,
        onInfo: (StockfishInfo) -> Unit,
        onFinished: (String?, String?) -> Unit
    ) {
        run(context, fen, depth.coerceIn(1, 24), 8, onInfo, onFinished)
    }

    fun bestMove(
        context: Context,
        fen: String,
        skillLevel: Int = 4,
        onFinished: (String?, String?) -> Unit
    ) {
        val skill = skillLevel.coerceIn(0, 20)
        val depth = when {
            skill <= 2 -> 4
            skill <= 6 -> 6
            skill <= 12 -> 8
            else -> 11
        }
        run(context, fen, depth, skill, {}, onFinished)
    }


    fun analyzePgn(
        context: Context,
        pgn: String,
        depth: Int = 8,
        onProgress: (Int, Int) -> Unit,
        onFinished: (GameAnalysisResult?, String?) -> Unit
    ) {
        thread(name = "rookx-stockfish-game-analysis", isDaemon = true) {
            var process: Process? = null
            try {
                val fen = Regex("""(?m)^\[FEN\s+"([^"]+)"\]\s*$""")
                    .find(pgn)?.groupValues?.getOrNull(1)
                    ?: "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
                val moveText = pgn
                    .replace(Regex("""(?m)^\[[^\]]*\]\s*$"""), " ")
                    .replace(Regex("""\{[^}]*}"""), " ")
                    .replace(Regex("""\([^)]*\)"""), " ")
                    .replace(Regex("""(?m);.*$"""), " ")
                    .replace(Regex("""\$\d+"""), " ")
                    .replace(Regex("""\s+"""), " ")
                    .trim()
                val sanMoves = moveText.split(Regex("""\s+"""))
                    .map { it.replace(Regex("""^\d+\.(\.\.)?"""), "").trim().trimEnd('!', '?') }
                    .filter { it.isNotBlank() && it !in setOf("1-0", "0-1", "1/2-1/2", "*", "e.p.") }
                if (sanMoves.isEmpty()) throw IllegalArgumentException("Die PGN-Datei enthält keine Züge.")

                val moveList = MoveList(fen)
                moveList.loadFromSan(sanMoves.joinToString(" "))
                if (moveList.isEmpty()) throw IllegalArgumentException("Die PGN-Zugfolge ist leer oder ungültig.")
                val sanTokens = moveList.toSan().split(Regex("""\s+""")).filter { it.isNotBlank() }
                val replay = Board()
                replay.loadFromFen(fen)
                val positions = mutableListOf<String>()
                positions += replay.getFen()
                moveList.forEach { move ->
                    if (!replay.doMove(move)) throw IllegalArgumentException("Eine PGN-Zugfolge enthält einen illegalen Zug.")
                    positions += replay.getFen()
                }
                val searchDepth = depth.coerceIn(4, 16)

                val executable = File(context.applicationInfo.nativeLibraryDir, "libstockfish.so")
                if (!executable.exists()) {
                    throw IllegalStateException("Diese APK enthält keine Stockfish-Datei für diese Gerätearchitektur.")
                }
                executable.setExecutable(true, false)
                process = ProcessBuilder(executable.absolutePath).redirectErrorStream(true).start()
                val writer = BufferedWriter(OutputStreamWriter(process.outputStream))
                val reader = BufferedReader(InputStreamReader(process.inputStream))

                fun send(command: String) {
                    writer.write(command)
                    writer.newLine()
                    writer.flush()
                }

                send("uci")
                var uciReady = false
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.trim() == "uciok") {
                        uciReady = true
                        break
                    }
                }
                if (!uciReady) throw IllegalStateException("Stockfish hat die UCI-Initialisierung nicht abgeschlossen.")
                send("setoption name Threads value 2")
                send("setoption name Hash value 64")
                send("setoption name Skill Level value 20")
                send("isready")
                var ready = false
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.trim() == "readyok") {
                        ready = true
                        break
                    }
                }
                if (!ready) throw IllegalStateException("Stockfish wurde nicht bereit.")

                val evaluations = mutableListOf<PositionEvaluation>()
                positions.forEachIndexed { index, positionFen ->
                    send("position fen " + positionFen)
                    send("go depth " + searchDepth)
                    var score: Int? = null
                    var bestMove: String? = null
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.startsWith("info ")) {
                            parseScore(line)?.let { score = it }
                        } else if (line.startsWith("bestmove ")) {
                            bestMove = line.split(Regex("""\s+""")).getOrNull(1)
                                ?.takeUnless { it == "(none)" }
                            break
                        }
                    }
                    evaluations += PositionEvaluation(score, bestMove)
                    onProgress(index + 1, positions.size)
                }

                val reviews = moveList.indices.map { index ->
                    val before = evaluations[index]
                    val afterForMover = evaluations[index + 1].scoreCp?.let { -it }
                    MoveReview(
                        san = sanTokens.getOrNull(index) ?: moveList[index].toString(),
                        evaluationBeforeCp = before.scoreCp,
                        evaluationAfterCp = afterForMover,
                        bestMoveSan = before.bestMove?.let { uciToSan(positions[index], it) },
                        quality = MoveReview.classifyMove(before.scoreCp, afterForMover)
                    )
                }
                onFinished(GameAnalysisResult(reviews, searchDepth), null)
            } catch (error: Throwable) {
                onFinished(null, error.message ?: "Die Partie konnte nicht analysiert werden.")
            } finally {
                runCatching { process?.destroy() }
            }
        }
    }

    private fun parseScore(line: String): Int? {
        val tokens = line.trim().split(Regex("""\s+"""))
        if ("upperbound" in tokens || "lowerbound" in tokens) return null
        val scoreIndex = tokens.indexOf("score")
        if (scoreIndex < 0 || scoreIndex + 2 >= tokens.size) return null
        if (tokens[scoreIndex + 1] != "cp") return null
        return tokens[scoreIndex + 2].toIntOrNull()
    }

    private fun uciToSan(fen: String, uci: String): String? = runCatching {
        val board = Board()
        board.loadFromFen(fen)
        val moves = MoveList(fen)
        moves.add(Move(uci, board.getSideToMove()))
        moves.toSan().trim()
    }.getOrNull()

    private fun run(
        context: Context,
        fen: String,
        depth: Int,
        skill: Int,
        onInfo: (StockfishInfo) -> Unit,
        onFinished: (String?, String?) -> Unit
    ) {
        thread(name = "rookx-stockfish", isDaemon = true) {
            var process: Process? = null
            try {
                val executable = File(context.applicationInfo.nativeLibraryDir, "libstockfish.so")
                if (!executable.exists()) {
                    throw IllegalStateException("Diese APK enthält noch keine Stockfish-Datei für die Gerätearchitektur.")
                }
                executable.setExecutable(true, false)
                process = ProcessBuilder(executable.absolutePath).redirectErrorStream(true).start()
                val writer = BufferedWriter(OutputStreamWriter(process.outputStream))
                val reader = BufferedReader(InputStreamReader(process.inputStream))

                fun send(command: String) {
                    writer.write(command)
                    writer.newLine()
                    writer.flush()
                }

                send("uci")
                var ready = false
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.trim() == "uciok") {
                        ready = true
                        break
                    }
                }
                if (!ready) throw IllegalStateException("Stockfish hat die UCI-Initialisierung nicht abgeschlossen.")

                send("setoption name Threads value 2")
                send("setoption name Hash value 64")
                send("setoption name Skill Level value " + skill.coerceIn(0, 20))
                send("isready")
                var readyForSearch = false
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.trim() == "readyok") {
                        readyForSearch = true
                        break
                    }
                }
                if (!readyForSearch) throw IllegalStateException("Stockfish wurde nicht bereit.")

                send("position fen " + fen)
                send("go depth " + depth)
                var bestMove: String? = null
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.startsWith("info ")) {
                        parseInfo(line)?.let(onInfo)
                    } else if (line.startsWith("bestmove ")) {
                        bestMove = line.split(Regex("\\s+")).getOrNull(1)?.takeUnless { it == "(none)" }
                        break
                    }
                }
                if (bestMove == null) {
                    onFinished(null, "Stockfish hat keinen legalen Zug geliefert.")
                } else {
                    onFinished(bestMove, null)
                }
            } catch (error: Throwable) {
                onFinished(null, error.message ?: "Stockfish konnte nicht gestartet werden.")
            } finally {
                runCatching { process?.destroy() }
            }
        }
    }

    private fun parseInfo(line: String): StockfishInfo? {
        val tokens = line.trim().split(Regex("\\s+"))
        val depthIndex = tokens.indexOf("depth")
        val scoreIndex = tokens.indexOf("score")
        if (depthIndex < 0 || scoreIndex < 0 || scoreIndex + 2 >= tokens.size) return null
        val depth = tokens.getOrNull(depthIndex + 1)?.toIntOrNull() ?: return null
        val scoreType = tokens[scoreIndex + 1]
        val scoreValue = tokens[scoreIndex + 2].toIntOrNull() ?: return null
        val scoreText = when (scoreType) {
            "cp" -> {
                val value = scoreValue / 100.0
                val prefix = if (value > 0) "+" else ""
                "Bewertung " + prefix + "%.2f".format(value)
            }
            "mate" -> "Mattbewertung: " + if (scoreValue > 0) "Matt in " + scoreValue else "Matt gegen uns in " + abs(scoreValue)
            else -> "Bewertung wird berechnet"
        }
        val pvIndex = tokens.indexOf("pv")
        val pv = if (pvIndex >= 0 && pvIndex + 1 < tokens.size) tokens.drop(pvIndex + 1).take(10).joinToString(" ") else ""
        return StockfishInfo(depth, scoreText, pv)
    }
}
