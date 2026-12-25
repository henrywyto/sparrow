package com.mahjongscores

import android.app.Application
import android.util.AtomicFile
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import com.mahjongscores.core.*
import java.io.File

sealed interface Screen
data object Home : Screen
data class Table(val id: Long) : Screen
data class Settle(val id: Long) : Screen

class NewGame(names: List<String>, rules: Rules) : Screen {
    var name by mutableStateOf("")
    var day by mutableStateOf<String?>(null)
    var names by mutableStateOf(names)
    var rules by mutableStateOf(rules)
    var late by mutableStateOf(false)
    var opening by mutableStateOf(Opening.fresh(rules))
}

/** Changing a game's name, date or rules. */
class EditGame(val id: Long, start: Game) : Screen {
    var name by mutableStateOf(start.name)
    var day by mutableStateOf(start.day)
    var rules by mutableStateOf(start.rules)
}

/** Changing the scores or round a game started from. */
class EditOpening(val id: Long, start: Opening) : Screen {
    var opening by mutableStateOf(start)
}

/** Recording a new hand, or editing hand [index]. */
class Record(val id: Long, val index: Int?, start: Hand, decided: Boolean) : Screen {
    var hand by mutableStateOf(start)
    /** Whether self-draw or a discarder has been chosen yet. */
    var decided by mutableStateOf(decided)
    var tab by mutableIntStateOf(0)
}

class AppModel(app: Application) : AndroidViewModel(app) {
    private val path = File(app.filesDir, "scores.json")
    private val file = AtomicFile(path)

    var data by mutableStateOf(load())
        private set
    var tab by mutableIntStateOf(0)
    private val stack = mutableStateListOf<Screen>(Home)
    val screen get() = stack.last()
    val canGoBack get() = stack.size > 1

    private fun load(): AppData = try {
        saved.decodeFromString(file.readFully().decodeToString())
    } catch (_: java.io.FileNotFoundException) {
        AppData()
    } catch (_: Exception) {
        // Keep an unreadable file instead of overwriting it.
        path.copyTo(File(path.parentFile, "scores-unreadable-${System.currentTimeMillis()}.json"))
        AppData()
    }

    private fun save(new: AppData) {
        data = new
        val out = file.startWrite()
        try {
            out.write(saved.encodeToString(AppData.serializer(), new).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: java.io.IOException) {
            file.failWrite(out)
        }
    }

    fun open(s: Screen) { stack += s }
    fun back() { if (canGoBack) stack.removeAt(stack.lastIndex) }
    fun home() { while (canGoBack) back() }

    fun backup(): String = saved.encodeToString(AppData.serializer(), data)
    /** How many games were added or updated. Throws if [text] isn't a Sparrow backup. */
    fun restore(text: String): Int {
        val merged = data.merge(readBackup(text))
        val changed = merged.games.count { it !in data.games }
        save(merged)
        return changed
    }

    fun setLook(l: Look) = save(data.copy(look = l))
    fun setCurrency(code: String) = save(data.copy(currency = code))
    fun setLang(l: Lang) = save(data.copy(chinese = l != Lang.EN, simplified = l == Lang.HANS))

    fun game(id: Long) = data.games.firstOrNull { it.id == id }
    fun rulesFor(set: RuleSet, currency: String = data.currency) =
        data.lastRules[set]?.let { if (it.currency == currency) it else it.withStakesFor(currency) } ?: Rules.default(set, currency)

    fun newGame() {
        val last = data.games.firstOrNull()
        open(NewGame(last?.players ?: List(4) { "" }, rulesFor(last?.rules?.set ?: RuleSet.HK)))
    }

    fun start(names: List<String>, rules: Rules, opening: Opening? = null, name: String = "", day: String? = null) {
        val g = Game(System.currentTimeMillis(), rules, names, opening = opening, name = name.trim(), day = day)
        save(data.copy(games = listOf(g) + data.games, lastRules = data.lastRules + (rules.set to rules), currency = rules.currency))
        back(); open(Table(g.id))
    }

    private fun update(id: Long, f: (Game) -> Game) = save(data.copy(games = data.games.map { if (it.id == id) f(it) else it }))

    fun put(id: Long, index: Int?, hand: Hand) = update(id) { g ->
        if (index == null) g.copy(hands = g.hands + hand.copy(time = System.currentTimeMillis()))
        else g.copy(hands = g.hands.toMutableList().also { it[index] = hand })
    }

    fun removeHand(id: Long, index: Int) = update(id) { g -> g.copy(hands = g.hands.filterIndexed { i, _ -> i != index }) }
    fun setOpening(id: Long, o: Opening) = update(id) { g -> g.copy(opening = o.takeIf { it != Opening.fresh(g.rules) }) }
    fun setRules(id: Long, r: Rules) = update(id) { it.withRules(r) }
    fun setDetails(id: Long, name: String, day: String?) = update(id) { it.copy(name = name.trim(), day = day) }
    fun setEnded(id: Long, on: Boolean) = update(id) { it.copy(ended = on) }
    fun deleteGame(id: Long) { home(); save(data.copy(games = data.games.filter { it.id != id })) }
}
