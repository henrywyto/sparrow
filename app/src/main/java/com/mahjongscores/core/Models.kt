package com.mahjongscores.core

import kotlinx.serialization.Serializable

@Serializable enum class RuleSet { HK, TW, RIICHI, MCR }

@Serializable enum class HandType { WIN, DRAW, PENALTY }

/**
 * One winner's hand. In pattern mode [picks] holds pattern id -> count.
 * In total mode [total] is what the player typed.
 * [extra] is house-rule faan/tai, dora (Riichi) or flowers (MCR).
 */
@Serializable
data class Win(
    val player: Int,
    val byPattern: Boolean = true,
    val total: Int = 0,
    val fu: Int = 30,
    val yakuman: Int = 0,
    val picks: Map<String, Int> = emptyMap(),
    val extra: Int = 0,
    val open: Boolean = false,
)

/** [discarder] is null for a self-draw. [liable] pays for everybody on a self-draw (包自摸). */
@Serializable
data class Hand(
    val type: HandType,
    val wins: List<Win> = emptyList(),
    val discarder: Int? = null,
    val liable: Int? = null,
    val riichi: Set<Int> = emptySet(),
    val tenpai: Set<Int> = emptySet(),
    val abortive: Boolean = false,
    val offender: Int = 0,
    val penaltyEach: Long = 0,
    val time: Long = 0,
    /** Only in games changed with version 1.2, which could keep old hands on old rules. Null means the game's rules. */
    val rules: Rules? = null,
)

/** Money is always in cents. Riichi and MCR keep points and convert to money with [rate]. */
@Serializable
data class Rules(
    val set: RuleSet = RuleSet.HK,
    val currency: String = "HKD",
    // Hong Kong
    val minFaan: Int = 3,
    val limitFaan: Int = 10,
    /** What a discarder pays, by faan 0..13. */
    val table: List<Long> = hkTable(50, true),
    /** true: the self-draw amount is split between three. false: each loser pays half of it. */
    val splitThree: Boolean = true,
    val roundTo: Long = 10,
    // Taiwanese
    val twBase: Long = 3000,
    val twTai: Long = 1000,
    val dealerTai: Boolean = true,
    // Hong Kong and Taiwanese
    val stayOnDraw: Boolean = true,
    // Riichi
    val start: Int = 25000,
    val ret: Int = 30000,
    val umaHigh: Int = 20,
    val umaLow: Int = 10,
    /** Riichi: cents per 1,000 points. MCR: cents per point. */
    val rate: Long = 500,
) {
    companion object {
        fun default(set: RuleSet) = when (set) {
            RuleSet.MCR -> Rules(set, rate = 100, stayOnDraw = false)
            else -> Rules(set)
        }

        fun default(set: RuleSet, currency: String) = default(set).withStakesFor(currency)
    }
}

fun hkStakes(currency: String) = currency(currency).stakes
fun roundings(currency: String) = currency(currency).roundings

/** Switches currency and starts from sensible stakes for it; every other option is kept. */
fun Rules.withStakesFor(code: String): Rules = currency(code).let {
    copy(currency = code, table = hkTable(it.stake, true), roundTo = it.roundTo, twBase = it.twBase, twTai = it.twTai,
        rate = if (set == RuleSet.MCR) it.perPoint else it.perThousand)
}

/** Switches only the currency sign, keeping every amount as it is. */
fun Rules.relabelled(code: String) = copy(currency = code, roundTo = if (roundTo in roundings(code)) roundTo else roundings(code)[0])

/** New rules partway through: every recorded hand is worked out again under them. */
fun Game.withRules(new: Rules) = copy(rules = new, hands = hands.map { it.copy(rules = null) })

/**
 * Full-payment table for faan 0..13. [chicken] is the 雞糊 stake per share (25, 50 or 100 cents);
 * a discarder covers four shares. Doubles up to 4 faan, then either keeps doubling (辣辣上)
 * or steps up by half each time (半辣上).
 */
fun hkTable(chicken: Long, half: Boolean): List<Long> {
    var v = chicken * 4
    return buildList {
        for (f in 0..13) {
            add(v)
            v = when {
                f < 4 || !half -> v * 2
                f % 2 == 0 -> v * 3 / 2
                else -> v * 4 / 3
            }
        }
    }
}

/** Where things stood when the app joined a game already under way. */
@Serializable
data class Opening(
    /** Cents (HK, TW) or points (Riichi, MCR), in seat order. */
    val scores: List<Long>,
    val turn: Int = 0,
    val streak: Int = 0,
    val pot: Int = 0,
) {
    companion object {
        fun fresh(r: Rules) = Opening(List(4) { if (r.set == RuleSet.RIICHI) r.start.toLong() else 0L })
    }
}

/** How far the scores are from adding up; 0 when they balance. */
fun Opening.off(r: Rules): Long = scores.sum() + pot - if (r.set == RuleSet.RIICHI) 4L * r.start else 0L

@Serializable
data class Game(
    val id: Long,
    val rules: Rules,
    /** In starting seat order: East, South, West, North. */
    val players: List<String>,
    val hands: List<Hand> = emptyList(),
    val ended: Boolean = false,
    val opening: Opening? = null,
    val name: String = "",
    /** Chosen date as yyyy-MM-dd; null means the day the game was started here. */
    val day: String? = null,
) {
    /** For listing games newest first. */
    val sortDay: String get() = day ?: localDay(id)
}

fun localDay(time: Long): String =
    java.time.Instant.ofEpochMilli(time).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()

/** English, Traditional Chinese, Simplified Chinese. */
enum class Lang { EN, HANT, HANS }

/** Hong Kong, Macau and Taiwan read Traditional Chinese unless the script says otherwise. */
fun langOf(l: java.util.Locale) = when {
    l.language != "zh" -> Lang.EN
    l.script == "Hant" || l.script.isEmpty() && l.country in listOf("HK", "MO", "TW") -> Lang.HANT
    else -> Lang.HANS
}

@Serializable enum class Look { LIGHT, DARK, GLASS }

@Serializable
data class AppData(
    val games: List<Game> = emptyList(),
    val look: Look? = null,
    /** Null follows the phone's language. */
    val chinese: Boolean? = null,
    /** Which Chinese, when [chinese] is true. Kept apart so that older versions can still read the file. */
    val simplified: Boolean = false,
    /** Offered first for new games. */
    val currency: String = "HKD",
    /** Last rules used for each rule set, offered again for the next game. */
    val lastRules: Map<RuleSet, Rules> = emptyMap(),
) {
    /** The chosen language, or null to follow the phone. */
    val lang: Lang? get() = chinese?.let { if (!it) Lang.EN else if (simplified) Lang.HANS else Lang.HANT }
}

/**
 * To add a currency: a line in [currencies], and its name in Words.kt. All amounts are in hundredths, even for
 * currencies that only use whole units. The last letter of [symbol] is used alone where space is short.
 */
class Currency(
    val code: String, val symbol: String,
    /** Hong Kong rules: the 雞糊 stakes offered, and the one to start with. */
    val stakes: List<Long>, val stake: Long,
    val roundings: List<Long>, val roundTo: Long,
    val twBase: Long, val twTai: Long,
    /** Riichi: worth of 1,000 points. */
    val perThousand: Long,
    /** Chinese Official: worth of 1 point. */
    val perPoint: Long,
)

val currencies = listOf(
    Currency("HKD", "HK$", listOf(25, 50, 100), 50, listOf(10, 50, 100), 10, 3000, 1000, 500, 100),
    Currency("CNY", "CN¥", listOf(25, 50, 100), 50, listOf(10, 50, 100), 10, 3000, 1000, 500, 100),
    Currency("TWD", "NT$", listOf(100, 200, 500), 200, listOf(100, 500, 1000), 100, 10000, 2000, 2000, 500),
    Currency("JPY", "JP¥", listOf(500, 1000, 2000), 1000, listOf(100, 1000, 5000, 10000), 1000, 60000, 20000, 10000, 2000),
    Currency("GBP", "£", listOf(5, 10, 25), 5, listOf(1, 10, 50, 100), 1, 300, 100, 50, 10),
)

fun currency(code: String) = currencies.firstOrNull { it.code == code } ?: currencies[0]
fun symbol(code: String) = currency(code).symbol

fun money(cents: Long, code: String = "HKD", sign: Boolean = false, short: Boolean = false): String {
    val abs = kotlin.math.abs(cents)
    val whole = "%,d".format(java.util.Locale.US, abs / 100)
    val part = if (abs % 100 == 0L) "" else ".%02d".format(java.util.Locale.US, abs % 100)
    val pre = if (cents < 0) "\u2212" else if (sign && cents > 0) "+" else ""
    return pre + symbol(code).let { if (short) it.takeLast(1) else it } + whole + part
}

fun points(n: Long, sign: Boolean = false): String =
    (if (n < 0) "\u2212" else if (sign && n > 0) "+" else "") + "%,d".format(java.util.Locale.US, kotlin.math.abs(n))
