package com.mahjongscores.core

import kotlinx.serialization.json.Json

/** The saved file, and backups of it. The web app reads and writes the same format. */
val saved = Json { ignoreUnknownKeys = true; encodeDefaults = true }

fun readBackup(text: String): AppData = saved.decodeFromString<AppData>(text).also { d ->
    require(d.games.all { it.players.size == 4 && it.rules.table.size == 14 && it.opening?.scores?.size ?: 4 == 4 })
    d.games.forEach { replay(it) } // anything that can't be worked out is refused here, not later
}

/** Adds the backup's games. If a game is in both, the copy with more hands is kept. Settings here don't change. */
fun AppData.merge(other: AppData): AppData {
    val mine = games.associateBy { it.id }
    val theirs = other.games.associateBy { it.id }
    val all = (mine.keys + theirs.keys).map { id ->
        val a = mine[id]; val b = theirs[id]
        if (a == null) b!! else if (b == null || b.hands.size <= a.hands.size) a else b
    }
    return copy(games = all.sortedByDescending { it.id }, lastRules = other.lastRules + lastRules)
}
