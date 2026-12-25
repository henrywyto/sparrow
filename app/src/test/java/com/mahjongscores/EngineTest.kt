package com.mahjongscores

import com.mahjongscores.core.*
import org.junit.Assert.*
import org.junit.Test

class EngineTest {
    private fun win(p: Int, n: Int, from: Int? = null, fu: Int = 30) =
        Hand(HandType.WIN, listOf(Win(p, byPattern = false, total = n, fu = fu)), discarder = from)
    private fun game(r: Rules, vararg h: Hand) = Game(1, r, listOf("A", "B", "C", "D"), h.toList())
    private fun d(r: Rules, vararg h: Hand) = replay(game(r, *h)).steps.last().deltas
    private val hk = Rules(RuleSet.HK)
    private val rii = Rules(RuleSet.RIICHI)

    @Test fun hkTables() {
        assertEquals(listOf(100L, 200, 400, 800, 1600, 2400, 3200, 4800, 6400, 9600, 12800), hkTable(25, true).take(11))
        assertEquals(listOf(1600L, 3200, 4800, 6400), hkTable(50, true).subList(3, 7))
        assertEquals(3200L, hkTable(25, false)[5])
    }

    @Test fun hkDiscarderPaysAll() = assertEquals(listOf(9600L, 0, -9600, 0), d(hk, win(0, 7, 2)))

    /** The owner's own example: 7 faan by self-draw counts as 8, and that amount is split between three. */
    @Test fun hkSelfDrawAddsOneAndSplits() {
        assertEquals(12800L, hk.table[8])
        assertEquals(listOf(12810L, -4270, -4270, -4270), d(hk, win(0, 7)))
        assertEquals(listOf(12900L, -4300, -4300, -4300), d(hk.copy(roundTo = 100), win(0, 7)))
        assertEquals(listOf(19200L, -6400, -6400, -6400), d(hk.copy(splitThree = false), win(0, 7)))
    }

    @Test fun hkLimitMinimumAndLiable() {
        assertEquals(hk.table[10], d(hk, win(1, 13, 0))[1])
        assertEquals(Problem.BELOW_MINIMUM, evaluate(hk, Win(0, false, 2), false).problem)
        assertNull(evaluate(hk, Win(0, false, 2), true).problem)
        assertEquals(listOf(12810L, 0, 0, -12810), d(hk, win(0, 7).copy(liable = 3)))
    }

    @Test fun hkTwoWinnersOneDiscard() = assertEquals(
        listOf(1600L, -4800, 3200, 0),
        d(hk, Hand(HandType.WIN, listOf(Win(0, false, 3), Win(2, false, 4)), discarder = 1)),
    )

    @Test fun hkDealerRotation() {
        val draw = Hand(HandType.DRAW)
        var s = replay(game(hk, win(0, 3, 1), draw))
        assertEquals(0, s.dealer); assertEquals(2, s.streak)
        s = replay(game(hk, win(1, 3, 0), win(0, 3, 1), win(0, 3, 2), win(0, 3, 1)))
        assertEquals(1, s.wind); assertEquals(0, s.dealer)
        assertEquals(1, replay(game(hk.copy(stayOnDraw = false), draw)).dealer)
        assertEquals(0, replay(game(hk, Hand(HandType.PENALTY, offender = 0, penaltyEach = 100))).turn)
    }

    @Test fun hkPatterns() {
        var p = emptyMap<String, Int>()
        fun tap(id: String) { p = toggle(RuleSet.HK, p, pattern(RuleSet.HK, id)!!) }
        tap("平胡"); tap("對對胡")
        assertFalse("平胡" in p)
        assertTrue(blocked(RuleSet.HK, p, "平胡"))
        tap("混一色"); tap("番子刻")
        assertEquals(7, evaluate(hk, Win(0, picks = p), false).n)
        assertEquals(8, evaluate(hk, Win(0, picks = p), true).n)
    }

    @Test fun everyExclusionNamesARealPattern() = RuleSet.entries.forEach { s ->
        patternsFor(s).forEach { p -> p.excludes.forEach { assertNotNull("$s ${p.id} -> $it", pattern(s, it)) } }
        assertEquals(patternsFor(s).size, patternsFor(s).map { it.id }.toSet().size)
    }

    @Test fun twDealerTai() {
        val r = Rules(RuleSet.TW)
        // Non-dealer wins on a non-dealer discard: 30 + 3x10
        assertEquals(6000L, d(r, win(1, 3, 2))[1])
        // Dealer wins on discard: one more tai
        assertEquals(7000L, d(r, win(0, 3, 2))[0])
        // Dealer self-draws after holding the deal once: 3 + self-draw 1 + dealer 3 = 7 tai each
        assertEquals(listOf(30000L, -10000, -10000, -10000), d(r, win(0, 3, 2), win(0, 3)))
        // Non-dealer self-draw: only the dealer pays the dealer tai
        assertEquals(listOf(-8000L, 22000, -7000, -7000), d(r, win(1, 3)))
    }

    @Test fun riichiPoints() {
        assertEquals(3900L, d(rii, win(1, 3, 2))[1])
        assertEquals(5800L, d(rii, win(0, 3, 2))[0])
        assertEquals(7700L, d(rii, win(1, 4, 2))[1])
        assertEquals(1600L, d(rii, win(1, 2, 2, 25))[1])
        assertEquals(8000L, d(rii, win(1, 5, 2))[1])
        assertEquals(12000L, d(rii, win(1, 6, 2))[1])
        assertEquals(48000L, d(rii, win(0, 13, 2))[0])
        assertEquals(listOf(-2000L, 4000, -1000, -1000), d(rii, win(1, 3)))
        assertEquals(listOf(12000L, -4000, -4000, -4000), d(rii, win(0, 5)))
    }

    @Test fun riichiHonbaSticksAndDraws() {
        val draw = Hand(HandType.DRAW, riichi = setOf(1), tenpai = setOf(0, 1))
        assertEquals(listOf(1500L, 500, -1500, -1500), d(rii, draw))
        val s = replay(game(rii, draw, win(2, 1, 3)))
        // 1,000 + 300 honba + 1,000 stick
        assertEquals(listOf(0L, 0, 2300, -1300), s.steps.last().deltas)
        assertEquals(100000L, s.scores.sum()); assertEquals(0, s.pot); assertEquals(1, s.dealer); assertEquals(0, s.streak)
        val passed = replay(game(rii, Hand(HandType.DRAW, tenpai = setOf(2))))
        assertEquals(1, passed.dealer); assertEquals(1, passed.streak)
        // Double ron: the first winner after the discarder (seat 3 -> 0) takes the stick
        val both = Hand(HandType.WIN, listOf(Win(1, false, 1), Win(0, false, 1)), discarder = 3, riichi = setOf(3))
        assertEquals(listOf(2500L, 1000, 0, -3500), d(rii, both))
    }

    @Test fun riichiYaku() {
        val w = Win(1, picks = mapOf("立直" to 1, "平和" to 1), extra = 1)
        assertEquals(Value(4, 20), evaluate(rii, w, true))
        assertEquals(Value(3, 30), evaluate(rii, w, false))
        assertEquals(Problem.NO_YAKU, evaluate(rii, Win(1, extra = 3, open = true), true).problem)
        assertEquals(5, evaluate(rii, Win(1, picks = mapOf("清一色" to 1), open = true), false).n)
        assertEquals(2, evaluate(rii, Win(1, picks = mapOf("大三元" to 1, "字一色" to 1)), false).yakuman)
        assertTrue("立直" in toggle(RuleSet.RIICHI, emptyMap(), pattern(RuleSet.RIICHI, "一發")!!))
    }

    @Test fun riichiPayoutWithUma() {
        // B wins 8,000 from C. B 33000, A and D 25000, C 17000
        val p = payouts(rii.copy(rate = 100), replay(game(rii, win(1, 5, 2))))
        assertEquals(listOf(500L, 4300, -3300, -1500), p)
        assertEquals(0L, p.sum())
    }

    @Test fun mcr() {
        val r = Rules.default(RuleSet.MCR)
        assertEquals(listOf(-8L, 34, -18, -8), d(r, win(1, 10, 2)))
        assertEquals(listOf(-18L, 54, -18, -18), d(r, win(1, 10)))
        assertEquals(1, replay(game(r, win(0, 10, 2))).dealer)
        assertEquals(81, mcrPatterns.size + 2) // self-drawn and flowers are handled separately
        assertEquals(Problem.BELOW_MINIMUM, evaluate(r, Win(0, picks = mapOf("碰碰和" to 1), extra = 5), false).problem)
        assertEquals(9, evaluate(r, Win(0, picks = mapOf("混一色" to 1, "箭刻" to 1)), true).n)
    }

    @Test fun settlement() {
        assertEquals(2, settle(listOf(100, -100, 50, -50)).size)
        val net = listOf(700L, -300, -250, -150)
        val back = LongArray(4)
        settle(net).forEach { back[it.from] -= it.amount; back[it.to] += it.amount }
        assertEquals(net, back.toList()); assertEquals(3, settle(net).size)
        assertTrue(settle(listOf(0, 0, 0, 0)).isEmpty())
    }

    @Test fun statsAddUp() {
        val s = stats(listOf(game(hk, win(0, 7), win(0, 3, 1)), game(rii, win(1, 5, 2))))
        val a = s.first { it.name == "A" }
        assertEquals(2, a.games); assertEquals(2, a.wins); assertEquals(1, a.selfDraws); assertEquals(8, a.best[RuleSet.HK])
        assertEquals(0L, s.sumOf { it.net.getValue("HKD") }); assertEquals(1, s.first { it.name == "B" }.dealIns)
    }

    @Test fun joiningLate() {
        // South round, C dealing for the second time; 30+10 base and tai below also use the repeat.
        val o = Opening(listOf(5000, -2000, -3000, 0), turn = 6, streak = 1)
        assertEquals(0L, o.off(hk))
        val s = replay(game(hk, win(0, 7, 2)).copy(opening = o))
        assertEquals(listOf(14600L, -2000, -12600, 0), s.scores)
        assertEquals(1, s.steps[0].wind); assertEquals(2, s.steps[0].dealer); assertEquals(3, s.dealer); assertEquals(0, s.streak)
        val tw = replay(game(Rules(RuleSet.TW), win(2, 3, 0)).copy(opening = o))
        assertEquals(9000L, tw.steps[0].deltas[2])
        val ro = Opening(listOf(30000, 24000, 25000, 20000), turn = 5, streak = 2, pot = 1000)
        assertEquals(0L, ro.off(rii))
        val rs = replay(game(rii, win(0, 1, 3)).copy(opening = ro))
        assertEquals(listOf(2600L, 0, 0, -1600), rs.steps[0].deltas); assertEquals(100000L, rs.scores.sum())
        assertTrue(payouts(rii, replay(game(rii).copy(opening = ro)))[0] > 0)
        assertEquals(5000L, stats(listOf(game(hk).copy(opening = o))).first().net["HKD"])
    }

    @Test fun gamesSavedByTheFirstVersionStillOpen() {
        val old = """{"id":1,"rules":{"set":"HK"},"players":["A","B","C","D"],"hands":[],"ended":false}"""
        assertNull(kotlinx.serialization.json.Json.decodeFromString<Game>(old).opening)
    }

    @Test fun changingRulesRecalculatesEveryHand() {
        val dearer = hk.copy(table = hkTable(100, true))
        val open = Opening(listOf(5000, -5000, 0, 0))
        val g = game(hk, win(0, 3, 1), win(0, 3, 1)).copy(opening = open).withRules(dearer)
        assertEquals(listOf(3200L, 3200), replay(g).steps.map { it.deltas[0] })
        assertEquals(listOf(11400L, -11400, 0, 0), replay(g).scores) // the opening scores stay as entered
        // Hands that version 1.2 left on old rules join in too.
        val mixed = g.copy(hands = g.hands.mapIndexed { i, h -> if (i == 0) h.copy(rules = hk) else h })
        assertEquals(listOf(1600L, 3200), replay(mixed).steps.map { it.deltas[0] })
        assertEquals(listOf(3200L, 3200), replay(mixed.withRules(dearer)).steps.map { it.deltas[0] })
    }

    @Test fun runningTotals() {
        val o = Opening(listOf(5000, -5000, 0, 0))
        val g = game(hk, win(0, 3, 1), win(2, 4, 0)).copy(opening = o)
        val tr = trackGame(g) { "$it" }
        assertEquals(listOf(5000L, 6600, 3400), tr.lines[0]); assertEquals(replay(g).scores, tr.lines.map { it.last() })
        assertEquals(listOf(0L, 0, 0, 0), trackGame(game(rii, win(1, 5, 2))) { "" }.lines.map { it.first() })

        val a = game(hk, win(0, 3, 1)).copy(id = 1, day = "2026-12-02")
        val b = game(hk, win(0, 3, 1)).copy(id = 2, day = "2026-12-01", players = listOf("E", "A", "C", "D"))
        val all = listOf(a, b, game(Rules.default(RuleSet.HK, "GBP"), win(0, 3, 1)))
        val across = trackGames(all, all, "HKD") { it?.day ?: "" }!!
        assertEquals(listOf("", "2026-12-01", "2026-12-02"), across.labels)
        assertEquals(listOf(0L, -1600, 0), across.lines[across.names.indexOf("A")])
        assertEquals(listOf(0L, 1600, 1600), across.lines[across.names.indexOf("E")]) // sat out the second game
        assertNull(trackGames(all, all, "GBP") { "" })
        assertEquals(listOf(-10000L, -5000, 0, 5000, 10000), ticks(-8000, 9000)); assertTrue(ticks(0, 0).size >= 2)
    }

    @Test fun pounds() {
        val r = Rules.default(RuleSet.HK, "GBP")
        assertEquals("£1.60", money(r.table[3], r.currency)); assertEquals("+£12.80", money(r.table[8], "GBP", true, true))
        assertEquals(listOf(1281L, -427, -427, -427), d(r, win(0, 7)))
        assertEquals(hk.table, hk.relabelled("GBP").table); assertEquals(10L, r.relabelled("HKD").roundTo)
        assertEquals(hk, hk.withStakesFor("GBP").withStakesFor("HKD"))
        // Pounds and dollars are never added together.
        val net = stats(listOf(game(hk, win(0, 3, 1)), game(r, win(0, 3, 1)))).first { it.name == "A" }.net
        assertEquals(mapOf("HKD" to 1600L, "GBP" to 160L), net)
    }

    @Test fun everyCurrency() {
        for (c in currencies) {
            assertTrue(c.code, c.stake in c.stakes && c.roundTo in c.roundings)
            for (s in RuleSet.entries) assertEquals(c.code, Rules.default(s, c.code).currency)
            assertEquals(hk, hk.withStakesFor(c.code).withStakesFor("HKD"))
        }
        // Yen and New Taiwan dollars come out in whole units
        for (c in listOf("JPY", "TWD")) for (half in listOf(true, false)) for (k in hkStakes(c)) assertTrue(hkTable(k, half).all { it % 100 == 0L })
        assertEquals("JP¥320", money(Rules.default(RuleSet.HK, "JPY").table[3], "JPY")); assertEquals("+¥320", money(32000, "JPY", true, true))
        assertEquals("NT$64", money(Rules.default(RuleSet.HK, "TWD").table[3], "TWD")); assertEquals("CN¥16", money(Rules.default(RuleSet.HK, "CNY").table[3], "CNY"))
    }

    @Test fun languages() {
        fun of(tag: String) = langOf(java.util.Locale.forLanguageTag(tag))
        for (x in listOf("zh", "zh-CN", "zh-SG", "zh-Hans-CN", "zh-Hans-HK")) assertEquals(x, Lang.HANS, of(x))
        for (x in listOf("zh-HK", "zh-TW", "zh-MO", "zh-Hant", "zh-Hant-CN", "zh-Hant-TW")) assertEquals(x, Lang.HANT, of(x))
        assertEquals(Lang.EN, of("en-GB")); assertEquals(Lang.EN, of("ja-JP")); assertNull(AppData().lang)
        // Saved before Simplified Chinese was added
        assertEquals(Lang.HANT, readBackup("""{"games":[],"chinese":true}""").lang)
    }

    @Test fun everyPatternHasBothScripts() = RuleSet.entries.forEach { s ->
        val traditional = "門風無槓開撈對連環羅漢獨聽魚斷發嶺氣貫寶燈綠龍雙釣張齊組節絕歸順國么"
        patternsFor(s).forEach { p -> assertTrue(p.cn, p.cn.none { it in traditional }) }
        assertEquals(patternsFor(s).size, patternsFor(s).map { it.cn }.toSet().size)
    }

    @Test fun moneyText() {
        assertEquals("+HK$1,234.50", money(123450, sign = true)); assertEquals("\u2212$5", money(-500, short = true))
    }
}
