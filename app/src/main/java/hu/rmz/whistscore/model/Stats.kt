package hu.rmz.whistscore.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Haladás és becsült hátralevő idő. */
data class Progress(
    val done: Int,
    val total: Int,
    /** Hány lapot osztottak ki eddig / összesen (a kör hossza ezzel arányos). */
    val cardsDone: Int,
    val cardsTotal: Int,
    /** Becsült hátralevő idő; null, ha még nincs elég adat. */
    val etaMs: Long?,
) {
    val fraction: Double get() = if (total == 0) 0.0 else done.toDouble() / total
}

data class PerGameStats(
    val playMs: Long,
    val rounds: Int,
    val avgRoundMs: Long,
    val longestRound: Round?,
    val avgBiddingMs: Long,
    /** Átlagos körhossz lapszám szerint. */
    val avgByCards: Map<Int, Long>,
)

data class PlayerStats(
    val name: String,
    val games: Int,
    val finished: Int,
    val wins: Int,
    val totalScore: Int,
    val bestScore: Int?,
    val rounds: Int,
    val made: Int,
    val bonusUp: Int,
    val bonusDown: Int,
    val zeroDeclared: Int,
    val zeroSuccess: Int,
) {
    val winRate: Double get() = if (finished == 0) 0.0 else wins.toDouble() / finished
    val accuracy: Double get() = if (rounds == 0) 0.0 else made.toDouble() / rounds
    val avgScore: Double get() = if (finished == 0) 0.0 else totalScore.toDouble() / finished
}

data class OverallStats(
    val games: Int,
    val finished: Int,
    val playMs: Long,
    val avgGameMs: Long,
    val rounds: Int,
    val avgRoundMs: Long,
    val avgBiddingMs: Long,
    val avgByCards: Map<Int, Long>,
    val players: List<PlayerStats>,
)

object StatsCalculator {
    private fun avg(values: List<Long>): Long = if (values.isEmpty()) 0 else values.sum() / values.size

    private fun biddingMs(r: Round): Long? = r.bidsDoneAt?.let { (it - r.startedAt).coerceAtLeast(0) }

    private fun byCards(rounds: List<Round>): Map<Int, Long> =
        rounds.groupBy { it.cards }.toSortedMap().mapValues { (_, rs) -> avg(rs.map { it.durationMs }) }

    fun progress(game: Game, now: Long): Progress {
        val schedule = game.schedule
        val done = game.rounds.size.coerceAtMost(schedule.size)
        val cardsDone = schedule.take(done).sum()
        val cardsTotal = schedule.sum()
        val playedMs = game.rounds.sumOf { it.durationMs }
        val playedCards = game.rounds.sumOf { it.cards }
        val eta = if (playedCards == 0 || done >= schedule.size) {
            if (done >= schedule.size) 0L else null
        } else {
            val msPerCard = playedMs.toDouble() / playedCards
            val remaining = (msPerCard * (cardsTotal - cardsDone)).toLong()
            // A folyamatban levő kör már eltelt ideje levonható.
            val d = game.draft
            val elapsed = if (d != null && game.status == GameStatus.ACTIVE) {
                (now - d.startedAt - d.pausedMs).coerceAtLeast(0)
            } else if (d != null) {
                ((d.pausedAt ?: now) - d.startedAt - d.pausedMs).coerceAtLeast(0)
            } else 0L
            val current = (msPerCard * schedule.getOrElse(done) { 0 }).toLong()
            remaining - elapsed.coerceAtMost(current)
        }
        return Progress(done, schedule.size, cardsDone, cardsTotal, eta?.coerceAtLeast(0))
    }

    fun forGame(game: Game): PerGameStats {
        val rs = game.rounds
        return PerGameStats(
            playMs = game.playTimeMs,
            rounds = rs.size,
            avgRoundMs = avg(rs.map { it.durationMs }),
            longestRound = rs.maxByOrNull { it.durationMs },
            avgBiddingMs = avg(rs.mapNotNull(::biddingMs)),
            avgByCards = byCards(rs),
        )
    }

    fun overall(games: List<Game>): OverallStats {
        val finished = games.filter { it.status == GameStatus.FINISHED }
        val rounds = games.flatMap { it.rounds }
        data class Acc(
            var name: String, var games: Int = 0, var finished: Int = 0, var wins: Int = 0, var total: Int = 0,
            var best: Int? = null, var rounds: Int = 0, var made: Int = 0, var up: Int = 0, var down: Int = 0,
            var zeroDecl: Int = 0, var zeroOk: Int = 0, var lastSeen: Long = 0,
        )
        val acc = linkedMapOf<String, Acc>()
        for (g in games) {
            val st = Scoring.standings(g)
            val isFinished = g.status == GameStatus.FINISHED
            val winners = if (isFinished) st.winners.map { it.id }.toSet() else emptySet()
            for (p in g.players) {
                val key = p.name.trim().lowercase()
                val a = acc.getOrPut(key) { Acc(p.name.trim()) }
                if (g.updatedAt >= a.lastSeen) { a.name = p.name.trim(); a.lastSeen = g.updatedAt }
                val s = st.summaries.getValue(p.id)
                a.games++
                a.rounds += s.made + s.failed
                a.made += s.made
                a.up += s.bonusUp
                a.down += s.bonusDown
                if (p.id in g.zeroDeclarations) {
                    a.zeroDecl++
                    if (isFinished && s.total == 0) a.zeroOk++
                }
                if (isFinished) {
                    a.finished++
                    a.total += s.total
                    a.best = maxOf(a.best ?: s.total, s.total)
                    if (p.id in winners) a.wins++
                }
            }
        }
        val players = acc.values.map {
            PlayerStats(it.name, it.games, it.finished, it.wins, it.total, it.best, it.rounds, it.made, it.up, it.down, it.zeroDecl, it.zeroOk)
        }.sortedWith(compareByDescending<PlayerStats> { it.winRate }.thenByDescending { it.wins }.thenByDescending { it.games })
        return OverallStats(
            games = games.size,
            finished = finished.size,
            playMs = games.sumOf { it.playTimeMs },
            avgGameMs = avg(finished.map { it.playTimeMs }),
            rounds = rounds.size,
            avgRoundMs = avg(rounds.map { it.durationMs }),
            avgBiddingMs = avg(rounds.mapNotNull(::biddingMs)),
            avgByCards = byCards(rounds),
            players = players,
        )
    }
}

object Format {
    private val dateTime = SimpleDateFormat("yyyy.MM.dd. HH:mm", Locale.forLanguageTag("hu"))
    private val time = SimpleDateFormat("HH:mm", Locale.forLanguageTag("hu"))
    private val fileDate = SimpleDateFormat("yyyyMMdd_HHmm", Locale.ROOT)

    fun dateTime(ms: Long): String = synchronized(dateTime) { dateTime.format(Date(ms)) }
    fun time(ms: Long): String = synchronized(time) { time.format(Date(ms)) }
    fun fileStamp(ms: Long): String = synchronized(fileDate) { fileDate.format(Date(ms)) }

    fun duration(ms: Long): String {
        val totalSec = ms / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    /** Emberi léptékű időtartam: "kb. 1 óra 20 perc". */
    fun approx(ms: Long): String {
        val min = ((ms + 30_000) / 60_000).toInt()
        return when {
            min < 1 -> "1 percen belül"
            min < 60 -> "kb. $min perc"
            else -> "kb. ${min / 60} óra" + if (min % 60 != 0) " ${min % 60} perc" else ""
        }
    }

    fun signed(v: Int): String = if (v > 0) "+$v" else if (v < 0) "−${-v}" else "0"
    fun percent(d: Double): String = "%.0f%%".format(d * 100)

    fun statusText(s: GameStatus): String = when (s) {
        GameStatus.ACTIVE -> "Folyamatban"
        GameStatus.PAUSED -> "Szüneteltetve"
        GameStatus.FINISHED -> "Befejezve"
    }

    fun trumpText(cards: Int): String = if (Rules.hasTrump(cards)) "Van tromf" else "Nincs tromf"

    fun safeFileName(s: String): String =
        s.replace(Regex("[^A-Za-z0-9áéíóöőúüűÁÉÍÓÖŐÚÜŰ_-]+"), "_").trim('_').take(40).ifEmpty { "jatek" }
}
