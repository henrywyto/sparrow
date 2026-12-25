package com.mahjongscores

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalConfiguration
import com.mahjongscores.core.Look
import com.mahjongscores.core.langOf
import com.mahjongscores.ui.*

class MainActivity : ComponentActivity() {
    val model: AppModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App(model) }
    }
    override fun onStart() {
        super.onStart()
        Updates.opened(applicationContext)
    }
}

@Composable
fun App(m: AppModel) {
    val look = m.data.look ?: if (isSystemInDarkTheme()) Look.DARK else Look.LIGHT
    val lang = m.data.lang ?: langOf(LocalConfiguration.current.locales[0])
    MahjongTheme(look, lang) {
        BackHandler(m.canGoBack) { m.back() }
        val s = m.screen
        key(s) {
            when (s) {
                Home -> HomeScreen(m, look)
                is NewGame -> NewGameScreen(m, s)
                is EditOpening -> m.game(s.id)?.let { OpeningScreen(m, it, s) }
                is EditGame -> m.game(s.id)?.let { EditGameScreen(m, it, s) }
                is Table -> m.game(s.id)?.let { TableScreen(m, it) }
                is Record -> m.game(s.id)?.let { RecordScreen(m, it, s) }
                is Settle -> m.game(s.id)?.let { SettleScreen(m, it) }
            }
        }
    }
}
