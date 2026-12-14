package com.example.mysudoku.ui.themes

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.mysudoku.R
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.digitsIn

@Composable
internal fun boardSymbolName(theme: BoardTheme, digit: Int): String = when (theme) {
    BoardTheme.NUMBERS -> digit.toString()
    BoardTheme.CHESS, BoardTheme.SOLAR_SYSTEM, BoardTheme.HARLEY ->
        stringResource(illustrations.getValue(theme)[digit - 1].name)
    BoardTheme.SPORTS, BoardTheme.FLAGS, BoardTheme.FRUITS, BoardTheme.INSTRUMENTS ->
        stringResource(emoji.getValue(theme)[digit - 1].name)
    BoardTheme.SHAPES -> stringResource(swatches[digit - 1].shapeName)
    BoardTheme.COLORS -> stringResource(swatches[digit - 1].colorName)
}

@Composable
internal fun boardSymbolNames(theme: BoardTheme, mask: Int): String =
    digitsIn(mask).map { boardSymbolName(theme, it) }.joinToString(", ")

@Composable
internal fun BoardSymbol(
    theme: BoardTheme,
    digit: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.titleLarge,
    tint: Color = LocalContentColor.current,
) {
    when (theme) {
        BoardTheme.NUMBERS -> Text(digit.toString(), modifier, color = tint, style = textStyle, maxLines = 1)
        BoardTheme.CHESS, BoardTheme.SOLAR_SYSTEM, BoardTheme.HARLEY -> Icon(
            painter = painterResource(illustrations.getValue(theme)[digit - 1].drawable),
            contentDescription = null,
            modifier = modifier.size(size),
            tint = if (theme == BoardTheme.CHESS) tint else Color.Unspecified,
        )
        BoardTheme.SPORTS, BoardTheme.FLAGS, BoardTheme.FRUITS, BoardTheme.INSTRUMENTS -> {
            val fontSize = with(LocalDensity.current) { (size * 0.9f).toSp() }
            Text(
                text = emoji.getValue(theme)[digit - 1].glyph,
                modifier = modifier,
                style = textStyle.copy(fontSize = fontSize, lineHeight = fontSize * 1.15f),
                maxLines = 1,
            )
        }
        BoardTheme.SHAPES -> ShapeTile(digit, modifier.size(size))
        BoardTheme.COLORS -> Box(modifier.size(size).background(boardSwatchColor(digit), RoundedCornerShape(3.dp)))
    }
}

internal fun boardSwatchColor(digit: Int): Color = swatches[digit - 1].color

internal fun swatchInk(fill: Color): Color = if (fill.luminance() > 0.42f) Color(0xFF202622) else Color.White

@Composable
private fun ShapeTile(digit: Int, modifier: Modifier) {
    val fill = boardSwatchColor(digit)
    val mark = swatchInk(fill)
    Canvas(modifier.background(fill, RoundedCornerShape(percent = 24))) {
        val reach = size.minDimension * 0.23f
        val stroke = size.minDimension * 0.09f
        val left = center - Offset(reach, 0f)
        val right = center + Offset(reach, 0f)
        val top = center - Offset(0f, reach)
        val bottom = center + Offset(0f, reach)
        when (digit) {
            1 -> drawCircle(mark, radius = reach * 0.8f)
            2 -> drawLine(mark, left, right, stroke, StrokeCap.Round)
            3 -> drawPath(Path().apply {
                moveTo(top.x, top.y)
                lineTo(left.x, bottom.y)
                lineTo(right.x, bottom.y)
                close()
            }, mark)
            4 -> drawRect(mark, center - Offset(reach, reach) * 0.8f, Size(reach * 1.6f, reach * 1.6f))
            5 -> drawPath(Path().apply {
                moveTo(top.x, top.y)
                lineTo(right.x, right.y)
                lineTo(bottom.x, bottom.y)
                lineTo(left.x, left.y)
                close()
            }, mark)
            6 -> for (direction in listOf(-1, 1)) {
                val offset = Offset(0f, reach * 0.5f * direction)
                drawLine(mark, left + offset, right + offset, stroke, StrokeCap.Round)
            }
            7 -> {
                drawLine(mark, top, bottom, stroke, StrokeCap.Round)
                drawLine(mark, left, right, stroke, StrokeCap.Round)
            }
            8 -> drawCircle(mark, radius = reach, style = Stroke(stroke))
            9 -> for (point in listOf(left, center, right)) {
                drawCircle(mark, radius = stroke * 0.55f, center = point)
            }
        }
    }
}

private data class DrawableToken(@get:DrawableRes val drawable: Int, @get:StringRes val name: Int)
private data class EmojiToken(val glyph: String, @get:StringRes val name: Int)
private data class Swatch(val color: Color, @get:StringRes val colorName: Int, @get:StringRes val shapeName: Int)

private val illustrations = mapOf(
    BoardTheme.CHESS to listOf(
        DrawableToken(R.drawable.board_piece_pawn, R.string.symbol_pawn),
        DrawableToken(R.drawable.board_piece_knight, R.string.symbol_knight),
        DrawableToken(R.drawable.board_piece_bishop, R.string.symbol_bishop),
        DrawableToken(R.drawable.board_piece_archer, R.string.symbol_archer),
        DrawableToken(R.drawable.board_piece_rook, R.string.symbol_rook),
        DrawableToken(R.drawable.board_piece_catapult, R.string.symbol_catapult),
        DrawableToken(R.drawable.board_piece_campfire, R.string.symbol_campfire),
        DrawableToken(R.drawable.board_piece_king, R.string.symbol_king),
        DrawableToken(R.drawable.board_piece_queen, R.string.symbol_queen),
    ),
    BoardTheme.SOLAR_SYSTEM to listOf(
        DrawableToken(R.drawable.board_planet_sun, R.string.symbol_sun),
        DrawableToken(R.drawable.board_planet_mercury, R.string.symbol_mercury),
        DrawableToken(R.drawable.board_planet_venus, R.string.symbol_venus),
        DrawableToken(R.drawable.board_planet_earth, R.string.symbol_earth),
        DrawableToken(R.drawable.board_planet_mars, R.string.symbol_mars),
        DrawableToken(R.drawable.board_planet_jupiter, R.string.symbol_jupiter),
        DrawableToken(R.drawable.board_planet_saturn, R.string.symbol_saturn),
        DrawableToken(R.drawable.board_planet_uranus, R.string.symbol_uranus),
        DrawableToken(R.drawable.board_planet_neptune, R.string.symbol_neptune),
    ),
    BoardTheme.HARLEY to listOf(
        DrawableToken(R.drawable.board_harley_motorcycle, R.string.symbol_harley_motorcycle),
        DrawableToken(R.drawable.board_harley_wheel, R.string.symbol_harley_wheel),
        DrawableToken(R.drawable.board_harley_exhaust, R.string.symbol_harley_exhaust),
        DrawableToken(R.drawable.board_harley_mountain_road, R.string.symbol_harley_mountain_road),
        DrawableToken(R.drawable.board_harley_handlebar, R.string.symbol_harley_handlebar),
        DrawableToken(R.drawable.board_harley_traffic_light, R.string.symbol_harley_traffic_light),
        DrawableToken(R.drawable.board_harley_shock, R.string.symbol_harley_shock),
        DrawableToken(R.drawable.board_harley_gloves, R.string.symbol_harley_gloves),
        DrawableToken(R.drawable.board_harley_tank, R.string.symbol_harley_tank),
    ),
)

private val emoji = mapOf(
    BoardTheme.SPORTS to listOf(
        EmojiToken("⚽", R.string.symbol_football),
        EmojiToken("🏀", R.string.symbol_basketball),
        EmojiToken("🎾", R.string.symbol_tennis),
        EmojiToken("🏐", R.string.symbol_volleyball),
        EmojiToken("🏈", R.string.symbol_american_football),
        EmojiToken("⚾", R.string.symbol_baseball),
        EmojiToken("🏓", R.string.symbol_table_tennis),
        EmojiToken("🏸", R.string.symbol_badminton),
        EmojiToken("🥊", R.string.symbol_boxing),
    ),
    BoardTheme.FLAGS to listOf(
        EmojiToken("🇫🇷", R.string.symbol_france),
        EmojiToken("🇯🇵", R.string.symbol_japan),
        EmojiToken("🇨🇦", R.string.symbol_canada),
        EmojiToken("🇧🇷", R.string.symbol_brazil),
        EmojiToken("🇨🇭", R.string.symbol_switzerland),
        EmojiToken("🇸🇪", R.string.symbol_sweden),
        EmojiToken("🇬🇧", R.string.symbol_united_kingdom),
        EmojiToken("🇿🇦", R.string.symbol_south_africa),
        EmojiToken("🇰🇷", R.string.symbol_south_korea),
    ),
    BoardTheme.FRUITS to listOf(
        EmojiToken("🍎", R.string.symbol_apple),
        EmojiToken("🍌", R.string.symbol_banana),
        EmojiToken("🍇", R.string.symbol_grapes),
        EmojiToken("🍉", R.string.symbol_watermelon),
        EmojiToken("🍓", R.string.symbol_strawberry),
        EmojiToken("🍍", R.string.symbol_pineapple),
        EmojiToken("🍐", R.string.symbol_pear),
        EmojiToken("🍒", R.string.symbol_cherries),
        EmojiToken("🍊", R.string.symbol_orange_fruit),
    ),
    BoardTheme.INSTRUMENTS to listOf(
        EmojiToken("🎹", R.string.symbol_piano),
        EmojiToken("🎸", R.string.symbol_guitar),
        EmojiToken("🎻", R.string.symbol_violin),
        EmojiToken("🎺", R.string.symbol_trumpet),
        EmojiToken("🎷", R.string.symbol_saxophone),
        EmojiToken("🥁", R.string.symbol_drum),
        EmojiToken("🪗", R.string.symbol_accordion),
        EmojiToken("🪕", R.string.symbol_banjo),
        EmojiToken("🔔", R.string.symbol_bell),
    ),
)

private val swatches = listOf(
    Swatch(Color(0xFFBE384A), R.string.symbol_red, R.string.symbol_disc),
    Swatch(Color(0xFF2D62B5), R.string.symbol_blue, R.string.symbol_dash),
    Swatch(Color(0xFF2C7B51), R.string.symbol_green, R.string.symbol_triangle),
    Swatch(Color(0xFFC26328), R.string.symbol_orange, R.string.symbol_square),
    Swatch(Color(0xFF7651A9), R.string.symbol_purple, R.string.symbol_diamond),
    Swatch(Color(0xFFE5B944), R.string.symbol_yellow, R.string.symbol_equals),
    Swatch(Color(0xFFC3447A), R.string.symbol_pink, R.string.symbol_plus),
    Swatch(Color(0xFF268F94), R.string.symbol_teal, R.string.symbol_ring),
    Swatch(Color(0xFF81563E), R.string.symbol_brown, R.string.symbol_three_dots),
)
