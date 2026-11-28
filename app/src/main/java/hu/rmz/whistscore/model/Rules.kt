package hu.rmz.whistscore.model

/** A játék szabályai: menetrend, osztó/kezdő, tipp-korlátok. */
object Rules {
    val PLAYER_COUNTS = 4..6
    const val MAX_CARDS = 8
    const val NO_TRUMP_CARDS = 8

    /** Pontozás. */
    const val MADE_BASE = 5
    const val STREAK_LENGTH = 5
    const val STREAK_MIN_TRICKS = 5
    const val BONUS_UP = 5
    const val BONUS_DOWN = -5

    /** A pakli legkisebb lapja a játékosszám alapján. */
    fun lowestCard(players: Int): String = when (players) {
        4 -> "7"
        5 -> "5"
        6 -> "3"
        else -> "?"
    }

    val cardOrder = listOf("3", "4", "5", "6", "7", "8", "9", "10", "alsó (J)", "felső (Q)", "király (K)", "ász (A)")

    /** A játékban használt lapok növekvő sorrendben. */
    fun deck(players: Int): List<String> {
        val i = cardOrder.indexOf(lowestCard(players))
        return if (i < 0) cardOrder else cardOrder.drop(i)
    }

    /** Körönként egy játékosnak kiosztott lapok száma: n×1, 2..7, n×8, 7..2, n×1. */
    fun schedule(players: Int): List<Int> = buildList {
        repeat(players) { add(1) }
        for (c in 2..7) add(c)
        repeat(players) { add(MAX_CARDS) }
        for (c in 7 downTo 2) add(c)
        repeat(players) { add(1) }
    }

    fun hasTrump(cards: Int): Boolean = cards != NO_TRUMP_CARDS

    /** Az 1-es körök nem számítanak a díjazáshoz. */
    fun countsForStreak(cards: Int): Boolean = cards > 1

    /** Az osztó ülésrendbeli indexe az adott körben (az első körben az utolsó játékos oszt). */
    fun dealerIndex(players: Int, roundIndex: Int): Int = (players - 1 + roundIndex) % players

    /** A kezdő (és elsőként tippelő) játékos: az osztó bal oldalán ülő. */
    fun starterIndex(players: Int, roundIndex: Int): Int = (dealerIndex(players, roundIndex) + 1) % players

    fun dealer(game: Game, roundIndex: Int = game.currentIndex): Player =
        game.players[dealerIndex(game.players.size, roundIndex)]

    fun starter(game: Game, roundIndex: Int = game.currentIndex): Player =
        game.players[starterIndex(game.players.size, roundIndex)]

    /** Tippelési sorrend: a kezdővel indul, az osztó tippel utoljára. */
    fun biddingOrder(game: Game, roundIndex: Int = game.currentIndex): List<Player> {
        val n = game.players.size
        val s = starterIndex(n, roundIndex)
        return List(n) { game.players[(s + it) % n] }
    }

    /**
     * A még tippelhető értékek egy játékosnak: 0..cards, kivéve az utolsó tippelőnél azt az értéket,
     * amellyel a tippek összege pont a lapszám lenne.
     */
    fun forbiddenBid(cards: Int, otherBidsSum: Int, isLast: Boolean): Int? =
        if (isLast) (cards - otherBidsSum).takeIf { it in 0..cards } else null

    fun allowedBids(cards: Int, otherBidsSum: Int, isLast: Boolean): List<Int> {
        val forbidden = forbiddenBid(cards, otherBidsSum, isLast)
        return (0..cards).filter { it != forbidden }
    }

    /** Pontszám egy körre (díjazás nélkül). */
    fun basePoints(bid: Int, tricks: Int): Int =
        if (bid == tricks) MADE_BASE + tricks else -kotlin.math.abs(bid - tricks)

    fun licitText(sum: Int, cards: Int): String = when {
        sum > cards -> "Fölé licit: +${sum - cards}"
        sum < cards -> "Alá licit: −${cards - sum}"
        else -> "Pont annyi, ahány lap"
    }
}
