package com.mahjongscores.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mahjongscores.*
import com.mahjongscores.core.*
import kotlin.math.abs

@Composable
fun OpeningScreen(m: AppModel, g: Game, s: EditOpening) {
    val t = LocalTr.current
    val ok = s.opening.off(g.rules) == 0L
    Page(t("Scores so far", "目前分數", "目前分数"), m::back, bar = {
        if (!ok) Note(t("The scores so far don't add up yet.", "目前分數尚未平衡。", "目前分数尚未平衡。"), Modifier.padding(8.dp), LocalPalette.current.down)
        Big(t("Save", "儲存", "保存"), ok) { m.back(); m.setOpening(g.id, s.opening) }
    }) {
        item {
            Card(tall = true) {
                Note(t("Enter how things stood before the first hand you recorded here. Hands already recorded are added on top.", "請輸入在此記錄第一鋪之前的情況，已記錄的各鋪會再加上去。", "请输入在此记录第一把之前的情况，已记录的各把会累加在上面。"))
                OpeningFields(g.rules, g.players, s.opening) { s.opening = it }
            }
        }
    }
}

@Composable
fun OpeningFields(r: Rules, names: List<String>, o: Opening, set: (Opening) -> Unit) {
    val t = LocalTr.current
    val cash = r.set == RuleSet.HK || r.set == RuleSet.TW
    val riichi = r.set == RuleSet.RIICHI
    fun score(i: Int, v: Long) = set(o.copy(scores = o.scores.toMutableList().also { it[i] = v }))

    Label(if (cash) t("Won or lost so far", "目前輸贏", "目前输赢") else t("Points so far", "目前分數", "目前分数"))
    if (!riichi) Note(t("Tap + or \u2212 to switch between winning and losing.", "按 + 或 \u2212 切換贏或輸。", "点 + 或 \u2212 切换赢或输。"))
    for (i in 0..3) SignedField(names[i], o.scores[i], if (cash) symbol(r.currency) else null) { score(i, it) }
    val off = o.off(r)
    if (off != 0L) {
        val gap = native(r, abs(off), signed = false)
        Note(if (off > 0) t("The total is $gap too high. Correct a score, or pick a player to take the difference.", "總數多了 $gap。請修正分數，或選一位玩家補足差額。", "总数多了 $gap。请修正分数，或选一位玩家补足差额。")
        else t("The total is $gap too low. Correct a score, or pick a player to take the difference.", "總數少了 $gap。請修正分數，或選一位玩家補足差額。", "总数少了 $gap。请修正分数，或选一位玩家补足差额。"))
        Flow { for (i in 0..3) Quiet(t("Adjust ${names[i]}", "調整 ${names[i]}", "调整 ${names[i]}")) { score(i, o.scores[i] - off) } }
    }

    Label(t("Round now", "現時圈數", "当前圈数"))
    Pick((0..3).map { it to t(windsEn[it], winds[it] + (if (riichi) "場" else "圈"), windsCn[it] + (if (riichi) "场" else "圈")) }, o.turn / 4 % 4) { set(o.copy(turn = it * 4 + o.turn % 4)) }
    Label(t("Dealer now", "現時莊家", "当前庄家"))
    Pick((0..3).map { it to names[it] }, o.turn % 4) { set(o.copy(turn = o.turn / 4 * 4 + it)) }
    if (r.set != RuleSet.MCR) Stepper(if (riichi) t("Honba", "本場", "本场") else t("Times the dealer has stayed", "連莊次數", "连庄次数"), o.streak, 0..30) { set(o.copy(streak = it)) }
    if (riichi) Stepper(t("Riichi sticks on the table", "供託立直棒", "供托立直棒"), o.pot / 1000, 0..20) { set(o.copy(pot = it * 1000)) }
}

/** Phone number pads often lack a minus key, so the sign has its own button. */
@Composable
private fun SignedField(name: String, value: Long, prefix: String?, onChange: (Long) -> Unit) {
    val t = LocalTr.current
    var minus by remember { mutableStateOf(value < 0) }
    LaunchedEffect(value) { if (value != 0L) minus = value < 0 }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Round(if (minus) "\u2212" else "+", if (minus) t("$name is losing. Switch to winning", "$name 輸，切換至贏", "$name 输，切换至赢") else t("$name is winning. Switch to losing", "$name 贏，切換至輸", "$name 赢，切换至输"), true) {
            minus = !minus; onChange(-value)
        }
        NumberField(name, abs(value), prefix, if (prefix != null) 2 else 0, Modifier.weight(1f)) { onChange(if (minus) -it else it) }
    }
}
