package com.mahjongscores.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahjongscores.*
import com.mahjongscores.core.*

@Composable
fun NewGameScreen(m: AppModel, s: NewGame) {
    val t = LocalTr.current
    val p = LocalPalette.current
    val r = s.rules
    val names = s.names.mapIndexed { i, n -> n.trim().ifEmpty { t("Player ${i + 1}", "玩家${i + 1}", "玩家${i + 1}") } }
    val twins = names.toSet().size < 4
    val known = remember(m.data.games) { m.data.games.flatMap { it.players }.distinct().take(12) }
    val problem = when {
        twins -> t("Two players have the same name. Give each a different one.", "有兩位玩家同名，請改用不同名稱。", "有两位玩家同名，请改用不同名称。")
        s.late && s.opening.off(r) != 0L -> t("The scores so far don't add up yet.", "目前分數尚未平衡。", "目前分数尚未平衡。")
        else -> t.problem(r)
    }
    Page(t("New game", "開新局", "开新局"), m::back, bar = {
        if (problem != null) Note(problem, Modifier.padding(8.dp), p.down)
        Big(t("Start game", "開始", "开始"), problem == null) { m.start(names, r, s.opening.takeIf { s.late }, s.name, s.day) }
    }) {
        item { DetailsCard(s.name, s.day, null, { s.name = it }, { s.day = it }) }
        item {
            Card(t("Rules", "玩法", "玩法")) {
                RuleSet.entries.forEach { set ->
                    val on = set == r.set
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .border(if (on) 2.dp else 1.dp, if (on) p.accent else p.line, RoundedCornerShape(14.dp))
                            .selectable(on, role = Role.RadioButton) { if (!on) { s.rules = m.rulesFor(set, r.currency); s.opening = Opening.fresh(s.rules) } }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Tile(ruleTile(set), 34.dp, if (on) tileRed else tileGreen)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(t.rules(set), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Note(t.rulesNote(set))
                        }
                    }
                }
            }
        }
        item {
            Card(t("Players, in seat order", "玩家（按座位次序）", "玩家（按座位次序）")) {
                for (i in 0..3) Row(verticalAlignment = Alignment.CenterVertically) {
                    Tile(winds[i], 34.dp)
                    OutlinedTextField(
                        s.names[i], { v -> s.names = s.names.toMutableList().also { it[i] = v.take(16) } },
                        Modifier.weight(1f).padding(start = 12.dp),
                        label = { Text(if (i == 0) t("East, first dealer", "東，起莊", "东，起庄") else t(windsEn[i], winds[i], windsCn[i])) },
                        placeholder = { Text(t("Player ${i + 1}", "玩家${i + 1}", "玩家${i + 1}")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = if (i < 3) ImeAction.Next else ImeAction.Done),
                        shape = RoundedCornerShape(14.dp), colors = fieldColors(),
                    )
                }
                val spare = known.filter { it !in s.names }
                val empty = s.names.indexOfFirst { it.isBlank() }
                if (spare.isNotEmpty() && empty >= 0) {
                    Note(t("Played before", "曾經同枱", "以前一起打过"))
                    Flow { spare.forEach { n -> Chip(n, false) { s.names = s.names.toMutableList().also { it[empty] = n } } } }
                }
            }
        }
        item {
            Card(tall = true) {
                SwitchRow(t("Already playing?", "牌局已經開始？", "牌局已经开始？"), s.late) { s.late = it }
                Note(t("Turn this on to enter the scores and round so far.", "開啟後可輸入目前分數及圈數。", "开启后可输入目前分数和圈数。"))
                if (s.late) OpeningFields(r, names, s.opening) { s.opening = it }
            }
        }
        item {
            Card(t("Currency", "貨幣", "货币")) {
                Pick(currencies.map { it.code to t.currency(it.code) }, r.currency) { if (it != r.currency) s.rules = r.withStakesFor(it) }
            }
        }
        item {
            RulesCard(r) {
                if (it.start != r.start) s.opening = Opening.fresh(it)
                s.rules = it
            }
        }
    }
}

/** [started] is when the game was started here, or null for a new game. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailsCard(name: String, day: String?, started: Long?, onName: (String) -> Unit, onDay: (String?) -> Unit) {
    val t = LocalTr.current
    val p = LocalPalette.current
    var picking by remember { mutableStateOf(false) }
    val shown = day ?: localDay(started ?: System.currentTimeMillis())
    Card(t("Name and date", "名稱及日期", "名称和日期")) {
        OutlinedTextField(
            name, { onName(it.take(40)) }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(t("Game name (optional)", "牌局名稱（可留空）", "牌局名称（可留空）")) },
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            shape = RoundedCornerShape(14.dp), colors = fieldColors(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.day(shown), Modifier.weight(1f), fontSize = 16.sp)
            Quiet(t("Change date", "更改日期", "更改日期")) { picking = true }
        }
    }
    if (picking) {
        // The picker works in UTC midnights, so convert plain dates both ways without time zones.
        val state = remember {
            DatePickerState(locale(t.lang), java.time.LocalDate.parse(shown).toEpochDay() * 86_400_000L)
        }
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { ms ->
                        val d = java.time.LocalDate.ofEpochDay(Math.floorDiv(ms, 86_400_000L)).toString()
                        if (d != shown) onDay(d)
                    }
                    picking = false
                }) { Text(t("OK", "確定", "确定"), color = p.accent) }
            },
            dismissButton = { TextButton({ picking = false }) { Text(t("Cancel", "取消", "取消"), color = p.accent) } },
        ) { DatePicker(state, title = null, headline = null, showModeToggle = false) }
    }
}

private fun Tr.problem(r: Rules): String? = when {
    r.set == RuleSet.HK && (r.minFaan..r.limitFaan).any { r.table[it] == 0L } -> this("Every faan needs an amount above zero.", "每個番數的金額都必須大於零。", "每个番数的金额都必须大于零。")
    r.set in listOf(RuleSet.RIICHI, RuleSet.MCR) && r.rate == 0L -> this("Set what the points are worth.", "請設定分數兌換金額。", "请设置分数兑换金额。")
    else -> null
}

@Composable
fun EditGameScreen(m: AppModel, g: Game, s: EditGame) {
    val t = LocalTr.current
    val r = s.rules
    val problem = t.problem(r)
    val newRules = !g.ended && r != g.rules
    val newDetails = s.name.trim() != g.name || s.day != g.day
    Page(t("Edit game", "修改牌局", "修改牌局"), m::back, bar = {
        if (problem != null) Note(problem, Modifier.padding(8.dp), LocalPalette.current.down)
        Big(t("Save changes", "儲存修改", "保存修改"), problem == null && (newRules || newDetails)) {
            m.back()
            if (newDetails) m.setDetails(g.id, s.name, s.day)
            if (newRules) m.setRules(g.id, r)
        }
    }) {
        item { DetailsCard(s.name, s.day, g.id, { s.name = it }, { s.day = it }) }
        if (g.ended) return@Page
        if (g.hands.any { it.rules != null }) item {
            Card(t("Some hands use earlier rules", "部分牌仍用舊細則", "部分牌仍用旧细则")) {
                Note(t("They were recorded before the last rule change. Work them out again with this game's saved rules?", "這些牌在上次更改細則前記錄。要用此牌局已儲存的細則重新計算嗎？", "这些牌在上次更改细则前记录。要用此牌局已保存的细则重新计算吗？"))
                Quiet(t("Update every hand", "更新所有牌", "更新所有牌"), Modifier.fillMaxWidth()) { m.setRules(g.id, g.rules) }
            }
        }
        if (g.hands.isNotEmpty()) item {
            Note(t("Rule changes apply to every hand recorded here, including past ones. ", "更改細則會套用至所有已記錄的牌，包括之前各鋪。", "更改细则会影响所有已记录的牌，包括之前的各把。") +
                (if (g.opening != null) t("Scores from before using the app stay the same.", "使用程式前的分數不變。", "使用本应用前的分数不变。") else ""), Modifier.wide().padding(horizontal = 4.dp))
        }
        item { RulesCard(r, inGame = true) { s.rules = it } }
        item {
            Card(t("Currency", "貨幣", "货币")) {
                Pick(currencies.map { it.code to t.currency(it.code) }, r.currency) { s.rules = r.relabelled(it) }
                Note(t("This changes the sign for the whole game. Amounts aren't converted.", "只會更改整場牌局的貨幣符號，金額不會換算。", "只会更改整场牌局的货币符号，金额不会换算。"))
            }
        }
    }
}

@Composable
private fun RulesCard(r: Rules, inGame: Boolean = false, set: (Rules) -> Unit) {
    val t = LocalTr.current
    val sym = symbol(r.currency)
    Card(t("Stakes and options", "注碼及細則", "底注和细则"), tall = true) {
        when (r.set) {
            RuleSet.HK -> {
                val named = mapOf(25L to t("Quarter (二五雞)", "二五雞", "二五鸡"), 50L to t("Half (五一)", "五一", "五一"), 100L to t("One-two (一二蚊)", "一二蚊", "一二蚊"))
                val presets = hkStakes(r.currency).map { c ->
                    val three = money(hkTable(c, true)[3], r.currency)
                    c to (named[c].takeIf { r.currency == "HKD" } ?: t("$three at 3 faan", "3番 $three", "3番 $three"))
                }
                val found = currencies.flatMap { hkStakes(it.code) }.firstNotNullOfOrNull { c ->
                    listOf(true, false).firstOrNull { hkTable(c, it) == r.table }?.let { c to it }
                }
                var half by remember { mutableStateOf(found?.second ?: true) }
                var editing by remember { mutableStateOf(false) }
                Pick(presets, found?.first ?: 0L) { set(r.copy(table = hkTable(it, half))) }
                Pick(listOf(true to t("Slower rise after 4 faan (半辣上)", "半辣上", "半辣上"), false to t("Double every faan (辣辣上)", "辣辣上", "辣辣上")), if (found == null) null else half) {
                    half = it!!; set(r.copy(table = hkTable(found?.first ?: hkStakes(r.currency)[0], half)))
                }
                Stepper(t("Minimum to win", "起糊", "起胡"), r.minFaan, 0..minOf(8, r.limitFaan), show = { t.amount(r.set, it) }) { set(r.copy(minFaan = it)) }
                Stepper(t("Limit", "封頂（爆棚）", "封顶"), r.limitFaan, maxOf(5, r.minFaan)..13, show = { t.amount(r.set, it) }) { set(r.copy(limitFaan = it)) }
                Label(t("What the discarder pays", "出銃所付金額", "点炮者付的金额"))
                for (row in (r.minFaan..r.limitFaan).chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (f in row) if (editing) NumberField(t.amount(r.set, f), r.table[f], sym, modifier = Modifier.weight(1f)) { v ->
                        set(r.copy(table = r.table.toMutableList().also { it[f] = v }))
                    } else Row(Modifier.weight(1f)) {
                        Note(t.amount(r.set, f), Modifier.weight(1f)); Text(money(r.table[f], r.currency), fontSize = 15.sp, style = figures, fontWeight = FontWeight.Medium)
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
                Quiet(if (editing) t("Done editing", "完成", "完成") else t("Edit amounts", "自訂金額", "自定义金额"), Modifier.fillMaxWidth()) { editing = !editing }
                Label(t("Self-draw", "自摸", "自摸"))
                Pick(listOf(true to t("Split between three", "金額三家平分", "金额三家平分"), false to t("Each pays half", "三家各付一半", "三家各付一半")), r.splitThree) { set(r.copy(splitThree = it)) }
                val eg = minOf(8, r.limitFaan)
                Note(t(
                    "A self-draw adds 1 faan. At $eg faan in total, each of the other three pays ${money(hkSelfDrawShare(r, eg), r.currency)}.",
                    "自摸加1番。合共${eg}番時，三家各付 ${money(hkSelfDrawShare(r, eg), r.currency)}。", "自摸加1番。合计${eg}番时，三家各付 ${money(hkSelfDrawShare(r, eg), r.currency)}。"))
                Label(t("Round each share to", "每份調整至最接近", "每份取整到"))
                Pick(roundings(r.currency).map { it to money(it, r.currency) }, r.roundTo) { set(r.copy(roundTo = it)) }
                SwitchRow(t("Dealer stays after a draw", "流局連莊", "流局连庄"), r.stayOnDraw) { set(r.copy(stayOnDraw = it)) }
            }
            RuleSet.TW -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField(t("Base", "底", "底"), r.twBase, sym, modifier = Modifier.weight(1f)) { set(r.copy(twBase = it)) }
                    NumberField(t("Each tai", "每台", "每台"), r.twTai, sym, modifier = Modifier.weight(1f)) { set(r.copy(twTai = it)) }
                }
                Note(t("The discarder pays in full. On a self-draw each of the other three pays base plus tai, with 1 tai added.", "出銃者獨付。自摸加1台，三家各付底加台。", "点炮者一人付。自摸加1台，三家各付底加台。"))
                SwitchRow(t("Add dealer tai (1, plus 2 for each repeat)", "計莊家台（連N拉N）", "计庄家台（连N拉N）"), r.dealerTai) { set(r.copy(dealerTai = it)) }
                SwitchRow(t("Dealer stays after a draw", "流局連莊", "流局连庄"), r.stayOnDraw) { set(r.copy(stayOnDraw = it)) }
            }
            RuleSet.RIICHI -> {
                NumberField(t("Worth of 1,000 points", "每1,000點", "每1,000点"), r.rate, sym, modifier = Modifier.fillMaxWidth()) { set(r.copy(rate = it)) }
                // Changing the starting points partway through would break the running total.
                if (!inGame) Label(t("Starting and return points", "原點及返點", "原点和返点"))
                if (!inGame) Pick(listOf(25000 to 30000, 25000 to 25000, 30000 to 30000).map { it to "${points(it.first.toLong())} / ${points(it.second.toLong())}" }, r.start to r.ret) { set(r.copy(start = it.first, ret = it.second)) }
                Label(t("Placement bonus (uma)", "順位馬", "顺位马"))
                Pick(listOf(0 to 0, 5 to 10, 10 to 20, 10 to 30).map { it to if (it.second == 0) t("None", "無", "无") else "${it.first}\u2013${it.second}" }, r.umaLow to r.umaHigh) { set(r.copy(umaLow = it.first, umaHigh = it.second)) }
            }
            RuleSet.MCR -> {
                NumberField(t("Worth of 1 point", "每分", "每分"), r.rate, sym, modifier = Modifier.fillMaxWidth()) { set(r.copy(rate = it)) }
                Note(t("Each loser pays 8 points. The discarder, or everyone on a self-draw, also pays the value of the hand. The deal passes every hand.", "輸家各付底分8分；出銃者（或自摸時三家）另付和牌分數。每鋪過莊。", "输家各付底分8分；点炮者（或自摸时三家）另付和牌分数。每把换庄。"))
            }
        }
    }
}
