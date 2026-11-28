package hu.rmz.whistscore.model

/** Megosztható, önálló HTML eredménylap (a papíros pontozólap mintájára). */
object HtmlReport {
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    fun render(game: Game, now: Long): String {
        val st = Scoring.standings(game)
        val players = game.players
        val gs = StatsCalculator.forGame(game)
        val pr = StatsCalculator.progress(game, now)
        val winners = if (st.finished) st.winners.map { it.id }.toSet() else emptySet()
        val sb = StringBuilder()
        sb.append(
            """<!doctype html><html lang="hu"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Whist – ${esc(players.joinToString(", ") { it.name })}</title>
<style>
:root{--bg:#f4f5f8;--card:#fff;--ink:#1b2130;--muted:#5f6878;--line:#d8dce6;--accent:#23407a;--neg:#b3261e;--pos:#1f6f4a;--gold:#9a6a00}
@media (prefers-color-scheme:dark){:root{--bg:#10131a;--card:#1a1f2a;--ink:#e5e8ef;--muted:#9aa3b5;--line:#2c3342;--accent:#a9c2ff;--neg:#ff8a80;--pos:#7fd3a6;--gold:#f0c048}}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--ink);font:15px/1.45 system-ui,-apple-system,Segoe UI,Roboto,sans-serif}
main{max-width:900px;margin:0 auto;padding:20px 16px 40px}
h1{font-size:22px;margin:0 0 4px}h2{font-size:15px;margin:28px 0 10px;color:var(--accent);text-transform:uppercase;letter-spacing:.06em}
.meta{color:var(--muted);font-size:13px}
.card{background:var(--card);border:1px solid var(--line);border-radius:12px;padding:12px 14px;margin:8px 0}
table{width:100%;border-collapse:collapse;font-variant-numeric:tabular-nums}
th,td{padding:6px 7px;border-bottom:1px solid var(--line);text-align:right;white-space:nowrap}
th:first-child,td:first-child{text-align:left}th{color:var(--muted);font-weight:600;font-size:12px}
td.bid{color:var(--muted);border-left:1px solid var(--line)}td.fail{color:var(--neg);text-decoration:line-through}
.neg{color:var(--neg)}.pos{color:var(--pos)}.big{font-size:20px;font-weight:700}
.bonus{font-size:11px;font-weight:700;margin-left:3px}.up{color:var(--gold)}.down{color:var(--neg)}
tr.reset td{border-bottom:2px solid var(--ink)}
.rank{display:flex;justify-content:space-between;align-items:baseline}
.small{font-size:12px;color:var(--muted)}.win{color:var(--gold);font-weight:700}
.wrap{overflow-x:auto}
</style></head><body><main>
""",
        )
        sb.append("<h1>Whist pontozás</h1>")
        sb.append("<div class=\"meta\">${esc(players.joinToString(", ") { it.name })} · ${players.size} játékos · legkisebb lap: ${Rules.lowestCard(players.size)}<br>")
        sb.append("Kezdés: ${Format.dateTime(game.createdAt)} · Állapot: ${Format.statusText(game.status)}")
        game.finishedAt?.let { sb.append(" · Vége: ${Format.dateTime(it)}") }
        sb.append("<br>Körök: ${pr.done}/${pr.total} (${Format.percent(pr.fraction)}) · Játékidő: ${Format.duration(gs.playMs)} · Átlagos kör: ${Format.duration(gs.avgRoundMs)}</div>")

        sb.append("<h2>${if (st.finished) "Végeredmény" else "Állás"}</h2>")
        st.ranking.forEachIndexed { i, p ->
            val t = st.total(p.id)
            val zero = if (p.id in game.zeroDeclarations) " <span class=small>(0-ra megy)</span>" else ""
            val win = if (p.id in winners) " <span class=win>★ győztes</span>" else ""
            sb.append("<div class=\"card rank\"><span>${i + 1}. ${esc(p.name)}$zero$win</span><span class=\"big ${cls(t)}\">$t</span></div>")
        }

        sb.append("<h2>Pontozólap</h2><div class=\"card wrap\"><table><tr><th>Lap</th>")
        players.forEach { sb.append("<th colspan=2>${esc(it.name)}</th>") }
        sb.append("</tr><tr><th></th>")
        players.forEach { _ -> sb.append("<th>tipp</th><th>pont</th>") }
        sb.append("</tr>")
        game.rounds.forEachIndexed { i, r ->
            val cells = st.cells[i]
            sb.append("<tr><td>${r.cards}${if (!Rules.hasTrump(r.cards)) " <span class=small>(nt)</span>" else ""}</td>")
            for (p in players) {
                val c = cells[p.id]
                if (c == null) { sb.append("<td class=bid></td><td></td>"); continue }
                val bidCell = if (c.made) "${c.bid}" else "${c.bid}<span class=small> (${Format.signed(c.deviation)})</span>"
                sb.append("<td class=\"bid${if (c.made) "" else " fail"}\">$bidCell</td>")
                val bonus = when {
                    c.bonus > 0 -> "<span class=\"bonus up\">+5</span>"
                    c.bonus < 0 -> "<span class=\"bonus down\">−5</span>"
                    else -> ""
                }
                sb.append("<td class=\"${cls(c.total)}\">${c.total}$bonus</td>")
            }
            sb.append("</tr>")
        }
        sb.append("</table></div>")

        sb.append("<h2>Összesítés</h2><div class=\"card wrap\"><table><tr><th>Játékos</th><th>Talált</th><th>Bukott</th><th>Ütések</th><th>Díjazás +</th><th>Díjazás −</th><th>Pont</th></tr>")
        for (p in players) {
            val s = st.summaries.getValue(p.id)
            sb.append("<tr><td>${esc(p.name)}</td><td>${s.made}</td><td>${s.failed}</td><td>${s.tricks}</td><td>${s.bonusUp}</td><td>${s.bonusDown}</td><td class=\"${cls(s.total)}\"><b>${s.total}</b></td></tr>")
        }
        sb.append("</table></div>")

        sb.append("<h2>Körök ideje</h2><div class=\"card wrap\"><table><tr><th>#</th><th>Lap</th><th>Osztó</th><th>Tippek összege</th><th>Kezdés</th><th>Időtartam</th></tr>")
        for (r in game.rounds) {
            val sum = r.bids.values.sum()
            sb.append("<tr><td>${r.index + 1}</td><td>${r.cards}</td><td>${esc(game.name(r.dealerId))}</td><td>$sum (${Format.signed(sum - r.cards)})</td><td>${Format.time(r.startedAt)}</td><td>${Format.duration(r.durationMs)}</td></tr>")
        }
        sb.append("</table></div>")
        sb.append("<p class=\"small\">Talált tipp: 5 + ütések száma. Bukás: −1 eltérésenként. Díjazás (1-es körök nélkül): 5 egymás utáni talált kör, legalább 5 ütéssel +5; 5 egymás utáni bukás −5. Készült: ${Format.dateTime(now)} · Whist pontozó</p>")
        sb.append("</main></body></html>")
        return sb.toString()
    }

    private fun cls(v: Int) = if (v < 0) "neg" else if (v > 0) "pos" else ""
}
