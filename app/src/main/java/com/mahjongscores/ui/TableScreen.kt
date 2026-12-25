package com.mahjongscores.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahjongscores.*
import com.mahjongscores.core.*

@Composable
fun TableScreen(m: AppModel, g: Game) {
    val t = LocalTr.current
    val p = LocalPalette.current
    val r = g.rules
    val s = remember(g) { replay(g) }
    val cash = remember(g) { payouts(r, s) }
    var graph by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var undo by remember { mutableStateOf(false) }
    val win = { who: Int -> m.open(Record(g.id, null, Hand(HandType.WIN, listOf(Win(who))), false)) }

    if (undo && g.hands.isNotEmpty()) Confirm(
        t("Undo the last hand?", "取消上一鋪？", "撤销上一把？"), t.describe(g, g.hands.last(), s.steps.last().values),
        t("Undo", "取消此鋪", "撤销"), { m.removeHand(g.id, g.hands.lastIndex); undo = false }, { undo = false },
    )

    Page(t.title(g), m::back, action = {
        Quiet(t("Edit game", "修改牌局", "修改牌局"), Modifier.widthIn(min = 76.dp)) { m.open(EditGame(g.id, g)) }
    }, bar = {
        if (g.ended) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Quiet(t("Reopen game", "繼續牌局", "继续牌局"), Modifier.weight(1f)) { m.setEnded(g.id, false) }
            Quiet(t("Result", "結果", "结果"), Modifier.weight(1f)) { m.open(Settle(g.id)) }
        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Quiet(t("Draw", "流局", "流局"), Modifier.weight(1f)) {
                if (r.set == RuleSet.RIICHI) m.open(Record(g.id, null, Hand(HandType.DRAW), true))
                else m.put(g.id, null, Hand(HandType.DRAW))
            }
            Quiet(t("Penalty", "詐糊", "诈胡"), Modifier.weight(1.1f)) {
                val each = when (r.set) { RuleSet.HK -> hkSelfDrawShare(r, r.limitFaan); RuleSet.TW -> r.twBase + r.twTai * 5; RuleSet.RIICHI -> 4000; RuleSet.MCR -> 10 }
                m.open(Record(g.id, null, Hand(HandType.PENALTY, penaltyEach = each), true))
            }
            Quiet(t("Undo", "還原", "撤销"), Modifier.weight(1f), g.hands.isNotEmpty()) { undo = true }
            Quiet(t("Settle", "找數", "结算"), Modifier.weight(1f), g.hands.isNotEmpty() || g.opening != null, p.accent) { m.open(Settle(g.id)) }
        }
    }) {
        item {
            @Composable fun RowScope.seat(i: Int) = Seat(
                g.players[i], winds[(i - s.dealer + 4) % 4], i == s.dealer && !g.ended,
                native(r, s.scores[i], r.set != RuleSet.RIICHI), if (r.set == RuleSet.RIICHI) null else sign(s.scores[i]),
                if (r.set == RuleSet.RIICHI || r.set == RuleSet.MCR) money(cash[i], r.currency, true, true) else null,
                !g.ended,
            ) { win(i) }
            // Play runs anticlockwise, so the next seat is on the right.
            Column(Modifier.wide(), Arrangement.spacedBy(10.dp)) {
                Row { Spacer(Modifier.weight(.5f)); seat(2); Spacer(Modifier.weight(.5f)) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    seat(3)
                    Column(Modifier.weight(.78f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Tile(winds[s.wind], 50.dp, tileRed)
                        Text(t.round(r.set, s.wind, s.dealer), Modifier.padding(top = 8.dp), textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
                        t.streak(r.set, s.streak)?.let { Text(it, fontSize = 13.sp, textAlign = TextAlign.Center, color = p.soft) }
                        if (s.pot > 0) Text(t("Sticks ", "供託 ", "供托 ") + points(s.pot.toLong()), fontSize = 13.sp, color = p.soft, textAlign = TextAlign.Center)
                    }
                    seat(1)
                }
                Row { Spacer(Modifier.weight(.5f)); seat(0); Spacer(Modifier.weight(.5f)) }
            }
        }
        item {
            val full = s.turn >= if (r.set == RuleSet.RIICHI) 8 else 16
            Column(Modifier.wide(), Arrangement.spacedBy(4.dp)) {
                Note(t.under(g))
            Note(when {
                g.ended -> t("This game is finished.", "牌局已完。", "牌局已结束。")
                full -> t("That's a full game. Settle up, or tap a winner to keep playing.", "已打完一場。可以找數，或按贏家繼續。", "已打完一场。可以结算，或点赢家继续。")
                else -> t("Tap the winner to record a hand.", "誰食糊就按誰。", "谁胡牌就点谁。")
            })
            }
        }
        if (g.hands.isNotEmpty()) item {
            Quiet(if (graph) t("Hide graph", "隱藏走勢圖", "隐藏走势图") else t("Show win/loss graph", "顯示輸贏走勢圖", "显示输赢走势图"), Modifier.wide()) { graph = !graph }
        }
        if (graph && g.hands.isNotEmpty()) item { GameGraph(g) }
        itemsIndexed(g.hands.asReversed()) { back, h ->
            val i = g.hands.lastIndex - back
            val step = s.steps[i]
            Column(
                Modifier.wide().panel(RoundedCornerShape(16.dp), lite = true)
                    .clickable(!g.ended, onClickLabel = t("Edit hand", "修改", "修改")) { m.open(Record(g.id, i, h, true)) }.padding(12.dp),
                Arrangement.spacedBy(6.dp),
            ) {
                Row {
                    Text(t.describe(g, h, step.values), Modifier.weight(1f).padding(end = 8.dp), fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp)
                    Note(t("${windsEn[step.wind]} ${step.dealer + 1}", "${winds[step.wind]}${step.dealer + 1}", "${windsCn[step.wind]}${step.dealer + 1}"))
                }
                if (step.deltas.any { it != 0L }) Deltas(g, step.deltas)
            }
        }
        if (!g.ended || g.opening != null) item { OpeningRow(m, g) }
    }
}

@Composable
private fun OpeningRow(m: AppModel, g: Game) {
    val t = LocalTr.current
    val o = g.opening
    Column(
        Modifier.wide().panel(RoundedCornerShape(16.dp), lite = true)
            .clickable(!g.ended, role = Role.Button) { m.open(EditOpening(g.id, o ?: Opening.fresh(g.rules))) }.padding(12.dp),
        Arrangement.spacedBy(6.dp),
    ) {
        Row {
            Text(if (o == null) t("Joined late? Add scores so far", "中途加入？輸入目前分數", "中途加入？输入目前分数") else t("Scores before using the app", "使用程式前的分數", "使用本应用前的分数"),
                Modifier.weight(1f).padding(end = 8.dp), fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp)
            if (o != null) Note(t("${windsEn[o.turn / 4 % 4]} ${o.turn % 4 + 1}", "${winds[o.turn / 4 % 4]}${o.turn % 4 + 1}", "${windsCn[o.turn / 4 % 4]}${o.turn % 4 + 1}"))
        }
        if (o != null) Deltas(g, o.scores, signed = g.rules.set != RuleSet.RIICHI)
    }
}

@Composable
fun Deltas(g: Game, d: List<Long>, signed: Boolean = true) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    for (i in 0..3) Column(Modifier.weight(1f)) {
        Text(g.players[i], fontSize = 13.sp, color = LocalPalette.current.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Amount(native(g.rules, d[i], signed), if (signed) sign(d[i]) else null, 14, fit = true)
    }
}

@Composable
private fun RowScope.Seat(name: String, wind: String, dealer: Boolean, score: String, up: Boolean?, cash: String?, enabled: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val t = LocalTr.current
    Column(
        Modifier.weight(1f).panel().clickable(enabled, t("Record a win", "記錄食糊", "记录胡牌"), Role.Button, onClick = onClick).padding(horizontal = 6.dp, vertical = 10.dp),
        Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(wind, fontFamily = TileFont, fontSize = 20.sp, color = if (dealer) p.down else p.soft)
            if (dealer) Text(
                t("Dealer", "莊", "庄"), Modifier.clip(RoundedCornerShape(6.dp)).background(tileRed).padding(horizontal = 6.dp, vertical = 1.dp),
                color = androidx.compose.ui.graphics.Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (cash != null) Text(score, fontSize = 18.sp, fontWeight = FontWeight.Bold, style = figures, maxLines = 1)
        else Amount(score, up, 19, FontWeight.Bold, true)
        if (cash != null) Amount(cash, sign(if (cash.startsWith("+")) 1 else if (cash.startsWith("\u2212")) -1 else 0), 13, fit = true)
    }
}
