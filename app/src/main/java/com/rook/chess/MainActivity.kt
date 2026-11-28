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

private val Ink = Color(0xFF101820)
private val Panel = Color(0xFF192630)
private val Mint = Color(0xFFB8F28B)
private val Muted = Color(0xFF9BAAB3)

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

    Surface(Modifier.fillMaxSize(), color = Ink) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("ROOK", fontSize = 31.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                    Text("DENKE. BERECHNE. SPIELE.", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                }
                TextButton(onClick = { showSettings = !showSettings }) { Text("EINSTELLUNGEN") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatPill("OFFLINE", "Bereit")
                StatPill("LEVEL", "Alle Stärken")
                StatPill("MODUS", selectedMode)
            }
            Text("Dein nächster Zug beginnt hier.", fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text("Spiele eine Partie oder trainiere mit spezialisierten Schach-Coaches.", color = Muted)
            Text("SPIELMODUS", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            ModeSelector(selectedMode) { selectedMode = it }
            if (blindfold) BlindfoldPanel() else ChessBoard()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Blindschach", fontWeight = FontWeight.SemiBold)
                    Text("Brett ausblenden und Züge im Kopf verfolgen", color = Muted, fontSize = 12.sp)
                }
                Switch(checked = blindfold, onCheckedChange = { blindfold = it })
            }
            CoachPanel(selectedCoach) { selectedCoach = it }
            if (showSettings) SettingsPanel()
            Text("ROOK  •  BUILD 0.1.0  •  FOUNDATION", color = Muted, fontSize = 10.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column(Modifier.background(Panel, MaterialTheme.shapes.medium).padding(horizontal = 12.dp, vertical = 9.dp)) {
        Text(label, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
        Text(value, color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
