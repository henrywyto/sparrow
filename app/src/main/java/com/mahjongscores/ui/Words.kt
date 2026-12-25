package com.mahjongscores.ui

import com.mahjongscores.core.*

val winds = listOf("東", "南", "西", "北")
val windsEn = listOf("East", "South", "West", "North")

fun Tr.rules(s: RuleSet) = when (s) {
    RuleSet.HK -> this("Hong Kong", "香港麻雀")
    RuleSet.TW -> this("Taiwanese", "台灣麻雀")
    RuleSet.RIICHI -> this("Japanese Riichi", "日本立直麻雀")
    RuleSet.MCR -> this("Chinese Official", "國標麻雀")
}

fun Tr.rulesNote(s: RuleSet) = when (s) {
    RuleSet.HK -> this("13 tiles, scored in faan", "13張，計番")
    RuleSet.TW -> this("16 tiles, scored in tai", "16張，計台")
    RuleSet.RIICHI -> this("13 tiles, han and fu", "13張，計翻符")
    RuleSet.MCR -> this("13 tiles, 8-point minimum", "13張，8分起和")
}

fun Tr.currency(code: String) = when (code) {
    "GBP" -> this("British pound (£)", "英鎊（£）")
    else -> this("Hong Kong dollar (HK$)", "港幣（HK$）")
}

fun ruleTile(s: RuleSet) = when (s) { RuleSet.HK -> "番"; RuleSet.TW -> "台"; RuleSet.RIICHI -> "立"; RuleSet.MCR -> "國" }

fun Tr.amount(s: RuleSet, n: Int) = when (s) {
    RuleSet.HK -> this("$n faan", "${n}番")
    RuleSet.TW -> this("$n tai", "${n}台")
    RuleSet.RIICHI -> this("$n han", "${n}翻")
    RuleSet.MCR -> this(if (n == 1) "1 point" else "$n points", "${n}分")
}

fun Tr.value(r: Rules, v: Value): String = if (r.set != RuleSet.RIICHI) amount(r.set, v.n) else when {
    v.yakuman > 1 -> this("${v.yakuman}× yakuman", "${v.yakuman}倍役滿")
    v.yakuman == 1 || v.n >= 13 -> this("Yakuman", "役滿")
    v.n >= 5 -> amount(r.set, v.n)
    else -> this("${v.n} han ${v.fu} fu", "${v.n}翻${v.fu}符")
}

fun Tr.round(set: RuleSet, wind: Int, dealer: Int): String =
    if (set == RuleSet.RIICHI) this("${windsEn[wind]} ${dealer + 1}", "${winds[wind]}${dealer + 1}局")
    else this("${windsEn[wind]} round, hand ${dealer + 1}", "${winds[wind]}圈 第${dealer + 1}局")

/** "East 2", "東2" */
fun Tr.short(wind: Int, dealer: Int) = this("${windsEn[wind]} ${dealer + 1}", "${winds[wind]}${dealer + 1}")

fun Tr.streak(set: RuleSet, n: Int): String? = when {
    n == 0 -> null
    set == RuleSet.RIICHI -> this("Honba $n", "${n}本場")
    else -> this("Dealer stays ×$n", "連莊 $n")
}

fun Tr.describe(g: Game, h: Hand, v: List<Value>): String = when (h.type) {
    HandType.DRAW -> if (h.abortive) this("Abortive draw", "途中流局") else this("Draw", "流局")
    HandType.PENALTY -> this("${g.players[h.offender]} paid a penalty", "${g.players[h.offender]} 罰款")
    HandType.WIN -> h.wins.mapIndexed { i, w ->
        val a = g.players[w.player]
        val how = h.discarder?.let { this("$a won off ${g.players[it]}", "$a 食 ${g.players[it]}") } ?: this("$a self-drew", "$a 自摸")
        how + this(", ", "，") + value(g.rules, v[i])
    }.joinToString("\n")
}

/** Scores during play: cents for HK and TW, points for Riichi and MCR. */
fun native(r: Rules, n: Long, signed: Boolean = true) =
    if (r.set == RuleSet.HK || r.set == RuleSet.TW) money(n, r.currency, signed, short = true) else points(n, signed)

fun Tr.title(g: Game) = g.name.ifEmpty { rules(g.rules.set) }

fun locale(zh: Boolean): java.util.Locale = java.util.Locale.forLanguageTag(if (zh) "zh-Hant-HK" else "en-GB")

fun Tr.day(iso: String): String =
    java.time.LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofPattern(if (zh) "yyyy年M月d日" else "d MMM yyyy", locale(zh)))

fun Tr.dayShort(g: Game): String =
    java.time.LocalDate.parse(g.sortDay).format(java.time.format.DateTimeFormatter.ofPattern(if (zh) "M月d日" else "d MMM", locale(zh)))

/** The chosen date, or when the game was started. */
fun Tr.date(g: Game): String = g.day?.let { day(it) }
    ?: java.text.SimpleDateFormat(if (zh) "yyyy年M月d日 HH:mm" else "d MMM yyyy, HH:mm", locale(zh)).format(java.util.Date(g.id))

/** Second line under a game's title: the rules, unless the title already says them, and the date. */
fun Tr.under(g: Game) = if (g.name.isEmpty()) date(g) else rules(g.rules.set) + this(", ", "，") + date(g)
