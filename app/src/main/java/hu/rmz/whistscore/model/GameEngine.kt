package hu.rmz.whistscore.model

import java.util.UUID

/** Eredmény beírásának ellenőrzése. */
data class ResultCheck(
    val cards: Int,
    /** Az elvitt ütések összege (függőben levő bukóknál a tippel számolva). */
    val tricksSum: Int,
    val pending: List<String>,
    val invalid: List<String>,
) {
    val missing: Int get() = cards - tricksSum
    val ok: Boolean get() = pending.isEmpty() && invalid.isEmpty() && missing == 0
    val message: String
        get() = when {
            invalid.isNotEmpty() -> "Érvénytelen ütésszám."
            pending.isNotEmpty() -> "Add meg a bukók eltérését."
            missing > 0 -> "Az ütések összege $tricksSum / $cards: még $missing ütés hiányzik. Jelöld be, ki bukott."
            missing < 0 -> "Az ütések összege $tricksSum / $cards: ${-missing} ütéssel túl sok. Javítsd az eltéréseket."
            else -> "Rendben: az ütések összege $cards."
        }
}

/** A játék állapotátmenetei (tiszta függvények). */
object GameEngine {
    fun newId(): String = UUID.randomUUID().toString()

    fun newGame(names: List<String>, now: Long): Game {
        require(names.size in Rules.PLAYER_COUNTS) { "4–6 játékos szükséges" }
        val players = names.map { Player(newId(), it.trim()) }
        return Game(
            id = newId(),
            title = players.joinToString(", ") { it.name },
            players = players,
            draft = RoundDraft(startedAt = now),
            createdAt = now,
            updatedAt = now,
            sessions = listOf(PlaySession(now)),
        )
    }

    fun cards(game: Game, index: Int = game.currentIndex): Int = game.schedule.getOrElse(index) { 0 }

    private fun draftOf(game: Game, now: Long): RoundDraft = game.draft ?: RoundDraft(startedAt = now)

    private fun withDraft(game: Game, draft: RoundDraft, now: Long) = game.copy(draft = draft, updatedAt = now)

    /** A következő tippelő, vagy null, ha mindenki tippelt. */
    fun nextBidder(game: Game): Player? {
        val bids = game.draft?.bids.orEmpty()
        return Rules.biddingOrder(game).firstOrNull { it.id !in bids }
    }

    /** A soron következő tippelő által választható értékek. */
    fun allowedBidsForNext(game: Game): List<Int> {
        nextBidder(game) ?: return emptyList()
        val bids = game.draft?.bids.orEmpty()
        val isLast = bids.size == game.players.size - 1
        return Rules.allowedBids(cards(game), bids.values.sum(), isLast)
    }

    fun placeBid(game: Game, bid: Int, now: Long): Game {
        if (game.status == GameStatus.FINISHED) return game
        val d = draftOf(game, now)
        if (d.phase != Phase.BIDDING) return game
        val p = nextBidder(game) ?: return game
        if (bid !in allowedBidsForNext(game)) return game
        val bids = d.bids + (p.id to bid)
        val done = bids.size == game.players.size
        return withDraft(
            game,
            d.copy(bids = bids, phase = if (done) Phase.PLAYING else Phase.BIDDING, bidsDoneAt = if (done) now else null),
            now,
        )
    }

    /** Tippelés újrakezdése az adott játékostól (az ő és az utána következők tippje törlődik). */
    fun rebidFrom(game: Game, playerId: String, now: Long): Game {
        val d = game.draft ?: return game
        if (d.phase == Phase.RESULTS) return game
        val order = Rules.biddingOrder(game).map { it.id }
        val idx = order.indexOf(playerId)
        if (idx < 0) return game
        val keep = order.take(idx).toSet()
        return withDraft(
            game,
            d.copy(bids = d.bids.filterKeys { it in keep }, phase = Phase.BIDDING, bidsDoneAt = null),
            now,
        )
    }

    fun toResults(game: Game, now: Long): Game {
        val d = game.draft ?: return game
        if (d.phase != Phase.PLAYING) return game
        return withDraft(game, d.copy(phase = Phase.RESULTS), now)
    }

    fun backToPlaying(game: Game, now: Long): Game {
        val d = game.draft ?: return game
        if (d.phase != Phase.RESULTS) return game
        return withDraft(game, d.copy(phase = Phase.PLAYING, deviations = emptyMap(), failedPending = emptySet()), now)
    }

    /** A bukott játékos választható eltérései (tényleges ütés 0..lapszám, de nem a tipp). */
    fun deviationOptions(cards: Int, bid: Int): List<Int> = (-bid..(cards - bid)).filter { it != 0 }

    fun checkResults(game: Game): ResultCheck {
        val d = game.draft
        val cards = cards(game)
        if (d == null) return ResultCheck(cards, 0, emptyList(), emptyList())
        var sum = 0
        val invalid = mutableListOf<String>()
        for (p in game.players) {
            val bid = d.bids[p.id] ?: 0
            val t = bid + (d.deviations[p.id] ?: 0)
            if (t !in 0..cards) invalid += p.id
            sum += t
        }
        return ResultCheck(cards, sum, d.failedPending.filter { it !in d.deviations }, invalid)
    }

    /**
     * Játékos bukottnak jelölése. Ha a hiányzó/többlet ütések egyértelműen kiadják az eltérést,
     * azt rögtön be is állítja.
     */
    fun setFailed(game: Game, playerId: String, failed: Boolean, now: Long): Game {
        val d = game.draft ?: return game
        if (d.phase != Phase.RESULTS || playerId !in d.bids) return game
        if (!failed) {
            return withDraft(game, d.copy(deviations = d.deviations - playerId, failedPending = d.failedPending - playerId), now)
        }
        if (playerId in d.deviations || playerId in d.failedPending) return game
        val missing = checkResults(game).missing
        val bid = d.bids.getValue(playerId)
        val opts = deviationOptions(cards(game), bid)
        val othersPending = d.failedPending.any { it !in d.deviations }
        return if (missing != 0 && missing in opts && !othersPending) {
            withDraft(game, d.copy(deviations = d.deviations + (playerId to missing)), now)
        } else {
            withDraft(game, d.copy(failedPending = d.failedPending + playerId), now)
        }
    }

    fun setDeviation(game: Game, playerId: String, deviation: Int, now: Long): Game {
        val d = game.draft ?: return game
        if (d.phase != Phase.RESULTS) return game
        val bid = d.bids[playerId] ?: return game
        if (deviation !in deviationOptions(cards(game), bid)) return game
        return withDraft(
            game,
            d.copy(deviations = d.deviations + (playerId to deviation), failedPending = d.failedPending - playerId),
            now,
        )
    }

    /** A kör rögzítése. Az utolsó kör után a játék befejeződik. */
    fun commitRound(game: Game, now: Long): Game {
        val d = game.draft ?: return game
        if (d.phase != Phase.RESULTS || !checkResults(game).ok) return game
        val index = game.currentIndex
        val round = Round(
            index = index,
            cards = cards(game, index),
            dealerId = Rules.dealer(game, index).id,
            bids = d.bids,
            tricks = d.bids.mapValues { (id, b) -> b + (d.deviations[id] ?: 0) },
            startedAt = d.startedAt,
            bidsDoneAt = d.bidsDoneAt,
            endedAt = now,
            pausedMs = d.pausedMs,
        )
        val rounds = game.rounds + round
        return if (rounds.size >= game.totalRounds) {
            game.copy(
                rounds = rounds,
                draft = null,
                status = GameStatus.FINISHED,
                finishedAt = now,
                updatedAt = now,
                sessions = closeSession(game.sessions, now),
            )
        } else {
            game.copy(rounds = rounds, draft = RoundDraft(startedAt = now), updatedAt = now)
        }
    }

    /** Az utolsó rögzített kör visszanyitása szerkesztésre (az eredmény beírásához). */
    fun reopenLastRound(game: Game, now: Long): Game {
        val last = game.rounds.lastOrNull() ?: return game
        val deviations = last.tricks.mapValues { (id, t) -> t - (last.bids[id] ?: 0) }.filterValues { it != 0 }
        val wasFinished = game.status == GameStatus.FINISHED
        return game.copy(
            rounds = game.rounds.dropLast(1),
            draft = RoundDraft(
                phase = Phase.RESULTS,
                bids = last.bids,
                deviations = deviations,
                startedAt = last.startedAt,
                bidsDoneAt = last.bidsDoneAt,
                pausedMs = last.pausedMs,
            ),
            status = if (wasFinished) GameStatus.ACTIVE else game.status,
            finishedAt = null,
            updatedAt = now,
            sessions = if (wasFinished) game.sessions + PlaySession(now) else game.sessions,
        )
    }

    fun toggleZero(game: Game, playerId: String, now: Long): Game {
        if (game.player(playerId) == null) return game
        val z = game.zeroDeclarations
        return game.copy(
            zeroDeclarations = if (playerId in z) z - playerId else z + (playerId to game.rounds.size),
            updatedAt = now,
        )
    }

    private fun closeSession(sessions: List<PlaySession>, now: Long): List<PlaySession> =
        sessions.map { if (it.end == null) it.copy(end = now) else it }

    /** Szüneteltetés: a munkamenet lezárul, a kör ideje megáll. */
    fun pause(game: Game, now: Long): Game {
        if (game.status == GameStatus.FINISHED) return game
        val d = game.draft?.let { if (it.pausedAt == null) it.copy(pausedAt = now) else it }
        return game.copy(status = GameStatus.PAUSED, draft = d, sessions = closeSession(game.sessions, now), updatedAt = now)
    }

    /** Folytatás: új munkamenet indul, a szünet ideje nem számít bele a kör idejébe. */
    fun resume(game: Game, now: Long): Game {
        if (game.status == GameStatus.FINISHED) return game
        val d = game.draft?.let { dr ->
            val p = dr.pausedAt
            if (p != null) dr.copy(pausedAt = null, pausedMs = dr.pausedMs + (now - p).coerceAtLeast(0)) else dr
        } ?: RoundDraft(startedAt = now)
        val open = game.sessions.any { it.end == null }
        return game.copy(
            status = GameStatus.ACTIVE,
            draft = d,
            sessions = if (open) game.sessions else game.sessions + PlaySession(now),
            updatedAt = now,
        )
    }
}
