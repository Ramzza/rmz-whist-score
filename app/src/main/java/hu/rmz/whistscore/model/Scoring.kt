package hu.rmz.whistscore.model

/** Egy játékos eredménye egy körben. */
data class Cell(
    val bid: Int,
    val tricks: Int,
    val base: Int,
    /** Díjazás ebben a körben: +5, -5 vagy 0. */
    val bonus: Int,
    /** Göngyölített pontszám a kör után. */
    val total: Int,
    /** A díjazási számlálók állása a kör után. */
    val upCount: Int,
    val upTricks: Int,
    val downCount: Int,
) {
    val made: Boolean get() = bid == tricks
    val points: Int get() = base + bonus
    val deviation: Int get() = tricks - bid
}

/** Díjazási számlálók egy játékosnál. */
data class Streak(val upCount: Int = 0, val upTricks: Int = 0, val downCount: Int = 0)

data class PlayerSummary(
    val total: Int,
    val made: Int,
    val failed: Int,
    val bonusUp: Int,
    val bonusDown: Int,
    val tricks: Int,
    val streak: Streak,
)

class Standing(val game: Game, val cells: List<Map<String, Cell>>, val summaries: Map<String, PlayerSummary>) {
    fun total(id: String): Int = summaries[id]?.total ?: 0
    fun streak(id: String): Streak = summaries[id]?.streak ?: Streak()

    val finished: Boolean get() = game.status == GameStatus.FINISHED

    /** Akik bejelentették a 0-ra menést és (jelenleg) pont 0-n állnak. */
    val zeroAchievers: List<Player>
        get() = game.players.filter { it.id in game.zeroDeclarations && total(it.id) == 0 }

    /** Győztes(ek): 0-ra menők, ha sikerült nekik, különben a legtöbb pont. */
    val winners: List<Player>
        get() {
            if (game.players.isEmpty()) return emptyList()
            zeroAchievers.takeIf { it.isNotEmpty() }?.let { return it }
            val max = game.players.maxOf { total(it.id) }
            return game.players.filter { total(it.id) == max }
        }

    /** Helyezési sorrend: a sikeres 0-ra menők elöl, utána pontszám szerint. */
    val ranking: List<Player>
        get() {
            val zero = zeroAchievers.map { it.id }.toSet()
            return game.players.sortedWith(compareByDescending<Player> { it.id in zero }.thenByDescending { total(it.id) })
        }
}

object Scoring {
    data class Step(val cell: Cell, val streak: Streak)

    /** Egy játékos egy körének kiértékelése a díjazási számlálókkal együtt. */
    fun step(prevTotal: Int, streak: Streak, cards: Int, bid: Int, tricks: Int): Step {
        val base = Rules.basePoints(bid, tricks)
        var bonus = 0
        var s = streak
        if (Rules.countsForStreak(cards)) {
            s = if (bid == tricks) {
                val next = Streak(upCount = s.upCount + 1, upTricks = s.upTricks + tricks, downCount = 0)
                if (next.upCount >= Rules.STREAK_LENGTH && next.upTricks >= Rules.STREAK_MIN_TRICKS) {
                    bonus = Rules.BONUS_UP
                    Streak()
                } else next
            } else {
                val next = Streak(upCount = 0, upTricks = 0, downCount = s.downCount + 1)
                if (next.downCount >= Rules.STREAK_LENGTH) {
                    bonus = Rules.BONUS_DOWN
                    Streak()
                } else next
            }
        }
        val total = prevTotal + base + bonus
        return Step(Cell(bid, tricks, base, bonus, total, s.upCount, s.upTricks, s.downCount), s)
    }

    fun standings(game: Game): Standing {
        val totals = game.players.associate { it.id to 0 }.toMutableMap()
        val streaks = game.players.associate { it.id to Streak() }.toMutableMap()
        val made = mutableMapOf<String, Int>()
        val failed = mutableMapOf<String, Int>()
        val up = mutableMapOf<String, Int>()
        val down = mutableMapOf<String, Int>()
        val tricks = mutableMapOf<String, Int>()
        val cells = game.rounds.map { r ->
            game.players.mapNotNull { p ->
                val bid = r.bids[p.id] ?: return@mapNotNull null
                val t = r.tricks[p.id] ?: return@mapNotNull null
                val st = step(totals.getValue(p.id), streaks.getValue(p.id), r.cards, bid, t)
                totals[p.id] = st.cell.total
                streaks[p.id] = st.streak
                if (st.cell.made) made.merge(p.id, 1, Int::plus) else failed.merge(p.id, 1, Int::plus)
                if (st.cell.bonus > 0) up.merge(p.id, 1, Int::plus)
                if (st.cell.bonus < 0) down.merge(p.id, 1, Int::plus)
                tricks.merge(p.id, t, Int::plus)
                p.id to st.cell
            }.toMap()
        }
        val summaries = game.players.associate { p ->
            p.id to PlayerSummary(
                total = totals.getValue(p.id),
                made = made[p.id] ?: 0,
                failed = failed[p.id] ?: 0,
                bonusUp = up[p.id] ?: 0,
                bonusDown = down[p.id] ?: 0,
                tricks = tricks[p.id] ?: 0,
                streak = streaks.getValue(p.id),
            )
        }
        return Standing(game, cells, summaries)
    }

    /** Előnézet: a beírás alatti kör pontjai a jelenlegi állás után. */
    fun preview(standing: Standing, cards: Int, bids: Map<String, Int>, tricks: Map<String, Int>): Map<String, Cell> =
        standing.game.players.mapNotNull { p ->
            val b = bids[p.id] ?: return@mapNotNull null
            val t = tricks[p.id] ?: return@mapNotNull null
            p.id to step(standing.total(p.id), standing.streak(p.id), cards, b, t).cell
        }.toMap()
}
