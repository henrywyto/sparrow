package com.mahjongscores.core

/** Running win or loss. Each line starts at the opening score, then has one value after every hand (or game). */
data class Track(
    val names: List<String>,
    /** Fixed colour slot for each line, so a player keeps their colour when others are filtered out. */
    val slots: List<Int>,
    val lines: List<List<Long>>,
    val labels: List<String>,
)

/** One game, in cents (HK, TW) or points won and lost (Riichi, MCR). */
fun trackGame(g: Game, label: (Int) -> String): Track {
    val base = if (g.rules.set == RuleSet.RIICHI) g.rules.start.toLong() else 0L
    val steps = replay(g).steps
    val first = (g.opening ?: Opening.fresh(g.rules)).scores
    val lines = (0..3).map { p -> steps.runningFold(first[p] - base) { sum, s -> sum + s.deltas[p] } }
    return Track(g.players, listOf(0, 1, 2, 3), lines, (0..steps.size).map(label))
}

const val MAX_LINES = 6

/** Money won and lost across games in one currency, oldest first. Players who sat a game out stay level. */
fun trackGames(all: List<Game>, shown: List<Game>, currency: String, label: (Game?) -> String): Track? {
    fun played(g: Game) = g.rules.currency == currency && (g.hands.isNotEmpty() || g.opening != null)
    val top = all.filter(::played).flatMap { it.players }.groupingBy { it }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(MAX_LINES).map { it.key }
    val games = shown.filter(::played).sortedWith(compareBy<Game> { it.sortDay }.thenBy { it.id })
    if (games.size < 2) return null
    val nets = games.map { g -> g.players.zip(payouts(g.rules, replay(g))).toMap() }
    val here = top.indices.filter { i -> nets.any { top[i] in it } }
    if (here.isEmpty()) return null
    return Track(
        here.map { top[it] }, here,
        here.map { i -> nets.runningFold(0L) { sum, n -> sum + (n[top[i]] ?: 0L) } },
        listOf(label(null)) + games.map { label(it) },
    )
}

/** Round axis values around the data, always including zero. */
fun ticks(lo: Long, hi: Long): List<Long> {
    val a = minOf(lo, 0L); val b = maxOf(hi, 0L)
    if (a == b) return listOf(-100, 0, 100)
    val rough = maxOf((b - a) / 4.0, 1.0)
    val ten = Math.pow(10.0, Math.floor(Math.log10(rough)))
    val step = maxOf(1L, (listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * ten >= rough - 1e-9 } * ten).toLong())
    return (Math.floorDiv(a, step)..Math.floorDiv(b + step - 1, step)).map { it * step }
}
