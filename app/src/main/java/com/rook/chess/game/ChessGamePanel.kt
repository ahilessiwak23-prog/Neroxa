package com.rook.chess.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move

private val BoardLight = Color(0xFFE9E2D0)
private val BoardDark = Color(0xFF668477)
private val BoardPanel = Color(0xFF192630)
private val BoardMint = Color(0xFFB8F28B)

/** Interactive local chess board backed by chesslib's legal move generator. */
@Composable
fun ChessGamePanel() {
    val board = remember { Board() }
    var revision by remember { mutableIntStateOf(0) }
    var selectedFrom by remember { mutableStateOf<String?>(null) }
    val legalMoves = remember(revision) { board.legalMoves() }
    val legalTargets = remember(selectedFrom, revision) {
        legalMoves.filter { selectedFrom != null && it.toString().take(2) == selectedFrom }
            .map { it.toString().substring(2, 4) }.toSet()
    }
    val side = board.getSideToMove().toString()
    val isMate = board.isMated
    val isStalemate = board.isStaleMate
    val isDraw = board.isDraw

    Column(
        Modifier.fillMaxWidth().background(BoardPanel, RoundedCornerShape(22.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("PARTIE AM BRETT", color = BoardMint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text(if (side.contains("WHITE", true)) "Weiß am Zug" else "Schwarz am Zug", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { if (board.getBackup().isNotEmpty()) { board.undoMove(); selectedFrom = null; revision++ } }, enabled = board.getBackup().isNotEmpty()) { Text("ZURÜCK") }
                TextButton(onClick = { board.loadFromFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"); selectedFrom = null; revision++ }) { Text("NEUE PARTIE") }
            }
        }
        for (rankIndex in 0..7) {
            Row(Modifier.fillMaxWidth()) {
                for (fileIndex in 0..7) {
                    val file = ('a'.code + fileIndex).toChar().toString()
                    val rank = (8 - rankIndex).toString()
                    val uci = file + rank
                    val square = Square.valueOf((file + rank).uppercase())
                    val piece = board.getPiece(square).name()
                    val isSelected = selectedFrom == uci
                    val isTarget = uci in legalTargets
                    val base = if ((rankIndex + fileIndex) % 2 == 0) BoardLight else BoardDark
                    val tile = when { isSelected -> BoardMint; isTarget -> Color(0xFFB5D99A); else -> base }
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).background(tile),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            onClick = {
                                val chosen = selectedFrom?.let { from ->
                                    legalMoves.firstOrNull { it.toString().take(4) == from + uci }
                                }
                                if (chosen != null) {
                                    board.doMove(chosen)
                                    selectedFrom = null
                                    revision++
                                } else if (legalMoves.any { it.toString().take(2) == uci }) {
                                    selectedFrom = uci
                                } else {
                                    selectedFrom = null
                                }
                            },
                            color = Color.Transparent
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(pieceGlyph(piece), fontSize = 29.sp, color = if (piece.startsWith("WHITE")) Color.White else Color(0xFF111820))
                                if (isTarget) Box(Modifier.size(10.dp).background(Color(0xAA263B2F), RoundedCornerShape(50)))
                            }
                        }
                    }
                }
            }
        }
        val status = when {
            isMate -> "Schachmatt – Partie beendet"
            isStalemate -> "Patt – Remis"
            isDraw -> "Remis"
            board.isKingAttacked -> "Schach! Prüfe deine Verteidigung."
            else -> "Tippe eine Figur und danach ein markiertes Zielfeld."
        }
        Text(status, color = if (isMate || isStalemate || isDraw) BoardMint else Color(0xFFB8C5CC), fontSize = 12.sp)
        Text("Regelprüfung aktiv · ${legalMoves.size} legale Züge · Rochade, En passant und Umwandlung durch die Schachbibliothek", color = Color(0xFF9BAAB3), fontSize = 10.sp)
    }
}

private fun pieceGlyph(piece: String): String = when (piece) {
    "WHITE_KING" -> "♔"; "WHITE_QUEEN" -> "♕"; "WHITE_ROOK" -> "♖"; "WHITE_BISHOP" -> "♗"; "WHITE_KNIGHT" -> "♘"; "WHITE_PAWN" -> "♙";
    "BLACK_KING" -> "♚"; "BLACK_QUEEN" -> "♛"; "BLACK_ROOK" -> "♜"; "BLACK_BISHOP" -> "♝"; "BLACK_KNIGHT" -> "♞"; "BLACK_PAWN" -> "♟";
    else -> ""
}