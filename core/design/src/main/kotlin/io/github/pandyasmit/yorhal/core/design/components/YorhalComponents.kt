package io.github.pandyasmit.yorhal.core.design.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalExtraColors
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabular
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Navigation destination with explicit light and dark accent colors so labels/icons
 * always maintain strong contrast on both light and dark pill bars.
 */
@Immutable
data class YorhalNavDestination<T>(
    val id: T,
    val label: String,
    val icon: ImageVector,
    val accentLight: Color,
    val accentDark: Color,
    val badgeCount: Int = 0,
) {
    fun accent(isDark: Boolean): Color = if (isDark) accentDark else accentLight
}

/** 4dp-grid segmented card stack corners: 20dp outer, 4dp inner seams. */
fun segmentedRowShape(index: Int, count: Int): Shape {
    val top = if (index == 0) 20.dp else 4.dp
    val bottom = if (index == count - 1) 20.dp else 4.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
}

@Composable
fun Modifier.yorhalPressBounce(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "press_bounce",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun YorhalGradientIconTile(
    icon: ImageVector,
    gradient: YorhalGradient,
    contentDescription: String? = null,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    corner: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(gradient.spec.brush()),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = gradient.spec.ink,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Reusable 2-column Bento section tile for Yorhal apps.
 * Set [subtleCornerCircle] = false for a pure clean gradient face.
 */
@Composable
fun YorhalBentoTile(
    title: String,
    subtitle: String,
    count: Int,
    icon: ImageVector,
    startColor: Color,
    endColor: Color,
    subtleCornerCircle: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalYorhalTactical.current
    val useOceanColors = t.theme == TacticalTheme.OCEAN
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, ExpressiveMotion.fastSpatial(), label = "bentoScale")

    val tileStart = if (useOceanColors) startColor else t.bgSurface2
    val tileEnd = if (useOceanColors) endColor else t.bgSurface
    val contentFg = if (useOceanColors) Color.White else t.text
    val subFg = if (useOceanColors) Color.White.copy(alpha = 0.86f) else t.textMuted
    val iconBg = if (useOceanColors) Color.White.copy(alpha = 0.22f) else t.accentSoft
    val iconFg = if (useOceanColors) Color.White else t.accent
    val iconBorder = if (useOceanColors) Color.Transparent else t.accentBorder
    val tileBorder = if (useOceanColors) Color.Transparent else t.borderStrong
    val circleColor = if (useOceanColors) Color.White.copy(alpha = 0.11f) else t.accent.copy(alpha = 0.08f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(114.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (!useOceanColors) Modifier.border(1.dp, tileBorder, t.cardShape) else Modifier),
        shape = t.cardShape,
        color = tileStart,
        contentColor = contentFg,
        shadowElevation = if (useOceanColors) 2.dp else 0.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(color = iconFg),
                    onClick = onClick,
                ),
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(tileStart, tileEnd),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                )
                if (subtleCornerCircle) {
                    drawCircle(
                        color = circleColor,
                        radius = size.height * 0.56f,
                        center = Offset(size.width * 0.94f, size.height * 0.10f),
                    )
                }
            }
            Column(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(t.chipShape)
                            .background(iconBg, t.chipShape)
                            .then(if (!useOceanColors) Modifier.border(1.dp, iconBorder, t.chipShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, contentDescription = null, tint = iconFg, modifier = Modifier.size(19.dp))
                    }
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.headlineSmall.tabular(),
                        fontWeight = FontWeight.ExtraBold,
                        color = contentFg,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = contentFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = subFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Reusable filter chip with gradient active state and crisp hairline-bordered inactive state.
 */
@Composable
fun YorhalFilterPill(
    label: String,
    selected: Boolean,
    startColor: Color,
    endColor: Color,
    count: Int? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalYorhalExtraColors.current.isDark
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, ExpressiveMotion.fastSpatial(), label = "fpS")
    val corner by animateDpAsState(if (selected) 20.dp else 12.dp, ExpressiveMotion.fastSpatial(), label = "fpC")
    val fg by animateColorAsState(if (selected) Color.White else cs.onSurfaceVariant, ExpressiveMotion.fastEffects(), label = "fpFg")

    Row(
        modifier = modifier
            .heightIn(min = 38.dp)
            .scale(scale)
            .clip(RoundedCornerShape(corner))
            .then(
                if (selected) {
                    Modifier.background(Brush.linearGradient(listOf(startColor, endColor)))
                } else {
                    Modifier
                        .background(if (isDark) cs.surfaceContainerHigh else Color.White.copy(alpha = 0.9f))
                        .border(1.dp, cs.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(corner))
                },
            )
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = if (selected) Color.White else startColor),
                onClick = onClick,
            )
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        if (count != null) {
            Text(
                text = count.toString(),
                color = if (selected) Color.White.copy(alpha = 0.92f) else if (isDark) cs.primary else startColor,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/**
 * Reusable section header row with vibrant icon badge, count pill, and optional "View all" action.
 */
@Composable
fun YorhalSectionHeader(
    title: String,
    icon: ImageVector,
    startColor: Color,
    endColor: Color,
    count: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalYorhalExtraColors.current.isDark
    val linkColor = if (isDark) cs.primary else startColor

    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(startColor, endColor))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.onBackground)
            if (count != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.14f) else startColor.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        count.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                        color = if (isDark) Color.White else startColor,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
        if (actionLabel != null && onAction != null) {
            Row(
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = linkColor, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = linkColor, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/**
 * Reusable empty-state card with emblem slot and primary/secondary pill actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YorhalEmptyStateCard(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    iconContent: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalYorhalExtraColors.current
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = extras.cardSurface,
        contentColor = cs.onSurface,
        tonalElevation = if (extras.isDark) 2.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, cs.outlineVariant.copy(alpha = if (extras.isDark) 0.25f else 0.45f), RoundedCornerShape(28.dp)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (iconContent != null) {
                iconContent()
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, color = cs.onSurface, textAlign = TextAlign.Center)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onPrimary, shape = CircleShape) {
                    Text(primaryLabel, fontWeight = FontWeight.Bold)
                }
                if (secondaryLabel != null && onSecondary != null) {
                    FilledTonalButton(onClick = onSecondary, shape = CircleShape) {
                        Text(secondaryLabel, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/**
 * Tactile frosted pill with haptic feedback, corner morph on press, and optional checkmark copy celebration.
 */
@Composable
fun YorhalFrostedPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    morphOnCopy: Boolean = false,
    containerColor: Color = Color.White.copy(alpha = 0.22f),
    contentColor: Color = Color.White,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var copied by remember { mutableStateOf(false) }
    var resetJob by remember { mutableStateOf<Job?>(null) }

    val corner by animateDpAsState(if (pressed) 10.dp else 20.dp, ExpressiveMotion.fastSpatial(), label = "fpCorner")
    val scale by animateFloatAsState(
        when {
            pressed -> 0.93f
            copied -> 1.04f
            else -> 1f
        },
        ExpressiveMotion.fastSpatial(),
        label = "fpScale",
    )
    val bg by animateColorAsState(if (copied) Color(0xFFD6FBE2) else containerColor, ExpressiveMotion.fastEffects(), label = "fpBg")
    val fg by animateColorAsState(if (copied) Color(0xFF06391C) else contentColor, ExpressiveMotion.fastEffects(), label = "fpFg")

    Row(
        modifier = modifier
            .scale(scale)
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = Color.White),
                role = Role.Button,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
                if (morphOnCopy) {
                    copied = true
                    resetJob?.cancel()
                    resetJob = scope.launch { delay(1300L); copied = false }
                }
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null || copied) {
            AnimatedContent(
                targetState = if (copied) Icons.Rounded.Check else icon,
                transitionSpec = { (scaleIn(ExpressiveMotion.fastSpatial()) + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
                label = "pillIcon",
            ) { targetIcon ->
                if (targetIcon != null) {
                    Icon(targetIcon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
                }
            }
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = if (copied) "Copied" else label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
        )
    }
}

/** 48dp accessible tactile copy button with corner morph & checkmark celebration. */
@Composable
fun YorhalMorphCopyButton(
    contentDescription: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    onGradient: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalYorhalExtraColors.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var copied by remember { mutableStateOf(false) }
    var resetJob by remember { mutableStateOf<Job?>(null) }

    val corner by animateDpAsState(if (pressed) 12.dp else 24.dp, ExpressiveMotion.fastSpatial(), label = "mcC")
    val scale by animateFloatAsState(
        when {
            pressed -> 0.88f
            copied -> 1.06f
            else -> 1f
        },
        ExpressiveMotion.fastSpatial(),
        label = "mcS",
    )
    val bg by animateColorAsState(
        when {
            copied && onGradient -> Color(0xFFD6FBE2)
            copied -> extras.successContainer
            onGradient -> Color.White.copy(alpha = 0.22f)
            else -> cs.primaryContainer
        },
        ExpressiveMotion.fastEffects(),
        label = "mcB",
    )
    val fg by animateColorAsState(
        when {
            copied && onGradient -> Color(0xFF06391C)
            copied -> extras.onSuccessContainer
            onGradient -> Color.White
            else -> cs.onPrimaryContainer
        },
        ExpressiveMotion.fastEffects(),
        label = "mcF",
    )

    Box(
        modifier = modifier
            .size(44.dp)
            .scale(scale)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = if (onGradient) Color.White else cs.primary),
                role = Role.Button,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCopy()
                copied = true
                resetJob?.cancel()
                resetJob = scope.launch { delay(1400L); copied = false }
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = copied,
            transitionSpec = { (scaleIn(ExpressiveMotion.fastSpatial()) + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
            label = "copyIconMorph",
        ) { done ->
            Icon(
                imageVector = if (done) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = contentDescription,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Soft 56dp pill search bar with clear button, hairline border, and IME dismissal. */
@Composable
fun YorhalSearchPill(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalYorhalExtraColors.current
    val focusManager = LocalFocusManager.current
    val iconTint = if (extras.isDark) cs.primary else Color(0xFF0E88A8)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .border(1.dp, cs.outlineVariant.copy(alpha = if (extras.isDark) 0.35f else 0.5f), CircleShape),
        shape = CircleShape,
        color = extras.cardSurface,
        contentColor = cs.onSurface,
        shadowElevation = if (extras.isDark) 0.dp else 2.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                    cursorBrush = SolidColor(iconTint),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * Stable floating pill navigation dock with theme-aware light/dark accents and
 * always-visible compact labels so the bar never jumps horizontally on tab changes.
 */
@Composable
fun <T> YorhalFloatingNavBar(
    destinations: List<YorhalNavDestination<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalYorhalExtraColors.current
    val haptics = LocalHapticFeedback.current
    val dockColor = if (extras.isDark) cs.surfaceContainerHigh else Color.White

    Surface(
        modifier = modifier
            .border(1.dp, cs.outlineVariant.copy(alpha = if (extras.isDark) 0.4f else 0.55f), CircleShape),
        shape = CircleShape,
        color = dockColor,
        contentColor = cs.onSurface,
        tonalElevation = if (extras.isDark) 6.dp else 2.dp,
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (dest in destinations) {
                val isSelected = dest.id == selected
                val accent = dest.accent(extras.isDark)
                val bg by animateColorAsState(
                    targetValue = if (isSelected) accent.copy(alpha = if (extras.isDark) 0.22f else 0.14f) else Color.Transparent,
                    animationSpec = ExpressiveMotion.fastEffects(),
                    label = "nav_bg",
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) accent else cs.onSurfaceVariant,
                    animationSpec = ExpressiveMotion.fastEffects(),
                    label = "nav_fg",
                )
                val interaction = remember(dest.id) { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .yorhalPressBounce(interaction, pressedScale = 0.92f)
                        .defaultMinSize(minWidth = 58.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable(interactionSource = interaction, indication = null) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(dest.id)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (dest.badgeCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = cs.error, contentColor = cs.onError) {
                                    Text(dest.badgeCount.coerceAtMost(99).toString())
                                }
                            },
                        ) {
                            Icon(dest.icon, contentDescription = dest.label, tint = fg, modifier = Modifier.size(20.dp))
                        }
                    } else {
                        Icon(dest.icon, contentDescription = dest.label, tint = fg, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
