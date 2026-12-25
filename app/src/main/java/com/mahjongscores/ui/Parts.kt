package com.mahjongscores.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val figures = TextStyle(fontFeatureSettings = "tnum")

/** An ivory tile with a jade back edge. */
@Composable
fun Tile(char: String, width: Dp, color: Color = Color(0xFF14342B), modifier: Modifier = Modifier) {
    val r = RoundedCornerShape(width * .16f)
    Box(
        modifier.size(width, width * 1.28f).clip(r).background(Color(0xFF1F8A66)).padding(bottom = width * .1f)
            .clip(r).background(Color(0xFFFBFBF4)).clearAndSetSemantics {},
        Alignment.Center,
    ) {
        // Sized in dp so the character always fits its tile, whatever the text size setting.
        val sp = with(LocalDensity.current) { (width * .74f).toSp() }
        Text(char, color = color, fontFamily = TileFont, fontSize = sp, lineHeight = sp)
    }
}

val tileRed = Color(0xFFC5202E)
val tileGreen = Color(0xFF13785A)

@Composable
fun Page(
    title: String,
    onBack: (() -> Unit)? = null,
    bar: (@Composable ColumnScope.() -> Unit)? = null,
    barBare: Boolean = false,
    action: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val t = LocalTr.current
    var barHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val typing = WindowInsets.ime.getBottom(density) > 0
    Stage(bar = {
        if (bar != null) Column(
            Modifier.align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)).padding(12.dp)
                .widthIn(max = 640.dp).fillMaxWidth()
                .then(if (barBare) Modifier else Modifier.panel(RoundedCornerShape(26.dp), floating = true).padding(10.dp))
                .onSizeChanged { barHeight = with(density) { it.height.toDp() } },
            content = bar,
        )
    }) {
        LazyColumn(
            // While typing, end the scroll area above the bar so it can't cover the field.
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.ime))
                .padding(bottom = if (typing) barHeight + 24.dp else 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 6.dp,
                bottom = barHeight + 56.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.wide().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) IconButton(onBack, Modifier.offset(x = (-12).dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, t("Back", "返回", "返回"))
                    }
                    Text(
                        title, Modifier.weight(1f).offset(x = if (onBack == null) 0.dp else (-8).dp).semantics { heading() },
                        fontSize = if (onBack == null) 28.sp else 22.sp, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    action?.invoke()
                }
            }
            content()
        }
    }
}

fun Modifier.wide() = this.widthIn(max = 640.dp).fillMaxWidth()

@Composable
fun Card(title: String? = null, modifier: Modifier = Modifier, tall: Boolean = false, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.wide().panel(lite = tall).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        if (title != null) Label(title)
        content()
    }

@Composable
fun Label(text: String) =
    Text(text, Modifier.semantics { heading() }, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)

@Composable
fun Note(text: String, modifier: Modifier = Modifier, color: Color = LocalPalette.current.soft) =
    Text(text, modifier, color = color, fontSize = 14.sp, lineHeight = 20.sp)

@Composable
fun Big(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) = Button(
    onClick, modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled, shape = RoundedCornerShape(18.dp),
    colors = LocalPalette.current.let {
        ButtonDefaults.buttonColors(it.accent, it.onAccent, it.field, it.soft)
    },
) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }

@Composable
fun Quiet(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = LocalPalette.current.ink, onClick: () -> Unit) =
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).background(LocalPalette.current.field)
            .clickable(enabled, role = Role.Button, onClick = onClick).alpha(if (enabled) 1f else .45f)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        Alignment.Center,
    ) { Text(text, color = color, fontSize = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
        maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 15.sp, .5.sp)) }

@Composable
fun Chip(text: String, on: Boolean, enabled: Boolean = true, single: Boolean = false, tail: String? = null, onClick: () -> Unit) {
    val p = LocalPalette.current
    val act = if (single) Modifier.selectable(on, enabled, Role.RadioButton, onClick = onClick)
    else Modifier.toggleable(on, enabled = enabled, role = Role.Checkbox) { onClick() }
    Row(
        Modifier.heightIn(min = 44.dp).alpha(if (enabled) 1f else .4f).clip(RoundedCornerShape(14.dp))
            .background(if (on) p.accent else p.field).then(act).padding(horizontal = 13.dp, vertical = 8.dp),
        Arrangement.spacedBy(7.dp), Alignment.CenterVertically,
    ) {
        Text(text, color = if (on) p.onAccent else p.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f, false))
        if (tail != null) Text(tail, color = if (on) p.onAccent else p.soft, fontSize = 14.sp, style = figures)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Flow(content: @Composable FlowRowScope.() -> Unit) = FlowRow(
    Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp), content = content,
)

@Composable
fun <T> Pick(options: List<Pair<T, String>>, value: T, onPick: (T) -> Unit) =
    Flow { options.forEach { (v, s) -> Chip(s, v == value, single = true) { onPick(v) } } }

@Composable
fun Stepper(label: String, value: Int, range: IntRange, step: Int = 1, show: (Int) -> String = { it.toString() }, onChange: (Int) -> Unit) {
    val t = LocalTr.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 8.dp), fontSize = 16.sp)
        Round("\u2212", t("Less: ", "減少：", "减少：") + label, value - step >= range.first) { onChange(value - step) }
        Text(show(value), Modifier.widthIn(min = 52.dp).padding(horizontal = 4.dp), textAlign = TextAlign.Center, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, style = figures)
        Round("+", t("More: ", "增加：", "增加：") + label, value + step <= range.last) { onChange(value + step) }
    }
}

@Composable
fun Round(text: String, label: String, enabled: Boolean, onClick: () -> Unit) = Box(
    Modifier.size(48.dp).padding(2.dp).alpha(if (enabled) 1f else .4f).clip(CircleShape).background(LocalPalette.current.field)
        .clickable(enabled, role = Role.Button, onClick = onClick).clearAndSetSemantics { contentDescription = label },
    Alignment.Center,
) { Text(text, fontSize = 22.sp, lineHeight = 22.sp) }

@Composable
fun SwitchRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val p = LocalPalette.current
    Text(label, Modifier.weight(1f).padding(end = 12.dp), fontSize = 16.sp)
    Switch(on, null, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent,
        uncheckedTrackColor = p.field, uncheckedThumbColor = p.soft, uncheckedBorderColor = p.soft))
}

@Composable
fun Tick(label: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox, onValueChange = onChange).heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val p = LocalPalette.current
    Checkbox(on, null, colors = CheckboxDefaults.colors(checkedColor = p.accent, checkmarkColor = p.onAccent, uncheckedColor = p.soft))
    Text(label, Modifier.padding(start = 12.dp), fontSize = 16.sp, color = p.ink)
}

@Composable
fun fieldColors() = LocalPalette.current.let {
    OutlinedTextFieldDefaults.colors(
        focusedContainerColor = it.field, unfocusedContainerColor = it.field, errorContainerColor = it.field,
        focusedBorderColor = it.accent, unfocusedBorderColor = it.line, cursorColor = it.accent,
        focusedTextColor = it.ink, unfocusedTextColor = it.ink, focusedLabelColor = it.accent, unfocusedLabelColor = it.soft,
        unfocusedPlaceholderColor = it.soft, focusedPlaceholderColor = it.soft,
        unfocusedPrefixColor = it.soft, focusedPrefixColor = it.soft,
    )
}

/** Edits a non-negative number kept as whole units (cents, or points when [decimals] is 0). */
@Composable
fun NumberField(label: String, value: Long, prefix: String? = null, decimals: Int = 2, modifier: Modifier = Modifier, onChange: (Long) -> Unit) {
    fun show(v: Long) = if (decimals == 0) "$v" else if (v % 100 == 0L) "${v / 100}" else "%d.%02d".format(java.util.Locale.US, v / 100, v % 100)
    fun read(s: String) = s.toBigDecimalOrNull()?.movePointRight(decimals)?.toLong()
    var text by remember { mutableStateOf(show(value)) }
    LaunchedEffect(value) { if ((read(text) ?: 0L) != value) text = show(value) }
    OutlinedTextField(
        text, { s ->
            if (s.length <= 9 && s.matches(if (decimals == 0) Regex("\\d*") else Regex("\\d*(\\.\\d{0,2})?"))) {
                text = s; onChange(read(s) ?: 0)
            }
        }, modifier, label = { Text(label) }, prefix = prefix?.let { { Text(it) } }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimals == 0) KeyboardType.Number else KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp), colors = fieldColors(),
    )
}

@Composable
fun Amount(text: String, positive: Boolean?, size: Int = 16, weight: FontWeight = FontWeight.SemiBold, fit: Boolean = false) {
    val p = LocalPalette.current
    Text(text, color = when (positive) { true -> p.up; false -> p.down; null -> p.soft },
        fontSize = size.sp, fontWeight = weight, style = figures, maxLines = 1,
        autoSize = if (fit) TextAutoSize.StepBased(8.sp, size.sp, .5.sp) else null)
}

fun sign(n: Long): Boolean? = if (n > 0) true else if (n < 0) false else null

@Composable
fun Confirm(title: String, body: String, yes: String, onYes: () -> Unit, onNo: () -> Unit) {
    val t = LocalTr.current
    AlertDialog(
        onDismissRequest = onNo, title = { Text(title) }, text = { Text(body) },
        confirmButton = { TextButton(onYes) { Text(yes, color = LocalPalette.current.down) } },
        dismissButton = { TextButton(onNo) { Text(t("Cancel", "取消", "取消")) } },
    )
}
