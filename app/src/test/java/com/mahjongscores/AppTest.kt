package com.mahjongscores

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.mahjongscores.core.*
import com.mahjongscores.ui.Tr
import com.mahjongscores.ui.resultImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Drives the real app from screen to screen and saves pictures of what it shows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rGB-w360dp-h760dp-xhdpi")
class AppTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val m get() = ui.activity.model

    @org.junit.Before fun clear() = ui.runOnUiThread { m.data.games.forEach { m.deleteGame(it.id) }; m.setLook(Look.LIGHT); m.setLang(Lang.EN) }

    private fun save(name: String, b: Bitmap) {
        val f = File(System.getProperty("shots")!!, "$name.png"); f.parentFile!!.mkdirs()
        f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun shot(name: String) {
        ui.waitForIdle()
        val v = ui.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        android.view.PixelCopy.request(ui.activity.window, b, {}, android.os.Handler(android.os.Looper.getMainLooper()))
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        save(name, b)
    }
    private val control = SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Role)
    private fun tap(text: String) = ui.onAllNodes(hasText(text) and hasClickAction() and control).onFirst().performClick()
    private fun find(text: String): SemanticsNodeInteraction {
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text) and control); return ui.onNode(hasText(text) and control)
    }

    @Test fun hongKongGame() {
        shot("en-light-empty")
        tap("Start a game")
        for ((i, n) in listOf("Amy", "Ben", "Chloe", "Dan").withIndex()) {
            ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(listOf("East, first dealer", "South", "West", "North")[i]))
            ui.onNode(hasText(listOf("East, first dealer", "South", "West", "North")[i]) and hasSetTextAction()).performTextInput(n)
        }
        shot("en-light-new1")
        find("Dealer stays after a draw"); shot("en-light-new2")
        tap("Start game")
        // Amy: all pungs, mixed one suit, dragon pung = 7; self-draw makes 8 and splits HK$128 by three.
        tap("Amy")
        shot("en-light-record1")
        ui.onNodeWithText("Save hand").assertIsNotEnabled()
        tap("Self-draw")
        listOf("All pungs", "Mixed one suit", "Dragon pung").forEach { find(it).performClick() }
        find("All chows").assertIsNotEnabled()
        ui.onAllNodesWithText("8 faan").assertCountEquals(2) // the pattern heading and the total
        shot("en-light-record2")
        tap("Save hand")
        assertEquals(listOf(12810L, -4270, -4270, -4270), replay(m.data.games[0]).scores)
        // Ben off Chloe, typed total
        tap("Ben"); tap("Chloe discarded"); find("Type the total").performClick(); find("4").performClick(); tap("Save hand")
        assertEquals(listOf(12810L, -1070, -7470, -4270), replay(m.data.games[0]).scores)
        tap("Draw"); assertEquals(3, m.data.games[0].hands.size)
        tap("Undo"); shot("en-light-undo"); ui.onAllNodesWithText("Undo").onLast().performClick()
        assertEquals(2, m.data.games[0].hands.size)
        tap("Settle"); shot("en-light-settle1")
    }

    private fun seed() = ui.runOnUiThread {
        val w = { p: Int, n: Int, d: Int? -> Hand(HandType.WIN, listOf(Win(p, false, n)), d) }
        fun play(names: List<String>, r: Rules, vararg h: Hand) { m.start(names, r); val id = m.data.games[0].id; h.forEach { m.put(id, null, it) }; m.home(); Thread.sleep(3) }
        val n = listOf("阿明", "家欣", "Uncle Wong", "Chloe")
        play(n, Rules.default(RuleSet.MCR), w(1, 24, null), w(2, 12, 0))
        play(n, Rules.default(RuleSet.TW), w(1, 5, 0), w(0, 3, null))
        play(n, Rules.default(RuleSet.RIICHI), Hand(HandType.DRAW, riichi = setOf(0, 2), tenpai = setOf(0, 2)), w(1, 3, 2))
        play(n, Rules.default(RuleSet.HK), w(0, 7, null), w(0, 3, 1), w(2, 5, 3), Hand(HandType.DRAW), w(3, 10, null), Hand(HandType.PENALTY, offender = 1, penaltyEach = 5000))
    }

    @Test fun everyLook() {
        seed()
        for (look in Look.entries) for (lang in Lang.entries) {
            val k = listOf("en", "zh", "cn")[lang.ordinal] + "-" + look.name.lowercase()
            ui.runOnUiThread { m.home(); m.setLook(look); m.setLang(lang); m.tab = 0 }
            shot("$k-games")
            ui.runOnUiThread { m.tab = 1 }; shot("$k-players")
            ui.runOnUiThread { m.tab = 2 }; shot("$k-settings")
            val g = m.data.games[0]
            ui.runOnUiThread { m.open(Table(g.id)) }; shot("$k-table")
            ui.runOnUiThread { m.open(Record(g.id, 0, g.hands[0].copy(wins = listOf(Win(0, picks = mapOf("對對胡" to 1, "混一色" to 1)))), true)) }; shot("$k-record")
            ui.runOnUiThread { m.back(); m.open(Settle(g.id)) }; shot("$k-settle")
            ui.runOnUiThread { m.home(); m.newGame() }; shot("$k-new")
            val r = m.data.games[1]
            ui.runOnUiThread { m.home(); m.open(Table(r.id)) }; shot("$k-riichi")
            ui.runOnUiThread { m.open(Record(r.id, null, Hand(HandType.WIN, listOf(Win(1, picks = mapOf("立直" to 1), extra = 2)), 0), true)) }; shot("$k-riichirec")
        }
        save("share-en", resultImage(ui.activity, m.data.games[0], Tr(Lang.EN)))
        save("share-cn", resultImage(ui.activity, m.data.games[1], Tr(Lang.HANS)))
        save("share-zh", resultImage(ui.activity, m.data.games[1], Tr(Lang.HANT)))
    }

    @Test @Config(fontScale = 1.5f) fun largeText() {
        seed(); ui.runOnUiThread { m.setLang(Lang.EN); m.setLook(Look.LIGHT); m.open(Table(m.data.games[0].id)) }; shot("big-table")
        ui.runOnUiThread { m.open(Record(m.data.games[0].id, null, Hand(HandType.WIN, listOf(Win(0))), true)) }; shot("big-record")
        ui.runOnUiThread { m.home() }; shot("big-games")
    }

    private fun SemanticsNodeInteraction.press() = performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    private fun type(label: String, value: String) {
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(label) and hasSetTextAction())
        ui.onNode(hasText(label) and hasSetTextAction()).performTextReplacement(value)
    }

    @Test fun startLate() {
        tap("Start a game")
        find("Already playing?").press()
        type("Player 1", "120"); type("Player 2", "50.5")
        ui.onNodeWithText("Start game").assertIsNotEnabled()
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("Player 2 is winning. Switch to losing"))
        ui.onNodeWithContentDescription("Player 2 is winning. Switch to losing").press()
        shot("en-light-late1")
        find("Adjust Player 4").press()
        find("South").press(); shot("en-light-late2")
        find("Player 3").press()
        tap("Start game"); shot("en-light-late3")
        var g = m.data.games[0]
        assertEquals(Opening(listOf(12000, -5050, 0, -6950), turn = 6), g.opening)
        tap("Player 1"); tap("Player 3 discarded"); find("Type the total").press(); find("3").press(); tap("Save hand")
        assertEquals(listOf(13600L, -5050, -1600, -6950), replay(m.data.games[0]).scores)
        // Correct the starting scores afterwards
        find("Scores before using the app").press()
        type("Player 1", "100"); find("Adjust Player 2").press(); tap("Save")
        g = m.data.games[0]
        assertEquals(listOf(11600L, -3050, -1600, -6950), replay(g).scores)
        ui.runOnUiThread { m.setLook(Look.GLASS); m.setLang(Lang.HANT) }; find("使用程式前的分數"); shot("zh-glass-late-table")
        ui.runOnUiThread { m.open(EditOpening(g.id, g.opening!!)) }; shot("zh-glass-late")
    }

    @Test fun changeRulesInTheMiddle() {
        seed(); val id = m.data.games[0].id
        ui.runOnUiThread { m.setLook(Look.GLASS); m.open(Table(id)) }; shot("en-glass-rules-table")
        tap("Edit game"); shot("en-glass-rules1")
        ui.onNodeWithText("Save changes").assertIsNotEnabled()
        find("Edit amounts").press(); type("3 faan", "20"); find("Done editing").press(); shot("en-glass-rules2")
        tap("Save changes")
        assertEquals(2000L, replay(m.game(id)!!).steps[1].deltas[0]) // an earlier 3-faan hand, was 1600
        shot("en-glass-rules-after")
        tap("阿明"); tap("家欣 discarded"); find("Type the total").press(); find("3").press(); tap("Save hand")
        assertEquals(2000L, replay(m.game(id)!!).steps.last().deltas[0])
        // A game that version 1.2 left with a hand on old rules
        ui.runOnUiThread { m.put(id, 1, m.game(id)!!.hands[1].copy(rules = Rules())) }
        assertEquals(1600L, replay(m.game(id)!!).steps[1].deltas[0])
        tap("Edit game"); shot("en-glass-rules-mixed"); find("Update every hand").press()
        assertEquals(2000L, replay(m.game(id)!!).steps[1].deltas[0])
        ui.runOnUiThread { m.back() }
        tap("Edit game"); find("British pound (£)").press(); shot("en-glass-rules3"); tap("Save changes")
        assertEquals(2000L, replay(m.game(id)!!).steps[1].deltas[0]); shot("en-glass-rules4")
        ui.runOnUiThread { m.home(); m.tab = 1; m.setLook(Look.LIGHT) }; shot("en-light-two-currencies")
        ui.runOnUiThread { m.tab = 0; m.setCurrency("GBP"); m.newGame() }; find("Edit amounts"); shot("en-light-gbp-new")
        val again = AppModel(m.getApplication()); assertEquals(m.data, again.data)
    }

    @Test fun nameAndDate() {
        tap("Start a game")
        type("Game name (optional)", "Winter game"); shot("en-light-name1")
        find("Change date").press(); ui.waitForIdle()
        ui.onNode(hasText("10", substring = true) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        tap("OK"); tap("Start game")
        val day = java.time.LocalDate.now(java.time.ZoneOffset.UTC).withDayOfMonth(10).toString()
        var g = m.data.games[0]
        assertEquals("Winter game" to day, g.name to g.day)
        tap("Player 1"); tap("Self-draw"); find("Type the total").press(); find("3").press(); tap("Save hand"); shot("en-light-name2")
        tap("Settle"); shot("en-light-name3"); tap("Finish game"); shot("en-light-name4")
        // A finished game can still be renamed, without touching its rules
        ui.runOnUiThread { m.open(Table(g.id)) }; tap("Edit game"); type("Game name (optional)", "聖誕麻雀"); shot("en-light-name5"); tap("Save changes")
        g = m.data.games[0]
        assertEquals("聖誕麻雀" to day, g.name to g.day); assertNull(g.hands[0].rules)
        save("share-named", resultImage(ui.activity, g, Tr(Lang.HANT)))
    }

    @Test fun graphsAndExport() {
        ui.runOnUiThread {
            val rnd = java.util.Random(4)
            for ((n, set) in listOf(RuleSet.HK, RuleSet.HK, RuleSet.TW, RuleSet.RIICHI).withIndex()) {
                m.start(listOf("Amy", "Ben", "Chloe", if (n == 1) "Uncle Wong" else "Dan"), Rules.default(set), name = if (n == 1) "Christmas" else "", day = "2026-12-${20 + n}")
                val id = m.data.games[0].id
                repeat(if (n == 1) 30 else 9) { val w = rnd.nextInt(4); m.put(id, null, Hand(HandType.WIN, listOf(Win(w, false, 3 + rnd.nextInt(5))), if (rnd.nextInt(3) == 0) null else (w + 1 + rnd.nextInt(3)) % 4)) }
                m.home(); Thread.sleep(3)
            }
        }
        val g = m.data.games[2]
        ui.runOnUiThread { m.open(Table(g.id)) }; tap("Show win/loss graph"); ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Net win or loss")); shot("en-light-graph-table")
        ui.runOnUiThread { m.open(Settle(g.id)) }; shot("en-light-settle-new")
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Delete game")); shot("en-light-graph-settle")
        ui.onNode(hasContentDescription("Net win or loss", substring = true)).performTouchInput { click(centerLeft + androidx.compose.ui.geometry.Offset(width * .4f, 0f)) }
        ui.onNodeWithText("Tap or drag", substring = true).assertDoesNotExist(); shot("en-light-graph-picked")
        tap("Export"); ui.onNodeWithText("Round breakdown").assertIsOn().performClick(); ui.onNodeWithText("Round breakdown").assertIsOff()
        ui.onNodeWithText("Result graph").assertIsOn(); ui.onNodeWithText("PDF").assertIsSelected(); tap("Cancel")
        tap("Share"); tap("Result graph"); ui.onAllNodesWithText("Share").onLast().performClick()
        val sent = org.robolectric.Shadows.shadowOf(ui.activity).nextStartedActivity
        assertEquals(android.content.Intent.ACTION_CHOOSER, sent.action)
        assertTrue(File(ui.activity.cacheDir, "share").list()!!.single().endsWith("Christmas 2026-12-21.png"))
        for (l in listOf(Look.DARK, Look.GLASS)) { ui.runOnUiThread { m.setLook(l); m.home(); m.tab = 1 }; shot("en-${l.name.lowercase()}-graph-players") }
        ui.runOnUiThread { m.setLang(Lang.HANT); m.open(Settle(m.data.games[0].id)) }; ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("刪除牌局")); shot("zh-glass-graph-riichi")
        for ((r, k) in listOf(false to false, true to false, false to true, true to true)) save("out-$r-$k", resultImage(ui.activity, g, Tr(Lang.EN), com.mahjongscores.ui.Parts(r, k)))
        save("out-zh-riichi", resultImage(ui.activity, m.data.games[0], Tr(Lang.HANT), com.mahjongscores.ui.Parts(true, true)))
        // The PDF writer itself needs a real phone, so check the pages it is given.
        val pages = mutableListOf<Bitmap>()
        com.mahjongscores.ui.resultPages(ui.activity, g, Tr(Lang.EN), com.mahjongscores.ui.Parts(true, true)) {
            Bitmap.createBitmap(com.mahjongscores.ui.A4W * 2, com.mahjongscores.ui.A4H * 2, Bitmap.Config.ARGB_8888).also { pages += it; it.eraseColor(-1) }.let { android.graphics.Canvas(it).apply { scale(2f, 2f) } }
        }
        assertTrue(pages.size in 2..4); pages.forEachIndexed { n, b -> save("page-$n", b) }
    }

    @Test @Config(qualifiers = "b+zh+Hans+CN-w360dp-h760dp-xhdpi") fun chooseSimplifiedChinese() {
        assertEquals("麻将计分", ui.activity.getString(R.string.app_name))
        ui.runOnUiThread { m.start(listOf("陳", "B", "C", "D"), Rules.default(RuleSet.HK, "CNY")); m.home(); m.tab = 2 }
        find("简体中文").press(); assertEquals(Lang.HANS, m.data.lang); find("人民币（CN¥）")
        ui.runOnUiThread { m.tab = 0 }; ui.onNodeWithText("陳").assertExists() // names stay as typed
        assertEquals(Lang.HANS, AppModel(m.getApplication()).data.lang)
        for (c in listOf("CNY", "TWD", "JPY")) for (set in listOf(RuleSet.TW, RuleSet.HK)) {
            ui.runOnUiThread { m.home(); m.start(listOf("陳", "B", "C", "D"), Rules.default(set, c)); m.put(m.data.games[0].id, null, Hand(HandType.WIN, listOf(Win(0, false, 8)))) }; shot("cn-light-$c-$set")
        }
        ui.runOnUiThread { m.home(); m.setCurrency("JPY"); m.newGame() }; find("自定义金额"); shot("cn-light-jpy-new")
    }

    /** Phones too old for blur and lens effects still get a readable glass look. */
    @Test @Config(sdk = [29]) fun glassOnAnOlderPhone() {
        seed(); ui.runOnUiThread { m.setLook(Look.GLASS); m.open(Table(m.data.games[0].id)) }; shot("old-glass-table")
    }

    @Test fun everyRuleSetRecordsAndSurvivesRestart() {
        seed()
        for (g in m.data.games) {
            ui.runOnUiThread { m.home(); m.open(Table(g.id)) }
            tap("家欣"); tap("阿明 discarded")
            find("Type the total").performClick()
            when (g.rules.set) {
                RuleSet.HK, RuleSet.RIICHI -> find("5").performClick()
                else -> { ui.onNode(hasSetTextAction()).performTextReplacement("12") }
            }
            tap("Save hand")
            assertEquals(g.hands.size + 1, m.game(g.id)!!.hands.size)
        }
        // Edit then delete an old hand
        val g = m.data.games[0]
        ui.runOnUiThread { m.home(); m.open(Table(g.id)); m.open(Record(g.id, 1, g.hands[1], true)) }
        tap("Delete"); ui.onAllNodesWithText("Delete").onLast().performClick()
        assertEquals(g.hands.size - 1, m.game(g.id)!!.hands.size)
        val again = AppModel(m.getApplication())
        assertEquals(m.data, again.data)
    }
}
