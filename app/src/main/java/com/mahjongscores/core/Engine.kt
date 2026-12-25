package com.mahjongscores.core

import kotlin.math.abs
import kotlin.math.min

enum class Problem { BELOW_MINIMUM, NO_YAKU, EMPTY }

/** The worked-out worth of a winning hand, before Taiwanese dealer tai. */
data class Value(val n: Int, val fu: Int = 0, val yakuman: Int = 0, val problem: Problem? = null)

fun evaluate(r: Rules, w: Win, selfDraw: Boolean): Value {
    val picks = w.picks.mapNotNull { (id, c) ->
        pattern(r.set, id)?.takeIf { it.usable(selfDraw, w.open && r.set == RuleSet.RIICHI) }?.let { it to c }
    }
    val sum = picks.sumOf { (p, c) -> p.value * c }
    return when (r.set) {
        RuleSet.HK -> {
            val n = (if (w.byPattern) sum + w.extra else w.total) + if (selfDraw) 1 else 0
            Value(min(n, r.limitFaan), problem = Problem.BELOW_MINIMUM.takeIf { n < r.minFaan })
        }
        RuleSet.TW -> Value((if (w.byPattern) sum + w.extra else w.total) + if (selfDraw) 1 else 0)
        RuleSet.MCR -> {
            if (!w.byPattern) return Value(w.total, problem = Problem.BELOW_MINIMUM.takeIf { w.total < 8 })
            val drawIncluded = listOf("不求人", "妙手回春", "槓上開花").any { it in w.picks }
            val n = sum + if (selfDraw && !drawIncluded) 1 else 0
            Value(n + w.extra, problem = Problem.BELOW_MINIMUM.takeIf { n < 8 })
        }
        RuleSet.RIICHI -> {
            if (!w.byPattern) return if (w.yakuman > 0) Value(13 * w.yakuman, yakuman = w.yakuman)
            else Value(w.total, w.fu, problem = Problem.EMPTY.takeIf { w.total < 1 })
            val yakuman = picks.count { it.first.yakuman }
            if (yakuman > 0) return Value(13 * yakuman, yakuman = yakuman)
            var yaku = picks.sumOf { (p, c) -> (if (w.open) p.open else p.value) * c }
            if (selfDraw && !w.open) yaku++
            val fu = when {
                w.picks.containsKey("七對子") && !w.open -> 25
                w.picks.containsKey("平和") && !w.open -> if (selfDraw) 20 else 30
                else -> w.fu
            }
            Value(yaku + w.extra, fu, problem = Problem.NO_YAKU.takeIf { yaku == 0 })
        }
    }
}

fun riichiBase(v: Value): Int = when {
    v.yakuman > 0 -> 8000 * v.yakuman
    v.n >= 13 -> 8000
    v.n >= 11 -> 6000
    v.n >= 8 -> 4000
    v.n >= 6 -> 3000
    v.n >= 5 -> 2000
    else -> min(2000, v.fu shl (2 + v.n))
}

private fun up100(n: Int) = (n + 99) / 100 * 100L

/** One loser's share of a Hong Kong self-draw. */
fun hkSelfDrawShare(r: Rules, faan: Int): Long {
    val amount = r.table[faan]
    return if (r.splitThree) (2 * amount + 3 * r.roundTo) / (6 * r.roundTo) * r.roundTo
    else (amount + r.roundTo) / (2 * r.roundTo) * r.roundTo
}

data class Step(
    val wind: Int,
    val dealer: Int,
    val streak: Int,
    /** Change for each player: cents (HK, TW) or points (Riichi, MCR). */
    val deltas: List<Long>,
    val values: List<Value>,
)

data class State(
    val steps: List<Step>,
    val scores: List<Long>,
    /** How many times the deal has passed. */
    val turn: Int,
    /** 連莊 count, or honba in Riichi. */
    val streak: Int,
    /** Riichi points waiting on the table. */
    val pot: Int,
) {
    val dealer get() = turn % 4
    val wind get() = turn / 4 % 4
}

/** Everything is worked out again from the list of hands, so any past hand can be edited or removed. */
fun replay(game: Game): State {
    val open = game.opening ?: Opening.fresh(game.rules)
    val scores = open.scores.toLongArray()
    var turn = open.turn
    var streak = open.streak
    var pot = open.pot
    val steps = game.hands.map { h ->
        val r = h.rules ?: game.rules
        val dealer = turn % 4
        val d = LongArray(4)
        fun pay(from: Int, to: Int, amount: Long) { d[from] -= amount; d[to] += amount }
        val selfDraw = h.discarder == null
        val values = h.wins.map { evaluate(r, it, selfDraw) }
        val step = Triple(turn / 4 % 4, dealer, streak)

        when (h.type) {
            HandType.PENALTY -> for (p in 0..3) if (p != h.offender) pay(h.offender, p, h.penaltyEach)

            HandType.DRAW -> {
                if (r.set == RuleSet.RIICHI) {
                    h.riichi.forEach { d[it] -= 1000L; pot += 1000 }
                    val t = h.tenpai
                    if (!h.abortive && t.size in 1..3) for (p in 0..3)
                        d[p] += if (p in t) 3000L / t.size else -3000L / (4 - t.size)
                }
                val stays = when (r.set) {
                    RuleSet.RIICHI -> h.abortive || dealer in h.tenpai
                    RuleSet.MCR -> false
                    else -> r.stayOnDraw
                }
                if (r.set == RuleSet.RIICHI || stays) streak++ else streak = 0
                if (!stays) turn++
            }

            HandType.WIN -> {
                // The liable player covers every loser's share of a self-draw.
                fun payer(p: Int, winner: Int) = if (selfDraw && h.liable != null && h.liable != winner) h.liable else p
                if (r.set == RuleSet.RIICHI) h.riichi.forEach { d[it] -= 1000L; pot += 1000 }
                // On a shared discard, sticks and honba go to the first winner after the discarder.
                val first = h.wins.minByOrNull { (it.player - (h.discarder ?: it.player) + 4) % 4 }

                h.wins.forEachIndexed { i, w ->
                    val v = values[i]
                    val me = w.player
                    val losers = (0..3).filter { it != me }
                    when (r.set) {
                        RuleSet.HK ->
                            if (selfDraw) losers.forEach { pay(payer(it, me), me, hkSelfDrawShare(r, v.n)) }
                            else pay(h.discarder, me, r.table[v.n])
                        RuleSet.TW -> {
                            fun owed(p: Int): Long {
                                val deal = if (r.dealerTai && (p == dealer || me == dealer)) 1 + 2 * streak else 0
                                return r.twBase + r.twTai * (v.n + deal)
                            }
                            if (selfDraw) losers.forEach { pay(payer(it, me), me, owed(it)) }
                            else pay(h.discarder, me, owed(h.discarder))
                        }
                        RuleSet.MCR -> losers.forEach {
                            pay(it, me, if (selfDraw || it == h.discarder) 8L + v.n else 8L)
                        }
                        RuleSet.RIICHI -> {
                            val b = riichiBase(v)
                            val honba = if (w === first) streak else 0
                            if (selfDraw) losers.forEach {
                                pay(it, me, up100(if (me == dealer || it == dealer) b * 2 else b) + 100L * honba)
                            } else pay(h.discarder, me, up100(b * if (me == dealer) 6 else 4) + 300L * honba)
                        }
                    }
                }
                if (first != null) { d[first.player] += pot.toLong(); pot = 0 }
                if (r.set != RuleSet.MCR && h.wins.any { it.player == dealer }) streak++
                else { streak = 0; turn++ }
            }
        }
        for (p in 0..3) scores[p] += d[p]
        Step(step.first, step.second, step.third, d.toList(), values)
    }
    return State(steps, scores.toList(), turn, streak, pot)
}

/** Players from first to last; earlier starting seat wins ties. */
fun ranking(scores: List<Long>): List<Int> = (0..3).sortedByDescending { scores[it] }

/** Each player's result in cents. Always adds up to zero. */
fun payouts(r: Rules, s: State): List<Long> = when (r.set) {
    RuleSet.HK, RuleSet.TW -> s.scores
    RuleSet.MCR -> s.scores.map { it * r.rate }
    RuleSet.RIICHI -> {
        if (s.scores.all { it == r.start.toLong() }) List(4) { 0L } else {
            val order = ranking(s.scores)
            val uma = listOf(r.umaHigh, r.umaLow, -r.umaLow, -r.umaHigh)
            val out = LongArray(4)
            // First place takes the remainder: the bonus for the return points and any sticks left over.
            for (i in 1..3) out[order[i]] = (s.scores[order[i]] - r.ret) * r.rate / 1000 + uma[i] * r.rate
            out[order[0]] = -out.sum()
            out.toList()
        }
    }
}

data class Transfer(val from: Int, val to: Int, val amount: Long)

/** Fewest transfers for four players: settle exact matches first, then largest against largest. */
fun settle(net: List<Long>): List<Transfer> {
    val left = net.toLongArray()
    val out = mutableListOf<Transfer>()
    fun move(from: Int, to: Int) {
        val a = min(-left[from], left[to])
        left[from] += a; left[to] -= a
        out += Transfer(from, to, a)
    }
    for (a in left.indices) for (b in left.indices)
        if (left[a] < 0 && left[a] == -left[b]) move(a, b)
    while (left.any { it != 0L }) {
        val from = left.indices.minBy { left[it] }
        val to = left.indices.maxBy { left[it] }
        if (left[from] >= 0 || left[to] <= 0) break
        move(from, to)
    }
    return out.sortedByDescending { abs(it.amount) }
}

data class PlayerStats(
    val name: String, val games: Int, /** By currency; never added together. */ val net: Map<String, Long>, val hands: Int,
    val wins: Int, val selfDraws: Int, val dealIns: Int, val best: Map<RuleSet, Int>,
)

fun stats(games: List<Game>): List<PlayerStats> {
    val out = linkedMapOf<String, PlayerStats>()
    games.filter { it.hands.isNotEmpty() || it.opening != null }.forEach { g ->
        val s = replay(g)
        val net = payouts(g.rules, s)
        g.players.forEachIndexed { p, name ->
            val o = out[name] ?: PlayerStats(name, 0, emptyMap(), 0, 0, 0, 0, emptyMap())
            val played = g.hands.filter { it.type != HandType.PENALTY }
            val won = g.hands.filter { h -> h.wins.any { it.player == p } }
            val top = g.hands.flatMapIndexed { i, h ->
                h.wins.mapIndexedNotNull { j, w -> s.steps[i].values[j].n.takeIf { w.player == p } }
            }.maxOrNull()
            out[name] = o.copy(
                games = o.games + 1, net = o.net + (g.rules.currency to (o.net[g.rules.currency] ?: 0) + net[p]), hands = o.hands + played.size,
                wins = o.wins + won.size, selfDraws = o.selfDraws + won.count { it.discarder == null },
                dealIns = o.dealIns + g.hands.count { it.type == HandType.WIN && it.discarder == p },
                best = if (top == null) o.best
                else o.best + (g.rules.set to maxOf(top, o.best[g.rules.set] ?: 0)),
            )
        }
    }
    val main = games.firstOrNull()?.rules?.currency
    return out.values.sortedByDescending { it.net[main] ?: Long.MIN_VALUE }
}
