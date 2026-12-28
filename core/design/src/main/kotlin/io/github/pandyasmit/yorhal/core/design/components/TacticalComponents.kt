package io.github.pandyasmit.yorhal.core.design.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical

enum class TacticalTone { DEFAULT, OK, WARN, ERR, INFO, PRIMARY }

@Immutable
data class TacticalNavItem<T>(
    val id: T,
    val label: String,
    val icon: ImageVector,
    val showAlertDot: Boolean = false,
)

/**
 * Reusable flat Tactical backdrop: solid canvas + subtle 28dp hairline grid
 * + optional CRT 4dp scanlines (strictly disabled on light themes & reduced motion).
 */
@Composable
fun TacticalBackdrop(modifier: Modifier = Modifier) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    val showScanlines = t.scanlines && !reducedMotion

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(t.bgCanvas),
    ) {
        val step = 28.dp.toPx()
        val line = t.gridLine
        var x = 0f
        while (x < size.width) {
            drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }
        if (showScanlines) {
            val sl = Color.White.copy(alpha = 0.028f)
            val gap = 4.dp.toPx()
            var sy = 0f
            while (sy < size.height) {
                drawLine(sl, Offset(0f, sy), Offset(size.width, sy), strokeWidth = 1f)
                sy += gap
            }
        }
    }
}

/**
 * Primary Tactical container using one shared shape instance for clip, background, and border
 * so chamfered CutCornerShape edges stay razor sharp with zero subpixel bleed.
 */
@Composable
fun TacticalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    contentPadding: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = LocalYorhalTactical.current
    val shape = t.cardShape
    val bg = backgroundColor ?: t.bgSurface
    val brd = borderColor ?: t.border

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, brd, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
    ) {
        CompositionLocalProvider(LocalContentColor provides t.text) {
            content()
        }
    }
}

@Composable
fun TacticalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: TacticalTone = TacticalTone.DEFAULT,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    val t = LocalYorhalTactical.current
    val shape = t.buttonShape
    val (bg, brd, fg) = when (tone) {
        TacticalTone.PRIMARY -> Triple(t.accent, t.accent, t.accentInk)
        TacticalTone.WARN -> Triple(t.warnSoft, t.warnBorder, t.warn)
        TacticalTone.ERR -> Triple(t.errSoft, t.err, t.err)
        TacticalTone.OK -> Triple(t.okSoft, t.ok, t.ok)
        TacticalTone.INFO -> Triple(t.infoSoft, t.info, t.info)
        TacticalTone.DEFAULT -> Triple(t.bgSurface2, t.borderStrong, t.text)
    }
    val alpha = if (enabled) 1f else 0.45f

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg.copy(alpha = bg.alpha * alpha), shape)
            .border(1.dp, brd.copy(alpha = brd.alpha * alpha), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fg.copy(alpha = alpha),
                modifier = Modifier.padding(end = 6.dp).size(14.dp),
            )
        }
        Text(
            text = text.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = fg.copy(alpha = alpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TacticalHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val t = LocalYorhalTactical.current
    val shape = t.buttonShape
    val bg = if (primary) t.accent else t.bgSurface
    val brd = if (primary) t.accent else t.border
    val fg = if (primary) t.accentInk else t.text

    Box(
        modifier = modifier
            .size(34.dp)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, brd, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = fg, modifier = Modifier.size(17.dp))
    }
}

@Composable
fun TacticalBadge(
    text: String,
    tone: TacticalTone = TacticalTone.DEFAULT,
    modifier: Modifier = Modifier,
) {
    val t = LocalYorhalTactical.current
    val (bg, brd, fg) = when (tone) {
        TacticalTone.OK -> Triple(t.okSoft, t.ok, t.ok)
        TacticalTone.WARN -> Triple(t.warnSoft, t.warnBorder, t.warn)
        TacticalTone.ERR -> Triple(t.errSoft, t.err, t.err)
        TacticalTone.INFO -> Triple(t.infoSoft, t.info, t.info)
        TacticalTone.PRIMARY -> Triple(t.accent, t.accent, t.accentInk)
        TacticalTone.DEFAULT -> Triple(t.accentSoft, t.accentBorder, t.accent)
    }
    Box(
        modifier = modifier
            .background(bg, t.chipShape)
            .border(1.dp, brd, t.chipShape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
fun TacticalChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalYorhalTactical.current
    val bg by animateColorAsState(if (selected) t.accent else t.bgSurface, ExpressiveMotion.fastEffects(), label = "tcBg")
    val brd by animateColorAsState(if (selected) t.accent else t.border, ExpressiveMotion.fastEffects(), label = "tcBrd")
    val fg by animateColorAsState(if (selected) t.accentInk else t.textMuted, ExpressiveMotion.fastEffects(), label = "tcFg")

    Box(
        modifier = modifier
            .clip(t.chipShape)
            .background(bg, t.chipShape)
            .border(1.dp, brd, t.chipShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
fun TacticalSectionHeader(
    left: String,
    right: String = "",
    modifier: Modifier = Modifier,
) {
    val t = LocalYorhalTactical.current
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = left.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = t.textDim,
        )
        if (right.isNotBlank()) {
            Text(
                text = right.uppercase(),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = t.textDim,
            )
        }
    }
}

@Composable
fun TacticalItemRow(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val t = LocalYorhalTactical.current
    val shape = t.cardShape
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.bgSurface, shape)
            .border(1.dp, t.border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = t.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    color = t.textDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            trailing()
        }
    }
}

@Composable
fun TacticalSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val t = LocalYorhalTactical.current
    val brd = if (checked) t.accent else t.borderStrong
    val bg = if (checked) t.accentSoft else t.bgInset
    val knob = if (checked) t.accent else t.textDim
    val alpha = if (enabled) 1f else 0.4f

    Box(
        modifier = modifier
            .size(width = 40.dp, height = 22.dp)
            .background(bg.copy(alpha = bg.alpha * alpha), t.chipShape)
            .border(1.dp, brd.copy(alpha = brd.alpha * alpha), t.chipShape)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(3.dp),
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .offset(x = if (checked) 18.dp else 0.dp)
                .background(knob.copy(alpha = alpha)),
        )
    }
}

/**
 * Reusable 15-segment telemetry bar for TOTP countdowns, password entropy, and transfer progress.
 */
@Composable
fun TacticalSegmentBar(
    activeCount: Int,
    totalCount: Int = 15,
    tone: TacticalTone = TacticalTone.PRIMARY,
    modifier: Modifier = Modifier,
) {
    val t = LocalYorhalTactical.current
    val activeColor = when (tone) {
        TacticalTone.OK -> t.ok
        TacticalTone.WARN -> t.warn
        TacticalTone.ERR -> t.err
        TacticalTone.INFO -> t.info
        else -> t.accent
    }
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0 until totalCount) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .background(if (i < activeCount) activeColor else t.border),
            )
        }
    }
}

/**
 * Docked top-bordered Tactical bottom navigation bar with sharp top active indicator line.
 * Works cleanly across any number of Yorhal app tabs (2–5).
 */
@Composable
fun <T> TacticalBottomNav(
    items: List<TacticalNavItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalYorhalTactical.current
    Column(modifier = modifier.fillMaxWidth().background(t.bgSurface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))
        Row(modifier = Modifier.fillMaxWidth().height(56.dp)) {
            for (item in items) {
                val active = item.id == selected
                val fg = if (active) t.accent else t.textDim
                val bg = if (active) t.accentSoft else Color.Transparent
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(bg)
                        .clickable { onSelect(item.id) },
                ) {
                    if (active) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(t.accent),
                        )
                    }
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Box {
                            Icon(item.icon, contentDescription = item.label, tint = fg, modifier = Modifier.size(17.dp))
                            if (item.showAlertDot) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .align(Alignment.TopEnd)
                                        .offset(x = 5.dp, y = (-2).dp)
                                        .background(t.warn, CircleShape),
                                )
                            }
                        }
                        Text(
                            text = item.label.uppercase(),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = fg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TacticalToast(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val t = LocalYorhalTactical.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(t.buttonShape)
            .background(t.bgSurface2, t.buttonShape)
            .border(1.dp, t.accentBorder, t.buttonShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = t.text,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel.uppercase(),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = t.accent,
                modifier = Modifier.clickable(onClick = onAction).padding(start = 10.dp),
            )
        } else {
            Text(
                text = "[ACK]",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = t.accent,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}
