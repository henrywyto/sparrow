package com.mahjongscores.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahjongscores.*
import com.mahjongscores.core.*

@Composable
fun HomeScreen(m: AppModel, look: Look) {
    val t = LocalTr.current
    val titles = listOf(t("Games", "牌局", "牌局"), t("Players", "戰績", "战绩"), t("Settings", "設定", "设置"))
    var filter by remember { mutableStateOf<RuleSet?>(null) }
    val table = remember(m.data.games, filter) { stats(m.data.games.filter { filter == null || it.rules.set == filter }) }

    Page(
        title = if (m.tab == 0) t("Sparrow", "麻雀計分", "麻将计分") else titles[m.tab],
        bar = {
            if (m.tab == 0 && m.data.games.isNotEmpty()) {
                Big(t("New game", "開新局", "开新局")) { m.newGame() }
                Spacer(Modifier.height(8.dp))
            }
            Row(Modifier.fillMaxWidth()) {
                val icons = listOf(Icons.AutoMirrored.Filled.List, Icons.Filled.Person, Icons.Filled.Settings)
                val p = LocalPalette.current
                titles.forEachIndexed { i, s ->
                    val on = i == m.tab
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).then(if (on) Modifier.background(p.field) else Modifier)
                            .selectable(on, role = Role.Tab) { m.tab = i }.padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(icons[i], null, tint = if (on) p.accent else p.soft)
                        Text(s, fontSize = 13.sp, color = if (on) p.accent else p.soft, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        },
    ) {
        when (m.tab) {
            0 -> games(m, t)
            1 -> players(m, t, table, filter) { filter = it }
            else -> settings(m, t, look)
        }
    }
}

private fun LazyListScope.games(m: AppModel, t: Tr) {
    when (Updates.state) {
        is UpdateState.Found, is UpdateState.Installing, is UpdateState.InstallFailed -> item(key = "update") { Card { UpdateStatus() } }
        else -> {}
    }
    if (m.data.games.isEmpty()) item {
        Card {
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                Tile("東", 52.dp); Tile("中", 52.dp, tileRed); Tile("發", 52.dp, tileGreen); Tile("北", 52.dp)
            }
            Text(t("Four players, one table", "四人一枱，計算清楚", "四人一桌，算得清楚"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Note(t("Start a game, then tap whoever wins each hand. The app works out who pays what.", "開局後，每鋪誰食糊就按誰，程式會計算每人輸贏。", "开局后，每把谁胡牌就点谁，应用会算好每人的输赢。"))
            Big(t("Start a game", "開局", "开局")) { m.newGame() }
        }
    }
    items(m.data.games.sortedWith(compareByDescending<Game> { it.sortDay }.thenByDescending { it.id }), key = { it.id }) { g ->
        val s = remember(g) { replay(g) }
        val net = remember(g) { payouts(g.rules, s) }
        Column(Modifier.wide().panel(lite = true).clickable { m.open(Table(g.id)) }.padding(14.dp), Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tile(ruleTile(g.rules.set), 32.dp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(t.title(g), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Note(t.under(g))
                }
                Note(if (g.ended) t("Finished", "已完", "已结束") else t.round(g.rules.set, s.wind, s.dealer))
            }
            for (pair in listOf(0 to 1, 2 to 3)) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                for (p in listOf(pair.first, pair.second)) Row(Modifier.weight(1f)) {
                    Text(g.players[p], Modifier.weight(1f).padding(end = 6.dp), maxLines = 1, fontSize = 15.sp, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Amount(money(net[p], g.rules.currency, true, true), sign(net[p]), 15)
                }
            }
        }
    }
}

private fun LazyListScope.players(m: AppModel, t: Tr, table: List<PlayerStats>, filter: RuleSet?, onFilter: (RuleSet?) -> Unit) {
    if (m.data.games.any { it.hands.isNotEmpty() || it.opening != null }) item {
        Box(Modifier.wide()) {
            Pick(listOf<Pair<RuleSet?, String>>(null to t("All rules", "全部", "全部")) + RuleSet.entries.map { it to t.rules(it) }, filter, onFilter)
        }
    }
    if (table.isEmpty()) item {
        Card { Note(t("Record a hand and each player's totals will show here. Players are matched by name.", "記錄一鋪牌後，每位玩家的戰績會在此顯示，並以名稱識別。", "记录一把牌后，这里会显示每位玩家的战绩，同名视为同一人。")) }
    }
    val shown = m.data.games.filter { filter == null || it.rules.set == filter }
    for (code in m.data.games.map { it.rules.currency }.distinct()) {
        val d = trackGames(m.data.games, shown, code) { g -> if (g == null) "" else t.dayShort(g) } ?: continue
        item(key = "graph-$code") {
            val many = m.data.games.flatMap { it.players }.distinct().size > MAX_LINES
            GraphCard(
                t("Net win or loss by game", "各場輸贏走勢", "各场输赢走势") + " (" + symbol(code) + ")", d, { money(it, code, true, true) }, { money(it, code, short = true) },
                if (many) t("Shows the $MAX_LINES players with the most games.", "顯示場數最多的${MAX_LINES}位玩家。", "显示场数最多的${MAX_LINES}位玩家。") else null,
            ) { i -> if (i == 0) t("Start", "開始", "开始") else t("After game $i, ${d.labels[i]}", "第${i}場後，${d.labels[i]}", "第${i}场后，${d.labels[i]}") }
        }
    }
    items(table, key = { it.name }) { s ->
        Column(Modifier.wide().panel(lite = true).padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.name, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Column(horizontalAlignment = Alignment.End) { s.net.forEach { (code, n) -> Amount(money(n, code, true), sign(n), 19) } }
            }
            fun pct(n: Int, of: Int) = if (of == 0) "0%" else "${Math.round(n * 100f / of)}%"
            Line(t("Games, hands", "場數、鋪數", "场数、把数"), "${s.games}, ${s.hands}")
            Line(t("Hands won", "食糊率", "胡牌率"), "${s.wins} (${pct(s.wins, s.hands)})")
            Line(t("Won by self-draw", "自摸佔食糊", "自摸占胡牌"), "${s.selfDraws} (${pct(s.selfDraws, s.wins)})")
            Line(t("Discarded the winning tile", "出銃率", "点炮率"), "${s.dealIns} (${pct(s.dealIns, s.hands)})")
            if (s.best.isNotEmpty()) Line(t("Biggest hand", "最大牌", "最大牌"), s.best.entries.sortedBy { it.key }.joinToString("\n") { t.amount(it.key, it.value) })
        }
    }
}

@Composable
private fun Line(a: String, b: String) = Row {
    Note(a, Modifier.weight(1f)); Text(b, fontSize = 14.sp, lineHeight = 20.sp, style = figures, textAlign = androidx.compose.ui.text.style.TextAlign.End)
}

private fun LazyListScope.settings(m: AppModel, t: Tr, look: Look) {
    item {
        Card(t("Language", "語言", "语言")) {
            Pick(listOf(Lang.EN to "English", Lang.HANT to "繁體中文", Lang.HANS to "简体中文"), t.lang) { m.setLang(it) }
        }
    }
    item {
        Card(t("Appearance", "外觀", "外观")) {
            Pick(listOf(Look.LIGHT to t("Light", "淺色", "浅色"), Look.DARK to t("Dark", "深色", "深色"), Look.GLASS to t("Liquid Glass", "液態玻璃", "液态玻璃")), look) { m.setLook(it) }
            if (android.os.Build.VERSION.SDK_INT < 33)
                Note(t("The full glass effect needs Android 13 or later. This phone shows a simpler version.", "完整玻璃效果需要 Android 13 或以上，此手機會顯示簡化版。", "完整玻璃效果需要 Android 13 或以上，此手机会显示简化版。"))
        }
    }
    item {
        Card(t("Currency", "貨幣", "货币")) {
            Pick(currencies.map { it.code to t.currency(it.code) }, m.data.currency) { m.setCurrency(it) }
            Note(t("Used for new games. Games already started keep their own currency.", "用於新牌局，已開始的牌局不受影響。", "用于新牌局，已开始的牌局不受影响。"))
        }
    }
    item { BackupCard(m) }
    item { UpdateCard() }
}

/** The new version and a button to install it. */
@Composable
private fun UpdateStatus() {
    val t = LocalTr.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    when (val s = Updates.state) {
        is UpdateState.Found -> {
            Label(t("Sparrow ${s.release.version} is available", "麻雀計分 ${s.release.version} 可供更新", "麻将计分 ${s.release.version} 可以更新"))
            Note(t("Your games are kept. The app closes while it updates.", "牌局紀錄會保留，更新時程式會關閉。", "牌局记录会保留，更新时应用会关闭。"))
            Big(t("Update", "更新", "更新")) { Updates.install(ctx.applicationContext, s.release) }
        }
        is UpdateState.Installing -> {
            Label(t("Updating to ${s.release.version}", "正在更新至 ${s.release.version}", "正在更新至 ${s.release.version}"))
            Note(if (s.percent < 100) t("Downloading, ${s.percent}%", "正在下載，${s.percent}%", "正在下载，${s.percent}%") else t("Installing", "正在安裝", "正在安装"))
        }
        is UpdateState.InstallFailed -> {
            Label(t("Couldn't update to ${s.release.version}", "未能更新至 ${s.release.version}", "无法更新至 ${s.release.version}"))
            Note(t("Check your connection and try again, or download it from the website.", "請檢查網絡後再試，或到網站下載。", "请检查网络后再试，或到网站下载。"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Quiet(t("Try again", "再試", "重试"), Modifier.weight(1f)) { Updates.install(ctx.applicationContext, s.release) }
                Quiet(t("Open website", "開啟網站", "打开网站"), Modifier.weight(1f)) {
                    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(RELEASES))) }
                }
            }
        }
        else -> {}
    }
}

@Composable
private fun UpdateCard() {
    val t = LocalTr.current
    val ctx = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var auto by remember { mutableStateOf(Updates.auto(ctx)) }
    val s = Updates.state
    Card(t("Updates", "更新", "更新")) {
        Note(t("Version ", "版本 ", "版本 ") + remember { Updates.version(ctx) })
        SwitchRow(t("Update automatically", "自動更新", "自动更新"), auto) { auto = it; Updates.setAuto(ctx, it) }
        Note(t("Looks for a new version on GitHub once a day. Nothing about you or your games is sent.", "每日到 GitHub 檢查新版本一次，不會傳送你的個人或牌局資料。", "每天在 GitHub 检查一次新版本，不会发送你的个人信息或牌局数据。"))
        when (s) {
            UpdateState.Latest -> Note(t("You have the latest version.", "已是最新版本。", "已是最新版本。"))
            UpdateState.CheckFailed -> Note(t("Couldn't check for updates. Try again when you're online.", "未能檢查更新，請連接網絡後再試。", "无法检查更新，请连接网络后再试。"))
            else -> {}
        }
        if (s is UpdateState.Found || s is UpdateState.Installing || s is UpdateState.InstallFailed) UpdateStatus()
        else Quiet(if (s == UpdateState.Checking) t("Checking", "正在檢查", "正在检查") else t("Check for updates", "檢查更新", "检查更新"), Modifier.fillMaxWidth(), s != UpdateState.Checking) { Updates.check(ctx) }
    }
}

@Composable
private fun BackupCard(m: AppModel) {
    val t = LocalTr.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    fun say(s: String) = android.widget.Toast.makeText(ctx, s, android.widget.Toast.LENGTH_LONG).show()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) say(
            if (runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(m.backup().encodeToByteArray()) } }.isSuccess) t("Backup saved", "已儲存備份", "已保存备份")
            else t("Couldn't save the file. Try another folder.", "未能儲存檔案，請試其他資料夾。", "无法保存文件，请换一个文件夹。"),
        )
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) say(
            runCatching { m.restore(ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }.decodeToString()) }
                .fold({ if (it == 0) t("Nothing new in this backup", "備份內沒有新牌局", "备份内没有新牌局") else t("Games added or updated: $it", "已新增或更新${it}場牌局", "已新增或更新${it}场牌局") }, { t("This isn't a Sparrow backup.", "這不是有效的備份檔案。", "这不是有效的备份文件。") }),
        )
    }
    Card(t("Backup", "備份", "备份")) {
        Note(t("Scores are saved on this phone only. A backup also moves your games to the Sparrow web app.", "紀錄只儲存於此手機。備份檔案亦可在網頁版使用。", "记录只保存于此手机。备份文件也可在网页版使用。"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Quiet(t("Save backup", "儲存備份", "保存备份"), Modifier.weight(1f), m.data.games.isNotEmpty()) { save.launch("sparrow-backup-" + localDay(System.currentTimeMillis()) + ".json") }
            Quiet(t("Restore", "還原備份", "恢复备份"), Modifier.weight(1f)) { open.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }
        }
    }
}
