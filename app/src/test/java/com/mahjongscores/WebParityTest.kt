package com.mahjongscores

import com.mahjongscores.core.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * Keeps the web app in step. It writes the hand patterns the web app uses, and a few hundred random games with
 * the results worked out here. `node web/test/parity.mjs` checks that the web app gets the same answers.
 */
class WebParityTest {
    private val r = Random(20261225)
    private fun <T> any(vararg x: T) = x[r.nextInt(x.size)]

    private fun rules(set: RuleSet): Rules {
        val code = currencies.random(r).code
        val d = Rules.default(set, code)
        return when (set) {
            RuleSet.HK -> d.copy(minFaan = r.nextInt(0, 5), limitFaan = any(8, 10, 13), table = hkTable(any(5L, 25L, 50L, 100L), r.nextBoolean()), splitThree = r.nextBoolean(), roundTo = any(1L, 10L, 50L, 100L), stayOnDraw = r.nextBoolean())
            RuleSet.TW -> d.copy(twBase = r.nextLong(1, 90) * 50, twTai = r.nextLong(1, 40) * 25, dealerTai = r.nextBoolean(), stayOnDraw = r.nextBoolean())
            RuleSet.RIICHI -> d.copy(start = any(25000, 30000), ret = 30000, umaHigh = any(0, 10, 20, 30), umaLow = any(0, 5, 10), rate = r.nextLong(1, 100) * 10)
            RuleSet.MCR -> d.copy(rate = r.nextLong(1, 50) * 10)
        }
    }

    private fun win(set: RuleSet, p: Int, selfDraw: Boolean): Win {
        val open = set == RuleSet.RIICHI && r.nextInt(3) == 0
        if (r.nextInt(3) == 0) return Win(p, false, when (set) { RuleSet.HK -> r.nextInt(0, 14); RuleSet.TW -> r.nextInt(0, 30); RuleSet.RIICHI -> r.nextInt(1, 14); RuleSet.MCR -> r.nextInt(8, 100) },
            any(25, 30, 40, 50, 70, 110), if (set == RuleSet.RIICHI && r.nextInt(8) == 0) r.nextInt(1, 3) else 0)
        var picks = emptyMap<String, Int>()
        repeat(r.nextInt(1, 7)) { val x = patternsFor(set).random(r); if (x.usable(selfDraw, open) && !blocked(set, picks, x.id)) picks = toggle(set, picks, x) }
        return Win(p, true, 0, any(20, 30, 40, 60), 0, picks, r.nextInt(0, 4), open)
    }

    private fun hand(set: RuleSet): Hand {
        val sticks = if (set == RuleSet.RIICHI) (0..3).filter { r.nextInt(4) == 0 }.toSet() else emptySet()
        return when (r.nextInt(10)) {
            0 -> Hand(HandType.PENALTY, offender = r.nextInt(4), penaltyEach = r.nextLong(1, 500) * 10, time = 5)
            1, 2 -> Hand(HandType.DRAW, riichi = sticks, tenpai = if (set == RuleSet.RIICHI) (0..3).filter { r.nextBoolean() }.toSet() else emptySet(), abortive = set == RuleSet.RIICHI && r.nextInt(5) == 0)
            else -> {
                val w = r.nextInt(4)
                val from = if (r.nextInt(3) == 0) null else (w + r.nextInt(1, 4)) % 4
                val more = if (from != null && set != RuleSet.MCR && r.nextInt(6) == 0) (0..3).filter { it != w && it != from }.take(r.nextInt(1, 3)) else emptyList()
                Hand(HandType.WIN, (listOf(w) + more).map { win(set, it, from == null) }, from,
                    if (from == null && set in listOf(RuleSet.HK, RuleSet.TW) && r.nextInt(5) == 0) (w + 1) % 4 else null, sticks)
            }
        }
    }

    private fun game(i: Int): Game {
        val set = RuleSet.entries[i % 4]
        val ru = rules(set)
        val open = if (r.nextInt(4) == 0) {
            val a = List(3) { r.nextLong(-90, 90) * 100 }
            val base = if (set == RuleSet.RIICHI) ru.start.toLong() else 0L
            val pot = if (set == RuleSet.RIICHI) r.nextInt(3) * 1000 else 0
            Opening(a.map { base + it } + (base - a.sum() - pot), r.nextInt(16), r.nextInt(4), pot)
        } else null
        return Game(1_790_000_000_000 + i * 7_200_000L, ru, listOf("A", "B", "C", "D").shuffled(r).let { if (i % 5 == 0) it.dropLast(1) + "E" else it },
            List(r.nextInt(0, 24)) { hand(set) }, opening = open, day = if (i % 3 == 0) "2026-11-%02d".format(1 + i % 28) else null)
    }

    private fun num(l: List<Long>) = JsonArray(l.map { JsonPrimitive(it) })

    @Test fun writeForTheWebApp() {
        val patterns = buildJsonObject {
            RuleSet.entries.forEach { s -> put(s.name, JsonArray(patternsFor(s).map { p -> buildJsonObject {
                put("zh", p.zh); put("cn", p.cn); put("en", p.en); put("value", p.value); if (p.max > 1) put("max", p.max)
                if (p.open != p.value) put("open", p.open); if (p.whenWon != When.ANY) put("when", p.whenWon.name); if (p.yakuman) put("yakuman", true)
                if (p.excludes.isNotEmpty()) put("ex", JsonArray(p.excludes.map { JsonPrimitive(it) }))
            } })) }
        }
        File(System.getProperty("patterns")!!).apply { parentFile!!.mkdirs() }.writeText(
            "// Made by WebParityTest from the Android app's Patterns.kt. Don't edit by hand.\nexport const PATTERNS = " +
                patterns.toString().replace("},{", "},\n{").replace(":[{", ":[\n{") + ";\n")

        val games = List(320) { game(it) }
        val out = buildJsonObject {
            put("games", JsonArray(games.map { g ->
                val s = replay(g)
                val net = payouts(g.rules, s)
                assertEquals(0L, net.sum())
                buildJsonObject {
                    put("game", saved.encodeToJsonElement(Game.serializer(), g))
                    put("steps", JsonArray(s.steps.map { x -> buildJsonObject {
                        put("at", num(listOf(x.wind.toLong(), x.dealer.toLong(), x.streak.toLong()))); put("deltas", num(x.deltas))
                        put("values", JsonArray(x.values.map { v -> JsonArray(listOf(JsonPrimitive(v.n), JsonPrimitive(v.fu), JsonPrimitive(v.yakuman), JsonPrimitive(v.problem?.name))) }))
                    } }))
                    put("scores", num(s.scores)); put("end", num(listOf(s.turn.toLong(), s.streak.toLong(), s.pot.toLong()))); put("net", num(net))
                    put("pays", JsonArray(settle(net).map { num(listOf(it.from.toLong(), it.to.toLong(), it.amount)) }))
                    put("off", (g.opening ?: Opening.fresh(g.rules)).off(g.rules))
                    put("track", JsonArray(trackGame(g) { "" }.lines.map(::num)))
                }
            }))
            put("stats", JsonArray(stats(games).map { x -> buildJsonObject {
                put("name", x.name); put("n", num(listOf(x.games, x.hands, x.wins, x.selfDraws, x.dealIns).map { it.toLong() }))
                put("net", buildJsonObject { x.net.forEach { (k, v) -> put(k, v) } }); put("best", buildJsonObject { x.best.forEach { (k, v) -> put(k.name, v) } })
            } }))
            for (c in currencies.map { it.code }) trackGames(games, games, c) { "" }!!.let { x -> put("across$c", buildJsonObject { put("names", JsonArray(x.names.map(::JsonPrimitive))); put("lines", JsonArray(x.lines.map(::num))) }) }
            put("tables", JsonArray(listOf(5L, 10, 25, 50, 100).flatMap { listOf(num(hkTable(it, true)), num(hkTable(it, false))) }))
            put("money", JsonArray(listOf(0L, 5, -5, 100, 123450, -98765432, 10).flatMap { listOf(money(it), money(it, "GBP", true, true), money(it, "JPY"), money(it, "TWD", true, true), points(it, true)) }.map(::JsonPrimitive)))
            put("ticks", JsonArray(listOf(0L to 0L, -8000L to 9000L, 0L to 37L, -123456L to 5L, -1L to 1L).map { num(ticks(it.first, it.second)) }))
            put("defaults", buildJsonObject { RuleSet.entries.forEach { s -> for (c in currencies.map { it.code }) put(s.name + c, saved.encodeToJsonElement(Rules.serializer(), Rules.default(s, c))) } })
            put("backup", saved.encodeToJsonElement(AppData.serializer(), AppData(games.take(6), Look.GLASS, true, true, "CNY", mapOf(RuleSet.HK to Rules()))))
        }
        File(System.getProperty("fixtures")!!).apply { parentFile!!.mkdirs() }.writeText(out.toString())
    }

    @Test fun backups() {
        val a = game(0); val b = game(1).copy(hands = List(3) { hand(RuleSet.TW) }); val c = game(2)
        val here = AppData(listOf(a, b.copy(hands = b.hands.take(1))), look = Look.DARK)
        val file = saved.encodeToString(AppData(listOf(b, c, a.copy(hands = emptyList())), look = Look.GLASS))
        val merged = here.merge(readBackup(file))
        assertEquals(setOf(a, b, c), merged.games.toSet()); assertEquals(Look.DARK, merged.look)
        for (bad in listOf("", "{}x", "[1]", """{"games":[{"id":1,"rules":{},"players":["A"]}]}"""))
            assertTrue(bad, runCatching { readBackup(bad) }.isFailure)
        // What the web app saves
        File(System.getProperty("fixtures")!!).resolveSibling("web-backup.json").takeIf { it.exists() }?.let { assertTrue(readBackup(it.readText()).games.isNotEmpty()) }
    }
}
