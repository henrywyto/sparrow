package com.mahjongscores.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahjongscores.*
import com.mahjongscores.core.*

private val riichiPick = listOf("立直", "雙立直")

/** Winners who ticked riichi have also put a stick on the table. */
private fun withSticks(set: RuleSet, h: Hand) = if (set != RuleSet.RIICHI || h.type != HandType.WIN) h else h.copy(
    riichi = h.riichi.filter { p -> h.wins.none { it.player == p && it.byPattern } }.toSet() +
        h.wins.filter { w -> w.byPattern && !w.open && riichiPick.any { it in w.picks } }.map { it.player },
)

@Composable
fun RecordScreen(m: AppModel, g: Game, s: Record) {
    val t = LocalTr.current
    val r = s.hand.rules ?: g.rules
    val h = withSticks(r.set, s.hand)
    val step = if (s.decided) replay(g.copy(hands = g.hands.take(s.index ?: g.hands.size) + h)).steps.last() else null
    var removing by remember { mutableStateOf(false) }

    val problem: String? = when {
        !s.decided -> t("Choose how it was won.", "請選擇自摸或出銃。", "请选择自摸或点炮。")
        h.type == HandType.PENALTY && h.penaltyEach == 0L -> t("Enter an amount.", "請輸入金額。", "请输入金额。")
        h.type != HandType.WIN -> null
        else -> step!!.values.withIndex().firstOrNull { it.value.problem != null }?.let { (i, v) ->
            val who = if (h.wins.size > 1) g.players[h.wins[i].player] + t(": ", "：", "：") else ""
            who + when (v.problem) {
                Problem.BELOW_MINIMUM -> {
                    val min = if (r.set == RuleSet.HK) r.minFaan else 8
                    t("The hand needs at least ${t.amount(r.set, min)}.", "最少要${t.amount(r.set, min)}才可食糊。", "至少要${t.amount(r.set, min)}才能胡牌。")
                }
                Problem.NO_YAKU -> t("The hand needs a yaku. Dora don't count as one.", "最少要一個役，寶牌不計。", "至少要一个役，宝牌不算。")
                else -> t("Enter the han.", "請輸入翻數。", "请输入番数。")
            }
        }
    }
    if (removing) Confirm(
        t("Delete this hand?", "刪除此鋪？", "删除这一把？"), t("Later hands will be worked out again without it.", "之後各鋪會重新計算。", "之后各把会重新计算。"),
        t("Delete", "刪除", "删除"), { m.back(); m.removeHand(g.id, s.index!!) }, { removing = false },
    )

    Page(
        when (h.type) {
            HandType.WIN -> t("${g.players[h.wins[0].player]} wins", "${g.players[h.wins[0].player]} 食糊", "${g.players[h.wins[0].player]} 胡牌")
            HandType.DRAW -> t("Draw", "流局", "流局")
            HandType.PENALTY -> t("Penalty", "詐糊罰款", "诈胡罚款")
        },
        m::back,
        action = if (s.index == null) null else ({
            TextButton({ removing = true }) { Text(t("Delete", "刪除", "删除"), color = LocalPalette.current.down) }
        }),
        bar = {
            if (step != null && (h.type != HandType.WIN || problem == null)) {
                if (h.type == HandType.WIN) Text(
                    step.values.joinToString(" + ") { t.value(r, it) } +
                        if (r.set == RuleSet.TW && r.dealerTai && (h.discarder == null || h.wins.any { it.player == step.dealer } || h.discarder == step.dealer))
                            t(" (dealer adds ${1 + 2 * step.streak})", "（莊家另加${1 + 2 * step.streak}台）", "（庄家另加${1 + 2 * step.streak}台）") else "",
                    Modifier.padding(horizontal = 4.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold,
                )
                Box(Modifier.padding(4.dp, 4.dp, 4.dp, 10.dp)) { Deltas(g, step.deltas) }
            }
            if (problem != null) Note(problem, Modifier.padding(4.dp, 2.dp, 4.dp, 10.dp))
            Big(if (s.index == null) t("Save hand", "記錄", "记录") else t("Save changes", "儲存修改", "保存修改"), problem == null) {
                m.back(); m.put(g.id, s.index, h)
            }
        },
    ) {
        when (h.type) {
            HandType.WIN -> {
                item { HowCard(g, s, h) }
                if (s.decided) {
                    if (h.wins.size > 1) item {
                        Card(t("Whose hand?", "哪位的牌？", "哪位的牌？")) { Pick(h.wins.mapIndexed { i, w -> i to g.players[w.player] }, s.tab) { s.tab = it } }
                    }
                    item { HandCard(r, h.wins[s.tab], h.discarder == null) { w -> s.hand = h.copy(wins = h.wins.toMutableList().also { it[s.tab] = w }) } }
                    if (r.set == RuleSet.RIICHI) item { SticksCard(g, s, h) }
                }
            }
            HandType.DRAW -> {
                if (r.set == RuleSet.RIICHI) {
                    item {
                        Card(t("Who was ready (tenpai)?", "誰聽牌？", "谁听牌？")) {
                            if (!h.abortive) Flow { for (i in 0..3) Chip(g.players[i], i in h.tenpai) { s.hand = h.copy(tenpai = h.tenpai.flip(i)) } }
                            SwitchRow(t("Abortive draw: no payments, dealer stays", "途中流局（不罰符，連莊）", "途中流局（不罚符，连庄）"), h.abortive) { s.hand = h.copy(abortive = it, tenpai = emptySet()) }
                        }
                    }
                    item { SticksCard(g, s, h) }
                } else item { Card { Note(t("Nobody won this hand.", "此鋪無人食糊。", "这把没人胡牌。")) } }
            }
            HandType.PENALTY -> item {
                Card(t("Who pays?", "誰受罰？", "谁受罚？")) {
                    Pick((0..3).map { it to g.players[it] }, h.offender) { s.hand = h.copy(offender = it) }
                    val cash = r.set == RuleSet.HK || r.set == RuleSet.TW
                    NumberField(
                        if (cash) t("Paid to each other player", "每家賠", "每家赔") else t("Points to each other player", "每家賠（分）", "每家赔（分）"),
                        h.penaltyEach, if (cash) symbol(g.rules.currency) else null, if (cash) 2 else 0, Modifier.fillMaxWidth(),
                    ) { s.hand = h.copy(penaltyEach = it) }
                    Note(t("The deal doesn't change after a penalty.", "罰款後莊家不變。", "罚款后庄家不变。"))
                }
            }
        }
    }
}

private fun Set<Int>.flip(i: Int) = if (i in this) this - i else this + i

@Composable
private fun HowCard(g: Game, s: Record, h: Hand) {
    val t = LocalTr.current
    val r = g.rules
    val main = h.wins[0].player
    val others = (1..3).map { (main + it) % 4 }
    Card(t("How was it won?", "如何食糊？", "怎么胡的？")) {
        Flow {
            Chip(t("Self-draw", "自摸", "自摸"), s.decided && h.discarder == null, single = true) {
                s.hand = h.copy(wins = h.wins.take(1), discarder = null); s.tab = 0; s.decided = true
            }
            others.forEach { i ->
                Chip(t("${g.players[i]} discarded", "${g.players[i]} 出銃", "${g.players[i]} 点炮"), s.decided && h.discarder == i, single = true) {
                    s.hand = h.copy(wins = h.wins.filter { it.player != i }, discarder = i, liable = null); s.tab = 0; s.decided = true
                }
            }
        }
        if (s.decided && h.discarder != null && r.set != RuleSet.MCR) {
            Note(t("Did anyone else win on this tile?", "還有其他人同時食糊嗎？", "还有其他人同时胡牌吗？"))
            Flow {
                others.filter { it != h.discarder }.forEach { i ->
                    val on = h.wins.any { it.player == i }
                    Chip(g.players[i], on) {
                        s.hand = h.copy(wins = if (on) h.wins.filter { it.player != i } else h.wins + Win(i, byPattern = h.wins[0].byPattern))
                        s.tab = if (on) 0 else h.wins.size
                    }
                }
            }
        }
        if (s.decided && h.discarder == null && (r.set == RuleSet.HK || r.set == RuleSet.TW)) {
            Note(t("Does one player pay for everyone?", "有人包自摸嗎？", "有人包自摸吗？"))
            Pick(listOf<Pair<Int?, String>>(null to t("No", "沒有", "没有")) + others.map { it to g.players[it] }, h.liable) { s.hand = h.copy(liable = it) }
        }
    }
}

@Composable
private fun SticksCard(g: Game, s: Record, h: Hand) {
    val t = LocalTr.current
    Card(t("Who declared riichi?", "誰立直？", "谁立直？")) {
        Flow {
            for (i in 0..3) Chip(g.players[i], i in h.riichi) {
                val at = h.wins.indexOfFirst { it.player == i && it.byPattern }
                s.hand = if (at < 0) h.copy(riichi = h.riichi.flip(i)) else {
                    val w = h.wins[at]
                    val picks = if (i in h.riichi) w.picks - riichiPick.toSet() - "一發" else w.picks + ("立直" to 1)
                    h.copy(wins = h.wins.toMutableList().also { it[at] = w.copy(picks = picks, open = false) })
                }
            }
        }
    }
}

@Composable
private fun HandCard(r: Rules, w: Win, selfDraw: Boolean, set: (Win) -> Unit) {
    val t = LocalTr.current
    val v = evaluate(r, w, selfDraw)
    Card(tall = true) {
        Pick(listOf(true to t("Tick patterns", "選牌型", "选牌型"), false to t("Type the total", "直接輸入${if (r.set == RuleSet.MCR) "分" else if (r.set == RuleSet.TW) "台" else if (r.set == RuleSet.RIICHI) "翻" else "番"}數", "直接输入${if (r.set == RuleSet.MCR) "分" else if (r.set == RuleSet.TW) "台" else "番"}数")), w.byPattern) {
            // Carry the worked-out total across, so switching doesn't lose the hand.
            set(if (it) w.copy(byPattern = true) else w.copy(
                byPattern = false, yakuman = v.yakuman, fu = v.fu.takeIf { f -> f > 0 } ?: w.fu,
                total = if (v.yakuman > 0) 13 else if (selfDraw && r.set in listOf(RuleSet.HK, RuleSet.TW)) (v.n - 1).coerceAtLeast(0) else v.n))
        }
        if (selfDraw) when (r.set) {
            RuleSet.HK -> Note(t("Leave out the self-draw. 1 faan is added for you.", "不用計自摸，程式會自動加1番。", "不用计自摸，应用会自动加1番。"))
            RuleSet.TW -> Note(t("Leave out self-draw and dealer tai. They are added for you.", "不用計自摸及莊家台，程式會自動加。", "不用计自摸和庄家台，应用会自动加。"))
            else -> if (w.byPattern) Note(t("Self-draw is counted for you.", "自摸會自動計算。", "自摸会自动计算。")) else Note(t("Include everything in the total.", "請輸入總數（包括自摸）。", "请输入总数（包括自摸）。"))
        } else if (r.set == RuleSet.TW && r.dealerTai) Note(t("Leave out dealer tai. They are added for you.", "不用計莊家台，程式會自動加。", "不用计庄家台，应用会自动加。"))

        val riichi = r.set == RuleSet.RIICHI
        if (!w.byPattern) {
            if (riichi) {
                Pick(listOf(0 to t("Han and fu", "翻符", "番符"), 1 to t("Yakuman", "役滿", "役满"), 2 to t("2× yakuman", "兩倍役滿", "两倍役满")), w.yakuman) { set(w.copy(yakuman = it)) }
                if (w.yakuman == 0) {
                    Numbers(1..13, w.total) { set(w.copy(total = it)) }
                    if (w.total < 5) Fu(w, selfDraw, set)
                }
            } else {
                val max = when (r.set) { RuleSet.HK -> r.limitFaan; RuleSet.TW -> 60; else -> 400 }
                if (r.set == RuleSet.HK) Numbers(maxOf(0, r.minFaan - if (selfDraw) 1 else 0)..max, w.total) { set(w.copy(total = it)) }
                else NumberField(if (r.set == RuleSet.TW) t("Tai", "台數", "台数") else t("Points", "分數", "分数"), w.total.toLong(), decimals = 0, modifier = Modifier.fillMaxWidth()) { set(w.copy(total = it.toInt().coerceAtMost(max))) }
            }
        } else {
            if (riichi) SwitchRow(t("Open hand (called tiles)", "副露（有鳴牌）", "副露（有鸣牌）"), w.open) { set(w.copy(open = it)) }
            val all = patternsFor(r.set).filter { it.usable(selfDraw, riichi && w.open) }
            if (all.any { it.max > 1 }) Note(t("Tap a ticked pattern again to count it twice, if it can repeat.", "可重複的牌型，再按一次會多計一次。", "可重复的牌型，再点一次会多计一次。"))
            all.groupBy { if (it.yakuman) 1000 else if (riichi && w.open) it.open else it.value }.toSortedMap().forEach { (n, list) ->
                Label(if (n == 1000) t("Yakuman", "役滿", "役满") else t.amount(r.set, n))
                Flow {
                    list.forEach { p ->
                        val c = w.picks[p.id] ?: 0
                        Chip(t(p.en, p.zh, p.cn), c > 0, !blocked(r.set, w.picks, p.id), tail = if (c > 1) "×$c" else null) { set(w.copy(picks = toggle(r.set, w.picks, p))) }
                    }
                }
            }
            Stepper(
                when (r.set) {
                    RuleSet.HK -> t("Extra faan (house rules)", "其他番數", "其他番数"); RuleSet.TW -> t("Extra tai (house rules)", "其他台數", "其他台数")
                    RuleSet.RIICHI -> t("Dora, including red fives", "寶牌（包括赤牌）", "宝牌（包括赤宝牌）"); RuleSet.MCR -> t("Flowers", "花牌", "花牌")
                }, w.extra, 0..(if (r.set == RuleSet.MCR) 8 else 20),
            ) { set(w.copy(extra = it)) }
            if (riichi && v.yakuman == 0 && v.n < 5) {
                if ((("七對子" in w.picks || "平和" in w.picks) && !w.open)) Note(t("${v.fu} fu, set by the pattern", "${v.fu}符（由牌型決定）", "${v.fu}符（由牌型决定）"))
                else Fu(w, selfDraw, set)
            }
        }
    }
}

@Composable
private fun Fu(w: Win, selfDraw: Boolean, set: (Win) -> Unit) {
    Label(LocalTr.current("Fu", "符", "符"))
    val list = (if (selfDraw) listOf(20) else emptyList()) + listOf(25) + (30..110 step 10)
    Numbers(list, w.fu) { set(w.copy(fu = it)) }
}

@Composable
private fun Numbers(list: Iterable<Int>, value: Int, onPick: (Int) -> Unit) = Pick(list.map { it to "$it" }, value, onPick)
