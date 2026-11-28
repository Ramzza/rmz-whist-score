package hu.rmz.whistscore.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import hu.rmz.whistscore.data.Sharing
import hu.rmz.whistscore.model.GameEngine
import hu.rmz.whistscore.model.JsonCodec
import hu.rmz.whistscore.model.Rules
import hu.rmz.whistscore.model.Scoring

@Composable
fun GameScreen(app: AppState, session: GameSession) {
    val game = session.game
    val standing = remember(game) { Scoring.standings(game) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var zeroDialog by remember { mutableStateOf(false) }
    var confirmReopen by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val saveJson = rememberJsonSaver()
    val saveHtml = rememberFileSaver(Sharing.MIME_HTML)
    val finished = game.isFinished

    fun exportText() = JsonCodec.encodeBundle(listOf(session.game), System.currentTimeMillis())

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (finished) "Játék vége" else "${game.currentIndex + 1}. kör · ${GameEngine.cards(game)} lap",
                subtitle = if (finished) game.players.joinToString(", ") { it.name }
                else "Oszt: ${Rules.dealer(game).name} · Kezd: ${Rules.starter(game).name}",
                onBack = { app.back() },
            ) {
                IconButton(onClick = session::undo, enabled = session.canUndo) { Icon(AppIcons.Undo, "Visszavonás") }
                IconButton(onClick = session::redo, enabled = session.canRedo) { Icon(AppIcons.Redo, "Újra") }
                IconButton(onClick = { menu = true }) { Icon(AppIcons.More, "Menü") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("0-ra menés bejelentése") }, onClick = { menu = false; zeroDialog = true })
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Mentés JSON fájlba") }, onClick = {
                        menu = false; saveJson("${gameFileBase(game)}.json", exportText())
                    })
                    DropdownMenuItem(text = { Text("Küldés WhatsAppon (JSON)") }, onClick = {
                        menu = false; shareJson(ctx, "${gameFileBase(game)}.json", exportText(), whatsapp = true)
                    })
                    DropdownMenuItem(text = { Text("Megosztás (JSON)…") }, onClick = {
                        menu = false; shareJson(ctx, "${gameFileBase(game)}.json", exportText(), whatsapp = false)
                    })
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Eredmény megosztása (HTML)…") }, onClick = { menu = false; shareHtml(ctx, game) })
                    DropdownMenuItem(text = { Text("Eredmény küldése WhatsAppon (HTML)") }, onClick = { menu = false; shareHtml(ctx, game, whatsapp = true) })
                    DropdownMenuItem(text = { Text("Eredmény mentése (HTML)") }, onClick = {
                        menu = false; saveHtml("${gameFileBase(game)}.html", htmlReport(game))
                    })
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Utolsó kör javítása") }, enabled = game.rounds.isNotEmpty(),
                        onClick = { menu = false; confirmReopen = true },
                    )
                    DropdownMenuItem(
                        text = { Text(if (finished) "Bezárás" else "Játék szüneteltetése") },
                        onClick = { menu = false; if (finished) app.back() else app.pauseCurrent() },
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar {
                val colors = NavigationBarItemDefaults.colors(selectedTextColor = MaterialTheme.colorScheme.primary)
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(AppIcons.Cards, null) }, label = { Text("Kör") }, colors = colors)
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(AppIcons.Scores, null) }, label = { Text("Pontok") }, colors = colors)
                NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(AppIcons.List, null) }, label = { Text("Körök") }, colors = colors)
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(8.dp))
            when (tab) {
                0 -> if (finished) FinishedPanel(
                    game, standing,
                    onScores = { tab = 1 },
                    onHome = { app.goHome() },
                    onShare = { shareHtml(ctx, game) },
                    onReopen = { confirmReopen = true },
                ) else RoundFlow(session, standing, onDeclareZero = { zeroDialog = true })
                1 -> ScoresView(game, standing)
                else -> RoundsView(game, standing)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (zeroDialog) AlertDialog(
        onDismissRequest = { zeroDialog = false },
        title = { Text("0-ra menés") },
        text = {
            Column {
                Text(
                    "Aki bejelenti, hogy 0-ra megy, és a játék végén pontosan 0 pontja lesz, az nyer.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                game.players.forEach { p ->
                    val on = p.id in game.zeroDeclarations
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(checked = on, onCheckedChange = { session.update { g, now -> GameEngine.toggleZero(g, p.id, now) } })
                        Column(Modifier.weight(1f)) {
                            Text(p.name)
                            game.zeroDeclarations[p.id]?.let {
                                Text(
                                    (if (it == 0) "bejelentve a játék elején" else "bejelentve a(z) $it. kör után") + " · most ${standing.total(p.id)} pont",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { zeroDialog = false }) { Text("Kész") } },
    )

    if (confirmReopen) AlertDialog(
        onDismissRequest = { confirmReopen = false },
        title = { Text("Utolsó kör javítása?") },
        text = { Text("A(z) ${game.rounds.size}. kör eredménye újra szerkeszthető lesz (visszavonással visszaállítható).") },
        confirmButton = {
            TextButton(onClick = { confirmReopen = false; tab = 0; session.update(GameEngine::reopenLastRound) }) { Text("Javítás") }
        },
        dismissButton = { TextButton(onClick = { confirmReopen = false }) { Text("Mégse") } },
    )
}
