package com.mahjongscores.core

enum class When { ANY, SELF_DRAW, DISCARD }

/**
 * A scoring pattern. The Traditional Chinese name doubles as the id; [cn] is the Simplified one.
 * [excludes] lists patterns that are already counted in this one, or can't occur with it.
 */
class Pattern(
    val zh: String,
    val cn: String,
    val en: String,
    val value: Int,
    excludes: String = "",
    val max: Int = 1,
    /** Riichi: value of an open hand; 0 means closed hands only. */
    val open: Int = value,
    val whenWon: When = When.ANY,
    val yakuman: Boolean = false,
) {
    val id get() = zh
    val excludes: Set<String> = excludes.split(' ').filter { it.isNotEmpty() }.toSet()
}

private const val HONOURS = "番子刻 門風刻 圈風刻"
private const val HK_FLOWERS = "無花 正花 一台花"

val hkPatterns = listOf(
    Pattern("平胡", "平胡", "All chows", 1),
    Pattern("門前清", "门前清", "Concealed hand", 1),
    Pattern("番子刻", "番子刻", "Dragon pung", 1, max = 2),
    Pattern("門風刻", "门风刻", "Seat wind pung", 1),
    Pattern("圈風刻", "圈风刻", "Round wind pung", 1),
    Pattern("無花", "无花", "No flowers", 1),
    Pattern("正花", "正花", "Own flower", 1, "無花", max = 2),
    Pattern("一台花", "一台花", "Full flower set", 2, "無花", max = 2),
    Pattern("搶槓", "抢杠", "Robbing a kong", 1, whenWon = When.DISCARD),
    Pattern("槓上開花", "杠上开花", "Win on a kong draw", 1, whenWon = When.SELF_DRAW),
    Pattern("海底撈月", "海底捞月", "Win on the last tile", 1),
    Pattern("對對胡", "对对胡", "All pungs", 3, "平胡 七對子"),
    Pattern("混一色", "混一色", "Mixed one suit", 3),
    Pattern("花胡", "花胡", "Seven flowers", 3, "$HK_FLOWERS 大花胡"),
    Pattern("七對子", "七对子", "Seven pairs", 4, "平胡 對對胡 $HONOURS"),
    Pattern("花么九", "花幺九", "Mixed terminals and honours", 4, "平胡 對對胡 七對子"),
    Pattern("小三元", "小三元", "Small three dragons", 5, "平胡 番子刻 七對子"),
    Pattern("小四喜", "小四喜", "Small four winds", 6, "平胡 混一色 七對子"),
    Pattern("清一色", "清一色", "Pure one suit", 7, "混一色 花么九 小三元 小四喜 $HONOURS"),
    Pattern("大三元", "大三元", "Big three dragons", 8, "平胡 番子刻 小三元 七對子"),
    Pattern("坎坎胡", "坎坎胡", "Four concealed pungs", 8, "平胡 對對胡 門前清 七對子"),
    Pattern("大花胡", "大花胡", "Eight flowers", 8, HK_FLOWERS),
    Pattern("字一色", "字一色", "All honours", 10, "平胡 對對胡 混一色 清一色 花么九 七對子"),
    Pattern("清么九", "清幺九", "All terminals", 10, "平胡 對對胡 混一色 清一色 花么九 七對子 $HONOURS"),
    Pattern("九子連環", "九子连环", "Nine gates", 10, "平胡 對對胡 混一色 清一色 花么九 七對子 門前清 $HONOURS"),
    Pattern("十三么", "十三幺", "Thirteen orphans", 13, "平胡 對對胡 混一色 清一色 花么九 七對子 門前清 $HONOURS"),
    Pattern("大四喜", "大四喜", "Big four winds", 13, "平胡 對對胡 混一色 清一色 小四喜 花么九 七對子 門風刻 圈風刻"),
    Pattern("十八羅漢", "十八罗汉", "Four kongs", 13, "平胡 對對胡 七對子"),
    Pattern("天胡", "天胡", "Heavenly hand", 13, "門前清 地胡", whenWon = When.SELF_DRAW),
    Pattern("地胡", "地胡", "Earthly hand", 13, "門前清"),
)

val twPatterns = listOf(
    Pattern("門清", "门清", "Concealed hand", 1),
    Pattern("不求", "不求", "Concealed self-draw bonus", 1, "全求人 半求人", whenWon = When.SELF_DRAW),
    Pattern("三元牌", "三元牌", "Dragon pung", 1, max = 2),
    Pattern("門風刻", "门风刻", "Seat wind pung", 1),
    Pattern("圈風刻", "圈风刻", "Round wind pung", 1),
    Pattern("正花", "正花", "Own flower", 1, max = 2),
    Pattern("獨聽", "独听", "Single wait", 1),
    Pattern("搶槓", "抢杠", "Robbing a kong", 1, whenWon = When.DISCARD),
    Pattern("槓上開花", "杠上开花", "Win on a kong draw", 1, whenWon = When.SELF_DRAW),
    Pattern("海底撈月", "海底捞月", "Last-tile self-draw", 1, whenWon = When.SELF_DRAW),
    Pattern("河底撈魚", "河底捞鱼", "Last-tile discard", 1, whenWon = When.DISCARD),
    Pattern("半求人", "半求人", "Four open sets, self-draw", 1, "門清 不求 獨聽", whenWon = When.SELF_DRAW),
    Pattern("全求人", "全求人", "Four open sets, on discard", 2, "門清 獨聽", whenWon = When.DISCARD),
    Pattern("平胡", "平胡", "All chows", 2, "三元牌 門風刻 圈風刻", whenWon = When.DISCARD),
    Pattern("花槓", "花杠", "Full flower set", 2, max = 2),
    Pattern("三暗刻", "三暗刻", "Three concealed pungs", 2, "平胡"),
    Pattern("碰碰胡", "碰碰胡", "All pungs", 4, "平胡"),
    Pattern("湊一色", "混一色", "Mixed one suit", 4),
    Pattern("小三元", "小三元", "Small three dragons", 4, "平胡 三元牌"),
    Pattern("地聽", "地听", "Ready within first turns", 4, "門清 不求"),
    Pattern("四暗刻", "四暗刻", "Four concealed pungs", 5, "平胡 三暗刻"),
    Pattern("清一色", "清一色", "Pure one suit", 8, "湊一色 小三元 三元牌 門風刻 圈風刻"),
    Pattern("大三元", "大三元", "Big three dragons", 8, "平胡 三元牌 小三元"),
    Pattern("小四喜", "小四喜", "Small four winds", 8, "平胡 門風刻 圈風刻"),
    Pattern("五暗刻", "五暗刻", "Five concealed pungs", 8, "平胡 三暗刻 四暗刻 碰碰胡 門清 不求"),
    Pattern("天聽", "天听", "Ready on the deal", 8, "門清 不求 地聽"),
    Pattern("七搶一", "七抢一", "Seven flowers rob one", 8, "正花 花槓"),
    Pattern("八仙過海", "八仙过海", "Eight flowers", 8, "正花 花槓 七搶一"),
    Pattern("大四喜", "大四喜", "Big four winds", 16, "平胡 小四喜 門風刻 圈風刻"),
    Pattern("字一色", "字一色", "All honours", 16, "平胡 湊一色 清一色 碰碰胡"),
    Pattern("地胡", "地胡", "Earthly hand", 16, "門清 不求 天聽 地聽", whenWon = When.SELF_DRAW),
    Pattern("天胡", "天胡", "Heavenly hand", 24, "門清 不求 天聽 地聽 地胡 獨聽", whenWon = When.SELF_DRAW),
)

private const val Y = "立直 雙立直 一發"
private fun yakuman(zh: String, cn: String, en: String, open: Boolean, ex: String = "", w: When = When.ANY) =
    Pattern(zh, cn, en, 1, ex, open = if (open) 1 else 0, whenWon = w, yakuman = true)

val riichiPatterns = listOf(
    Pattern("立直", "立直", "Riichi", 1, open = 0),
    Pattern("一發", "一发", "Ippatsu", 1, open = 0),
    Pattern("平和", "平和", "Pinfu", 1, "役牌 場風 自風", open = 0),
    Pattern("斷么九", "断幺九", "Tanyao", 1, "役牌 場風 自風"),
    Pattern("一盃口", "一杯口", "Iipeikou", 1, open = 0),
    Pattern("役牌", "役牌", "Dragon yakuhai", 1, max = 3),
    Pattern("場風", "场风", "Round wind", 1),
    Pattern("自風", "自风", "Seat wind", 1),
    Pattern("嶺上開花", "岭上开花", "Rinshan kaihou", 1, "海底撈月", whenWon = When.SELF_DRAW),
    Pattern("槍槓", "抢杠", "Chankan", 1, "河底撈魚", whenWon = When.DISCARD),
    Pattern("海底撈月", "海底捞月", "Haitei", 1, "一發", whenWon = When.SELF_DRAW),
    Pattern("河底撈魚", "河底捞鱼", "Houtei", 1, whenWon = When.DISCARD),
    Pattern("雙立直", "双立直", "Double riichi", 2, "立直", open = 0),
    Pattern("三色同順", "三色同顺", "Sanshoku doujun", 2, open = 1),
    Pattern("一氣通貫", "一气通贯", "Ittsuu", 2, "三色同順 斷么九", open = 1),
    Pattern("混全帶么九", "混全带幺九", "Chanta", 2, "斷么九 一氣通貫", open = 1),
    Pattern("三色同刻", "三色同刻", "Sanshoku doukou", 2, "平和 三色同順 一氣通貫"),
    Pattern("對對和", "对对和", "Toitoi", 2, "平和 一盃口 三色同順 一氣通貫 混全帶么九"),
    Pattern("三暗刻", "三暗刻", "Sanankou", 2, "平和 一盃口 三色同順 一氣通貫"),
    Pattern("三槓子", "三杠子", "Sankantsu", 2, "平和 一盃口 三色同順 一氣通貫"),
    Pattern("小三元", "小三元", "Shousangen", 2, "平和 斷么九"),
    Pattern("混老頭", "混老头", "Honroutou", 2, "平和 斷么九 一盃口 混全帶么九 三色同順 一氣通貫"),
    Pattern("七對子", "七对子", "Chiitoitsu", 2, "平和 一盃口 役牌 場風 自風 三色同順 一氣通貫 混全帶么九 三色同刻 對對和 三暗刻 三槓子 小三元", open = 0),
    Pattern("混一色", "混一色", "Honitsu", 3, "三色同順 三色同刻", open = 2),
    Pattern("純全帶么九", "纯全带幺九", "Junchan", 3, "混全帶么九 斷么九 混一色 役牌 場風 自風 對對和 混老頭 七對子", open = 2),
    Pattern("二盃口", "两杯口", "Ryanpeikou", 3, "一盃口 七對子 對對和 三暗刻 三槓子", open = 0),
    Pattern("清一色", "清一色", "Chinitsu", 6, "混一色 役牌 場風 自風 三色同順 三色同刻 混全帶么九 混老頭 小三元", open = 5),
    yakuman("國士無雙", "国士无双", "Kokushi musou", false),
    yakuman("四暗刻", "四暗刻", "Suuankou", false),
    yakuman("九蓮寶燈", "九莲宝灯", "Chuuren poutou", false),
    yakuman("天和", "天和", "Tenhou", false, w = When.SELF_DRAW),
    yakuman("地和", "地和", "Chiihou", false, "天和", When.SELF_DRAW),
    yakuman("大三元", "大三元", "Daisangen", true),
    yakuman("小四喜", "小四喜", "Shousuushii", true),
    yakuman("大四喜", "大四喜", "Daisuushii", true, "小四喜"),
    yakuman("字一色", "字一色", "Tsuuiisou", true),
    yakuman("綠一色", "绿一色", "Ryuuiisou", true),
    yakuman("清老頭", "清老头", "Chinroutou", true),
    yakuman("四槓子", "四杠子", "Suukantsu", true),
)

private const val SELF = "不求人"
val mcrPatterns = listOf(
    Pattern("一般高", "一般高", "Pure double chow", 1, max = 2),
    Pattern("喜相逢", "喜相逢", "Mixed double chow", 1, max = 2),
    Pattern("連六", "连六", "Short straight", 1, max = 2),
    Pattern("老少副", "老少副", "Two terminal chows", 1, max = 2),
    Pattern("么九刻", "幺九刻", "Pung of terminals or honours", 1, max = 4),
    Pattern("明槓", "明杠", "Melded kong", 1),
    Pattern("缺一門", "缺一门", "One voided suit", 1),
    Pattern("無字", "无字", "No honours", 1),
    Pattern("邊張", "边张", "Edge wait", 1),
    Pattern("嵌張", "坎张", "Closed wait", 1, "邊張"),
    Pattern("單釣將", "单钓将", "Single wait", 1, "邊張 嵌張"),
    Pattern("箭刻", "箭刻", "Dragon pung", 2),
    Pattern("圈風刻", "圈风刻", "Prevalent wind", 2),
    Pattern("門風刻", "门风刻", "Seat wind", 2),
    Pattern("門前清", "门前清", "Concealed hand", 2, whenWon = When.DISCARD),
    Pattern("平和", "平和", "All chows", 2, "無字 么九刻 箭刻 圈風刻 門風刻"),
    Pattern("四歸一", "四归一", "Tile hog", 2, max = 3),
    Pattern("雙同刻", "双同刻", "Double pung", 2, max = 2),
    Pattern("雙暗刻", "双暗刻", "Two concealed pungs", 2, "平和"),
    Pattern("暗槓", "暗杠", "Concealed kong", 2),
    Pattern("斷么", "断幺", "All simples", 2, "無字 么九刻 老少副"),
    Pattern("全帶么", "全带幺", "Outside hand", 4, "斷么"),
    Pattern("不求人", "不求人", "Fully concealed hand", 4, whenWon = When.SELF_DRAW),
    Pattern("雙明槓", "双明杠", "Two melded kongs", 4, "明槓 平和"),
    Pattern("和絕張", "和绝张", "Last tile of its kind", 4),
    Pattern("碰碰和", "碰碰和", "All pungs", 6, "平和"),
    Pattern("混一色", "混一色", "Half flush", 6, "缺一門"),
    Pattern("三色三步高", "三色三步高", "Mixed shifted chows", 6),
    Pattern("五門齊", "五门齐", "All types", 6, "缺一門 無字 混一色"),
    Pattern("全求人", "全求人", "Melded hand", 6, "單釣將", whenWon = When.DISCARD),
    Pattern("雙暗槓", "双暗杠", "Two concealed kongs", 6, "暗槓 雙暗刻 平和"),
    Pattern("雙箭刻", "双箭刻", "Two dragon pungs", 6, "箭刻 平和"),
    Pattern("花龍", "花龙", "Mixed straight", 8),
    Pattern("推不倒", "推不倒", "Reversible tiles", 8, "缺一門"),
    Pattern("三色三同順", "三色三同顺", "Mixed triple chow", 8, "喜相逢"),
    Pattern("三色三節高", "三色三节高", "Mixed shifted pungs", 8, "平和"),
    Pattern("無番和", "无番和", "Chicken hand", 8),
    Pattern("妙手回春", "妙手回春", "Last tile draw", 8, whenWon = When.SELF_DRAW),
    Pattern("海底撈月", "海底捞月", "Last tile claim", 8, whenWon = When.DISCARD),
    Pattern("槓上開花", "杠上开花", "Out with replacement tile", 8, whenWon = When.SELF_DRAW),
    Pattern("搶槓和", "抢杠和", "Robbing the kong", 8, "和絕張", whenWon = When.DISCARD),
    Pattern("全不靠", "全不靠", "Lesser honours and knitted tiles", 12, "五門齊 $SELF 單釣將 門前清 平和"),
    Pattern("組合龍", "组合龙", "Knitted straight", 12),
    Pattern("大於五", "大于五", "Upper four", 12, "無字"),
    Pattern("小於五", "小于五", "Lower four", 12, "無字"),
    Pattern("三風刻", "三风刻", "Big three winds", 12, "平和"),
    Pattern("清龍", "清龙", "Pure straight", 16, "連六 老少副"),
    Pattern("三色雙龍會", "三色双龙会", "Three-suited terminal chows", 16, "喜相逢 老少副 無字 平和"),
    Pattern("一色三步高", "一色三步高", "Pure shifted chows", 16),
    Pattern("全帶五", "全带五", "All fives", 16, "斷么 無字"),
    Pattern("三同刻", "三同刻", "Triple pung", 16, "雙同刻 平和"),
    Pattern("三暗刻", "三暗刻", "Three concealed pungs", 16, "雙暗刻 平和"),
    Pattern("七對", "七对", "Seven pairs", 24, "$SELF 門前清 單釣將 平和 碰碰和"),
    Pattern("七星不靠", "七星不靠", "Greater honours and knitted tiles", 24, "全不靠 五門齊 $SELF 單釣將 門前清 平和"),
    Pattern("全雙刻", "全双刻", "All even pungs", 24, "碰碰和 斷么 無字 平和"),
    Pattern("清一色", "清一色", "Full flush", 24, "混一色 缺一門 無字"),
    Pattern("一色三同順", "一色三同顺", "Pure triple chow", 24, "一般高"),
    Pattern("一色三節高", "一色三节高", "Pure shifted pungs", 24, "平和"),
    Pattern("全大", "全大", "Upper tiles", 24, "大於五 無字"),
    Pattern("全中", "全中", "Middle tiles", 24, "斷么 無字"),
    Pattern("全小", "全小", "Lower tiles", 24, "小於五 無字"),
    Pattern("一色四步高", "一色四步高", "Four pure shifted chows", 32, "一色三步高 連六 老少副"),
    Pattern("三槓", "三杠", "Three kongs", 32, "明槓 雙明槓 平和"),
    Pattern("混么九", "混幺九", "All terminals and honours", 32, "碰碰和 么九刻 全帶么 平和"),
    Pattern("一色四同順", "一色四同顺", "Quadruple chow", 48, "一色三同順 一般高 四歸一 一色三節高"),
    Pattern("一色四節高", "一色四节高", "Four pure shifted pungs", 48, "一色三節高 一色三同順 碰碰和 平和"),
    Pattern("清么九", "清幺九", "All terminals", 64, "碰碰和 么九刻 全帶么 混么九 無字 雙同刻 平和"),
    Pattern("小四喜", "小四喜", "Little four winds", 64, "三風刻 么九刻 平和"),
    Pattern("小三元", "小三元", "Little three dragons", 64, "箭刻 雙箭刻 平和"),
    Pattern("字一色", "字一色", "All honours", 64, "碰碰和 么九刻 全帶么 混么九 混一色 缺一門 平和"),
    Pattern("四暗刻", "四暗刻", "Four concealed pungs", 64, "碰碰和 三暗刻 雙暗刻 門前清 $SELF 平和"),
    Pattern("一色雙龍會", "一色双龙会", "Pure terminal chows", 64, "七對 清一色 平和 一般高 老少副 缺一門 無字"),
    Pattern("大四喜", "大四喜", "Big four winds", 88, "三風刻 小四喜 碰碰和 圈風刻 門風刻 么九刻 平和"),
    Pattern("大三元", "大三元", "Big three dragons", 88, "箭刻 雙箭刻 小三元 平和"),
    Pattern("綠一色", "绿一色", "All green", 88, "混一色 缺一門"),
    Pattern("九蓮寶燈", "九莲宝灯", "Nine gates", 88, "清一色 $SELF 門前清 么九刻 無字 缺一門 混一色"),
    Pattern("四槓", "四杠", "Four kongs", 88, "三槓 雙明槓 明槓 雙暗槓 暗槓 碰碰和 單釣將 平和"),
    Pattern("連七對", "连七对", "Seven shifted pairs", 88, "七對 清一色 $SELF 單釣將 門前清 缺一門 無字 混一色"),
    Pattern("十三么", "十三幺", "Thirteen orphans", 88, "五門齊 $SELF 單釣將 門前清 混么九"),
)

fun patternsFor(set: RuleSet) = when (set) {
    RuleSet.HK -> hkPatterns
    RuleSet.TW -> twPatterns
    RuleSet.RIICHI -> riichiPatterns
    RuleSet.MCR -> mcrPatterns
}

private val byId = RuleSet.entries.associateWith { s -> patternsFor(s).associateBy { it.id } }

fun pattern(set: RuleSet, id: String): Pattern? = byId.getValue(set)[id]

fun Pattern.usable(selfDraw: Boolean, openHand: Boolean) =
    (whenWon == When.ANY || (whenWon == When.SELF_DRAW) == selfDraw) && !(openHand && open == 0)

fun blocked(set: RuleSet, picks: Map<String, Int>, id: String): Boolean =
    picks.keys.any { it != id && pattern(set, it)?.excludes?.contains(id) == true }

/** Tap behaviour: add one, up to the maximum, then back to none. */
fun toggle(set: RuleSet, picks: Map<String, Int>, p: Pattern): Map<String, Int> {
    val n = picks[p.id] ?: 0
    if (n >= p.max) {
        val out = picks - p.id
        return if (set == RuleSet.RIICHI && p.id in listOf("立直", "雙立直")) out - "一發" else out
    }
    var out = picks.filterKeys { it !in p.excludes } + (p.id to n + 1)
    if (set == RuleSet.RIICHI && p.id == "一發" && Y.split(' ').take(2).none { it in out }) out = out + ("立直" to 1)
    return out
}
