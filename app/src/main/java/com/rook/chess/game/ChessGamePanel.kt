package com.rook.chess.game

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveList
import com.rook.chess.StockfishRunner
import java.time.LocalDate

private val BoardPanel = Color(0xFFFFFFFF)
private val BoardInk = Color(0xFF171717)
private val BoardMuted = Color(0xFF6D6A64)
private val Accent = Color(0xFF8A765F)

@Composable
fun ChessGamePanel(
    timeControl: TimeControl,
    boardTheme: String,
    showCoordinates: Boolean,
    showLegalHints: Boolean,
    blindfold: Boolean,
    playAgainstEngine: Boolean,
    engineSkill: Int,
    initialPgn: String,
    moveSound: Boolean,
    onPositionChanged: (String) -> Unit,
    onPgnChanged: (String) -> Unit,
    onGameFinished: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val restoredGame = remember {
        if (initialPgn.isBlank()) null else runCatching { parsePgn(initialPgn) }.getOrNull()
    }
    var board by remember { mutableStateOf(restoredGame?.first ?: Board()) }
    var moveList by remember { mutableStateOf(restoredGame?.second ?: MoveList()) }
    var revision by remember { mutableIntStateOf(0) }
    var selectedFrom by remember { mutableStateOf<String?>(null) }
    var flipped by remember { mutableStateOf(false) }
    var pendingPromotion by remember { mutableStateOf<List<Move>>(emptyList()) }
    var blindfoldSan by remember { mutableStateOf("") }
    var engineThinking by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Wähle eine Figur und danach ein markiertes Zielfeld.") }
    var lastExportText by remember { mutableStateOf("") }
    var gameResultReported by remember { mutableStateOf(false) }
    var clock by remember(timeControl) { mutableStateOf(ClockState.start(timeControl)) }
    val fen = board.getFen()
    val side = board.getSideToMove().toString()
    val gameOver = board.isMated || board.isStaleMate || board.isDraw
    val legalMoves = remember(revision) { board.legalMoves() }
    val legalTargets = remember(selectedFrom, revision) {
        legalMoves.filter { selectedFrom != null && it.toString().take(2) == selectedFrom }
            .map { it.toString().substring(2, 4) }.toSet()
    }
    val sanText = remember(revision) {
        runCatching { moveList.toSanWithMoveNumbers() }.getOrElse { moveList.joinToString(" ") { it.toString() } }
    }

    fun reportGameResult(result: String) {
        if (gameResultReported) return
        gameResultReported = true
        val notation = runCatching { moveList.toSanWithMoveNumbers() }
            .getOrElse { moveList.joinToString(" ") { it.toString() } }
        onGameFinished(result, notation, buildPgn(moveList, board))
    }

    fun publishPosition() {
        revision++
        selectedFrom = null
        onPositionChanged(board.getFen())
        onPgnChanged(buildPgn(moveList, board))
    }

    fun beep(ok: Boolean) {
        if (!moveSound) return
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
            tone.startTone(if (ok) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_NACK, 85)
            Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 140)
        }
    }

    fun restartClock() {
        clock = ClockState.start(timeControl, side.contains("WHITE", true))
    }

    fun requestEngineMove() {
        if (!playAgainstEngine || engineThinking || board.isMated || board.isStaleMate || board.isDraw || !board.getSideToMove().toString().contains("BLACK", true)) return
        engineThinking = true
        statusMessage = "Stockfish berechnet einen Zug …"
        StockfishRunner.bestMove(context, board.getFen(), engineSkill) { uci, error ->
            Handler(Looper.getMainLooper()).post {
                engineThinking = false
                if (error != null) {
                    statusMessage = error
                } else if (uci != null) {
                    runCatching {
                        val engineMove = Move(uci, board.getSideToMove())
                        if (!board.doMove(engineMove)) error("Stockfish-Zug war in der aktuellen Stellung nicht legal.")
                        moveList.add(engineMove)
                        clock = clock.completeMove(timeControl)
                        publishPosition()
                        statusMessage = "Stockfish hat " + uci + " gespielt."
                        when {
                            board.isMated && board.getSideToMove().toString().contains("WHITE", true) -> {
                                clock = clock.copy(running = false)
                                reportGameResult("BLACK_WIN")
                            }
                            board.isMated -> {
                                clock = clock.copy(running = false)
                                reportGameResult("WHITE_WIN")
                            }
                            board.isStaleMate || board.isDraw -> {
                                clock = clock.copy(running = false)
                                reportGameResult("DRAW")
                            }
                        }
                    }.onFailure { statusMessage = "Engine-Zug konnte nicht übernommen werden: " + (it.message ?: "unbekannter Fehler") }
                } else {
                    statusMessage = "Stockfish hat keinen Zug zurückgegeben."
                }
            }
        }
    }

    fun commitMove(move: Move, allowEngineReply: Boolean = true) {
        if (gameOver || engineThinking || clock.flagged) return
        val success = runCatching { board.doMove(move) }.getOrDefault(false)
        if (!success) {
            beep(false)
            statusMessage = "Dieser Zug ist nicht erlaubt."
            return
        }
        moveList.add(move)
        clock = clock.completeMove(timeControl)
        beep(true)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        publishPosition()
        statusMessage = when {
            board.isMated -> "Schachmatt – Partie beendet."
            board.isStaleMate -> "Patt – Remis."
            board.isDraw -> "Remis."
            board.isKingAttacked -> "Schach! Prüfe deine Verteidigung."
            else -> if (board.getSideToMove().toString().contains("WHITE", true)) "Weiß ist am Zug." else "Schwarz ist am Zug."
        }
        when {
            board.isMated && board.getSideToMove().toString().contains("WHITE", true) -> {
                clock = clock.copy(running = false)
                reportGameResult("BLACK_WIN")
            }
            board.isMated -> {
                clock = clock.copy(running = false)
                reportGameResult("WHITE_WIN")
            }
            board.isStaleMate || board.isDraw -> {
                clock = clock.copy(running = false)
                reportGameResult("DRAW")
            }
        }
        if (!gameOver && allowEngineReply && playAgainstEngine && board.getSideToMove().toString().contains("BLACK", true)) requestEngineMove()
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val pgn = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Datei konnte nicht geöffnet werden.")
                val imported = parsePgn(pgn)
                board = imported.first
                moveList = imported.second
                gameResultReported = true
                clock = ClockState.start(timeControl, board.getSideToMove().toString().contains("WHITE", true)).copy(running = false)
                statusMessage = "PGN importiert: " + moveList.size + " Halbzüge wurden legal nachgespielt."
                publishPosition()
            }.onFailure {
                statusMessage = "PGN-Import fehlgeschlagen: " + (it.message ?: "Datei ist ungültig.")
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-chess-pgn")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(lastExportText) }
                    ?: error("Datei konnte nicht gespeichert werden.")
                statusMessage = "PGN wurde exportiert."
            }.onFailure { statusMessage = "PGN-Export fehlgeschlagen: " + (it.message ?: "Dateifehler.") }
        }
    }

    LaunchedEffect(clock.running, clock.activeWhite, gameOver, timeControl) {
        var previous = SystemClock.elapsedRealtime()
        while (clock.running && !gameOver) {
            kotlinx.coroutines.delay(200)
            val now = SystemClock.elapsedRealtime()
            clock = clock.tick(now - previous)
            previous = now
            if (clock.flagged) {
                statusMessage = if (clock.activeWhite) "Zeit abgelaufen – Schwarz gewinnt auf Zeit." else "Zeit abgelaufen – Weiß gewinnt auf Zeit."
                reportGameResult(if (clock.activeWhite) "BLACK_WIN" else "WHITE_WIN")
            }
        }
    }

    LaunchedEffect(fen) {
        onPositionChanged(fen)
    }
    LaunchedEffect(fen, playAgainstEngine) {
        if (playAgainstEngine &&
            board.getSideToMove().toString().contains("BLACK", true) &&
            !board.isMated && !board.isStaleMate && !board.isDraw
        ) {
            requestEngineMove()
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BoardPanel),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color(0xFFE6E0D6)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("ROOKX · PARTIE", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                    Text(
                        when {
                            board.isMated -> "Schachmatt"
                            board.isStaleMate -> "Patt"
                            board.isDraw -> "Remis"
                            engineThinking -> "Stockfish denkt …"
                            side.contains("WHITE", true) -> "Weiß am Zug"
                            else -> "Schwarz am Zug"
                        },
                        color = BoardInk, fontWeight = FontWeight.Bold, fontSize = 19.sp
                    )
                }
                TextButton(onClick = { flipped = !flipped }) { Text("BRETT DREHEN", color = BoardInk, fontSize = 10.sp) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClockCard("WEISS", formatClock(clock.whiteMillis), clock.activeWhite && clock.running, Modifier.weight(1f))
                ClockCard("SCHWARZ", formatClock(clock.blackMillis), !clock.activeWhite && clock.running, Modifier.weight(1f))
            }

            if (blindfold) {
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFFF5F3EE), RoundedCornerShape(12.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("BLINDSCHACH", color = Accent, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                    Text("Das Brett ist ausgeblendet. Gib deinen Zug in algebraischer Notation ein, zum Beispiel e4, Sf3 oder O-O.", color = BoardMuted, fontSize = 13.sp)
                    OutlinedTextField(
                        value = blindfoldSan, onValueChange = { blindfoldSan = it },
                        modifier = Modifier.fillMaxWidth(), label = { Text("Dein Zug (SAN)") },
                        singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
                    )
                    Button(
                        onClick = {
                            runCatching {
                                val next = MoveList(moveList.startFen)
                                val history = moveList.toSan()
                                next.loadFromSan((history + " " + blindfoldSan.trim()).trim())
                                val rebuilt = Board()
                                rebuilt.loadFromFen(next.startFen)
                                next.forEach { if (!rebuilt.doMove(it)) error("Ungültige Zugfolge") }
                                board = rebuilt
                                moveList = next
                                blindfoldSan = ""
                                clock = clock.completeMove(timeControl)
                                publishPosition()
                                statusMessage = "Zug angenommen."
                            }.onFailure {
                                beep(false)
                                statusMessage = "Zug nicht erkannt: " + (it.message ?: "Bitte prüfe die Notation.")
                            }
                        },
                        enabled = blindfoldSan.isNotBlank() && !gameOver && !engineThinking,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = BoardInk, contentColor = Color.White)
                    ) { Text("ZUG AUSFÜHREN") }
                }
            } else {
                val (lightSquare, darkSquare) = when (boardTheme) {
                    "walnut" -> Color(0xFFE8D9C3) to Color(0xFF825B3E)
                    "slate" -> Color(0xFFE4E6E7) to Color(0xFF65717C)
                    "olive" -> Color(0xFFE7E6D0) to Color(0xFF777D56)
                    else -> Color(0xFFF0EDE5) to Color(0xFF9A8874)
                }
                Column(Modifier.fillMaxWidth().background(Color(0xFFF7F5F0), RoundedCornerShape(10.dp)).padding(5.dp)) {
                    for (displayRow in 0..7) {
                        Row(Modifier.fillMaxWidth()) {
                            for (displayFile in 0..7) {
                                val rank = if (!flipped) 8 - displayRow else displayRow + 1
                                val fileIndex = if (!flipped) displayFile else 7 - displayFile
                                val file = ('a'.code + fileIndex).toChar().toString()
                                val uci = file + rank.toString()
                                val square = Square.valueOf(uci.uppercase())
                                val piece = board.getPiece(square).name
                                val selected = selectedFrom == uci
                                val target = uci in legalTargets
                                val light = (rank + fileIndex) % 2 == 1
                                val tile = when {
                                    selected -> Color(0xFFD8B98D)
                                    showLegalHints && target -> Color(0xFFDDE7C8)
                                    light -> lightSquare
                                    else -> darkSquare
                                }
                                Box(
                                    Modifier.weight(1f).aspectRatio(1f).background(tile).clickable(enabled = !engineThinking && !gameOver && !blindfold && !clock.flagged) {
                                        val from = selectedFrom
                                        val matching = if (from != null) legalMoves.filter { it.toString().take(4) == from + uci } else emptyList()
                                        when {
                                            matching.size > 1 -> pendingPromotion = matching
                                            matching.size == 1 -> commitMove(matching.first())
                                            legalMoves.any { it.toString().take(2) == uci } -> selectedFrom = uci
                                            else -> selectedFrom = null
                                        }
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        pieceGlyph(piece),
                                        fontSize = 27.sp,
                                        color = if (piece.startsWith("WHITE")) Color.White else Color(0xFF181818),
                                        style = TextStyle(shadow = Shadow(Color(0x99000000), blurRadius = 2.5f))
                                    )
                                    if (showLegalHints && target) {
                                        Box(Modifier.size(9.dp).background(Color(0xAA333333), CircleShape).align(Alignment.Center))
                                    }
                                    if (showCoordinates && ((displayFile == 0) || (displayRow == 7))) {
                                        val coordinate = if (displayFile == 0) rank.toString() else file
                                        Text(
                                            coordinate,
                                            modifier = Modifier.align(if (displayFile == 0) Alignment.TopStart else Alignment.BottomEnd).padding(2.dp),
                                            fontSize = 8.sp, fontWeight = FontWeight.Bold,
                                            color = if (light) Color(0xFF75634F) else Color(0xFFF7F1E8)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (pendingPromotion.isNotEmpty()) {
                AlertDialog(
                    onDismissRequest = { pendingPromotion = emptyList() },
                    title = { Text("Bauernumwandlung") },
                    text = { Text("Wähle die Figur für die Umwandlung.") },
                    confirmButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            pendingPromotion.forEach { move ->
                                val letter = move.toString().last().uppercaseChar()
                                TextButton(onClick = { pendingPromotion = emptyList(); commitMove(move) }) {
                                    Text(when (letter) { 'Q' -> "Dame"; 'R' -> "Turm"; 'B' -> "Läufer"; 'N' -> "Springer"; else -> letter.toString() })
                                }
                            }
                        }
                    }
                )
            }

            Text(statusMessage, color = BoardMuted, fontSize = 12.sp)
            if (clock.flagged) Text("Partie durch Zeitüberschreitung beendet.", color = Color(0xFF9A4A36), fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        if (moveList.isNotEmpty()) {
                            val newList = MoveList(moveList)
                            if (newList.isNotEmpty()) newList.removeLast()
                            val rebuilt = Board()
                            rebuilt.loadFromFen(newList.startFen)
                            newList.forEach { rebuilt.doMove(it) }
                            board = rebuilt
                            moveList = newList
                            gameResultReported = false
                            clock = ClockState.start(timeControl, board.getSideToMove().toString().contains("WHITE", true))
                            publishPosition()
                            statusMessage = "Letzter Zug zurückgenommen. Uhr neu gestartet."
                        }
                    },
                    enabled = moveList.isNotEmpty() && !engineThinking && !gameOver,
                    modifier = Modifier.weight(1f)
                ) { Text("ZURÜCK") }
                OutlinedButton(
                    onClick = {
                        board = Board()
                        moveList = MoveList()
                        gameResultReported = false
                        pendingPromotion = emptyList()
                        clock = ClockState.start(timeControl)
                        publishPosition()
                        statusMessage = "Neue Partie gestartet."
                    },
                    enabled = !engineThinking,
                    modifier = Modifier.weight(1f)
                ) { Text("NEUE PARTIE") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = {
                    lastExportText = buildPgn(moveList, board)
                    exportLauncher.launch("rookx-partie-" + LocalDate.now().toString() + ".pgn")
                }, modifier = Modifier.weight(1f)) { Text("PGN EXPORT") }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/x-chess-pgn", "text/plain", "*/*")) }, modifier = Modifier.weight(1f)) { Text("PGN IMPORT") }
            }
            Text("ZUGLISTE", color = Accent, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.7.sp)
            Text(if (sanText.isBlank()) "Noch keine Züge." else sanText, color = BoardInk, fontSize = 12.sp)
            Text("Regelprüfung aktiv · " + legalMoves.size + " legale Züge · Rochade, En passant, Remis und Umwandlung werden geprüft.", color = BoardMuted, fontSize = 10.sp)
            if (playAgainstEngine) {
                Text(if (engineThinking) "Stockfish rechnet …" else "Engine-Gegner ist aktiviert.", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ClockCard(label: String, time: String, active: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier.background(if (active) Color(0xFFEFE8DC) else Color(0xFFF5F3EE), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Text(label, color = BoardMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(time, color = BoardInk, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

private fun formatClock(millis: Long): String {
    val seconds = (millis.coerceAtLeast(0) / 1000)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

private fun buildPgn(moveList: MoveList, board: Board): String {
    val result = when {
        board.isMated && board.getSideToMove().toString().contains("WHITE", true) -> "0-1"
        board.isMated -> "1-0"
        board.isStaleMate || board.isDraw -> "1/2-1/2"
        else -> "*"
    }
    val fenTag = if (moveList.startFen != "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1") {
        "[SetUp \"1\"]\n[FEN \"" + moveList.startFen + "\"]\n"
    } else ""
    val moves = runCatching { moveList.toSanWithMoveNumbers() }.getOrElse { moveList.joinToString(" ") { it.toString() } }
    return "[Event \"ROOKX Local Game\"]\n[Site \"ROOKX Android\"]\n[Date \"" +
        LocalDate.now().toString().replace("-", ".") + "\"]\n[Round \"-\"]\n[White \"Local Player\"]\n" +
        "[Black \"Local Player\"]\n[Result \"" + result + "\"]\n" + fenTag + "\n" + moves + " " + result + "\n"
}

private fun parsePgn(pgn: String): Pair<Board, MoveList> {
    val fen = Regex("(?m)^\\[FEN\\s+\"([^\"]+)\"\\]\\s*$").find(pgn)?.groupValues?.getOrNull(1)
        ?: "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
    val movesOnly = pgn
        .replace(Regex("(?m)^\\[[^\\]]*\\]\\s*$"), " ")
        .replace(Regex("\\{[^}]*}"), " ")
        .replace(Regex("\\([^)]*\\)"), " ")
        .replace(Regex("(?m);.*$"), " ")
        .replace(Regex("\\$\\d+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    val moveTokens = movesOnly.split(Regex("\\s+"))
        .filter { it !in setOf("1-0", "0-1", "1/2-1/2", "*") }
        .map { it.trim().trimEnd('!', '?') }
        .filter { it.isNotBlank() && it != "e.p." }
        .joinToString(" ")
    val moveList = MoveList(fen)
    moveList.loadFromSan(moveTokens)
    val board = Board()
    board.loadFromFen(fen)
    moveList.forEach { if (!board.doMove(it)) error("Ungültiger Zug: " + it.toString()) }
    return board to moveList
}

private fun pieceGlyph(piece: String): String = when (piece) {
    "WHITE_KING" -> "♔"; "WHITE_QUEEN" -> "♕"; "WHITE_ROOK" -> "♖"; "WHITE_BISHOP" -> "♗"; "WHITE_KNIGHT" -> "♘"; "WHITE_PAWN" -> "♙"
    "BLACK_KING" -> "♚"; "BLACK_QUEEN" -> "♛"; "BLACK_ROOK" -> "♜"; "BLACK_BISHOP" -> "♝"; "BLACK_KNIGHT" -> "♞"; "BLACK_PAWN" -> "♟"
    else -> ""
}
