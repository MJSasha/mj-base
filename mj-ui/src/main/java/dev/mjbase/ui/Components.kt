package dev.mjbase.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MjAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondary: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    pill: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val loadingDescription = stringResource(R.string.mj_loading)
    val shape = if (pill) RoundedCornerShape(50) else MaterialTheme.shapes.medium
    val width = if (LocalConfiguration.current.screenWidthDp.dp >= MjDefaults.compactWidth) {
        Modifier.widthIn(max = 320.dp)
    } else Modifier
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = width.then(modifier)
            .heightIn(min = if (secondary) MjDefaults.minimumTarget else MjDefaults.primaryActionHeight)
            .semantics {
                if (loading) {
                    stateDescription = loadingDescription
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                }
            },
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (secondary) colors.surface else colors.primary,
            contentColor = if (secondary) colors.onSurface else colors.onPrimary,
        ),
        contentPadding = PaddingValues(
            horizontal = when {
                trailingIcon != null -> 12.dp
                secondary -> 20.dp
                else -> 24.dp
            },
            vertical = 12.dp,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (loading) {
                CircularProgressIndicator(
                    Modifier.size(20.dp).clearAndSetSemantics {},
                    color = LocalContentColor.current,
                    strokeWidth = 2.dp,
                )
            } else if (icon != null) {
                Icon(icon, null, Modifier.size(20.dp))
            }
            Text(
                text, Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
            )
            if (trailingIcon != null) Icon(trailingIcon, null, Modifier.size(20.dp))
        }
    }
}

@Composable
fun MjIconAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(onClick, modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp), enabled) {
        Icon(icon, label)
    }
}

@Composable
fun MjCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = MjDefaults.minimumTarget).semantics { this.selected = selected },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) colors.primaryContainer else colors.surface,
            contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        ),
        border = if (selected) BorderStroke(1.dp, colors.primary) else null,
        content = content,
    )
}

@Composable
fun MjChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(
        if (selected) colors.primaryContainer else colors.surface, tween(180), label = "Chip selection",
    )
    val ink by animateColorAsState(
        if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant, tween(150), label = "Chip label",
    )
    FilterChip(
        selected, onClick,
        label = { Text(text, style = MaterialTheme.typography.bodyMedium) },
        modifier = modifier.heightIn(min = MjDefaults.minimumTarget),
        shape = MaterialTheme.shapes.small,
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = fill, labelColor = ink, selectedContainerColor = fill, selectedLabelColor = ink,
        ),
    )
}

enum class MjBadgeTone { Neutral, Accent, Warning }

@Composable
fun MjBadge(text: String, modifier: Modifier = Modifier, tone: MjBadgeTone = MjBadgeTone.Neutral) {
    val colors = MaterialTheme.colorScheme
    val ink = when (tone) {
        MjBadgeTone.Neutral -> colors.onSurfaceVariant
        MjBadgeTone.Accent -> colors.onPrimaryContainer
        MjBadgeTone.Warning -> if (colors.background.luminance() < .5f) Color(0xFFF1C879) else Color(0xFF775500)
    }
    Surface(
        modifier, shape = RoundedCornerShape(8.dp),
        color = if (tone == MjBadgeTone.Accent) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = ink,
    ) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun MjSectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        action?.invoke()
    }
}

@Composable
fun MjSettingsGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Column(content = content)
    }
}

@Composable
fun MjSettingsRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    Surface(onClick, modifier.fillMaxWidth().heightIn(min = MjDefaults.minimumTarget),
        enabled = enabled, color = MaterialTheme.colorScheme.surface) {
        SettingsContent(label, description, icon, trailing = trailing)
    }
}

@Composable
fun MjToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
) {
    SettingsContent(
        label, description, icon,
        modifier.fillMaxWidth().heightIn(min = MjDefaults.minimumTarget)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
        trailing = { Switch(checked, onCheckedChange = null) },
    )
}

@Composable
private fun SettingsContent(
    label: String,
    description: String?,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)?,
) {
    Row(
        modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun MjField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    error: String? = null,
    leadingIcon: ImageVector? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value, onValueChange, modifier, enabled = enabled, label = { Text(label) }, singleLine = true,
        isError = error != null, supportingText = error?.let { message -> { Text(message) } },
        leadingIcon = leadingIcon?.let { icon -> { Icon(icon, null) } },
        shape = MaterialTheme.shapes.small, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
    )
}

@Composable
fun MjWordmark(name: String, modifier: Modifier = Modifier) {
    val wordmark = buildAnnotatedString {
        pushStyle(SpanStyle(color = MaterialTheme.colorScheme.primary))
        append("MJ")
        pop()
        append(name)
    }
    Text(wordmark, modifier, fontSize = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.8).sp)
}
