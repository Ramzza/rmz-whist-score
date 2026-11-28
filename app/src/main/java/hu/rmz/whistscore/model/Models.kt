package hu.rmz.whistscore.model

import kotlinx.serialization.Serializable

@Serializable
data class Player(val id: String, val name: String)

/** Egy lejátszott (rögzített) kör. */
@Serializable
data class Round(
    /** A kör sorszáma a menetrendben (0-tól). */
    val index: Int,
    /** Hány lapot osztottak egy játékosnak. */
    val cards: Int,
    val dealerId: String,
    /** Tippek játékosonként. */
    val bids: Map<String, Int>,
    /** Ténylegesen elvitt ütések játékosonként. */
    val tricks: Map<String, Int>,
    val startedAt: Long,
    /** Mikor lett meg az utolsó tipp (a licit vége). */
    val bidsDoneAt: Long? = null,
    val endedAt: Long,
    /** A kör közbeni szünetek összege. */
    val pausedMs: Long = 0,
) {
    val durationMs: Long get() = (endedAt - startedAt - pausedMs).coerceAtLeast(0)
    fun made(playerId: String): Boolean = bids[playerId] == tricks[playerId]
}

@Serializable
enum class Phase { BIDDING, PLAYING, RESULTS }

/** A folyamatban levő kör beírásának állapota (mentődik, így újraindítás után is folytatható). */
@Serializable
data class RoundDraft(
    val phase: Phase = Phase.BIDDING,
    val bids: Map<String, Int> = emptyMap(),
    /** Eredmény beírásakor: a bukott játékosok eltérése a tipptől (pl. -1 = eggyel kevesebbet vitt). */
    val deviations: Map<String, Int> = emptyMap(),
    /** Bukottnak jelölt, de még eltérés nélküli játékosok. */
    val failedPending: Set<String> = emptySet(),
    val startedAt: Long,
    val bidsDoneAt: Long? = null,
    val pausedMs: Long = 0,
    val pausedAt: Long? = null,
)

@Serializable
data class PlaySession(val start: Long, val end: Long? = null)

@Serializable
enum class GameStatus { ACTIVE, PAUSED, FINISHED }

@Serializable
data class Game(
    val id: String,
    val title: String = "",
    /** Ülésrend: az első kezd, az utolsó oszt az első körben. */
    val players: List<Player>,
    val rounds: List<Round> = emptyList(),
    val draft: RoundDraft? = null,
    /** 0-ra menés bejelentése: játékos -> hány lejátszott kör után jelentette be. */
    val zeroDeclarations: Map<String, Int> = emptyMap(),
    val status: GameStatus = GameStatus.ACTIVE,
    val createdAt: Long,
    val updatedAt: Long,
    val finishedAt: Long? = null,
    val sessions: List<PlaySession> = emptyList(),
    val imported: Boolean = false,
    val importedAt: Long? = null,
) {
    fun player(id: String?): Player? = players.firstOrNull { it.id == id }
    fun name(id: String?): String = player(id)?.name ?: "?"

    val schedule: List<Int> get() = Rules.schedule(players.size)
    val totalRounds: Int get() = schedule.size
    /** A következő (vagy folyamatban levő) kör indexe. */
    val currentIndex: Int get() = rounds.size

    /** Összes játékidő a munkamenetek alapján. */
    val playTimeMs: Long
        get() = sessions.sumOf { ((it.end ?: updatedAt) - it.start).coerceAtLeast(0) }
}

/** Export/import csomag (egy vagy több játék). */
@Serializable
data class ExportBundle(
    val format: String = FORMAT,
    val version: Int = 1,
    val exportedAt: Long,
    val games: List<Game>,
) {
    companion object {
        const val FORMAT = "whist-score"
    }
}
