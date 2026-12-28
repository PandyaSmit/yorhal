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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalExtraColors
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
data class YorhalNavDestination<T>(
    val id: T,
    val label: String,
    val icon: ImageVector,
    val accent: Color,
    val badgeCount: Int = 0,
)

/** 4dp-grid segmented card stack corners: 20dp outer, 4dp inner seams. */
fun segmentedRowShape(index: Int, count: Int): Shape {
    val top = if (index == 0) 20.dp else 4.dp
    val bottom = if (index == count - 1) 20.dp else 4.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
}

@Composable
fun Modifier.yorhalPressBounce(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f,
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
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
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
            copied -> 1.05f
            else -> 1f
        },
        ExpressiveMotion.fastSpatial(),
        label = "fpScale",
    )
    val bg by animateColorAsState(
        if (copied) Color(0xFFD6FBE2) else containerColor,
        ExpressiveMotion.fastEffects(),
        label = "fpBg",
    )
    val fg by animateColorAsState(
        if (copied) Color(0xFF06391C) else contentColor,
        ExpressiveMotion.fastEffects(),
        label = "fpFg",
    )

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
                    resetJob = scope.launch {
                        delay(1300L)
                        copied = false
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null || copied) {
            AnimatedContent(
                targetState = if (copied) Icons.Rounded.Check else icon,
                transitionSpec = {
                    (scaleIn(ExpressiveMotion.fastSpatial()) + fadeIn()) togetherWith (scaleOut() + fadeOut())
                },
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
            copied -> 1.08f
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
            .size(48.dp)
            .padding(4.dp)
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
                resetJob = scope.launch {
                    delay(1400L)
                    copied = false
                }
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

/** Soft pill search bar with clear button and IME dismissal. */
@Composable
fun YorhalSearchPill(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val isDark = LocalYorhalExtraColors.current.isDark

    Surface(
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = CircleShape,
        color = if (isDark) cs.surfaceContainerHigh.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.92f),
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f).padding(vertical = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant.copy(alpha = 0.78f),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface),
                    cursorBrush = SolidColor(cs.primary),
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

@Composable
fun <T> YorhalFloatingNavBar(
    destinations: List<YorhalNavDestination<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (dest in destinations) {
                val isSelected = dest.id == selected
                val bg by animateColorAsState(
                    targetValue = if (isSelected) dest.accent.copy(alpha = 0.16f) else Color.Transparent,
                    animationSpec = ExpressiveMotion.fastEffects(),
                    label = "nav_bg",
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) dest.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = ExpressiveMotion.fastEffects(),
                    label = "nav_fg",
                )
                val interaction = remember(dest.id) { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .yorhalPressBounce(interaction, pressedScale = 0.94f)
                        .defaultMinSize(minHeight = 46.dp, minWidth = 46.dp)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable(interactionSource = interaction, indication = null) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(dest.id)
                        }
                        .padding(horizontal = if (isSelected) 13.dp else 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (dest.badgeCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = MaterialTheme.colorScheme.error) {
                                    Text(dest.badgeCount.coerceAtMost(99).toString())
                                }
                            },
                        ) {
                            Icon(dest.icon, contentDescription = dest.label, tint = fg, modifier = Modifier.size(21.dp))
                        }
                    } else {
                        Icon(dest.icon, contentDescription = dest.label, tint = fg, modifier = Modifier.size(21.dp))
                    }
                    if (isSelected) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
