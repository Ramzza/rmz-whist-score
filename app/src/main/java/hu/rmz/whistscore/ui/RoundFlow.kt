@file:OptIn(ExperimentalLayoutApi::class)

package hu.rmz.whistscore.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import hu.rmz.whistscore.model.Format
import hu.rmz.whistscore.model.Game
import hu.rmz.whistscore.model.GameEngine
import hu.rmz.whistscore.model.GameStatus
import hu.rmz.whistscore.model.Phase
import hu.rmz.whistscore.model.Rules
import hu.rmz.whistscore.model.Scoring
import hu.rmz.whistscore.model.Standing
import hu.rmz.whistscore.model.StatsCalculator
import kotlinx.coroutines.delay

/** Kerek számgombok sora (tipp / eltérés beírása). */
@Composable
fun ValuePicker(
    values: List<Int>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    disabled: Set<Int> = emptySet(),
    label: (Int) -> String = { it.toString() },
    accent: Color? = null,
    descriptionPrefix: String = "",
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (v in values) {
            val sel = v == selected
            val off = v in disabled
            val scheme = MaterialTheme.colorScheme
            val main = accent ?: scheme.primary
            Surface(
                onClick = { onSelect(v) },
                enabled = !off,
                shape = CircleShape,
                color = when {
                    sel -> main
                    off -> scheme.surfaceContainer.copy(alpha = 0.5f)
                    else -> scheme.surfaceContainerHigh
                },
                contentColor = when {
                    sel -> if (accent != null) Color.White else scheme.onPrimary
                    off -> scheme.outline
                    else -> scheme.onSurface
                },
                border = if (off) BorderStroke(1.dp, scheme.outlineVariant) else null,
                modifier = Modifier.size(52.dp).semantics { contentDescription = "$descriptionPrefix${label(v)}" },
            ) {
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (off) "✕" else label(v),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(6.dp), color = color.copy(alpha = 0.14f), contentColor = color) {
        Text(text, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

/** Játékos neve a szerep-címkékkel (kezd / oszt / 0-ra megy). */
@Composable
fun PlayerLabel(game: Game, playerId: String, modifier: Modifier = Modifier, roundIndex: Int = game.currentIndex) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(game.name(playerId), style = MaterialTheme.typography.titleMedium)
        if (roundIndex < game.totalRounds) {
            if (Rules.starter(game, roundIndex).id == playerId) Tag("kezd", scheme.primary)
            if (Rules.dealer(game, roundIndex).id == playerId) Tag("oszt", scheme.onSurfaceVariant)
        }
        if (playerId in game.zeroDeclarations) Tag("0-ra megy", scheme.tertiary)
    }
}

@Composable
private fun InfoTile(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color? = null) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = valueColor ?: MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

/** Aktuális kör adatai: lapszám, osztó, kezdő, tromf, haladás és becsült hátralevő idő. */
@Composable
fun RoundHeader(game: Game) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(game.id) {
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }
    val idx = game.currentIndex
    val cards = GameEngine.cards(game)
    val pr = StatsCalculator.progress(game, maxOf(now, game.updatedAt))
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${idx + 1}. kör / ${game.totalRounds}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$cards lapot kell osztani", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Text("$cards", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            InfoTile("Oszt", Rules.dealer(game).name, Modifier.weight(1.3f))
            InfoTile("Kezd", Rules.starter(game).name, Modifier.weight(1.3f))
            InfoTile("Tromf", if (Rules.hasTrump(cards)) "Van" else "Nincs", Modifier.weight(1f), if (Rules.hasTrump(cards)) null else MaterialTheme.colorScheme.tertiary)
            InfoTile("Legkisebb", Rules.lowestCard(game.players.size), Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(progress = { pr.fraction.toFloat() }, modifier = Modifier.fillMaxWidth().height(6.dp))
        Spacer(Modifier.height(4.dp))
        Row {
            Text(
                "${Format.percent(pr.fraction)} kész (${pr.done}/${pr.total} kör)",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                pr.etaMs?.let { "Hátra: ${Format.approx(it)}" } ?: "Hátra: az 1. kör után becsülhető",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val next = game.schedule.getOrNull(idx + 1)
        if (next != null) Text(
            "Következő kör: $next lap" + if (!Rules.hasTrump(next)) " (tromf nélkül)" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Tippek összege és a fölé/alá licit. */
@Composable
private fun BidSumCard(game: Game, complete: Boolean) {
    val cards = GameEngine.cards(game)
    val bids = game.draft?.bids.orEmpty()
    val sum = bids.values.sum()
    val diff = sum - cards
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Tippek összege", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$sum / $cards", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    if (complete) Rules.licitText(sum, cards) else "Eddig: ${Format.signed(diff)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = when {
                        diff > 0 -> MaterialTheme.colorScheme.secondary
                        diff < 0 -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
                Text("${bids.size}/${game.players.size} tippelt", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun RoundFlow(session: GameSession, standing: Standing, onDeclareZero: () -> Unit) {
    val game = session.game
    val draft = game.draft ?: return
    RoundHeader(game)
    Spacer(Modifier.height(12.dp))
    when (draft.phase) {
        Phase.BIDDING -> BiddingStep(session)
        Phase.PLAYING -> PlayingStep(session)
        Phase.RESULTS -> ResultsStep(session, standing)
    }
    Spacer(Modifier.height(16.dp))
    MiniStandings(game, standing)
    TextButton(onClick = onDeclareZero, modifier = Modifier.fillMaxWidth()) { Text("0-ra menés bejelentése…") }
}

@Composable
private fun BiddingStep(session: GameSession) {
    val game = session.game
    val draft = game.draft ?: return
    val cards = GameEngine.cards(game)
    val next = GameEngine.nextBidder(game) ?: return
    val bids = draft.bids
    val isLast = bids.size == game.players.size - 1
    val allowed = GameEngine.allowedBidsForNext(game)
    val forbidden = Rules.forbiddenBid(cards, bids.values.sum(), isLast)

    BidSumCard(game, complete = false)
    Spacer(Modifier.height(12.dp))
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("Ki tippel most?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("${next.name} tippel", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                if (isLast && forbidden != null) "Utolsóként tippel: a(z) $forbidden nem választható, mert akkor a tippek összege pont $cards lenne."
                else "Hány ütést visz? (0–$cards)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            ValuePicker(
                values = (0..cards).toList(),
                selected = null,
                disabled = (0..cards).filter { it !in allowed }.toSet(),
                onSelect = { v -> session.update { g, now -> GameEngine.placeBid(g, v, now) } },
                descriptionPrefix = "Tipp ",
            )
        }
    }
    SectionTitle("Tippelési sorrend")
    BidList(session, editable = true)
}

/** A tippek listája a tippelés sorrendjében. Koppintásra az adott játékostól újra lehet tippelni. */
@Composable
private fun BidList(session: GameSession, editable: Boolean) {
    val game = session.game
    val bids = game.draft?.bids.orEmpty()
    val next = GameEngine.nextBidder(game)
    InfoCard {
        Rules.biddingOrder(game).forEachIndexed { i, p ->
            val bid = bids[p.id]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            ) {
                Text("${i + 1}.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(28.dp))
                PlayerLabel(game, p.id, Modifier.weight(1f))
                when {
                    bid != null && editable -> TextButton(onClick = { session.update { g, now -> GameEngine.rebidFrom(g, p.id, now) } }) {
                        Text("$bid", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    bid != null -> Text("$bid", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 12.dp))
                    p.id == next?.id -> Text("tippel…", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 12.dp))
                    else -> Text("—", color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(end = 12.dp))
                }
            }
        }
        if (editable && bids.isNotEmpty()) Text(
            "Elírás esetén koppints egy tippre: onnantól újra lehet tippelni (vagy használd a visszavonást).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlayingStep(session: GameSession) {
    val game = session.game
    BidSumCard(game, complete = true)
    Spacer(Modifier.height(12.dp))
    InfoCard {
        Text("Játsszátok le a kört!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            "${Rules.starter(game).name} kezd. ${Format.trumpText(GameEngine.cards(game))}. Színre színt, ha nincs, tromfot, ha az sincs, bármit.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(12.dp))
    Button(
        onClick = { session.update { g, now -> GameEngine.toResults(g, now) } },
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) { Text("Kör vége: eredmény beírása", style = MaterialTheme.typography.titleMedium) }
    SectionTitle("Tippek")
    BidList(session, editable = true)
}

@Composable
private fun ResultsStep(session: GameSession, standing: Standing) {
    val game = session.game
    val draft = game.draft ?: return
    val cards = GameEngine.cards(game)
    val check = GameEngine.checkResults(game)
    val tricks = draft.bids.mapValues { (id, b) -> b + (draft.deviations[id] ?: 0) }
    val preview = Scoring.preview(standing, cards, draft.bids, tricks)

    InfoCard {
        Text("Ki bukott?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            "Csak a bukókat kell bejelölni, és hogy mennyivel tévedtek (− kevesebbet, + többet vitt). A többiek annyit vittek, amennyit tippeltek.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(10.dp))
    for (p in Rules.biddingOrder(game)) {
        val bid = draft.bids[p.id] ?: continue
        val dev = draft.deviations[p.id]
        val failed = dev != null || p.id in draft.failedPending
        val cell = preview[p.id]
        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    PlayerLabel(game, p.id)
                    Text(
                        "Tipp: $bid" + (dev?.let { " · vitt: ${bid + it}" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (cell != null && (!failed || dev != null)) Column(horizontalAlignment = Alignment.End) {
                    Text(Format.signed(cell.points), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ScoreColors.of(cell.points))
                    if (cell.bonus != 0) Text(
                        if (cell.bonus > 0) "díjazás +5" else "díjazás −5",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (cell.bonus > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !failed,
                    onClick = { session.update { g, now -> GameEngine.setFailed(g, p.id, false, now) } },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text("Talált") }
                SegmentedButton(
                    selected = failed,
                    onClick = { session.update { g, now -> GameEngine.setFailed(g, p.id, true, now) } },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.errorContainer,
                        activeContentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) { Text("Bukott") }
            }
            if (failed) {
                Spacer(Modifier.height(8.dp))
                Text("Mennyivel tévedett?", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                ValuePicker(
                    values = GameEngine.deviationOptions(cards, bid),
                    selected = dev,
                    onSelect = { v -> session.update { g, now -> GameEngine.setDeviation(g, p.id, v, now) } },
                    label = { Format.signed(it) },
                    accent = MaterialTheme.colorScheme.secondary,
                    descriptionPrefix = "${p.name} eltérés ",
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    val ok = check.ok
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (ok) ScoreColors.positive.copy(alpha = 0.12f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            check.message,
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = if (ok) ScoreColors.positive else MaterialTheme.colorScheme.onErrorContainer,
        )
    }
    Spacer(Modifier.height(12.dp))
    ConfirmRow(
        onCancel = { session.update { g, now -> GameEngine.backToPlaying(g, now) } },
        onConfirm = { session.update { g, now -> GameEngine.commitRound(g, now) } },
        confirmText = if (game.currentIndex == game.totalRounds - 1) "Utolsó kör rögzítése" else "Kör rögzítése",
        enabled = ok,
    )
}

/** Rövid állás a kör képernyő alján. */
@Composable
fun MiniStandings(game: Game, standing: Standing) {
    if (game.rounds.isEmpty()) return
    SectionTitle("Állás")
    InfoCard {
        standing.ranking.forEachIndexed { i, p ->
            val s = standing.streak(p.id)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                Text("${i + 1}.", modifier = Modifier.width(28.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    PlayerLabel(game, p.id)
                    streakText(s.upCount, s.upTricks, s.downCount)?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    "${standing.total(p.id)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = ScoreColors.of(standing.total(p.id)),
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 48.dp),
                )
            }
        }
    }
}

fun streakText(up: Int, upTricks: Int, down: Int): String? = when {
    up > 0 -> "Sorozat: $up talált, $upTricks ütés"
    down > 0 -> "Sorozat: $down bukás"
    else -> null
}

/** Befejezett játék összefoglalója. */
@Composable
fun FinishedPanel(game: Game, standing: Standing, onScores: () -> Unit, onHome: () -> Unit, onShare: () -> Unit, onReopen: () -> Unit) {
    val winners = standing.winners
    InfoCard {
        Text("Vége a játéknak!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            (if (winners.size > 1) "Győztesek: " else "Győztes: ") + winners.joinToString(", ") { it.name },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.tertiary,
        )
        if (standing.zeroAchievers.isNotEmpty()) Text(
            "0-ra ment és pont 0 ponttal végzett.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Játékidő: ${Format.duration(game.playTimeMs)} · ${game.rounds.size} kör",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    SectionTitle("Végeredmény")
    RankingList(game, standing)
    Spacer(Modifier.height(16.dp))
    Button(onClick = onShare, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Eredmény megosztása (HTML)") }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onScores, Modifier.weight(1f).height(52.dp)) { Text("Pontozólap") }
        OutlinedButton(onClick = onHome, Modifier.weight(1f).height(52.dp)) { Text("Kezdőlap") }
    }
    TextButton(onClick = onReopen, modifier = Modifier.fillMaxWidth()) { Text("Utolsó kör javítása") }
}

val Game.isFinished: Boolean get() = status == GameStatus.FINISHED
