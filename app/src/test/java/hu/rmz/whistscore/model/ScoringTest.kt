package hu.rmz.whistscore.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringTest {
    private val names = listOf("Jani", "Laci", "Bela", "Bandi")

    /**
     * A whist-score-pelda.jpg papírlap első 12 köre: (tipp, vitt) játékosonként.
     * Sorrend: Jani, Laci, Bela, Bandi.
     */
    private val paper: List<List<Pair<Int, Int>>> = listOf(
        listOf(1 to 1, 0 to 0, 0 to 0, 1 to 0), // 1
        listOf(0 to 0, 0 to 1, 0 to 0, 0 to 0), // 1
        listOf(0 to 0, 1 to 0, 1 to 0, 1 to 1), // 1
        listOf(1 to 0, 1 to 1, 0 to 0, 0 to 0), // 1
        listOf(0 to 2, 0 to 0, 0 to 0, 0 to 0), // 2
        listOf(0 to 1, 1 to 1, 1 to 1, 0 to 0), // 3
        listOf(0 to 2, 1 to 1, 1 to 1, 0 to 0), // 4
        listOf(0 to 1, 2 to 2, 0 to 2, 0 to 0), // 5
        listOf(0 to 1, 0 to 0, 6 to 5, 1 to 0), // 6 – Jani 5. bukása: −5
        listOf(0 to 0, 0 to 0, 7 to 7, 1 to 0), // 7
        listOf(2 to 2, 1 to 1, 4 to 5, 0 to 0), // 8 – Laci díjazás: +5
        listOf(1 to 1, 2 to 2, 3 to 3, 1 to 2), // 8
    )

    /** A papíron levő göngyölített pontok. */
    private val expected = mapOf(
        "Jani" to listOf(6, 11, 16, 15, 13, 12, 10, 9, 3, 8, 15, 21),
        "Laci" to listOf(5, 4, 3, 9, 14, 20, 26, 33, 38, 43, 54, 61),
        "Bela" to listOf(5, 10, 9, 14, 19, 25, 31, 29, 28, 40, 39, 47),
        "Bandi" to listOf(-1, 4, 10, 15, 20, 25, 30, 35, 34, 33, 38, 37),
    )

    private fun id(g: Game, name: String) = g.players.first { it.name == name }.id

    /** A papír köreinek lejátszása a motoron keresztül, ahogy a felhasználó gombokkal tenné. */
    private fun playPaper(rounds: Int = paper.size): Game {
        var t = 1_000L
        var g = GameEngine.newGame(names, t)
        for (r in paper.take(rounds)) {
            for (p in Rules.biddingOrder(g)) {
                val bid = r[names.indexOf(p.name)].first
                val before = g
                g = GameEngine.placeBid(g, bid, ++t)
                assertTrue("tipp elfogadva: ${p.name} $bid", g != before)
            }
            assertEquals(Phase.PLAYING, g.draft!!.phase)
            g = GameEngine.toResults(g, ++t)
            for ((i, name) in names.withIndex()) {
                val (bid, tricks) = r[i]
                if (bid != tricks) {
                    g = GameEngine.setFailed(g, id(g, name), true, ++t)
                    g = GameEngine.setDeviation(g, id(g, name), tricks - bid, ++t)
                }
            }
            assertTrue(GameEngine.checkResults(g).message, GameEngine.checkResults(g).ok)
            g = GameEngine.commitRound(g, t + 60_000)
            t += 60_000
        }
        return g
    }

    @Test
    fun paperSheetIsReproduced() {
        val g = playPaper()
        val st = Scoring.standings(g)
        for (name in names) {
            val pid = id(g, name)
            assertEquals(name, expected.getValue(name), st.cells.map { it.getValue(pid).total })
        }
        val jani = id(g, "Jani")
        val laci = id(g, "Laci")
        assertEquals(-5, st.cells[8].getValue(jani).bonus)
        assertEquals(5, st.cells[10].getValue(laci).bonus)
        assertEquals(1, st.summaries.getValue(laci).bonusUp)
        assertEquals(1, st.summaries.getValue(jani).bonusDown)
        // Más díjazás nem történt.
        assertEquals(2, st.cells.sumOf { c -> c.values.count { it.bonus != 0 } })
    }

    @Test
    fun scheduleDependsOnPlayerCount() {
        assertEquals(listOf(1, 1, 1, 1, 2, 3, 4, 5, 6, 7, 8, 8, 8, 8, 7, 6, 5, 4, 3, 2, 1, 1, 1, 1), Rules.schedule(4))
        assertEquals(27, Rules.schedule(5).size)
        assertEquals(30, Rules.schedule(6).size)
        assertEquals("7", Rules.lowestCard(4))
        assertEquals("5", Rules.lowestCard(5))
        assertEquals("3", Rules.lowestCard(6))
        // Minden játékos legfeljebb 8 lapot kap: a pakli 4 színből áll.
        for (n in 4..6) assertEquals(32 + (n - 4) * 8, Rules.deck(n).size * 4)
        assertFalse(Rules.hasTrump(8))
        assertTrue(Rules.hasTrump(7))
    }

    @Test
    fun dealerAndStarterRotate() {
        val g = GameEngine.newGame(names, 0)
        assertEquals("Bandi", Rules.dealer(g, 0).name)
        assertEquals("Jani", Rules.starter(g, 0).name)
        assertEquals("Jani", Rules.dealer(g, 1).name)
        assertEquals("Laci", Rules.starter(g, 1).name)
        assertEquals(listOf("Laci", "Bela", "Bandi", "Jani"), Rules.biddingOrder(g, 1).map { it.name })
    }

    @Test
    fun lastBidderCannotMakeSumEqualCards() {
        var g = GameEngine.newGame(names, 0)
        // 1 lap: Jani 0, Laci 0, Bela 0 → Bandi nem mondhat 1-et.
        repeat(3) { g = GameEngine.placeBid(g, 0, 1) }
        assertEquals(listOf(0), GameEngine.allowedBidsForNext(g))
        val same = GameEngine.placeBid(g, 1, 2)
        assertEquals(g, same)
        g = GameEngine.placeBid(g, 0, 2)
        assertEquals(Phase.PLAYING, g.draft!!.phase)
        // Nem lehet a lapszámnál nagyobbat tippelni.
        val g2 = GameEngine.newGame(names, 0)
        assertEquals(g2, GameEngine.placeBid(g2, 2, 1))
        // Ha a többiek már túltippeltek, az utolsónak nincs tiltott értéke.
        assertNull(Rules.forbiddenBid(3, 4, isLast = true))
        assertEquals(listOf(0, 1, 2, 3), Rules.allowedBids(3, 4, isLast = true))
    }

    @Test
    fun resultCheckAndAutoDeviation() {
        var g = GameEngine.newGame(names, 0)
        // 1 lap, mindenki 0-t tippel (az osztó is), tehát valaki vitt 1-et.
        repeat(4) { g = GameEngine.placeBid(g, 0, 1) }
        g = GameEngine.toResults(g, 2)
        assertFalse(GameEngine.checkResults(g).ok)
        assertEquals(1, GameEngine.checkResults(g).missing)
        // Bukottnak jelölés: a hiányzó 1 ütés miatt az eltérés automatikusan +1.
        g = GameEngine.setFailed(g, id(g, "Laci"), true, 3)
        assertEquals(1, g.draft!!.deviations[id(g, "Laci")])
        assertTrue(GameEngine.checkResults(g).ok)
        g = GameEngine.commitRound(g, 4)
        assertEquals(1, g.rounds.size)
        assertEquals(-1, Scoring.standings(g).total(id(g, "Laci")))
    }

    @Test
    fun ambiguousFailureNeedsExplicitDeviation() {
        var g = GameEngine.newGame(names, 0)
        repeat(4) { g = GameEngine.placeBid(g, 0, 1) } // 1. kör
        g = GameEngine.toResults(g, 2)
        g = GameEngine.setFailed(g, id(g, "Laci"), true, 3)
        g = GameEngine.setFailed(g, id(g, "Bela"), true, 3)
        // Laci automatikusan +1, így Bélánál már nincs hiány: függőben marad.
        assertTrue(id(g, "Bela") in g.draft!!.failedPending)
        val check = GameEngine.checkResults(g)
        assertFalse(check.ok)
        assertEquals(listOf(id(g, "Bela")), check.pending)
        // Csak érvényes eltérés választható (0 tippnél −1 nem).
        assertEquals(listOf(1), GameEngine.deviationOptions(1, 0))
    }

    @Test
    fun oneCardRoundsDoNotBreakStreaks() {
        // 5 talált kör, köztük 1-es bukással: a díjazás megmarad.
        var s = Streak()
        var total = 0
        val seq = listOf(Triple(2, 1, 1), Triple(3, 1, 1), Triple(1, 1, 0), Triple(4, 1, 1), Triple(5, 1, 1), Triple(6, 1, 1))
        val bonuses = seq.map { (cards, bid, tricks) ->
            val st = Scoring.step(total, s, cards, bid, tricks)
            total = st.cell.total
            s = st.streak
            st.cell.bonus
        }
        assertEquals(listOf(0, 0, 0, 0, 0, 5), bonuses)
        assertEquals(Streak(), s)
    }

    @Test
    fun upBonusWaitsForFiveTricks() {
        var s = Streak()
        var total = 0
        val bonuses = (1..7).map { i ->
            val tricks = if (i == 7) 5 else 0
            val st = Scoring.step(total, s, 7, tricks, tricks)
            total = st.cell.total
            s = st.streak
            st.cell.bonus
        }
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 5), bonuses)
        assertEquals(6 * 5 + 10 + 5, total)
    }

    @Test
    fun fiveFailuresGiveMinusFiveAndReset() {
        var s = Streak()
        var total = 0
        val bonuses = (1..10).map {
            val st = Scoring.step(total, s, 4, 0, 1)
            total = st.cell.total
            s = st.streak
            st.cell.bonus
        }
        assertEquals(listOf(0, 0, 0, 0, -5, 0, 0, 0, 0, -5), bonuses)
        assertEquals(-20, total)
    }

    @Test
    fun fullGameFinishes() {
        var t = 0L
        var g = GameEngine.newGame(names, t)
        while (g.status != GameStatus.FINISHED) {
            val cards = GameEngine.cards(g)
            // Mindenki a lehető legnagyobbat tippeli, a kezdő viszi az összes ütést.
            repeat(names.size) { g = GameEngine.placeBid(g, GameEngine.allowedBidsForNext(g).last(), ++t) }
            g = GameEngine.toResults(g, ++t)
            val first = Rules.starter(g).id
            for (p in g.players) {
                val bid = g.draft!!.bids.getValue(p.id)
                val tricks = if (p.id == first) cards else 0
                if (bid != tricks) {
                    g = GameEngine.setFailed(g, p.id, true, ++t)
                    g = GameEngine.setDeviation(g, p.id, tricks - bid, ++t)
                }
            }
            assertTrue(GameEngine.checkResults(g).message, GameEngine.checkResults(g).ok)
            g = GameEngine.commitRound(g, ++t)
        }
        assertEquals(24, g.rounds.size)
        assertEquals(Rules.schedule(4), g.rounds.map { it.cards })
        assertNull(g.draft)
        assertTrue(g.sessions.all { it.end != null })
        assertEquals(1.0, StatsCalculator.progress(g, t).fraction, 0.0)
        // Befejezett játékba nem lehet tovább tippelni.
        assertEquals(g, GameEngine.placeBid(g, 0, t + 1))
    }

    @Test
    fun zeroDeclarationBeatsHigherScore() {
        val g0 = GameEngine.newGame(names, 0)
        val (jani, laci, bela, bandi) = g0.players.map { it.id }
        // Laci ebben a körben nem szerepel, így 0-n áll; Jani 6 ponttal vezet.
        val r0 = Round(0, 1, bandi, mapOf(jani to 1, bela to 0, bandi to 0), mapOf(jani to 1, bela to 0, bandi to 0), 0, null, 1)
        val finished = g0.copy(rounds = listOf(r0), status = GameStatus.FINISHED)
        assertEquals(listOf("Jani"), Scoring.standings(finished).winners.map { it.name })

        val declared = finished.copy(zeroDeclarations = mapOf(laci to 0))
        val st = Scoring.standings(declared)
        assertEquals(0, st.total(laci))
        assertEquals(listOf("Laci"), st.winners.map { it.name })
        assertEquals("Laci", st.ranking.first().name)

        // Ha a 0-ra menő nem 0-n végez, a legtöbb pont nyer.
        val r1 = Round(1, 1, jani, mapOf(laci to 1, jani to 0, bela to 1, bandi to 0), mapOf(laci to 0, jani to 0, bela to 0, bandi to 1), 1, null, 2)
        val failed = declared.copy(rounds = listOf(r0, r1))
        val st2 = Scoring.standings(failed)
        assertEquals(-1, st2.total(laci))
        assertEquals(listOf(11, -1, 4, 4), failed.players.map { st2.total(it.id) })
        assertEquals(listOf("Jani"), st2.winners.map { it.name })
    }

    @Test
    fun reopenLastRoundRestoresResults() {
        val g = playPaper(3)
        val reopened = GameEngine.reopenLastRound(g, 999_999)
        assertEquals(2, reopened.rounds.size)
        assertEquals(Phase.RESULTS, reopened.draft!!.phase)
        assertTrue(GameEngine.checkResults(reopened).ok)
        assertEquals(g.rounds.last().tricks, GameEngine.commitRound(reopened, 1_000_000).rounds.last().tricks)
    }

    @Test
    fun pauseIsExcludedFromRoundTime() {
        var g = GameEngine.newGame(names, 0)
        g = GameEngine.pause(g, 10_000)
        assertEquals(GameStatus.PAUSED, g.status)
        g = GameEngine.resume(g, 70_000)
        assertEquals(60_000, g.draft!!.pausedMs)
        repeat(4) { g = GameEngine.placeBid(g, 0, 80_000) }
        g = GameEngine.toResults(g, 80_000)
        g = GameEngine.setFailed(g, g.players[0].id, true, 80_000)
        g = GameEngine.commitRound(g, 100_000)
        assertEquals(40_000, g.rounds[0].durationMs)
        assertEquals(2, g.sessions.size)
    }

    @Test
    fun progressEstimatesRemainingTimeByCards() {
        val g = playPaper(4) // 4 db 1-es kör, mindegyik 60 s + néhány ms
        val pr = StatsCalculator.progress(g, g.updatedAt)
        assertEquals(4, pr.done)
        assertEquals(24, pr.total)
        val totalCards = Rules.schedule(4).sum()
        val expectedMs = (totalCards - 4) * 60_000L
        assertTrue("eta ${pr.etaMs} ~ $expectedMs", kotlin.math.abs(pr.etaMs!! - expectedMs) < expectedMs / 50)
        assertNull(StatsCalculator.progress(GameEngine.newGame(names, 0), 0).etaMs)
    }

    @Test
    fun jsonRoundTripAndBundles() {
        val g = playPaper(5)
        val single = JsonCodec.decodeAny(JsonCodec.encodeGame(g))
        assertEquals(listOf(g), single)
        val g2 = GameEngine.newGame(listOf("A", "B", "C", "D", "E"), 5)
        val bundle = JsonCodec.decodeAny(JsonCodec.encodeBundle(listOf(g, g2), 7))
        assertEquals(listOf(g, g2), bundle)
        assertTrue(HtmlReport.render(g, 0).contains("Pontozólap"))
    }

    @Test
    fun overallStatsCountWins() {
        var g = playPaper()
        g = g.copy(status = GameStatus.FINISHED)
        val stats = StatsCalculator.overall(listOf(g, GameEngine.newGame(names, 0)))
        val laci = stats.players.first { it.name == "Laci" }
        assertEquals(2, laci.games)
        assertEquals(1, laci.finished)
        assertEquals(1, laci.wins)
        assertEquals(61, laci.bestScore)
        assertEquals(10, laci.made)
        assertEquals(12, laci.rounds)
        assertEquals(12, stats.rounds)
    }
}
