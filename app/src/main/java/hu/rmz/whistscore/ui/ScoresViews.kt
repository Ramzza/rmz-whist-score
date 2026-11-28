@file:OptIn(ExperimentalLayoutApi::class)

package hu.rmz.whistscore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hu.rmz.whistscore.model.Format
import hu.rmz.whistscore.model.Game
import hu.rmz.whistscore.model.Rules
import hu.rmz.whistscore.model.Standing
import hu.rmz.whistscore.model.StatsCalculator

@Composable
fun RankingList(game: Game, standing: Standing) {
    val winners = if (standing.finished) standing.winners.map { it.id }.toSet() else emptySet()
    standing.ranking.forEachIndexed { i, p ->
        val s = standing.summaries.getValue(p.id)
        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}.", style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(36.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlayerLabel(game, p.id)
                        if (p.id in winners) Text("  ★ győztes", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Talált: ${s.made} · bukott: ${s.failed} · ütés: ${s.tricks}" +
                            (if (s.bonusUp + s.bonusDown > 0) " · díjazás: ${s.bonusUp}× +5, ${s.bonusDown}× −5" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!standing.finished) streakText(s.streak.upCount, s.streak.upTricks, s.streak.downCount)?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    "${s.total}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = ScoreColors.of(s.total),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun ScoresView(game: Game, standing: Standing) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Összpontszám") })
        FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Pontozólap") })
    }
    Spacer(Modifier.height(8.dp))
    if (mode == 0) {
        RankingList(game, standing)
        Text(
            "Talált tipp: 5 + ütések. Bukás: −1 eltérésenként. Díjazás (1-es körök nélkül): legalább 5 egymás utáni talált kör, összesen legalább 5 ütéssel: +5; 5 egymás utáni bukás: −5. Díjazás után a számláló elölről indul.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else ScoreSheet(game, standing)
}

private val CardsCol: Dp = 44.dp
private val BidCol: Dp = 30.dp
private val PtsCol: Dp = 46.dp

/** Papíros pontozólap: soronként egy kör, játékosonként tipp | göngyölített pont. */
@Composable
fun ScoreSheet(game: Game, standing: Standing) {
    val scheme = MaterialTheme.colorScheme
    val line = scheme.outlineVariant
    val strong = scheme.onSurface
    InfoCard {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            Column {
                // Fejléc
                Row(Modifier.padding(bottom = 4.dp)) {
                    Text("Lap", Modifier.width(CardsCol), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    for (p in game.players) {
                        Text(
                            p.name + if (p.id in game.zeroDeclarations) " (0)" else "",
                            Modifier.width(BidCol + PtsCol),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
                HorizontalDivider(color = strong)
                val draft = game.draft
                game.schedule.forEachIndexed { i, cards ->
                    val cells = standing.cells.getOrNull(i)
                    val isCurrent = i == game.currentIndex && draft != null
                    // Elválasztó a menetrend szakaszai között (mint a papíron).
                    val sectionEnd = i + 1 < game.schedule.size && (cards == 1) != (game.schedule[i + 1] == 1)
                    Row(
                        Modifier
                            .background(if (isCurrent) scheme.primaryContainer.copy(alpha = 0.35f) else androidx.compose.ui.graphics.Color.Transparent)
                            .drawBehind {
                                val y = size.height
                                drawLine(if (sectionEnd) strong else line, Offset(0f, y), Offset(size.width, y), if (sectionEnd) 2.dp.toPx() else 0.5.dp.toPx())
                            }
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "$cards" + if (!Rules.hasTrump(cards)) "ⁿᵗ" else "",
                            Modifier.width(CardsCol),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (cells == null && !isCurrent) scheme.outline else scheme.onSurfaceVariant,
                        )
                        for (p in game.players) {
                            val c = cells?.get(p.id)
                            val pendingBid = if (isCurrent) draft?.bids?.get(p.id) else null
                            Box(
                                Modifier.width(BidCol),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    c != null -> Text(
                                        "${c.bid}",
                                        color = if (c.made) scheme.onSurface else scheme.secondary,
                                        textDecoration = if (c.made) null else TextDecoration.LineThrough,
                                        fontWeight = if (c.made) FontWeight.Normal else FontWeight.Bold,
                                    )
                                    pendingBid != null -> Text("$pendingBid", fontStyle = FontStyle.Italic, color = scheme.primary)
                                }
                            }
                            Box(
                                Modifier.width(PtsCol).drawBehind {
                                    drawLine(line, Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
                                    if (c != null && c.bonus != 0) {
                                        // Díjazás után vonal: a számláló elölről indul.
                                        drawLine(strong, Offset(0f, size.height + 4.dp.toPx()), Offset(size.width, size.height + 4.dp.toPx()), 2.dp.toPx())
                                    }
                                },
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                if (c != null) Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (c.bonus != 0) Text(
                                        if (c.bonus > 0) "★" else "▼",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (c.bonus > 0) scheme.tertiary else scheme.secondary,
                                    )
                                    Text(
                                        "${c.total}",
                                        fontWeight = if (c.bonus != 0) FontWeight.Bold else FontWeight.Medium,
                                        color = ScoreColors.of(c.total),
                                        modifier = Modifier.padding(end = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row {
                    Text("Össz.", Modifier.width(CardsCol), style = MaterialTheme.typography.labelLarge)
                    for (p in game.players) {
                        Text(
                            "${standing.total(p.id)}",
                            Modifier.width(BidCol + PtsCol).padding(end = 4.dp),
                            textAlign = TextAlign.End,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ScoreColors.of(standing.total(p.id)),
                        )
                    }
                }
            }
        }
    }
    Text(
        "Áthúzott piros tipp = bukás. ★ = díjazás felfelé (+5), ▼ = díjazás lefelé (−5), alatta vonal: a számláló újraindul. ⁿᵗ = tromf nélküli kör. Dőlt: a folyamatban levő kör tippjei.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/** Körök listája időadatokkal és a játék időstatisztikáival. */
@Composable
fun RoundsView(game: Game, standing: Standing) {
    val gs = StatsCalculator.forGame(game)
    val pr = StatsCalculator.progress(game, System.currentTimeMillis())
    SectionTitle("Idő")
    InfoCard {
        StatRow("Kezdés", Format.dateTime(game.createdAt))
        game.finishedAt?.let { StatRow("Befejezés", Format.dateTime(it)) }
        StatRow("Játékidő", Format.duration(gs.playMs))
        StatRow("Haladás", "${pr.done}/${pr.total} kör · ${Format.percent(pr.fraction)}")
        pr.etaMs?.takeIf { pr.done < pr.total }?.let { StatRow("Becsült hátralevő idő", Format.approx(it)) }
        StatRow("Átlagos kör", Format.duration(gs.avgRoundMs))
        StatRow("Átlagos tippelés", Format.duration(gs.avgBiddingMs))
        gs.longestRound?.let { StatRow("Leghosszabb kör", "${it.index + 1}. (${it.cards} lap) · ${Format.duration(it.durationMs)}") }
        if (gs.avgByCards.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Text("Átlagos körhossz lapszám szerint", style = MaterialTheme.typography.labelMedium)
            gs.avgByCards.forEach { (c, ms) -> StatRow("$c lap", Format.duration(ms)) }
        }
    }
    SectionTitle("Körök")
    if (game.rounds.isEmpty()) EmptyState("Még nincs lejátszott kör.")
    game.rounds.reversed().forEach { r ->
        val cells = standing.cells[r.index]
        val sum = r.bids.values.sum()
        InfoCard(Modifier.padding(bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${r.index + 1}. kör · ${r.cards} lap", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(Format.duration(r.durationMs), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                "Osztó: ${game.name(r.dealerId)} · ${Format.trumpText(r.cards)} · tippek: $sum (${Format.signed(sum - r.cards)}) · ${Format.time(r.startedAt)}–${Format.time(r.endedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            for (p in game.players) {
                val c = cells[p.id] ?: continue
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (c.made) "tipp ${c.bid} ✓" else "tipp ${c.bid}, vitt ${c.tricks}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (c.made) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                    Text(
                        Format.signed(c.points) + when {
                            c.bonus > 0 -> " ★"
                            c.bonus < 0 -> " ▼"
                            else -> ""
                        },
                        Modifier.widthIn(min = 52.dp),
                        textAlign = TextAlign.End,
                        color = ScoreColors.of(c.points),
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}
