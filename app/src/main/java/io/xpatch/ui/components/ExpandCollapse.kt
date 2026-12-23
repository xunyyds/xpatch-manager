package io.xpatch.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import io.xpatch.ui.theme.AnimationQuality
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.LocalAnimationQuality
import io.xpatch.ui.theme.Motion
import top.yukonga.miuix.kmp.basic.Icon

@Composable
internal fun ExpandCollapse(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduced = LocalAnimationQuality.current == AnimationQuality.REDUCED
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reduced) {
            EnterTransition.None
        } else {
            expandVertically(tween(Motion.containerMs), expandFrom = Alignment.Top) + fadeIn(Motion.fadeIn)
        },
        exit = if (reduced) {
            ExitTransition.None
        } else {
            shrinkVertically(tween(Motion.containerExitMs), shrinkTowards = Alignment.Top) + fadeOut(Motion.fadeOut)
        },
        label = "expandCollapse",
    ) {
        Column {
            content()
        }
    }
}

@Composable
internal fun ExpandChevron(
    expanded: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    size: Dp = IconSize.small,
) {
    val reduced = LocalAnimationQuality.current == AnimationQuality.REDUCED
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduced) snap() else Motion.control,
        label = "expandChevron",
    )
    Icon(
        imageVector = Icons.Rounded.ExpandMore,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size).rotate(rotation),
    )
}
