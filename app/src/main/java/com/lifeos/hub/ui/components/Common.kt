package com.lifeos.hub.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.ui.RootTab

/** Height reserved under scrolling content for the floating navigation bar. */
val BottomNavSpace: Dp = 108.dp

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    minLines: Int = 1,
    leadingIcon: ImageVector? = null,
) {
    val c = LocalLifeOsColors.current
    val accent = LocalLifeOsAccent.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = c.textTertiary) } },
        singleLine = singleLine,
        minLines = minLines,
        shape = RoundedCornerShape(18.dp),
        leadingIcon = leadingIcon?.let {
            { Icon(it, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(19.dp)) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.textPrimary,
            unfocusedTextColor = c.textPrimary,
            focusedContainerColor = c.glassHighlight,
            unfocusedContainerColor = c.glassHighlight,
            focusedBorderColor = accent.primary,
            unfocusedBorderColor = c.strokeBottom,
            cursorColor = accent.primary,
            focusedLabelColor = accent.primary,
            unfocusedLabelColor = c.textTertiary,
            focusedPlaceholderColor = c.textTertiary,
            unfocusedPlaceholderColor = c.textTertiary,
        ),
    )
}

@Composable
fun LifeOsSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalLifeOsAccent.current
    val c = LocalLifeOsColors.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = accent.primary,
            uncheckedThumbColor = c.textTertiary,
            uncheckedTrackColor = c.textPrimary.copy(alpha = 0.12f),
            uncheckedBorderColor = c.strokeBottom,
        ),
    )
}

/** Rounded gradient tile that anchors a row or a quick action. */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    tint: Color? = null,
    background: Color? = null,
) {
    val c = LocalLifeOsColors.current
    val accent = LocalLifeOsAccent.current
    val color = tint ?: accent.primary
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.34f))
            .background(
                Brush.linearGradient(
                    listOf(
                        (background ?: color).copy(alpha = 0.28f),
                        (background ?: color).copy(alpha = 0.10f),
                    ),
                ),
            )
            .border(1.dp, color.copy(alpha = 0.22f), RoundedCornerShape(size * 0.34f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.48f))
    }
}

/** Round check control used by reminders and shopping rows. */
@Composable
fun RoundCheck(
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    size: Dp = 24.dp,
) {
    val c = LocalLifeOsColors.current
    val accent = LocalLifeOsAccent.current
    val color = tint ?: accent.primary
    val progress by animateFloatAsState(if (checked) 1f else 0f, spring(), label = "check")
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { alpha = 1f }
            .clip(CircleShape)
            .background(if (checked) color.copy(alpha = 0.22f) else Color.Transparent)
            .border(
                1.6.dp,
                if (checked) color else c.textTertiary.copy(alpha = 0.55f),
                CircleShape,
            )
            .clickable(role = Role.Checkbox, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (progress > 0.2f) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = color,
                modifier = Modifier
                    .size(size * 0.62f)
                    .graphicsLayer { alpha = progress; scaleX = progress; scaleY = progress },
            )
        }
    }
}

@Composable
fun CountBadge(count: Int, modifier: Modifier = Modifier, tone: Color? = null) {
    if (count <= 0) return
    val c = LocalLifeOsColors.current
    val color = tone ?: LocalLifeOsAccent.current.primary
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(color)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            fontSize = 10.sp,
        )
    }
}

/** A labelled action row used in menus, service lists and settings. */
@Composable
fun ActionRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    onClick: (() -> Unit)? = null,
) {
    val c = LocalLifeOsColors.current
    val rowModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
    } else {
        modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 10.dp)
    }
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            IconTile(icon = icon, size = 38.dp, tint = iconTint ?: c.textSecondary)
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = trailing,
        )
    }
}

@Composable
fun Chevron(tint: Color? = null) {
    val c = LocalLifeOsColors.current
    Icon(
        Icons.Rounded.ChevronRight,
        contentDescription = null,
        tint = tint ?: c.textTertiary,
        modifier = Modifier.size(18.dp),
    )
}

/** Two-or-three option segmented control used for filters. */
@Composable
fun <T> PillTabs(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
) {
    val c = LocalLifeOsColors.current
    val accent = LocalLifeOsAccent.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(100))
            .background(c.glassHighlight)
            .border(1.dp, c.strokeBottom, RoundedCornerShape(100))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            val active = option == selected
            val background by animateColorAsState(
                if (active) accent.primary.copy(alpha = 0.24f) else Color.Transparent,
                label = "pill",
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100))
                    .background(background)
                    .clickable(role = Role.Tab, onClick = { onSelect(option) })
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) accent.primary else c.textSecondary,
                )
            }
        }
    }
}

/** Compact metric block: value on top, label underneath. */
@Composable
fun Metric(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color? = null,
    alignEnd: Boolean = false,
) {
    val c = LocalLifeOsColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = valueColor ?: c.textPrimary,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
            maxLines = 1,
        )
    }
}

/** The floating glass navigation bar. */
@Composable
fun BottomGlassNav(
    active: RootTab,
    pendingApprovals: Int,
    onSelect: (RootTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalLifeOsColors.current
    val accent = LocalLifeOsAccent.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(c.navTint)
                .border(
                    1.dp,
                    Brush.linearGradient(listOf(c.strokeTop, c.strokeBottom)),
                    RoundedCornerShape(28.dp),
                )
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            RootTab.entries.forEach { tab ->
                val selected = tab == active
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .then(
                            if (selected) {
                                Modifier.background(accent.primary.copy(alpha = 0.16f))
                            } else {
                                Modifier
                            },
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(tab) },
                        )
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) accent.primary else c.textTertiary,
                            modifier = Modifier.size(21.dp),
                        )
                        if (tab == RootTab.SYNC && pendingApprovals > 0) {
                            CountBadge(
                                count = pendingApprovals,
                                modifier = Modifier
                                    .offset(x = 13.dp, y = (-6).dp),
                            )
                        }
                    }
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) accent.primary else c.textTertiary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** A glass panel that groups a title, a caption and content. */
@Composable
fun PanelCard(
    title: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    action: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val c = LocalLifeOsColors.current
    GlassCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                if (caption != null) {
                    Text(caption, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
            }
            action?.invoke()
        }
        content()
    }
}

/** Thin row used under charts to show a legend or an axis. */
@Composable
fun AxisLabels(labels: List<String>, modifier: Modifier = Modifier) {
    val c = LocalLifeOsColors.current
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        labels.forEachIndexed { index, label ->
            if (index > 0) Spacer(Modifier.weight(1f))
            Text(label, style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
        }
        Spacer(Modifier.width(2.dp))
    }
}
