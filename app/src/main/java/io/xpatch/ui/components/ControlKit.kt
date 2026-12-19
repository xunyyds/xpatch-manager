package io.xpatch.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import io.xpatch.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.AnimationQuality
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.LocalAnimationQuality
import io.xpatch.ui.theme.Motion
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.xpShape
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun Modifier.controlSurface(
    interaction: MutableInteractionSource,
    color: Color,
    outline: Shape = xpShape(Radius.control),
): Modifier {
    val reduced = LocalAnimationQuality.current == AnimationQuality.REDUCED
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.97f else 1f,
        animationSpec = if (reduced) snap() else if (pressed) Motion.fadeOut else Motion.control,
        label = "controlPress",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        shape = outline
        clip = true
    }.background(color).indication(interaction, LocalIndication.current)
}

@Composable
internal fun XpChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedContainer: Color = MiuixTheme.colorScheme.primaryContainer,
    selectedContent: Color = MiuixTheme.colorScheme.onPrimaryContainer,
    textStyle: TextStyle = MiuixTheme.textStyles.footnote1,
) {
    val container = if (selected) selectedContainer else MiuixTheme.colorScheme.surfaceContainerHigh
    val content = if (selected) selectedContent else MiuixTheme.colorScheme.onSurfaceVariantSummary
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = ControlHeight.min)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = ControlHeight.chip)
                .controlSurface(interaction, container)
                .padding(horizontal = Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixText(
                text,
                style = textStyle,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun XpTag(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    container: Color = Color.Transparent,
) {
    Box(
        modifier = modifier
            .height(ControlHeight.tag)
            .clip(xpShape(Radius.tag))
            .background(container)
            .padding(horizontal = Space.s),
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(
            text,
            style = MiuixTheme.textStyles.footnote2,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun XpPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    MiuixButton(
        onClick = onClick,
        enabled = enabled && !busy,
        modifier = modifier.height(ControlHeight.primary),
        colors = ButtonDefaults.buttonColorsPrimary(),
    ) {
        if (busy) {
            Spinner(color = MiuixTheme.colorScheme.onPrimary)
        } else {
            MiuixText(
                text,
                style = MiuixTheme.textStyles.button,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun XpCompactButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = MiuixTheme.colorScheme.primaryContainer,
    contentColor: Color = MiuixTheme.colorScheme.onPrimaryContainer,
) {
    val interaction = remember { MutableInteractionSource() }
    val alpha = if (enabled) 1f else Alpha.disabled
    Box(
        modifier = modifier
            .heightIn(min = ControlHeight.min)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = ControlHeight.compact)
                .controlSurface(interaction, container.copy(alpha = container.alpha * alpha))
                .padding(horizontal = Space.m),
            contentAlignment = Alignment.Center,
        ) {
            MiuixText(
                text = text,
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = contentColor.copy(alpha = contentColor.alpha * alpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun XpBanner(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MiuixTheme.colorScheme.primary,
    accentContainer: Color = MiuixTheme.colorScheme.primaryContainer,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    val primaryLabel = primaryActionLabel
    val primaryHandler = onPrimaryAction
    val secondaryLabel = secondaryActionLabel
    val secondaryHandler = onSecondaryAction
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(xpShape(Radius.card))
            .background(MiuixTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(start = PagePad.content, end = Space.s, top = Space.m, bottom = Space.m),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = Space.xxs)
                    .size(IconSize.badge)
                    .clip(xpShape(Radius.tag))
                    .background(accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(IconSize.small),
                )
            }
            Spacer(Modifier.width(Space.m))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Space.xs),
            ) {
                MiuixText(
                    text = title,
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(Space.xxs))
                    MiuixText(
                        text = subtitle,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.control_collapse),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(IconSize.medium),
                    )
                }
            }
        }
        if (primaryLabel != null || secondaryLabel != null) {
            Spacer(Modifier.height(Space.s))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = Space.s),
                horizontalArrangement = Arrangement.spacedBy(Space.xs, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (secondaryLabel != null && secondaryHandler != null) {
                    MiuixTextButton(
                        text = secondaryLabel,
                        onClick = secondaryHandler,
                        colors = ButtonDefaults.textButtonColors(
                            color = Color.Transparent,
                            textColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        ),
                        textStyle = MiuixTheme.textStyles.footnote1,
                        insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
                    )
                }
                if (primaryLabel != null && primaryHandler != null) {
                    XpCompactButton(
                        text = primaryLabel,
                        onClick = primaryHandler,
                        container = accentContainer,
                        contentColor = accent,
                    )
                }
            }
        }
    }
}
