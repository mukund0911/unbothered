package app.unbothered.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The shades glyph from the app icon: two lenses joined by a bar (the voicemail symbol).
 * Drawn on a 56 x 28 grid, so give it a 2:1 size.
 */
@Composable
fun ShadesGlyph(modifier: Modifier, color: Color, glint: Color? = Color.White) {
    Canvas(modifier) {
        val s = size.width / 56f
        fun p(x: Float, y: Float) = Offset((x - 26f) * s, (y - 40f) * s)
        drawCircle(color, radius = 12f * s, center = p(40f, 54f))
        drawCircle(color, radius = 12f * s, center = p(68f, 54f))
        drawRoundRect(color, topLeft = p(40f, 62.5f), size = Size(28f * s, 3.5f * s), cornerRadius = CornerRadius(1.2f * s))
        if (glint != null) {
            for (cx in listOf(40f, 68f)) {
                drawArc(
                    glint, startAngle = 200f, sweepAngle = 55f, useCenter = false,
                    topLeft = p(cx - 7.5f, 46.5f), size = Size(15f * s, 15f * s),
                    style = Stroke(width = 2.2f * s, cap = StrokeCap.Round),
                )
            }
        }
    }
}

/** The app icon itself, for the setup screen. */
@Composable
fun AppIcon(size: Dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.27f)).background(C.Sky),
        contentAlignment = Alignment.Center,
    ) {
        ShadesGlyph(Modifier.width(size * 0.52f).height(size * 0.26f), color = C.Ink)
    }
}

/** White rounded card that holds rows separated by thin lines. */
@Composable
fun CardBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.Card).padding(horizontal = 18.dp),
        content = content,
    )
}

@Composable
fun RowDivider() = HorizontalDivider(thickness = 1.dp, color = C.Line)

/** A settings-style row: title, optional subtitle and extra content, and something on the right. */
@Composable
fun SettingRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    below: (@Composable ColumnScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.rowTitle)
            if (subtitle != null) Text(subtitle, style = T.small, modifier = Modifier.padding(top = 2.dp))
            if (below != null) below()
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = C.Sky,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = C.Off,
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

enum class TagKind(val bg: Color, val fg: Color) {
    Sky(C.SkySoft, C.SkyDeep),
    Grey(C.GreySoft, C.Grey),
    Green(C.GreenSoft, C.Green),
}

@Composable
fun Tag(text: String, kind: TagKind) {
    Text(
        text,
        style = T.tag.copy(color = kind.fg),
        modifier = Modifier.clip(CircleShape).background(kind.bg).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** A rounded square tile holding a line icon. */
@Composable
fun IconTile(icon: ImageVector, bg: Color, fg: Color, size: Dp = 38.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
    }
}

/** Small uppercase label above a group of settings. */
@Composable
fun GroupLabel(text: String) {
    Text(text.uppercase(), style = T.overline, modifier = Modifier.padding(start = 6.dp, top = 22.dp, bottom = 8.dp))
}

@Composable
fun Chip(text: String, selected: Boolean = false, onClick: (() -> Unit)? = null, trailing: ImageVector? = null, struck: Boolean = false) {
    Row(
        Modifier.clip(CircleShape)
            .background(if (selected) C.Ink else C.Surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 11.dp, end = if (trailing != null) 7.dp else 11.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = T.caption.copy(
                color = when {
                    selected -> Color.White
                    struck -> C.Faint
                    else -> C.Grey
                },
                textDecoration = if (struck) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing != null) {
            Spacer(Modifier.width(4.dp))
            Icon(trailing, contentDescription = null, tint = C.Faint, modifier = Modifier.size(14.dp))
        }
    }
}
