package com.mahjongscores.ui

import androidx.compose.foundation.layout.*
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahjongscores.AppModel
import com.mahjongscores.core.*

@Composable
fun SettleScreen(m: AppModel, g: Game) {
    val t = LocalTr.current
    val ctx = LocalContext.current
    val s = remember(g) { replay(g) }
    val net = remember(g) { payouts(g.rules, s) }
    val pointed = g.rules.set == RuleSet.RIICHI || g.rules.set == RuleSet.MCR
    var deleting by remember { mutableStateOf(false) }
    if (deleting) Confirm(
        t("Delete this game?", "刪除此牌局？", "删除此牌局？"), t("All ${g.hands.size} hands will be removed. This can't be undone.", "全部${g.hands.size}鋪紀錄會被刪除，無法還原。", "全部${g.hands.size}把记录都会被删除，且无法恢复。"),
        t("Delete game", "刪除牌局", "删除牌局"), { m.deleteGame(g.id) }, { deleting = false },
    )
    // null, or which dialog is open
    var sending by remember { mutableStateOf<Boolean?>(null) }
    var rounds by rememberSaveable { mutableStateOf(true) }
    var graph by rememberSaveable { mutableStateOf(true) }
    var pdf by rememberSaveable { mutableStateOf(true) }
    val parts = Parts(rounds, graph)
    fun saved(uri: android.net.Uri?, write: (java.io.OutputStream) -> Unit) {
        if (uri == null) return // cancelled
        val ok = runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use(write) }.isSuccess
        Toast.makeText(ctx, if (ok) t("Saved", "已儲存", "已保存") else t("Couldn't save the file. Try another folder.", "未能儲存檔案，請試其他資料夾。", "无法保存文件，请换一个文件夹。"), Toast.LENGTH_LONG).show()
    }
    val toPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { saved(it) { o -> resultPdf(ctx, g, t, parts, o) } }
    val toPng = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { saved(it) { o -> resultImage(ctx, g, t, parts).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o) } }
    sending?.let { export ->
        AlertDialog(
            onDismissRequest = { sending = null },
            title = { Text(if (export) t("Export result", "匯出結果", "导出结果") else t("Share result", "分享結果", "分享结果")) },
            text = {
                Column {
                    Note(t("The final result is always included. Add:", "必定包括最終結果。另加：", "一定包含最终结果。另加："))
                    Tick(t("Round breakdown", "各鋪詳情", "每把详情"), rounds) { rounds = it }
                    Tick(t("Result graph", "輸贏走勢圖", "输赢走势图"), graph) { graph = it }
                    if (export) {
                        Spacer(Modifier.height(12.dp)); Label(t("Save as", "儲存為", "保存为")); Spacer(Modifier.height(8.dp))
                        Pick(listOf(true to t("PDF", "PDF", "PDF"), false to t("Picture", "圖片", "图片")), pdf) { pdf = it }
                    }
                }
            },
            confirmButton = {
                TextButton({
                    sending = null
                    if (!export) shareResult(ctx, g, t, parts) else if (pdf) toPdf.launch(fileName(g) + ".pdf") else toPng.launch(fileName(g) + ".png")
                }) { Text(if (export) t("Export", "匯出", "导出") else t("Share", "分享", "分享"), color = LocalPalette.current.accent) }
            },
            dismissButton = { TextButton({ sending = null }) { Text(t("Cancel", "取消", "取消"), color = LocalPalette.current.accent) } },
        )
    }
    Page(if (g.ended) t("Result", "結果", "结果") else t("Settle up", "找數", "结算"), m::back, bar = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Big(t("Share", "分享", "分享"), modifier = Modifier.weight(1f)) { sending = false }
            Big(t("Export", "匯出", "导出"), modifier = Modifier.weight(1f)) { sending = true }
        }
        Spacer(Modifier.height(8.dp))
        if (g.ended) Quiet(t("Reopen game", "繼續牌局", "继续牌局"), Modifier.fillMaxWidth()) { m.setEnded(g.id, false); m.back() }
        else Quiet(t("Finish game", "完場", "结束牌局"), Modifier.fillMaxWidth()) { m.setEnded(g.id, true); m.home() }
    }) {
        item {
            Card {
                if (g.name.isNotEmpty()) Label(g.name)
                Note(t.rules(g.rules.set) + t(", ", "，", "，") + t.date(g))
                ranking(net).forEachIndexed { i, p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", Modifier.width(28.dp), fontSize = 18.sp, color = LocalPalette.current.soft, style = figures)
                        Column(Modifier.weight(1f)) {
                            Text(g.players[p], fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            if (pointed) Note(t("${points(s.scores[p])} points", "${points(s.scores[p])}分", "${points(s.scores[p])}分"))
                        }
                        Amount(money(net[p], g.rules.currency, true), sign(net[p]), 20, FontWeight.Bold)
                    }
                }
                if (g.rules.set == RuleSet.RIICHI) Note(t("Money includes the placement bonus. First place also takes the return-point bonus.", "金額已包括順位馬，頭名另得返點差額。", "金额已包括顺位马，第一名另得返点差额。"))
            }
        }
        item {
            Card(t("Who pays whom", "誰找數給誰", "谁付给谁")) {
                val list = settle(net)
                if (list.isEmpty()) Note(t("Everyone is even.", "打和，不用找數。", "打平，无需结算。"))
                list.forEach { x ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("${g.players[x.from]} pays ${g.players[x.to]}", "${g.players[x.from]} 付給 ${g.players[x.to]}", "${g.players[x.from]} 付给 ${g.players[x.to]}"), Modifier.weight(1f).padding(end = 8.dp), fontSize = 16.sp)
                        Text(money(x.amount, g.rules.currency), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, style = figures)
                    }
                }
            }
        }
        if (g.hands.isNotEmpty()) item { GameGraph(g) }
        item { Quiet(t("Delete game", "刪除牌局", "删除牌局"), Modifier.wide(), color = LocalPalette.current.down) { deleting = true } }
    }
}
