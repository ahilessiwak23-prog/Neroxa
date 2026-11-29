package com.rook.chess

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rook.chess.analysis.MoveQuality
import com.rook.chess.analysis.MoveReview
import com.rook.chess.coaching.CoachEngine
import com.rook.chess.coaching.ThinkingPhase
import com.rook.chess.game.ChessGamePanel
import com.rook.chess.game.TimeControl
import com.rook.chess.training.TrainingCatalog
import com.rook.chess.training.TrainingTrack
import com.rook.chess.tournament.LocalTournament
import com.rook.chess.tournament.MatchResult
import com.rook.chess.tournament.TournamentEngine
import com.rook.chess.opening.OpeningBook
import com.rook.chess.tournament.TournamentFormat
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private val Page = Color(0xFFF5F3EE)
private val Paper = Color(0xFFFFFFFF)
private val Ink = Color(0xFF171717)
private val Muted = Color(0xFF6D6A64)
private val Warm = Color(0xFF8A765F)
private val Line = Color(0xFFE5E0D7)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RookTheme { RookXApp() } }
    }
}

@Composable
private fun RookTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Ink, onPrimary = Color.White, secondary = Warm, onSecondary = Color.White,
            background = Page, onBackground = Ink, surface = Paper, onSurface = Ink,
            surfaceVariant = Color(0xFFECE7DE), onSurfaceVariant = Muted, outline = Line
        ),
        content = content
    )
}

private val introSteps = listOf(
    "Dein Schachplatz" to "ROOKX vereint Schachpartien, Training, Coaches und deine persönliche Sammlung. Die App startet mit lokal gespeicherten Daten.",
    "Partie am Brett" to "Wähle eine Zeitkontrolle, spiele lokal zu zweit oder aktiviere Stockfish. Das Brett prüft legale Züge, zeigt die Zugliste und kann PGN-Dateien importieren und exportieren.",
    "Stockfish und Analyse" to "Stockfish läuft direkt auf unterstützten ARM64-Android-Geräten. Du kannst seine Spielstärke wählen und Stellungen mit einer Engine-Bewertung und Hauptvariante analysieren.",
    "Training und Coaches" to "Die fünf Trainingsbereiche enthalten Lektionen und Wissensfragen. Coaches geben offline verfügbare Hinweise. Bereits abgeschlossene Lektionen und XP bleiben gespeichert.",
    "Turniere und Shop" to "Du kannst Turnierpläne lokal vorbereiten und kosmetische Bretter mit ROOK Coins erwerben. Coins haben keinen Geldwert und bringen keinen Spielvorteil.",
    "Profil und Online-Funktionen" to "Dein Profil, Fortschritt und Einstellungen sind in dieser Version lokal. Online-Konten, verifizierte Titel, Ranglisten, Chat, Live-Matchmaking und offizielle Turniere benötigen noch einen angebundenen ROOKX-Server."
)

private fun engineStrengthLabel(level: Int): String = when {
    level <= 2 -> "Sehr niedrig"
    level <= 6 -> "Niedrig"
    level <= 12 -> "Mittel"
    level <= 16 -> "Hoch"
    else -> "Sehr hoch"
}

private data class SavedGameRecord(
    val date: String,
    val result: String,
    val notation: String,
    val pgn: String
)

private fun loadSavedGameArchive(json: String): List<SavedGameRecord> = runCatching {
    val array = JSONArray(json)
    (0 until array.length()).mapNotNull { index ->
        val item = array.optJSONObject(index) ?: return@mapNotNull null
        SavedGameRecord(
            date = item.optString("date"),
            result = item.optString("result"),
            notation = item.optString("notation"),
            pgn = item.optString("pgn")
        ).takeIf { it.pgn.isNotBlank() }
    }
}.getOrDefault(emptyList())

private fun saveGameArchive(games: List<SavedGameRecord>): String {
    val array = JSONArray()
    games.forEach { game ->
        array.put(
            JSONObject()
                .put("date", game.date)
                .put("result", game.result)
                .put("notation", game.notation)
                .put("pgn", game.pgn)
        )
    }
    return array.toString()
}

private data class QuizQuestion(val prompt: String, val options: List<String>, val answer: Int, val explanation: String)

private data class AchievementProgress(
    val lessons: Int,
    val games: Int,
    val engineWins: Int
)

private data class AchievementDefinition(
    val id: String,
    val title: String,
    val description: String,
    val rewardCoins: Int,
    val requirement: (AchievementProgress) -> Boolean
)

private val achievementCatalog = listOf(
    AchievementDefinition("lesson_first", "Erster Lernschritt", "Schließe deine erste Trainingslektion ab.", 10) { it.lessons >= 1 },
    AchievementDefinition("lesson_five", "Fleißiger Schüler", "Schließe fünf Trainingslektionen ab.", 20) { it.lessons >= 5 },
    AchievementDefinition("lesson_all", "Trainingsmeister", "Schließe alle acht Startlektionen ab.", 50) { it.lessons >= 8 },
    AchievementDefinition("game_first", "Erste Partie", "Beende deine erste Schachpartie.", 5) { it.games >= 1 },
    AchievementDefinition("game_ten", "Zehn Partien", "Beende zehn Schachpartien.", 25) { it.games >= 10 },
    AchievementDefinition("engine_five", "Engine-Bezwinger", "Gewinne fünf Partien gegen Stockfish.", 30) { it.engineWins >= 5 }
)

private fun questionFor(id: String): QuizQuestion = when (id) {
    "center-01" -> QuizQuestion("Welche vier Felder bilden das klassische Zentrum?",
        listOf("e4, d4, e5 und d5", "a1, h1, a8 und h8", "b1, g1, b8 und g8"), 0,
        "Das Zentrum besteht aus e4, d4, e5 und d5. Kontrolle dort gibt Figuren mehr Bewegungsfreiheit.")
    "develop-01" -> QuizQuestion("Was ist ein wichtiges Eröffnungsziel?",
        listOf("Leichtfiguren entwickeln und den König sichern", "Dieselbe Figur ohne Grund immer wieder ziehen", "Möglichst früh alle Randbauern bewegen"), 0,
        "Entwicklung und Königssicherheit helfen, die Figuren aktiv ins Spiel zu bringen.")
    "king-01" -> QuizQuestion("Was erreicht die Rochade normalerweise?",
        listOf("Der König wird sicherer und ein Turm kommt ins Spiel", "Die Dame wird automatisch getauscht", "Ein Bauer darf zwei Felder zurückziehen"), 0,
        "Bei der Rochade zieht der König zwei Felder und der Turm springt auf das Feld neben ihm.")
    "fork-01" -> QuizQuestion("Was beschreibt eine Schachgabel?",
        listOf("Eine Figur greift zwei oder mehr Ziele gleichzeitig an", "Zwei Könige stehen nebeneinander", "Ein Zug wird rückgängig gemacht"), 0,
        "Bei einer Gabel bedroht eine Figur mehrere Ziele. Der Gegner kann oft nicht alle gleichzeitig retten.")
    "pin-01" -> QuizQuestion("Was ist eine absolute Fesselung?",
        listOf("Eine Figur darf nicht ziehen, weil sonst der eigene König im Schach wäre", "Eine Figur steht am Brettrand", "Eine Figur kann nicht geschlagen werden"), 0,
        "Bei einer absoluten Fesselung würde das Wegziehen den eigenen König einem Angriff aussetzen.")
    "italian-01" -> QuizQuestion("Worauf zielt der weiße Läufer nach 1.e4 e5 2.Sf3 Sc6 3.Lc4 besonders?",
        listOf("Auf das Feld f7", "Auf das Feld a2", "Auf das Feld h7"), 0,
        "Der Läufer auf c4 übt Druck auf f7 aus, das zu Beginn nur vom König gedeckt wird.")
    "opposition-01" -> QuizQuestion("Was bedeutet direkte Opposition im Königsendspiel?",
        listOf("Die Könige stehen sich mit einem Feld Abstand gegenüber", "Beide Könige stehen in derselben Ecke", "Beide Könige stehen auf derselben Farbe"), 0,
        "Die direkte Opposition ist ein wichtiges Werkzeug, um Zugang zu Schlüsselfeldern zu gewinnen.")
    else -> QuizQuestion("Was ist ein dauerhaft schwaches Feld?",
        listOf("Ein Feld, das gegnerische Bauern kaum oder nicht mehr kontrollieren können", "Ein Feld, auf dem eine Dame steht", "Ein Feld direkt neben dem König"), 0,
        "Ein dauerhaft schwaches Feld kann ein guter Vorposten für Springer oder andere Figuren werden.")
}

@Composable
private fun RookXApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("rookx_local_v1", android.content.Context.MODE_PRIVATE) }
    var tutorialStep by remember { mutableIntStateOf(0) }
    var route by remember { mutableStateOf(if (prefs.getBoolean("tutorial_seen", false)) "Start" else "Einführung") }
    var xp by remember { mutableIntStateOf(prefs.getInt("xp", 0)) }
    var coins by remember { mutableIntStateOf(prefs.getInt("coins", 0)) }
    var username by remember { mutableStateOf(prefs.getString("username", "Schachfreund") ?: "Schachfreund") }
    var completedLessons by remember { mutableStateOf(prefs.getStringSet("completed_lessons", emptySet())?.toSet() ?: emptySet()) }
    var ownedItems by remember { mutableStateOf(prefs.getStringSet("owned_items", setOf("board_classic"))?.toSet() ?: setOf("board_classic")) }
    var boardTheme by remember { mutableStateOf(prefs.getString("board_theme", "classic") ?: "classic") }
    var coordinates by remember { mutableStateOf(prefs.getBoolean("coordinates", true)) }
    var legalHints by remember { mutableStateOf(prefs.getBoolean("legal_hints", true)) }
    var moveSound by remember { mutableStateOf(prefs.getBoolean("move_sound", true)) }
    var blindfold by remember { mutableStateOf(false) }
    var versusEngine by remember { mutableStateOf(false) }
    var engineSkill by remember { mutableIntStateOf(prefs.getInt("engine_skill", 5)) }
    var selectedTimeControl by remember { mutableStateOf(TimeControl.BLITZ_3_2) }
    var showCustomClock by remember { mutableStateOf(false) }
    var customMinutesText by remember { mutableStateOf("10") }
    var customIncrementText by remember { mutableStateOf("0") }
    var selectedCoach by remember { mutableStateOf(CoachType.GRANDMASTER) }
    var selectedTrack by remember { mutableStateOf(TrainingTrack.FOUNDATIONS) }
    var selectedLessonId by remember { mutableStateOf(TrainingCatalog.lessons.first().id) }
    var selectedAnswer by remember { mutableIntStateOf(-1) }
    var answerChecked by remember { mutableStateOf(false) }
    var currentFen by remember { mutableStateOf("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1") }
    var currentGamePgn by remember { mutableStateOf(prefs.getString("current_game_pgn", "") ?: "") }
    var profileNameDraft by remember { mutableStateOf(username) }
    var tournamentName by remember { mutableStateOf("ROOKX Club Arena") }
    var tournamentFormat by remember { mutableStateOf("Schweizer System") }
    var tournamentRounds by remember { mutableIntStateOf(5) }
    var participantDraft by remember { mutableStateOf("") }
    var localTournamentState by remember {
        mutableStateOf(TournamentEngine.deserialize(prefs.getString("local_tournament_state", null)))
    }
    var localTournament by remember { mutableStateOf(prefs.getString("local_tournament", "") ?: "") }
    var gamesPlayed by remember { mutableIntStateOf(prefs.getInt("games_played", 0)) }
    var whiteWins by remember { mutableIntStateOf(prefs.getInt("white_wins", 0)) }
    var blackWins by remember { mutableIntStateOf(prefs.getInt("black_wins", 0)) }
    var gameDraws by remember { mutableIntStateOf(prefs.getInt("game_draws", 0)) }
    var engineWins by remember { mutableIntStateOf(prefs.getInt("engine_wins", 0)) }
    var engineLosses by remember { mutableIntStateOf(prefs.getInt("engine_losses", 0)) }
    var engineDraws by remember { mutableIntStateOf(prefs.getInt("engine_draws", 0)) }
    var recentGames by remember { mutableStateOf(prefs.getString("recent_games", "") ?: "") }
    var savedGameArchive by remember {
        mutableStateOf(loadSavedGameArchive(prefs.getString("saved_games_json", "[]") ?: "[]"))
    }
    var lastGameMessage by remember { mutableStateOf(prefs.getString("last_game_message", "") ?: "") }
    var unlockedAchievements by remember {
        mutableStateOf(prefs.getStringSet("unlocked_achievements", emptySet())?.toSet() ?: emptySet())
    }
    var notice by remember { mutableStateOf("") }
    var confirmLocalDataDeletion by remember { mutableStateOf(false) }

    val today = LocalDate.now().toString()
    val alreadyClaimed = prefs.getString("daily_reward_date", "") == today
    LaunchedEffect(Unit) {
        if (!alreadyClaimed) {
            xp += 10
            coins += 2
            prefs.edit().putInt("xp", xp).putInt("coins", coins).putString("daily_reward_date", today).apply()
        }
    }

    val level = 1 + xp / 200
    val coachAdvice = remember(selectedCoach) { CoachEngine().prompt(selectedCoach, ThinkingPhase.BEFORE_MOVE) }

    fun persistEconomy() {
        prefs.edit().putInt("xp", xp).putInt("coins", coins).apply()
    }

    fun saveTournamentState(state: LocalTournament) {
        localTournamentState = state
        prefs.edit().putString("local_tournament_state", TournamentEngine.serialize(state)).apply()
    }

    fun grantNewAchievements(): List<AchievementDefinition> {
        val progress = AchievementProgress(completedLessons.size, gamesPlayed, engineWins)
        val newlyUnlocked = achievementCatalog.filter {
            it.id !in unlockedAchievements && it.requirement(progress)
        }
        if (newlyUnlocked.isNotEmpty()) {
            unlockedAchievements = unlockedAchievements + newlyUnlocked.map { it.id }
            coins += newlyUnlocked.sumOf { it.rewardCoins }
            prefs.edit().putStringSet("unlocked_achievements", unlockedAchievements).apply()
            persistEconomy()
        }
        return newlyUnlocked
    }

    if (confirmLocalDataDeletion) {
        AlertDialog(
            onDismissRequest = { confirmLocalDataDeletion = false },
            title = { Text("Lokale Daten löschen?") },
            text = {
                Text("Dabei werden dein Profilname, XP, ROOK Coins, Erfolge, Partien, PGN-Archiv, Turnierdaten und Einstellungen von diesem Gerät entfernt. Dieser Schritt kann nicht rückgängig gemacht werden.")
            },
            confirmButton = {
                TextButton(onClick = {
                    context.deleteSharedPreferences("rookx_local_v1")
                    confirmLocalDataDeletion = false
                    val restart = Intent(context, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    context.startActivity(restart)
                }) { Text("Alle lokalen Daten löschen", color = Color(0xFF9A3028)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLocalDataDeletion = false }) { Text("Abbrechen", color = Ink) }
            }
        )
    }

    Scaffold(
        containerColor = Page,
        bottomBar = {
            NavigationBar(containerColor = Paper, contentColor = Ink) {
                val tabs = listOf("Start", "Spielen", "Training", "Mehr", "Profil")
                val icons = listOf("⌂", "♟", "▤", "•••", "◉")
                tabs.forEachIndexed { index, tab ->
                    val selected = when (tab) {
                        "Mehr" -> route in listOf("Mehr", "Coaches", "Analyse", "Turniere", "Shop", "Erfolge", "Einstellungen")
                        else -> route == tab
                    }
                    NavigationBarItem(
                        selected = selected, onClick = { route = tab; notice = "" },
                        icon = { Text(icons[index], fontSize = 19.sp, fontWeight = FontWeight.Bold) },
                        label = { Text(tab, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Ink, selectedTextColor = Ink, indicatorColor = Color(0xFFEAE3D8),
                            unselectedIconColor = Muted, unselectedTextColor = Muted
                        )
                    )
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TopBrand(route) { route = "Einstellungen" }
            when (route) {
                "Einführung" -> {
                    val step = introSteps[tutorialStep.coerceIn(0, introSteps.lastIndex)]
                    HeaderCard("Willkommen bei ROOKX", "Die kurze Einführung erklärt dir die wichtigsten Bereiche und was auf diesem Gerät bereits funktioniert.", "START") {
                        LinearProgressIndicator(
                            progress = { (tutorialStep + 1).toFloat() / introSteps.size.toFloat() },
                            modifier = Modifier.fillMaxWidth(),
                            color = Warm
                        )
                        Text("SCHRITT " + (tutorialStep + 1) + " VON " + introSteps.size, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    CardBlock {
                        Text(step.first, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(step.second, color = Muted, fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { tutorialStep = (tutorialStep - 1).coerceAtLeast(0) },
                                enabled = tutorialStep > 0,
                                modifier = Modifier.weight(1f)
                            ) { Text("Zurück") }
                            Button(
                                onClick = {
                                    if (tutorialStep < introSteps.lastIndex) {
                                        tutorialStep++
                                    } else {
                                        prefs.edit().putBoolean("tutorial_seen", true).apply()
                                        route = "Start"
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.White)
                            ) { Text(if (tutorialStep == introSteps.lastIndex) "Einführung beenden" else "Weiter") }
                        }
                        TextButton(onClick = {
                            prefs.edit().putBoolean("tutorial_seen", true).apply()
                            route = "Start"
                        }, modifier = Modifier.align(Alignment.End)) { Text("Überspringen", color = Muted) }
                    }
                }
                "Start" -> {
                    HeaderCard("Willkommen bei ROOKX", "Klassisches Schach. Durchdachtes Training. Deine nächsten Züge.", "DEIN SCHACHPLATZ") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Metric("LEVEL", level.toString(), Modifier.weight(1f))
                            Metric("XP", xp.toString(), Modifier.weight(1f))
                            Metric("COINS", coins.toString(), Modifier.weight(1f))
                        }
                    }
                    CardBlock {
                        SectionEyebrow("TAGESCOACH")
                        Text("Hallo, " + username + ".", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Dein täglicher Bonus wurde gutgeschrieben. Dein Trainingsfortschritt bleibt auf diesem Gerät gespeichert.", color = Muted)
                        Text("„" + coachAdvice.message + "“", color = Ink, fontWeight = FontWeight.Medium)
                        Text("Dein nächster Schritt: " + coachAdvice.nextDrill, color = Muted, fontSize = 13.sp)
                        if (lastGameMessage.isNotBlank()) {
                            Divider(color = Line)
                            Text("RÜCKMELDUNG ZUR LETZTEN PARTIE", color = Warm, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(lastGameMessage, color = Muted, fontSize = 13.sp)
                            TextButton(onClick = { route = "Analyse" }) { Text("Partie analysieren", color = Ink) }
                        }
                        ActionButton("Training fortsetzen") { route = "Training" }
                    }
                    CardBlock {
                        SectionEyebrow("SCHNELLSTART")
                        Text("Wähle deine Partie", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Lokales Spiel für zwei Personen auf einem Gerät oder gegen Stockfish.", color = Muted)
                        ActionButton("Partie starten") { route = "Spielen" }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { versusEngine = true; route = "Spielen" }, modifier = Modifier.weight(1f)) { Text("Gegen Engine") }
                            OutlinedButton(onClick = { versusEngine = false; route = "Spielen" }, modifier = Modifier.weight(1f)) { Text("Zwei Spieler") }
                        }
                        OutlinedButton(
                            onClick = {
                                versusEngine = true
                                engineSkill = 0
                                prefs.edit().putInt("engine_skill", 0).apply()
                                route = "Spielen"
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Mit Rudi spielen · Anfänger-Stufe") }
                        Text("Rudi nutzt die niedrigste Engine-Stufe. Sie ist keine gemessene Elo-Wertung.", color = Muted, fontSize = 10.sp)
                    }
                    CardBlock {
                        SectionEyebrow("DEINE BEREICHE")
                        MoreRow("Coaches", "Fünf Trainerprofile und der Anfänger-Coach") { route = "Coaches" }
                        MoreRow("Analyse", "PGN importieren und Stockfish-Auswertung starten") { route = "Analyse" }
                        MoreRow("Turniere", "Lokale Turnierverwaltung und Online-Status") { route = "Turniere" }
                        MoreRow("Shop", "Bretter und Profiloptik mit ROOK Coins") { route = "Shop" }
                    }
                }
                "Spielen" -> {
                    if (showCustomClock) {
                        AlertDialog(
                            onDismissRequest = { showCustomClock = false },
                            title = { Text("Eigene Zeitkontrolle") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = customMinutesText,
                                        onValueChange = { customMinutesText = it.filter(Char::isDigit).take(3) },
                                        label = { Text("Minuten pro Spieler") },
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = customIncrementText,
                                        onValueChange = { customIncrementText = it.filter(Char::isDigit).take(2) },
                                        label = { Text("Inkrement in Sekunden") },
                                        singleLine = true
                                    )
                                    Text("Erlaubt: 1–180 Minuten und 0–60 Sekunden Inkrement.", color = Muted, fontSize = 11.sp)
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    val minutes = customMinutesText.toIntOrNull()
                                    val increment = customIncrementText.toIntOrNull()
                                    if (minutes != null && minutes in 1..180 && increment != null && increment in 0..60) {
                                        selectedTimeControl = TimeControl("Eigene " + minutes + "+" + increment, minutes * 60, increment)
                                        showCustomClock = false
                                    } else {
                                        notice = "Bitte gib gültige Werte für Minuten und Inkrement ein."
                                    }
                                }) { Text("Übernehmen", color = Ink) }
                            },
                            dismissButton = {
                                TextButton(onClick = { showCustomClock = false }) { Text("Abbrechen", color = Muted) }
                            }
                        )
                    }
                    HeaderCard("Partie am Brett", "Legale Schachzüge, Zugliste, Partieuhren und PGN-Dateien.", "SPIELEN")
                    CardBlock {
                        SectionEyebrow("ZEITKONTROLLE")
                        TimeControl.presets.forEach { time ->
                            FilterChip(selected = selectedTimeControl == time, onClick = { selectedTimeControl = time }, label = { Text(time.name) })
                        }
                        OutlinedButton(onClick = { showCustomClock = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (selectedTimeControl.name.startsWith("Eigene")) selectedTimeControl.name else "Eigene Zeitkontrolle")
                        }
                        SettingToggle("Gegen Stockfish", "Du spielst Weiß; Stockfish antwortet mit Schwarz.", versusEngine) { versusEngine = it }
                        if (versusEngine) {
                            Text("Engine-Stärke: " + engineStrengthLabel(engineSkill) + " · Stufe " + engineSkill, fontWeight = FontWeight.SemiBold)
                            Slider(
                                value = engineSkill.toFloat(),
                                onValueChange = { engineSkill = it.toInt(); prefs.edit().putInt("engine_skill", engineSkill).apply() },
                                valueRange = 0f..20f,
                                steps = 19
                            )
                            Text("Die Stufe ist keine Elo-Angabe. Niedrigere Werte verwenden eine kleinere Suchtiefe und die Stockfish-Schwächung.", color = Muted, fontSize = 11.sp)
                        }
                        SettingToggle("Blindschach", "Brett ausblenden und Züge in Notation eingeben.", blindfold) { blindfold = it }
                    }
                    ChessGamePanel(
                        timeControl = selectedTimeControl, boardTheme = boardTheme,
                        showCoordinates = coordinates, showLegalHints = legalHints,
                        blindfold = blindfold, playAgainstEngine = versusEngine, engineSkill = engineSkill,
                        initialPgn = currentGamePgn,
                        moveSound = moveSound,
                        onPositionChanged = { currentFen = it },
                        onPgnChanged = { currentGamePgn = it; prefs.edit().putString("current_game_pgn", it).apply() },
                        onGameFinished = { result, notation, fullPgn ->
                            gamesPlayed += 1
                            when (result) {
                                "WHITE_WIN" -> whiteWins += 1
                                "BLACK_WIN" -> blackWins += 1
                                "DRAW" -> gameDraws += 1
                            }
                            if (versusEngine) {
                                when (result) {
                                    "WHITE_WIN" -> engineWins += 1
                                    "BLACK_WIN" -> engineLosses += 1
                                    "DRAW" -> engineDraws += 1
                                }
                            }
                            val label = when (result) {
                                "WHITE_WIN" -> "Weiß gewinnt"
                                "BLACK_WIN" -> "Schwarz gewinnt"
                                else -> "Remis"
                            }
                            val record = LocalDate.now().toString() + " · " + label + " · " + notation.take(130)
                            lastGameMessage = when (result) {
                                "WHITE_WIN" -> "Stark gespielt! Schau dir in der Analyse an, welche Züge besonders gut waren und wie du den Vorteil aufgebaut hast."
                                "BLACK_WIN" -> "Diesmal hat Schwarz gewonnen. Kein Problem: Prüfe in der Analyse die größten Bewertungsverluste und nimm eine Sache fürs nächste Spiel mit."
                                else -> "Ein Remis! Sieh dir an, an welchen Stellen du noch Chancen hattest oder die Stellung ausgeglichen gehalten hast."
                            }
                            prefs.edit().putString("last_game_message", lastGameMessage).apply()
                            recentGames = (listOf(record) + recentGames.lines().filter { it.isNotBlank() }).take(10).joinToString("\n")
                            savedGameArchive = (listOf(
                                SavedGameRecord(LocalDate.now().toString(), label, notation, fullPgn)
                            ) + savedGameArchive).take(30)
                            prefs.edit().putString("saved_games_json", saveGameArchive(savedGameArchive)).apply()
                            val gameRewardDay = prefs.getString("game_reward_day", "")
                            val gameRewardCount = if (gameRewardDay == today) prefs.getInt("game_reward_count", 0) else 0
                            if (gameRewardCount < 3) {
                                xp += 10
                                coins += 2
                                prefs.edit().putString("game_reward_day", today).putInt("game_reward_count", gameRewardCount + 1).apply()
                            }
                            prefs.edit()
                                .putInt("games_played", gamesPlayed)
                                .putInt("white_wins", whiteWins)
                                .putInt("black_wins", blackWins)
                                .putInt("game_draws", gameDraws)
                                .putInt("engine_wins", engineWins)
                                .putInt("engine_losses", engineLosses)
                                .putInt("engine_draws", engineDraws)
                                .putString("recent_games", recentGames)
                                .apply()
                            val newAchievements = grantNewAchievements()
                            if (newAchievements.isNotEmpty()) {
                                notice = "Erfolg freigeschaltet: " + newAchievements.joinToString(", ") { it.title }
                            }
                            persistEconomy()
                        }
                    )
                    Text("Partien auf diesem Gerät sind lokal. Ein gemeinsamer Online-Spielserver ist noch nicht verbunden.", color = Muted, fontSize = 12.sp)
                }
                "Training" -> {
                    HeaderCard("Training Center", "Interaktive Wissensfragen, Fortschritt, XP und Wiederholung.", "LERNEN")
                    CardBlock {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Dein Fortschritt", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text(completedLessons.size.toString() + " von " + TrainingCatalog.lessons.size + " Lektionen abgeschlossen", color = Muted, fontSize = 12.sp)
                            }
                            Text(xp.toString() + " XP", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { completedLessons.size.toFloat() / TrainingCatalog.lessons.size.coerceAtLeast(1) },
                            modifier = Modifier.fillMaxWidth(), color = Warm
                        )
                        TrainingTrack.entries.forEach { track ->
                            FilterChip(selected = selectedTrack == track, onClick = {
                                selectedTrack = track
                                selectedLessonId = TrainingCatalog.byTrack(track).first().id
                                selectedAnswer = -1
                                answerChecked = false
                            }, label = { Text(track.label) })
                        }
                        TrainingCatalog.byTrack(selectedTrack).forEach { lesson ->
                            Surface(
                                onClick = { selectedLessonId = lesson.id; selectedAnswer = -1; answerChecked = false },
                                color = if (selectedLessonId == lesson.id) Color(0xFFF0EAE0) else Paper,
                                shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Line)
                            ) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(lesson.title, fontWeight = FontWeight.SemiBold)
                                        Text("Level " + lesson.level + " · " + lesson.durationMinutes + " Minuten", color = Muted, fontSize = 11.sp)
                                    }
                                    Text(if (lesson.id in completedLessons) "ERLEDIGT" else "ÖFFNEN", color = Warm, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    val lesson = TrainingCatalog.find(selectedLessonId) ?: TrainingCatalog.lessons.first()
                    val q = questionFor(lesson.id)
                    CardBlock {
                        SectionEyebrow("LEKTION")
                        Text(lesson.title, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text(lesson.objective, color = Warm, fontWeight = FontWeight.SemiBold)
                        Text(lesson.explanation, color = Muted)
                        Text(q.prompt, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        q.options.forEachIndexed { index, option ->
                            Row(
                                Modifier.fillMaxWidth().clickable { selectedAnswer = index; answerChecked = false }
                                    .background(if (selectedAnswer == index) Color(0xFFF0EAE0) else Page, RoundedCornerShape(10.dp))
                                    .padding(9.dp), verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = selectedAnswer == index, onClick = { selectedAnswer = index; answerChecked = false })
                                Text(option, Modifier.weight(1f), fontSize = 13.sp)
                            }
                        }
                        if (answerChecked) {
                            val correct = selectedAnswer == q.answer
                            Text(if (correct) "Richtig. Gut erkannt." else "Noch nicht richtig. Schau dir die Erklärung an.",
                                color = if (correct) Color(0xFF3B6C46) else Color(0xFF9A4A36), fontWeight = FontWeight.Bold)
                            Text(q.explanation, color = Muted, fontSize = 13.sp)
                        }
                        ActionButton("Antwort prüfen", enabled = selectedAnswer >= 0) {
                            answerChecked = true
                            if (selectedAnswer == q.answer && lesson.id !in completedLessons) {
                                completedLessons = completedLessons + lesson.id
                                xp += 35
                                coins += 5
                                prefs.edit().putStringSet("completed_lessons", completedLessons).apply()
                                persistEconomy()
                                val newAchievements = grantNewAchievements()
                                notice = if (newAchievements.isEmpty()) {
                                    "+35 XP und +5 ROOK Coins erhalten."
                                } else {
                                    "+35 XP, +5 ROOK Coins und Erfolg: " + newAchievements.joinToString(", ") { it.title }
                                }
                            }
                        }
                        if (lesson.id in completedLessons) Text("Diese Lektion wurde bereits gewertet. Wiederholen ist weiterhin möglich.", color = Muted, fontSize = 11.sp)
                        if (notice.isNotBlank()) Text(notice, color = Warm, fontWeight = FontWeight.SemiBold)
                    }
                }
                "Mehr" -> {
                    HeaderCard("ROOKX Bereiche", "Alle Werkzeuge und persönlichen Einstellungen.", "MENÜ")
                    CardBlock {
                        MoreRow("Coaches", "Trainer, Taktikcoach und täglicher Anfänger-Coach") { route = "Coaches" }
                        MoreRow("Analyse", "PGN-Dateien und Stockfish-Engine") { route = "Analyse" }
                        MoreRow("Turniere", "Turnierformate, Runden und lokale Vorbereitung") { route = "Turniere" }
                        MoreRow("Shop", "Kosmetische Bretter und Profilgegenstände") { route = "Shop" }
                        MoreRow("Erfolge", "Einmalige Ziele und ROOK Coin Belohnungen") { route = "Erfolge" }
                        MoreRow("Einstellungen", "Brett, Koordinaten, Zughilfen und Sound") { route = "Einstellungen" }
                    }
                }
                "Coaches" -> {
                    HeaderCard("Coach Akademie", "Wähle aus fünf Schwerpunkten. Die Hinweise sind offline verfügbar.", "TRAINER")
                    CardBlock {
                        CoachType.entries.forEach { coach ->
                            Surface(onClick = { selectedCoach = coach },
                                color = if (selectedCoach == coach) Color(0xFFF0EAE0) else Paper,
                                shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Line)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(13.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(coach.title, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                        if (selectedCoach == coach) Text("AKTIV", color = Warm, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(coach.description, color = Muted, fontSize = 12.sp)
                                    Text("Fokus: " + coach.focus, color = Warm, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    CardBlock {
                        SectionEyebrow("DEIN COACH")
                        Text(selectedCoach.title, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text(coachAdvice.message, color = Muted)
                        coachAdvice.questions.forEach { Text("• " + it, fontSize = 13.sp) }
                        Text("Nächste Übung: " + coachAdvice.nextDrill, color = Warm, fontWeight = FontWeight.SemiBold)
                    }
                    CardBlock {
                        SectionEyebrow("ANFÄNGER-COACH")
                        Text("Hallo! Ich bin Rudi, dein Schachbegleiter.", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Ich erkläre dir die Figuren, Zugregeln und einfache Pläne. Du kannst diese Einführung jederzeit erneut öffnen.", color = Muted)
                        ActionButton("Grundlagen-Lektion öffnen") {
                            selectedTrack = TrainingTrack.FOUNDATIONS
                            selectedLessonId = "center-01"
                            route = "Training"
                        }
                    }
                }
                "Analyse" -> {
                    HeaderCard("Partieanalyse", "Importiere eine PGN-Datei oder analysiere die aktuelle Brettstellung.", "ANALYSE")
                    CardBlock {
                        Text("Aktuelle Stellung", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(currentFen, color = Muted, fontSize = 11.sp)
                        Text("Öffne „Spielen“, mache Züge und komme hierher zurück, um die Stellung mit Stockfish zu untersuchen.", color = Muted, fontSize = 13.sp)
                        StockfishAnalysisPanel(fen = currentFen, pgn = currentGamePgn)
                    }
                    CardBlock {
                        Text("PGN-Unterstützung", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Der Spielbildschirm enthält Import und Export. Die Zugfolge wird beim Import auf legale Züge geprüft.", color = Muted)
                        ActionButton("Zur Partie und PGN-Verwaltung") { route = "Spielen" }
                    }
                }
                "Turniere" -> {
                    HeaderCard("Turnierzentrum", "Erstelle lokale Turniere mit Teilnehmern, Paarungen, Ergebnissen und Tabelle.", "TURNIERE")
                    CardBlock {
                        OutlinedTextField(
                            value = tournamentName,
                            onValueChange = { tournamentName = it.take(50) },
                            label = { Text("Turniername") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Format", fontWeight = FontWeight.SemiBold)
                        listOf("Schweizer System", "K.-o.-System", "Rundenturnier").forEach { format ->
                            FilterChip(
                                selected = tournamentFormat == format,
                                onClick = { tournamentFormat = format },
                                label = { Text(format) }
                            )
                        }
                        Text("Geplante Runden: " + tournamentRounds, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = tournamentRounds.toFloat(),
                            onValueChange = { tournamentRounds = it.toInt() },
                            valueRange = 3f..15f,
                            steps = 11
                        )
                        ActionButton("Neues lokales Turnier anlegen") {
                            runCatching {
                                val state = TournamentEngine.create(
                                    tournamentName,
                                    TournamentFormat.fromLabel(tournamentFormat),
                                    tournamentRounds
                                )
                                saveTournamentState(state)
                                notice = "Turnier angelegt. Füge jetzt die Teilnehmer hinzu."
                            }.onFailure { notice = it.message ?: "Turnier konnte nicht angelegt werden." }
                        }
                    }

                    localTournamentState?.let { tournament ->
                        CardBlock {
                            SectionEyebrow("TURNIERSTATUS")
                            Text(tournament.name, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Text(
                                when {
                                    tournament.championId != null -> "Turnier beendet · Sieger: " + TournamentEngine.playerName(tournament, tournament.championId)
                                    tournament.isFinished -> "Geplante Rundenzahl abgeschlossen"
                                    tournament.currentRound == 0 -> "Bereit zur Teilnehmeraufnahme"
                                    else -> "Runde " + tournament.currentRound + " von " + tournament.effectiveRoundLimit()
                                },
                                color = Warm,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (tournament.currentRound == 0) {
                                OutlinedTextField(
                                    value = participantDraft,
                                    onValueChange = { participantDraft = it.take(24) },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Teilnehmername") },
                                    singleLine = true
                                )
                                ActionButton("Teilnehmer hinzufügen", enabled = participantDraft.trim().length >= 2) {
                                    runCatching {
                                        saveTournamentState(TournamentEngine.addPlayer(tournament, participantDraft))
                                        participantDraft = ""
                                        notice = "Teilnehmer hinzugefügt."
                                    }.onFailure { notice = it.message ?: "Teilnehmer konnte nicht hinzugefügt werden." }
                                }
                            }
                            Text("Teilnehmer: " + tournament.players.size, color = Muted, fontSize = 12.sp)
                            tournament.let { current ->
                                TournamentEngine.standings(current).forEachIndexed { index, player ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text((index + 1).toString() + ". " + player.name, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(player.points.toString() + " Pkt.", color = Warm, fontWeight = FontWeight.Bold)
                                            Text("Buchholz " + TournamentEngine.buchholzScore(current, player.id), color = Muted, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                            if (tournament.players.size >= 2 && !tournament.isFinished) {
                                ActionButton(
                                    if (tournament.currentRound == 0) "Erste Runde auslosen" else "Nächste Runde auslosen",
                                    enabled = tournament.isRoundComplete
                                ) {
                                    runCatching {
                                        saveTournamentState(TournamentEngine.pairNextRound(tournament))
                                        notice = "Paarungen für Runde " + tournament.currentRound + " erstellt."
                                    }.onFailure { notice = it.message ?: "Runde konnte nicht ausgelost werden." }
                                }
                            }
                            if (tournament.currentRound > 0) {
                                Divider(color = Line)
                                Text("Paarungen · Runde " + tournament.currentRound, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                tournament.pairings.filter { it.round == tournament.currentRound }.forEach { pairing ->
                                    Column(
                                        Modifier.fillMaxWidth().background(Page, RoundedCornerShape(12.dp)).padding(11.dp),
                                        verticalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        val whiteName = TournamentEngine.playerName(tournament, pairing.whiteId)
                                        val blackName = TournamentEngine.playerName(tournament, pairing.blackId)
                                        Text(whiteName + "  –  " + blackName, fontWeight = FontWeight.SemiBold)
                                        when (pairing.result) {
                                            MatchResult.WHITE_WIN -> Text("Ergebnis: 1 – 0", color = Warm)
                                            MatchResult.BLACK_WIN -> Text("Ergebnis: 0 – 1", color = Warm)
                                            MatchResult.DRAW -> Text("Ergebnis: ½ – ½", color = Warm)
                                            MatchResult.BYE -> Text("Freilos · 1 Punkt", color = Warm)
                                            null -> {
                                                if (pairing.blackId != null) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        TextButton(onClick = {
                                                            runCatching {
                                                                saveTournamentState(TournamentEngine.recordResult(tournament, pairing.id, MatchResult.WHITE_WIN))
                                                            }.onFailure { notice = it.message ?: "Ergebnis konnte nicht gespeichert werden." }
                                                        }, modifier = Modifier.weight(1f)) { Text("1–0", color = Ink) }
                                                        if (tournament.format != TournamentFormat.KNOCKOUT) {
                                                            TextButton(onClick = {
                                                                runCatching {
                                                                    saveTournamentState(TournamentEngine.recordResult(tournament, pairing.id, MatchResult.DRAW))
                                                                }.onFailure { notice = it.message ?: "Ergebnis konnte nicht gespeichert werden." }
                                                            }, modifier = Modifier.weight(1f)) { Text("½–½", color = Ink) }
                                                        }
                                                        TextButton(onClick = {
                                                            runCatching {
                                                                saveTournamentState(TournamentEngine.recordResult(tournament, pairing.id, MatchResult.BLACK_WIN))
                                                            }.onFailure { notice = it.message ?: "Ergebnis konnte nicht gespeichert werden." }
                                                        }, modifier = Modifier.weight(1f)) { Text("0–1", color = Ink) }
                                                    }
                                                } else {
                                                    Text("Freilos wird automatisch gewertet.", color = Muted, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                                Divider(color = Line)
                                Text("Tabelle", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                TournamentEngine.standings(tournament).forEachIndexed { index, player ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text((index + 1).toString() + ". " + player.name, Modifier.weight(1f))
                                        Text(
                                            player.points.toString() + " P · " + player.wins + " S · " + player.draws + " R · " + player.losses + " N",
                                            color = Muted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                            if (tournament.championId != null) {
                                Text(
                                    "Turniersieger: " + TournamentEngine.playerName(tournament, tournament.championId),
                                    color = Warm,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                )
                            }
                            if (notice.isNotBlank()) Text(notice, color = Warm, fontWeight = FontWeight.SemiBold)
                            OutlinedButton(onClick = {
                                localTournamentState = null
                                prefs.edit().remove("local_tournament_state").apply()
                                notice = "Lokales Turnier zurückgesetzt."
                            }, modifier = Modifier.fillMaxWidth()) { Text("Turnier löschen") }
                        }
                    } ?: CardBlock {
                        Text("Noch kein Turnier angelegt.", color = Muted)
                        Text("Lege oben ein Turnier an, trage die Teilnehmer ein und lose die erste Runde aus.", color = Muted, fontSize = 12.sp)
                    }
                    Text(
                        "Diese Turnierverwaltung läuft lokal auf diesem Gerät. Online-Paarungen, offizielle ROOKX-Turniere, Live-Ranglisten und verifizierte Veranstalter benötigen einen veröffentlichten Server.",
                        color = Muted,
                        fontSize = 12.sp
                    )
                }
                "Shop" -> {
                    HeaderCard("ROOKX Shop", "Nur kosmetische Gegenstände. Keine spielstärkenden Käufe.", "SHOP")
                    CardBlock {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Dein Guthaben", Modifier.weight(1f), color = Muted)
                            Text(coins.toString() + " ROOK Coins", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                        val items = listOf(
                            Triple("board_classic", "Klassisches Turnierbrett", 0),
                            Triple("board_walnut", "Walnussbrett", 25),
                            Triple("board_slate", "Schieferbrett", 35),
                            Triple("board_olive", "Olivenholzbrett", 45),
                            Triple("frame_gold", "Goldener Profilrahmen", 30),
                            Triple("frame_royal", "Königlicher Profilrahmen", 60)
                        )
                        items.forEach { item ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.second, fontWeight = FontWeight.SemiBold)
                                    Text(if (item.third == 0) "Kostenlos" else item.third.toString() + " Coins", color = Muted, fontSize = 12.sp)
                                }
                                val owned = item.first in ownedItems
                                Button(
                                    enabled = owned || coins >= item.third,
                                    onClick = {
                                        if (owned) {
                                            if (item.first.startsWith("board_")) {
                                                boardTheme = item.first.removePrefix("board_")
                                                prefs.edit().putString("board_theme", boardTheme).apply()
                                                notice = "Brettdesign ausgerüstet."
                                            } else notice = "Profilgegenstand ist in deinem Inventar."
                                        } else {
                                            coins -= item.third
                                            ownedItems = ownedItems + item.first
                                            prefs.edit().putStringSet("owned_items", ownedItems).apply()
                                            persistEconomy()
                                            notice = "Gegenstand gekauft. Du kannst ihn jetzt ausrüsten."
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.White)
                                ) {
                                    Text(if (owned && item.first.startsWith("board_") && boardTheme == item.first.removePrefix("board_")) "Aktiv" else if (owned) "Auswählen" else "Kaufen")
                                }
                            }
                            Divider(color = Line)
                        }
                        if (notice.isNotBlank()) Text(notice, color = Warm, fontWeight = FontWeight.SemiBold)
                        Text("ROOK Coins sind virtuelle Spielpunkte ohne Geldwert. Sie können weder ausgezahlt noch gegen Gutscheine oder Guthaben eingetauscht werden.", color = Muted, fontSize = 11.sp)
                    }
                }
                "Profil" -> {
                    HeaderCard("Dein Spielerprofil", "Dein lokaler Fortschritt und deine Sammlungsgegenstände.", "PROFIL")
                    CardBlock {
                        OutlinedTextField(value = profileNameDraft, onValueChange = { profileNameDraft = it.take(24) }, label = { Text("Anzeigename") }, modifier = Modifier.fillMaxWidth())
                        ActionButton("Profil speichern") {
                            username = profileNameDraft.ifBlank { "Schachfreund" }
                            prefs.edit().putString("username", username).apply()
                            notice = "Anzeigename gespeichert."
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Metric("LEVEL", level.toString(), Modifier.weight(1f))
                            Metric("XP", xp.toString(), Modifier.weight(1f))
                            Metric("COINS", coins.toString(), Modifier.weight(1f))
                        }
                        Text(completedLessons.size.toString() + "/" + TrainingCatalog.lessons.size + " Trainingslektionen abgeschlossen", color = Muted)
                        Text(ownedItems.size.toString() + " kosmetische Gegenstände im Inventar", color = Muted)
                        Divider(color = Line)
                        Text("Partiestatistik", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Erfolge: " + unlockedAchievements.size + " / " + achievementCatalog.size, color = Warm, fontWeight = FontWeight.SemiBold)
                        ActionButton("Erfolge ansehen") { route = "Erfolge" }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Metric("PARTIEN", gamesPlayed.toString(), Modifier.weight(1f))
                            Metric("WEISS", whiteWins.toString(), Modifier.weight(1f))
                            Metric("SCHWARZ", blackWins.toString(), Modifier.weight(1f))
                            Metric("REMIS", gameDraws.toString(), Modifier.weight(1f))
                        }
                        Text("Gegen Stockfish · Siege " + engineWins + " · Niederlagen " + engineLosses + " · Remis " + engineDraws, color = Muted, fontSize = 12.sp)
                        Text("Letzte Partien", fontWeight = FontWeight.Bold)
                        Text(if (recentGames.isBlank()) "Noch keine abgeschlossenen Partien gespeichert." else recentGames, color = Muted, fontSize = 11.sp)
                        Divider(color = Line)
                        Text("PGN-Archiv · letzte 30 Partien", fontWeight = FontWeight.Bold)
                        if (savedGameArchive.isEmpty()) {
                            Text("Hier erscheinen beendete Partien mit vollständiger PGN-Zugfolge.", color = Muted, fontSize = 11.sp)
                        } else {
                            savedGameArchive.take(10).forEachIndexed { index, game ->
                                Column(
                                    Modifier.fillMaxWidth().background(Page, RoundedCornerShape(10.dp)).padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(game.date + " · " + game.result, fontWeight = FontWeight.SemiBold)
                                    OpeningBook.identify(game.pgn)?.let { opening ->
                                        Text(opening.name + " · " + opening.eco, color = Warm, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(game.notation.ifBlank { "Keine Zugnotation verfügbar." }, color = Muted, fontSize = 10.sp, maxLines = 2)
                                    TextButton(
                                        onClick = {
                                            currentGamePgn = game.pgn
                                            prefs.edit().putString("current_game_pgn", game.pgn).apply()
                                            route = "Analyse"
                                        },
                                        modifier = Modifier.align(Alignment.End)
                                    ) { Text("Partie mit Stockfish analysieren", color = Ink, fontSize = 11.sp) }
                                }
                            }
                        }
                        if (notice.isNotBlank()) Text(notice, color = Warm)
                        Text("Das Profil wird momentan lokal auf diesem Gerät gespeichert. E-Mail-Verifizierung, Passwort-Zurücksetzen, Cloud-Synchronisierung, offizielle Titel und öffentliche Ranglisten werden erst mit dem Kontoserver aktiv.", color = Muted, fontSize = 12.sp)
                    }
                }
                "Erfolge" -> {
                    HeaderCard("Deine Erfolge", "Einmalige Ziele für Training und Partien. Jede Belohnung wird nur einmal gutgeschrieben.", "ERFOLGE")
                    CardBlock {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Freigeschaltet", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            Text(unlockedAchievements.size.toString() + " / " + achievementCatalog.size, color = Warm, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { unlockedAchievements.size.toFloat() / achievementCatalog.size.toFloat() },
                            modifier = Modifier.fillMaxWidth(),
                            color = Warm
                        )
                        achievementCatalog.forEach { achievement ->
                            Row(
                                Modifier.fillMaxWidth().background(if (achievement.id in unlockedAchievements) Color(0xFFF0EAE0) else Page, RoundedCornerShape(11.dp)).padding(11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(achievement.title, fontWeight = FontWeight.Bold)
                                    Text(achievement.description, color = Muted, fontSize = 11.sp)
                                    Text("Belohnung: " + achievement.rewardCoins + " ROOK Coins", color = Warm, fontSize = 10.sp)
                                }
                                Text(if (achievement.id in unlockedAchievements) "ERHALTEN" else "OFFEN", color = if (achievement.id in unlockedAchievements) Warm else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                "Einstellungen" -> {
                    HeaderCard("Einstellungen", "Passe dein Schachbrett und die Rückmeldungen an.", "OPTIONEN")
                    CardBlock {
                        SettingToggle("Brettkoordinaten", "Datei- und Rangangaben am Brett zeigen", coordinates) {
                            coordinates = it; prefs.edit().putBoolean("coordinates", it).apply()
                        }
                        SettingToggle("Mögliche Züge markieren", "Legale Zielfelder hervorheben", legalHints) {
                            legalHints = it; prefs.edit().putBoolean("legal_hints", it).apply()
                        }
                        SettingToggle("Zug-Sound", "Kurzer Ton nach einem gültigen Zug", moveSound) {
                            moveSound = it; prefs.edit().putBoolean("move_sound", it).apply()
                        }
                        Text("Brettdesign: " + boardTheme, color = Muted)
                        ActionButton("Zum Shop für weitere Bretter") { route = "Shop" }
                        ActionButton("Einführung erneut ansehen") { tutorialStep = 0; route = "Einführung" }
                    }
                    CardBlock {
                        Text("Datenschutz und Konten", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("ROOKX läuft in diesem Build offline. Das Android-Manifest fordert keine Internetberechtigung an. Profilname, Partiehistorie, PGN-Archiv, Fortschritt, Guthaben, Turnierpläne und Einstellungen bleiben in den App-Daten auf diesem Gerät. PGN-Dateien werden nur über den Android-Dateiauswahldialog geöffnet oder gespeichert.", color = Muted, fontSize = 12.sp)
                        Text("Beim Deinstallieren oder Löschen der App-Daten gehen diese lokalen Daten verloren. Es gibt keine Cloud-Wiederherstellung.", color = Muted, fontSize = 12.sp)
                        OutlinedButton(
                            onClick = { confirmLocalDataDeletion = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF9A3028))
                        ) { Text("Alle lokalen ROOKX-Daten löschen") }
                        Text("Für eine spätere Online-Version müssen Serverbetrieb, E-Mail-Konten, Kontolöschung, Moderation, Datenschutzerklärung und Nutzungsbedingungen separat eingerichtet werden.", color = Muted, fontSize = 11.sp)
                    }
                }
                else -> route = "Start"
            }
            Spacer(Modifier.height(6.dp))
            Text("ROOKX · 0.4.0 · KLASSISCHES SCHACH", color = Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun TopBrand(route: String, onSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("ROOKX", fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, color = Ink)
            Text(route.uppercase(), fontSize = 9.sp, color = Muted, letterSpacing = 2.sp)
        }
        TextButton(onClick = onSettings) { Text("EINSTELLUNGEN", color = Ink, fontSize = 10.sp) }
    }
}

@Composable
private fun HeaderCard(title: String, subtitle: String, eyebrow: String, content: @Composable ColumnScope.() -> Unit = {}) {
    Card(colors = CardDefaults.cardColors(containerColor = Paper), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SectionEyebrow(eyebrow)
            Text(title, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text(subtitle, fontSize = 13.sp, color = Muted)
            content()
        }
    }
}

@Composable
private fun CardBlock(content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Paper), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun SectionEyebrow(text: String) {
    Text(text, color = Warm, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Page, RoundedCornerShape(12.dp)).padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
        Text(value, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ActionButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.White, disabledContainerColor = Line, disabledContentColor = Muted),
        shape = RoundedCornerShape(12.dp)) { Text(label, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun MoreRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontWeight = FontWeight.Bold, color = Ink)
                Text(subtitle, color = Muted, fontSize = 12.sp)
            }
            Text("›", fontSize = 25.sp, color = Warm)
        }
        Divider(color = Line)
    }
}

@Composable
private fun SettingToggle(title: String, subtitle: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
        Switch(checked = value, onCheckedChange = onChange)
    }
}

private fun hasPgnMoves(pgn: String): Boolean {
    val body = pgn.substringAfter("\n\n", "")
    val resultTokens = setOf("1-0", "0-1", "1/2-1/2", "*")
    return body.split(Regex("""\s+""")).any { token ->
        token.isNotBlank() &&
            token !in resultTokens &&
            !token.matches(Regex("""\d+\.(\.\.)?"""))
    }
}

private fun moveQualityLabel(quality: MoveQuality): String = when (quality) {
    MoveQuality.BRILLIANT -> "Brillant"
    MoveQuality.BEST -> "Bester Zug"
    MoveQuality.EXCELLENT -> "Ausgezeichnet"
    MoveQuality.GOOD -> "Gut"
    MoveQuality.INACCURACY -> "Ungenauigkeit"
    MoveQuality.MISTAKE -> "Fehler"
    MoveQuality.BLUNDER -> "Patzer"
    MoveQuality.UNCLASSIFIED -> "Nicht klassifiziert"
}

@Composable
private fun StockfishAnalysisPanel(fen: String, pgn: String) {
    val context = LocalContext.current
    var positionRunning by remember(fen) { mutableStateOf(false) }
    var evaluation by remember(fen) { mutableStateOf("Noch keine Analyse") }
    var line by remember(fen) { mutableStateOf("") }
    var engineInfo by remember { mutableStateOf("Stockfish 19 wird direkt auf dem Gerät ausgeführt.") }
    var gameRunning by remember(pgn) { mutableStateOf(false) }
    var gameProgress by remember(pgn) { mutableIntStateOf(0) }
    var gameTotal by remember(pgn) { mutableIntStateOf(0) }
    var gameError by remember(pgn) { mutableStateOf("") }
    var reviews by remember(pgn) { mutableStateOf(emptyList<MoveReview>()) }
    val hasMoves = remember(pgn) { hasPgnMoves(pgn) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CardBlock {
            SectionEyebrow("STELLUNGSANALYSE")
            Text(engineInfo, color = Muted, fontSize = 11.sp)
            ActionButton(if (positionRunning) "Analyse läuft …" else "Aktuelle Stellung analysieren · Tiefe 12", enabled = !positionRunning) {
                positionRunning = true
                evaluation = "Engine startet …"
                line = ""
                StockfishRunner.analyze(context, fen, 12, onInfo = { info ->
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        evaluation = info.scoreText
                        line = "Tiefe " + info.depth + " · " + info.pv
                        engineInfo = "Stockfish sucht die beste Fortsetzung."
                    }
                }, onFinished = { bestMove, error ->
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        positionRunning = false
                        if (error != null) {
                            evaluation = "Engine nicht verfügbar"
                            engineInfo = error
                        } else {
                            engineInfo = "Stellungsanalyse abgeschlossen."
                            if (bestMove != null) line += "\nBester Zug: " + bestMove
                        }
                    }
                })
            }
            Text(evaluation, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text(line, color = Muted, fontSize = 12.sp)
        }

        CardBlock {
            SectionEyebrow("ZUG-FÜR-ZUG-ANALYSE")
            Text("Gesamte Partie analysieren", fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(
                if (hasMoves) "Die gespeicherte PGN enthält eine Zugfolge. Stockfish bewertet jede Stellung vor und nach jedem Halbzug."
                else "Spiele eine Partie oder importiere zuerst eine PGN-Datei im Spielbereich.",
                color = Muted,
                fontSize = 12.sp
            )
            ActionButton(
                if (gameRunning) "Partie wird analysiert …" else "Alle Züge mit Stockfish prüfen · Tiefe 8",
                enabled = hasMoves && !gameRunning
            ) {
                gameRunning = true
                gameProgress = 0
                gameTotal = 0
                gameError = ""
                reviews = emptyList()
                StockfishRunner.analyzePgn(
                    context = context,
                    pgn = pgn,
                    depth = 8,
                    onProgress = { done, total ->
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            gameProgress = done
                            gameTotal = total
                        }
                    },
                    onFinished = { result, error ->
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            gameRunning = false
                            if (error != null) {
                                gameError = error
                            } else if (result != null) {
                                reviews = result.reviews
                                gameProgress = result.reviews.size + 1
                                gameTotal = result.reviews.size + 1
                                engineInfo = "Partieanalyse abgeschlossen · Stockfish-Tiefe " + result.engineDepth
                            }
                        }
                    }
                )
            }
            if (gameRunning && gameTotal > 0) {
                LinearProgressIndicator(
                    progress = { gameProgress.toFloat() / gameTotal.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                    color = Warm
                )
                Text("Stellungen bewertet: " + gameProgress + " / " + gameTotal, color = Muted, fontSize = 11.sp)
            }
            if (gameError.isNotBlank()) Text(gameError, color = Color(0xFF9A4A36), fontSize = 12.sp)
            if (reviews.isNotEmpty()) {
                Divider(color = Line)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Zugbewertung", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text(reviews.size.toString() + " Halbzüge", color = Muted, fontSize = 11.sp)
                }
                reviews.forEachIndexed { index, review ->
                    Column(
                        Modifier.fillMaxWidth().background(Page, RoundedCornerShape(10.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text((index + 1).toString() + ". " + review.san, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            Text(moveQualityLabel(review.quality), color = Warm, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        val loss = review.centipawnLoss
                        Text(
                            if (loss == null) "Centipawn-Verlust: nicht verfügbar (z. B. Mattbewertung)"
                            else "Centipawn-Verlust: " + loss + " cp",
                            color = Muted,
                            fontSize = 11.sp
                        )
                        if (review.bestMoveSan != null) {
                            Text("Engine-Vorschlag: " + review.bestMoveSan, color = Muted, fontSize = 11.sp)
                        }
                    }
                }
                Text(
                    "Die Bewertung basiert auf Stockfish-Stellungen und Centipawn-Verlust. Eine automatische Brillant-Einstufung wird in dieser Version noch nicht vergeben.",
                    color = Muted,
                    fontSize = 11.sp
                )
            }
        }
    }
}
