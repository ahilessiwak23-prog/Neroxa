package com.rook.chess

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFFF7F6F2)
private val Panel = Color(0xFFFFFFFF)
private val Mint = Color(0xFF242424)
private val Muted = Color(0xFF686868)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RookTheme { RookHome() } }
    }
}

@Composable
private fun RookTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(primary = Mint, background = Ink, surface = Panel,
            onBackground = Color.White, onSurface = Color.White),
        content = content
    )
}

@Composable
private fun RookHome() {
    var selectedMode by remember { mutableStateOf("Klassisch") }
    var selectedCoach by remember { mutableStateOf(CoachType.GRANDMASTER) }
    var showSettings by remember { mutableStateOf(false) }
    var blindfold by remember { mutableStateOf(false) }
    var selectedTrack by remember { mutableStateOf(com.rook.chess.training.TrainingTrack.FOUNDATIONS) }
    var selectedLessonId by remember { mutableStateOf(com.rook.chess.training.TrainingCatalog.lessons.first().id) }
    var completedLessons by remember { mutableStateOf(setOf<String>()) }
    var totalXp by remember { mutableIntStateOf(0) }

    Surface(Modifier.fillMaxSize(), color = Ink) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("ROOKX", fontSize = 31.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, color = Color(0xFF111111))
                    Text("SCHACH · TRAINING · TURNIERE", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp)
                }
                TextButton(onClick = { showSettings = !showSettings }) { Text("EINSTELLUNGEN") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatPill("OFFLINE", "Bereit")
                StatPill("LEVEL", "Alle Stärken")
                StatPill("MODUS", selectedMode)
            }
            Text("Dein nächster Zug beginnt hier.", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color(0xFF171717))
            Text("Spiele eine Partie oder trainiere mit spezialisierten Schach-Coaches.", color = Muted)
            Text("SPIELMODUS", color = Color(0xFF333333), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            ModeSelector(selectedMode) { selectedMode = it }
            if (blindfold) BlindfoldPanel() else com.rook.chess.game.ChessGamePanel()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Blindschach", fontWeight = FontWeight.SemiBold)
                    Text("Brett ausblenden und Züge im Kopf verfolgen", color = Muted, fontSize = 12.sp)
                }
                Switch(checked = blindfold, onCheckedChange = { blindfold = it })
            }
            CoachPanel(selectedCoach) { selectedCoach = it }
            TrainingCenterPanel(selectedTrack, selectedLessonId, completedLessons, totalXp,
                onTrack = { selectedTrack = it; selectedLessonId = com.rook.chess.training.TrainingCatalog.byTrack(it).first().id },
                onLesson = { selectedLessonId = it },
                onComplete = { if (selectedLessonId !in completedLessons) { completedLessons = completedLessons + selectedLessonId; totalXp += 37 } })
            if (showSettings) SettingsPanel()
            Text("ROOKX  •  BUILD 0.2.0", color = Muted, fontSize = 10.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column(Modifier.background(Panel, MaterialTheme.shapes.medium).padding(horizontal = 12.dp, vertical = 9.dp)) {
        Text(label, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
        Text(value, color = Color(0xFF222222), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ModeSelector(selected: String, onSelect: (String) -> Unit) {
    val modes = listOf("Klassisch", "Blitz", "Rapid", "960", "Training")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        modes.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { mode ->
                    FilterChip(selected = selected == mode, onClick = { onSelect(mode) },
                        label = { Text(mode) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Mint, selectedLabelColor = Ink))
                }
            }
        }
    }
}

@Composable
private fun ChessBoard() {
    val pieces = remember {
        listOf("♜","♞","♝","♛","♚","♝","♞","♜","♟","♟","♟","♟","♟","♟","♟","♟",
            "","","","","","","","","","","","","","","","","","","","","","","","","","","","","","","","","",
            "♙","♙","♙","♙","♙","♙","♙","♙","♖","♘","♗","♕","♔","♗","♘","♖")
    }
    var selected by remember { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(10.dp)) {
        for (rank in 0..7) {
            Row {
                for (file in 0..7) {
                    val index = rank * 8 + file
                    val light = (rank + file) % 2 == 0
                    val square = if (selected == index) Mint else if (light) Color(0xFFE5E1D8) else Color(0xFF668477)
                    Box(Modifier.weight(1f).aspectRatio(1f).background(square), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { selected = if (selected == index) -1 else index },
                            contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxSize()) {
                            Text(pieces[index], fontSize = 29.sp,
                                color = if (pieces[index].isNotEmpty() && index < 32) Ink else Color.White)
                        }
                    }
                }
            }
        }
        Text("Demo-Stellung – die vollständige Zug- und Engine-Logik folgt in den nächsten Ausbaustufen.",
            color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun BlindfoldPanel() {
    Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(18.dp)) {
        Text("BLINDSCHACH", color = Mint, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Spacer(Modifier.height(8.dp))
        Text("Das Brett ist ausgeblendet.", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Trainiere deine Vorstellungskraft. Sprachausgabe und Notations-Eingabe werden ergänzt.",
            color = Muted)
    }
}

@Composable
private fun CoachPanel(selected: CoachType, onSelect: (CoachType) -> Unit) {
    val advice = remember(selected) { com.rook.chess.coaching.CoachEngine().prompt(selected, com.rook.chess.coaching.ThinkingPhase.BEFORE_MOVE) }
    Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("DEINE COACHES", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Wähle einen Trainer mit eigenem Schwerpunkt.", color = Muted, fontSize = 12.sp)
        CoachType.entries.forEach { coach ->
            Surface(onClick = { onSelect(coach) },
                color = if (coach == selected) Color(0xFF293C36) else Color(0xFF202E38),
                shape = MaterialTheme.shapes.medium) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(coach.title, fontWeight = FontWeight.Bold)
                        Text(coach.description, color = Muted, fontSize = 11.sp)
                    }
                    if (coach == selected) Text("AKTIV", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text("Schwerpunkt: ${selected.focus}", color = Mint, fontSize = 12.sp)
        Text(advice.message, color = Muted, fontSize = 12.sp)
        advice.questions.forEach { question -> Text("• " + question, fontSize = 11.sp) }
        Text("Training: " + advice.nextDrill, color = Mint, fontSize = 11.sp)
    }
}

@Composable
private fun SettingsPanel() {
    var coordinates by remember { mutableStateOf(true) }
    var hints by remember { mutableStateOf(true) }
    var sound by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(16.dp)) {
        Text("SPIELEINSTELLUNGEN", color = Mint, fontWeight = FontWeight.Bold)
        SettingSwitch("Brettkoordinaten", coordinates) { coordinates = it }
        SettingSwitch("Mögliche Züge anzeigen", hints) { hints = it }
        SettingSwitch("Soundeffekte", sound) { sound = it }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun TrainingCenterPanel(
    track: com.rook.chess.training.TrainingTrack,
    lessonId: String,
    completed: Set<String>,
    xp: Int,
    onTrack: (com.rook.chess.training.TrainingTrack) -> Unit,
    onLesson: (String) -> Unit,
    onComplete: () -> Unit
) {
    val lessons = com.rook.chess.training.TrainingCatalog.byTrack(track)
    val lesson = com.rook.chess.training.TrainingCatalog.find(lessonId) ?: lessons.first()
    Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("ROOK TRAINING CENTER", color = Mint, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Dein Trainingsplan", fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text("Lerne systematisch: Grundlagen, Taktik, Eröffnungen, Strategie und Endspiele.", color = Muted, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("FORTSCHRITT: " + completed.size + "/" + com.rook.chess.training.TrainingCatalog.lessons.size, Modifier.weight(1f), color = Muted, fontSize = 11.sp)
            Text(xp.toString() + " XP", color = Mint, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { completed.size.toFloat() / com.rook.chess.training.TrainingCatalog.lessons.size.toFloat() },
            modifier = Modifier.fillMaxWidth(), color = Mint
        )
        com.rook.chess.training.TrainingTrack.entries.forEach { item ->
            FilterChip(selected = item == track, onClick = { onTrack(item) }, label = { Text(item.label) })
        }
        lessons.forEach { item ->
            Surface(onClick = { onLesson(item.id) }, color = if (item.id == lessonId) Color(0xFF293C36) else Color(0xFF202E38),
                shape = MaterialTheme.shapes.medium) {
                Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, fontWeight = FontWeight.SemiBold)
                        Text(item.durationMinutes.toString() + " Minuten · Level " + item.level, color = Muted, fontSize = 11.sp)
                    }
                    Text(if (item.id in completed) "✓ ERLEDIGT" else "ÖFFNEN", color = Mint, fontSize = 10.sp)
                }
            }
        }
        Divider(color = Color(0xFF34434B))
        Text(lesson.title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(lesson.objective, color = Mint, fontSize = 13.sp)
        Text(lesson.explanation, color = Muted, fontSize = 12.sp)
        Text("AUFGABE", color = Mint, fontWeight = FontWeight.Bold, fontSize = 10.sp)
        Text(lesson.challenge, fontSize = 13.sp)
        Text("COACH-TIPP: " + lesson.coachTip, color = Muted, fontSize = 12.sp)
        Button(onClick = onComplete, enabled = lesson.id !in completed, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
            Text(if (lesson.id in completed) "LEKTION ABGESCHLOSSEN" else "LEKTION ABSCHLIESSEN · +37 XP")
        }
        Text("Hinweis: Der Abschluss ist aktuell ein Fortschritts-Demo. Interaktive Aufgaben mit echter Schachstellung folgen.",
            color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun CoachAcademyPanel() {
    val engine = remember { com.rook.chess.coaching.CoachEngine() }
    Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("COACH AKADEMIE", color = Mint, fontWeight = FontWeight.Bold)
        CoachType.entries.forEach { coach ->
            val advice = engine.prompt(coach, com.rook.chess.coaching.ThinkingPhase.BEFORE_MOVE)
            Text(coach.title, fontWeight = FontWeight.Bold)
            Text(advice.message, color = Muted, fontSize = 12.sp)
            Text(advice.questions.first(), fontSize = 12.sp)
            Text("Training: " + advice.nextDrill, color = Mint, fontSize = 11.sp)
        }
    }
}