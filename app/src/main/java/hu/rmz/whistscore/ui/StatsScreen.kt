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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import hu.rmz.whistscore.model.Format
import hu.rmz.whistscore.model.GameStatus
import hu.rmz.whistscore.model.StatsCalculator

@Composable
fun StatsScreen(app: AppState) {
    var onlyFinished by rememberSaveable { mutableStateOf(false) }
    val games = app.games.toList().filter { !onlyFinished || it.status == GameStatus.FINISHED }
    val stats = remember(games) { StatsCalculator.overall(games) }

    Scaffold(topBar = { AppTopBar("Statisztika", subtitle = "${stats.games} játék", onBack = { app.back() }) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !onlyFinished, onClick = { onlyFinished = false }, label = { Text("Összes játék") })
                FilterChip(selected = onlyFinished, onClick = { onlyFinished = true }, label = { Text("Csak befejezett") })
            }
            if (stats.games == 0) {
                EmptyState("Még nincs játék. A statisztika a lejátszott játékokból készül.")
                return@Column
            }
            SectionTitle("Összesen")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("játék", "${stats.games}")
                StatTile("befejezett", "${stats.finished}")
                StatTile("kör", "${stats.rounds}")
                StatTile("játékidő", Format.duration(stats.playMs))
            }
            SectionTitle("Idő")
            InfoCard {
                StatRow("Átlagos játék (befejezett)", if (stats.finished > 0) Format.duration(stats.avgGameMs) else "–")
                StatRow("Átlagos kör", Format.duration(stats.avgRoundMs))
                StatRow("Átlagos tippelés", Format.duration(stats.avgBiddingMs))
                if (stats.avgByCards.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Átlagos körhossz lapszám szerint", style = MaterialTheme.typography.labelMedium)
                    stats.avgByCards.forEach { (c, ms) -> StatRow("$c lap", Format.duration(ms)) }
                }
            }
            SectionTitle("Játékosok")
            stats.players.forEach { p ->
                InfoCard(Modifier.padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(
                            "${p.wins}/${p.finished} győzelem",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { p.winRate.toFloat() }, modifier = Modifier.fillMaxWidth().height(6.dp))
                    Spacer(Modifier.height(6.dp))
                    StatRow("Győzelmi arány", Format.percent(p.winRate))
                    StatRow("Játszott / befejezett játék", "${p.games} / ${p.finished}")
                    StatRow("Átlagpont (befejezett)", if (p.finished > 0) "%.1f".format(p.avgScore) else "–")
                    StatRow("Legjobb eredmény", p.bestScore?.toString() ?: "–")
                    StatRow("Talált tippek", "${p.made}/${p.rounds} (${Format.percent(p.accuracy)})")
                    StatRow("Díjazás +5 / −5", "${p.bonusUp} / ${p.bonusDown}")
                    if (p.zeroDeclared > 0) StatRow("0-ra menés (sikeres / bejelentett)", "${p.zeroSuccess} / ${p.zeroDeclared}")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
