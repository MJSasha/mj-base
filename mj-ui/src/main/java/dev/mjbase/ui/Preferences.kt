package dev.mjbase.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mjbase.foundation.MjSettingsDimensions as Metrics

/** Vertical spacing between settings cards. */
val MjPreferenceCardGap = Metrics.GROUP_GAP_DP.dp

/** A titled settings card based on MJ Reader. */
@Composable
fun MjPreferenceCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Metrics.CARD_RADIUS_DP.dp),
        color = colors.surface,
    ) {
        Column(Modifier.padding(
            horizontal = Metrics.CARD_HORIZONTAL_PADDING_DP.dp,
            vertical = Metrics.CARD_VERTICAL_PADDING_DP.dp,
        )) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Metrics.ICON_GAP_DP.dp),
            ) {
                Icon(icon, null, Modifier.size(Metrics.ICON_DP.dp), tint = colors.primary)
                Text(
                    title,
                    Modifier.weight(1f).semantics { heading() },
                    fontSize = Metrics.HEADING_SP.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(Metrics.HEADING_GAP_DP.dp))
            content()
        }
    }
}

@Composable
fun MjPreferenceLink(
    title: String,
    value: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
) {
    PreferenceRow(title, value, icon, modifier, interaction = {
        Modifier.clickable(interactionSource = it, indication = null, role = Role.Button, onClick = onClick)
    }) {
        Icon(trailingIcon, null, Modifier.size(Metrics.ICON_DP.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MjPreferenceToggle(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    icon: ImageVector? = null,
) {
    PreferenceRow(title, value, icon, modifier, interaction = {
        Modifier.toggleable(
            value = checked, interactionSource = it, indication = null,
            role = Role.Switch, onValueChange = onCheckedChange,
        )
    }) {
        Switch(checked, onCheckedChange = null, modifier = Modifier.scale(.9f))
    }
}

@Composable
private fun PreferenceRow(
    title: String,
    value: String?,
    icon: ImageVector?,
    modifier: Modifier,
    interaction: (MutableInteractionSource) -> Modifier,
    trailing: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Metrics.LINK_RADIUS_DP.dp)
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val hovered by interactions.collectIsHoveredAsState()
    val light = colors.surface.luminance() > .5f
    val tint = if (light) colors.primary else colors.onSurface
    val background = when {
        pressed -> tint.copy(alpha = if (light) 64 / 255f else 46 / 255f)
        focused -> Color.Transparent
        hovered -> tint.copy(alpha = if (light) 40 / 255f else 24 / 255f)
        else -> Color.Transparent
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = Metrics.LINK_HEIGHT_DP.dp).clip(shape)
            .background(background)
            .then(if (focused && !pressed) Modifier.border(2.dp, colors.primary, shape) else Modifier)
            .then(interaction(interactions))
            .padding(horizontal = Metrics.LINK_HORIZONTAL_PADDING_DP.dp, vertical = Metrics.LINK_VERTICAL_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(Metrics.ICON_DP.dp), tint = colors.onSurface)
            Spacer(Modifier.width(Metrics.ICON_GAP_DP.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Metrics.VALUE_GAP_DP.dp)) {
            Text(title, fontSize = Metrics.TITLE_SP.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
            if (!value.isNullOrEmpty()) {
                Text(value, fontSize = Metrics.VALUE_SP.sp, lineHeight = 17.sp, color = colors.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(Metrics.TRAILING_GAP_DP.dp))
        trailing()
    }
}

@Composable
fun MjPreferenceDivider() {
    HorizontalDivider(
        Modifier.padding(horizontal = Metrics.DIVIDER_INSET_DP.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = Metrics.DIVIDER_ALPHA / 255f),
    )
}
