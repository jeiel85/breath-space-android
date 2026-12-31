package com.jeiel85.breathspace.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.breathspace.R

private val family = FontFamily(Font(R.font.sans_light, FontWeight.Light), Font(R.font.sans_regular, FontWeight.Normal))
private val glow = Shadow(Color(0x99000A1E), Offset(0f, 1f), 14f)

val Ink = Color(0xFFF3F8FF)
val Dim = Color(0xC7E2EEFF)
val Faint = Color(0x8FD6E6FF)
val Line = Color(0x24FFFFFF)

object Type {
    private val even = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
    /** 한글을 낱말 가운데서 끊지 않는다(안드로이드 13부터). */
    private val phrase = LineBreak(LineBreak.Strategy.HighQuality, LineBreak.Strictness.Normal, LineBreak.WordBreak.Phrase)
    val display = TextStyle(Ink, 30.sp, FontWeight.Light, fontFamily = family, lineHeight = 40.sp, letterSpacing = (-0.4).sp, shadow = glow, lineHeightStyle = even)
    val title = TextStyle(Ink, 20.sp, FontWeight.Light, fontFamily = family, lineHeight = 28.sp, shadow = glow, lineHeightStyle = even)
    val body = TextStyle(Ink, 16.sp, FontWeight.Normal, fontFamily = family, lineHeight = 24.sp, shadow = glow, lineHeightStyle = even, lineBreak = phrase)
    val small = TextStyle(Dim, 14.sp, FontWeight.Normal, fontFamily = family, lineHeight = 21.sp, shadow = glow, lineHeightStyle = even, lineBreak = phrase)
    val count = TextStyle(Dim, 22.sp, FontWeight.Light, fontFamily = family, lineHeight = 28.sp, shadow = glow, fontFeatureSettings = "tnum")
}

@Composable
fun Say(text: String, style: TextStyle = Type.body, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Unspecified, color: Color = Color.Unspecified, lines: Int = Int.MAX_VALUE) =
    BasicText(text, modifier, style.merge(TextStyle(color = color, textAlign = align)), maxLines = lines)

/** 물속의 유리 같은 단추. */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, strong: Boolean = false, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }; val down by touch.collectIsPressedAsState(); val k by animateFloatAsState(if (down) 0.96f else 1f, label = "k")
    Box(
        modifier.scale(k).clip(CircleShape)
            .background(Brush.verticalGradient(if (strong) listOf(Color(0x52FFFFFF), Color(0x24FFFFFF)) else listOf(Color(0x1FFFFFFF), Color(0x0FFFFFFF))))
            .border(1.dp, Brush.verticalGradient(listOf(Color(if (strong) 0x99FFFFFF else 0x4DFFFFFF), Color(0x1AFFFFFF))), CircleShape)
            .clickable(touch, null, role = Role.Button, onClick = onClick).defaultMinSize(minHeight = if (strong) 60.dp else 48.dp).padding(horizontal = if (strong) 44.dp else 22.dp),
        Alignment.Center,
    ) { Say(text, if (strong) Type.title else Type.body) }
}

/** 여럿 가운데 하나. 고른 것은 밝고 아래에 빛이 맺힌다. */
@Composable
fun Pick(text: String, chosen: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val lit by animateFloatAsState(if (chosen) 1f else 0f, label = "lit")
    Box(modifier.clip(CircleShape).selectable(chosen, role = Role.RadioButton, onClick = onClick).background(Color.White.copy(alpha = 0.17f * lit)).defaultMinSize(56.dp, 48.dp).padding(horizontal = 14.dp), Alignment.Center) {
        Say(text, Type.body, color = if (chosen) Ink else Dim)
    }
}

@Composable
fun Switch(on: Boolean, name: String, onChange: (Boolean) -> Unit) {
    val x by animateFloatAsState(if (on) 1f else 0f, label = "x")
    Box(Modifier.size(56.dp, 48.dp).toggleable(on, MutableInteractionSourceNone(), null, role = Role.Switch, onValueChange = onChange).semantics { contentDescription = name }, Alignment.Center) {
        Canvas(Modifier.size(48.dp, 28.dp)) {
            val r = size.height / 2
            drawRoundRect(Color(0x22FFFFFF), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r)); drawRoundRect(Color(0xFF6FC3F0).copy(alpha = 0.75f * x), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
            drawRoundRect(Color(0x40FFFFFF), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r), style = Stroke(1.dp.toPx())); drawCircle(Ink, r - 4.dp.toPx(), Offset(r + (size.width - 2 * r) * x, r))
        }
    }
}

@Composable private fun MutableInteractionSourceNone() = remember { MutableInteractionSource() }

enum class Glyph { CLOSE, BACK, LOG, SETTINGS, SOUND, MUTE, TOUCH, STILL, NEXT }

@Composable
fun IconButton(glyph: Glyph, name: String, modifier: Modifier = Modifier, faint: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier.size(48.dp).clip(CircleShape).clickable(enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = name }, Alignment.Center) { Canvas(Modifier.size(24.dp)) { glyph(glyph, if (!enabled) Line else if (faint) Faint else Ink) } }
}

/** 선 하나로 그린 그림들. 24칸 위에 그린다. */
private fun DrawScope.glyph(g: Glyph, c: Color) {
    val u = size.width / 24f; val s = Stroke(1.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun line(vararg p: Float) = drawPath(Path().apply { moveTo(p[0] * u, p[1] * u); for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u) }, c, style = s)
    when (g) {
        Glyph.CLOSE -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
        Glyph.BACK -> line(14.5f, 5.5f, 8f, 12f, 14.5f, 18.5f)
        Glyph.NEXT -> line(9.5f, 5.5f, 16f, 12f, 9.5f, 18.5f)
        Glyph.LOG -> {
            drawPath(Path().apply { moveTo(4.5f * u, 11.5f * u); cubicTo(4.5f * u, 1.8f * u, 19.5f * u, 1.8f * u, 19.5f * u, 11.5f * u); cubicTo(17f * u, 10f * u, 14.5f * u, 10f * u, 12f * u, 11.5f * u); cubicTo(9.5f * u, 10f * u, 7f * u, 10f * u, 4.5f * u, 11.5f * u) }, c, style = s)
            for ((x, d) in listOf(7.6f to 1f, 12f to -1f, 16.4f to 1f)) drawPath(Path().apply { moveTo(x * u, 14f * u); cubicTo((x - 1.6f * d) * u, 16f * u, (x + 1.6f * d) * u, 18f * u, x * u, 20.5f * u) }, c, style = s)
        }
        Glyph.SETTINGS -> { line(4f, 8f, 13f, 8f); line(18.4f, 8f, 20f, 8f); drawCircle(c, 2.5f * u, Offset(15.7f * u, 8f * u), style = s); line(4f, 16f, 5.6f, 16f); line(11f, 16f, 20f, 16f); drawCircle(c, 2.5f * u, Offset(8.3f * u, 16f * u), style = s) }
        Glyph.SOUND, Glyph.MUTE -> {
            drawPath(Path().apply { moveTo(4f * u, 9.6f * u); lineTo(7.4f * u, 9.6f * u); lineTo(11.6f * u, 6f * u); lineTo(11.6f * u, 18f * u); lineTo(7.4f * u, 14.4f * u); lineTo(4f * u, 14.4f * u); close() }, c, style = s)
            if (g == Glyph.MUTE) { line(15.4f, 9.6f, 20.2f, 14.4f); line(20.2f, 9.6f, 15.4f, 14.4f) } else { drawArc(c, -45f, 90f, false, Offset(10.8f * u, 8.4f * u), Size(7.2f * u, 7.2f * u), style = s); drawArc(c, -45f, 90f, false, Offset(9.4f * u, 5.2f * u), Size(13.6f * u * 0.86f, 13.6f * u), style = s) }
        }
        Glyph.TOUCH, Glyph.STILL -> {
            drawRoundRect(c, Offset(8f * u, 5f * u), Size(8f * u, 14f * u), androidx.compose.ui.geometry.CornerRadius(2f * u), style = s)
            if (g == Glyph.STILL) line(4.5f, 19.5f, 19.5f, 4.5f) else { line(4.6f, 9f, 4.6f, 15f); line(19.4f, 9f, 19.4f, 15f) }
        }
    }
}
