package io.github.pandyasmit.yorhal.core.design.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient

@Immutable
data class YorhalNavDestination<T>(
    val id: T,
    val label: String,
    val icon: ImageVector,
    val accent: Color,
    val badgeCount: Int = 0,
)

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

@Composable
fun YorhalFrostedPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = Color.White.copy(alpha = 0.22f),
    contentColor: Color = Color.White,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .yorhalPressBounce(interaction, pressedScale = 0.95f)
            .defaultMinSize(minHeight = 36.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
        )
    }
}

@Composable
fun <T> YorhalFloatingNavBar(
    destinations: List<YorhalNavDestination<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                        .defaultMinSize(minHeight = 48.dp, minWidth = 48.dp)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable(interactionSource = interaction, indication = null) {
                            onSelect(dest.id)
                        }
                        .padding(horizontal = if (isSelected) 16.dp else 12.dp, vertical = 10.dp),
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
                            Icon(dest.icon, contentDescription = dest.label, tint = fg)
                        }
                    } else {
                        Icon(dest.icon, contentDescription = dest.label, tint = fg)
                    }
                    if (isSelected) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = fg,
                        )
                    }
                }
            }
        }
    }
}
