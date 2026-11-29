package com.rook.chess

import android.content.Context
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
