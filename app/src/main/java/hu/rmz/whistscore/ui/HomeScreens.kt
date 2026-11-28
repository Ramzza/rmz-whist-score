@file:OptIn(ExperimentalLayoutApi::class)

package hu.rmz.whistscore.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import hu.rmz.whistscore.model.Format
import hu.rmz.whistscore.model.Game
import hu.rmz.whistscore.model.GameStatus
import hu.rmz.whistscore.model.Rules
import hu.rmz.whistscore.model.Scoring
import hu.rmz.whistscore.model.StatsCalculator

@Composable
fun HomeScreen(app: AppState, onImport: () -> Unit) {
    Scaffold { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Cards, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("Whist pontozó", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            }
            Text(
                "Tippek, ütések, díjazás — a pontozást a gép vezeti.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = { app.navigate(Screen.NewGame) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Új játék", style = MaterialTheme.typography.titleMedium)
            }

            val open = app.sortedGames.filter { it.status != GameStatus.FINISHED }
            if (open.isNotEmpty()) {
                SectionTitle("Folytatható játékok")
                open.take(4).forEach { g ->
                    GameSummaryCard(g, onClick = { app.openGame(g.id) })
                    Spacer(Modifier.height(8.dp))
                }
            }

            SectionTitle("Menü")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { app.navigate(Screen.History) }, Modifier.weight(1f).height(52.dp)) { Text("Előzmények") }
                FilledTonalButton(onClick = { app.navigate(Screen.Stats) }, Modifier.weight(1f).height(52.dp)) { Text("Statisztika") }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { app.navigate(Screen.Rules) }, Modifier.weight(1f).height(52.dp)) { Text("Szabályok") }
                FilledTonalButton(onClick = onImport, Modifier.weight(1f).height(52.dp)) { Text("Importálás") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun GameSummaryCard(
    g: Game,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val st = remember(g) { Scoring.standings(g) }
    val pr = remember(g) { StatsCalculator.progress(g, g.updatedAt) }
    ChoiceButton(
        title = g.players.joinToString(" · ") { it.name },
        subtitle = buildString {
            append(Format.statusText(g.status))
            append(" · ${pr.done}/${pr.total} kör (${Format.percent(pr.fraction)}) · ")
            if (g.status == GameStatus.FINISHED) {
                append("győztes: ${st.winners.joinToString(", ") { it.name }}")
            } else {
                val lead = st.ranking.firstOrNull()
                if (lead != null && g.rounds.isNotEmpty()) append("vezet: ${lead.name} (${st.total(lead.id)})") else append("még nincs kör")
            }
            append("\n").append(Format.dateTime(g.updatedAt))
            if (g.imported) append(" · importált")
        },
        selected = selected,
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
    )
}

@Composable
fun NewGameScreen(app: AppState) {
    val names = remember { mutableStateListOf("", "", "", "") }
    val known = remember(app.games.size) {
        app.games.flatMap { g -> g.players.map { it.name } }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }.take(15)
    }
    val trimmed = names.map { it.trim() }
    val duplicate = trimmed.filter { it.isNotEmpty() }.groupBy { it.lowercase() }.any { it.value.size > 1 }
    val valid = trimmed.all { it.isNotEmpty() } && !duplicate && names.size in Rules.PLAYER_COUNTS
    val n = names.size

    Scaffold(topBar = { AppTopBar("Új játék", onBack = { app.back() }) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            Text(
                "Add meg a játékosokat ülésrendben. Az első játékos kezd (ő tippel elsőként), az utolsó oszt az első körben.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionTitle("Játékosok ($n)")
            names.forEachIndexed { i, name ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { names[i] = it.take(24) },
                        label = { Text(if (i == names.lastIndex) "${i + 1}. játékos (oszt)" else if (i == 0) "1. játékos (kezd)" else "${i + 1}. játékos") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { if (i > 0) names.add(i - 1, names.removeAt(i)) }, enabled = i > 0) {
                        Icon(AppIcons.Up, "Feljebb")
                    }
                    IconButton(onClick = { if (i < names.lastIndex) names.add(i + 1, names.removeAt(i)) }, enabled = i < names.lastIndex) {
                        Icon(AppIcons.Down, "Lejjebb")
                    }
                    if (names.size > Rules.PLAYER_COUNTS.first) IconButton(onClick = { names.removeAt(i) }) { Icon(AppIcons.Close, "Törlés") }
                }
                Spacer(Modifier.height(6.dp))
            }
            if (names.size < Rules.PLAYER_COUNTS.last) {
                TextButton(onClick = { names.add("") }) { Text("+ ${names.size + 1}. játékos hozzáadása") }
            }
            if (duplicate) Text("Két játékosnak nem lehet azonos neve.", color = MaterialTheme.colorScheme.error)

            val unused = known.filter { k -> trimmed.none { it.equals(k, ignoreCase = true) } }
            if (unused.isNotEmpty()) {
                Text("Korábbi játékosok:", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    unused.forEach { k ->
                        AssistChip(onClick = {
                            val idx = names.indexOfFirst { it.isBlank() }
                            if (idx >= 0) names[idx] = k else if (names.size < Rules.PLAYER_COUNTS.last) names.add(k)
                        }, label = { Text(k) })
                    }
                }
            }

            SectionTitle("A játék")
            InfoCard {
                val schedule = Rules.schedule(n)
                StatRow("Legkisebb lap", Rules.lowestCard(n))
                StatRow("Lapok a pakliban", "${Rules.deck(n).size * 4}")
                StatRow("Körök száma", "${schedule.size}")
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    "Menetrend: " + schedule.joinToString(" "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { app.startNewGame(trimmed) },
                enabled = valid,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Játék indítása", style = MaterialTheme.typography.titleMedium) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun ConfirmRow(onCancel: () -> Unit, onConfirm: () -> Unit, confirmText: String, cancelText: String = "Vissza", enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onCancel, Modifier.weight(1f).height(52.dp)) { Text(cancelText) }
        Button(onClick = onConfirm, enabled = enabled, modifier = Modifier.weight(2f).height(52.dp)) { Text(confirmText) }
    }
}
