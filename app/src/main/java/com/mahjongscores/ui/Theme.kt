package com.mahjongscores.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.mahjongscores.R
import com.mahjongscores.core.Lang
import com.mahjongscores.core.Look

val TileFont = FontFamily(Font(R.font.tile))

/** English, Traditional and Simplified Chinese sit side by side at every use, so none can fall behind. */
class Tr(val lang: Lang) {
    val zh get() = lang != Lang.EN
    operator fun invoke(en: String, zh: String, cn: String) = when (lang) { Lang.EN -> en; Lang.HANT -> zh; Lang.HANS -> cn }
}

val LocalTr = staticCompositionLocalOf { Tr(Lang.EN) }

class Palette(
    val bg: Color, val surface: Color, val field: Color, val ink: Color, val soft: Color, val line: Color,
    val accent: Color, val onAccent: Color, val up: Color, val down: Color, val dark: Boolean,
)

val lightPalette = Palette(
    Color(0xFFE9F0EC), Color.White, Color(0xFFF0F5F2), Color(0xFF12211C), Color(0xFF52645C), Color(0xFFD0DCD5),
    Color(0xFF0B6B50), Color.White, Color(0xFF0B6B50), Color(0xFFB9202C), false,
)
val darkPalette = Palette(
    Color(0xFF0D1512), Color(0xFF16211D), Color(0xFF1F2C27), Color(0xFFE8F0EC), Color(0xFF9FB2A9), Color(0xFF2C3B35),
    Color(0xFF5FD3A6), Color(0xFF06231A), Color(0xFF5FD3A6), Color(0xFFFF8F89), true,
)
val glassPalette = Palette(
    Color(0xFF0B3A36), Color(0xFF17403C), Color(0x24FFFFFF), Color.White, Color(0xDBFFFFFF), Color(0x42FFFFFF),
    Color(0xFFC9F7E1), Color(0xFF06312A), Color(0xFFB4F8D6), Color(0xFFFFC2BD), true,
)

val LocalPalette = staticCompositionLocalOf { lightPalette }
val LocalLook = staticCompositionLocalOf { Look.LIGHT }

/** What glass cards bend: the wallpaper. */
val LocalWall = staticCompositionLocalOf<LayerBackdrop?> { null }

/** What floating bars bend: the wallpaper and the page scrolling over it. */
val LocalPage = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
fun MahjongTheme(look: Look, lang: Lang, content: @Composable () -> Unit) {
    val p = when (look) { Look.LIGHT -> lightPalette; Look.DARK -> darkPalette; Look.GLASS -> glassPalette }
    val base = if (p.dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.ink,
        surface = p.surface, onSurface = p.ink, onSurfaceVariant = p.soft, outline = p.line,
        surfaceContainerHigh = p.surface, surfaceContainerHighest = p.field, error = p.down,
        surfaceContainer = p.surface, secondaryContainer = p.field, onSecondaryContainer = p.ink,
    )
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let {
            WindowCompat.getInsetsController(it, view).run {
                isAppearanceLightStatusBars = !p.dark
                isAppearanceLightNavigationBars = !p.dark
            }
        }
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalPalette provides p, LocalLook provides look, LocalTr provides Tr(lang),
            LocalContentColor provides p.ink, content = content,
        )
    }
}

/** Page background, page content, and a bar floating over both. */
@Composable
fun Stage(bar: @Composable BoxScope.() -> Unit, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    if (LocalLook.current != Look.GLASS) {
        Box(Modifier.fillMaxSize().background(p.bg)) { content(); bar() }
        return
    }
    val wall = rememberLayerBackdrop()
    val page = rememberLayerBackdrop()
    CompositionLocalProvider(LocalWall provides wall, LocalPage provides page) {
        Box(Modifier.fillMaxSize().background(p.bg)) {
            Box(Modifier.fillMaxSize().layerBackdrop(page)) {
                Wallpaper(Modifier.fillMaxSize().layerBackdrop(wall))
                content()
            }
            bar()
        }
    }
}

/** Oversized 筒 circles and 索 sticks: strong edges, so the glass has something to bend. */
@Composable
private fun Wallpaper(modifier: Modifier) = Canvas(modifier) {
    drawRect(Brush.linearGradient(listOf(Color(0xFF0A4A40), Color(0xFF0B3550), Color(0xFF2A2456)), Offset.Zero, Offset(size.width, size.height)))
    val w = size.width
    fun dot(x: Float, y: Float, r: Float, outer: Color, ring: Color, core: Color) {
        val c = Offset(x * w, y * size.height)
        drawCircle(outer, r * w, c)
        drawCircle(ring, r * w * .72f, c, style = Stroke(r * w * .16f))
        drawCircle(core, r * w * .34f, c)
    }
    dot(.92f, .10f, .40f, Color(0xFF11694F), Color(0xFF0A4A40), Color(0xFF1B4480))
    dot(.06f, .43f, .34f, Color(0xFF23509A), Color(0xFF102F5E), Color(0xFF127A5E))
    dot(.88f, .72f, .36f, Color(0xFF8A2433), Color(0xFF54152A), Color(0xFF23509A))
    rotate(-24f, Offset(w * .2f, size.height * .86f)) {
        for (i in 0..2) for (j in 0..1) {
            val o = Offset(w * (.02f + i * .15f), size.height * (.76f + j * .13f))
            drawRoundRect(Color(0xFF178F6A), o, Size(w * .085f, size.height * .115f), CornerRadius(w * .05f))
            drawRoundRect(Color(0xFF0A4A40), o + Offset(w * .035f, size.height * .015f), Size(w * .015f, size.height * .085f), CornerRadius(w * .01f))
        }
    }
}

val cardShape = RoundedCornerShape(18.dp)

/** A card surface. [floating] bars bend the page itself; [lite] skips the lens for long lists. */
@Composable
fun Modifier.panel(shape: CornerBasedShape = cardShape, floating: Boolean = false, lite: Boolean = false): Modifier {
    val p = LocalPalette.current
    if (LocalLook.current != Look.GLASS) return this.clip(shape).background(p.surface).border(1.dp, p.line, shape)
    val back = if (floating) LocalPage.current else LocalWall.current
    if (lite || back == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S)
        return this.clip(shape)
            .background(if (floating) Color(0xF0123B3A) else Color(0x66062A28))
            .border(1.dp, p.line, shape)
    return this.drawBackdrop(
        backdrop = back,
        shape = { shape },
        effects = {
            vibrancy()
            blur((if (floating) 5.dp else 3.dp).toPx())
            lens(16.dp.toPx(), 30.dp.toPx(), chromaticAberration = floating)
        },
        highlight = { Highlight.Default.copy(width = 1.dp, alpha = .9f) },
        shadow = { Shadow(radius = 18.dp, color = Color.Black.copy(alpha = .22f)) },
        onDrawSurface = { drawRect(if (floating) Color(0x8C052624) else Color(0x5C052624)) },
    ).clip(shape)
}
