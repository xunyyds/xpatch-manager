package io.xpatch.ui.components

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import io.xpatch.R
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.AnimationQuality
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.ListMetrics
import io.xpatch.ui.theme.LocalAnimationQuality
import io.xpatch.ui.theme.LocalXpDark
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.xpShape
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val iconCache = Collections.synchronizedMap(WeakHashMap<Drawable, MutableMap<Int, ImageBitmap>>())

@Composable
fun AppIcon(drawable: Drawable?, size: Int = RowMetrics.iconInt) {
    val density = LocalDensity.current
    val px = with(density) { size.dp.roundToPx() }.coerceAtLeast(1)
    val bitmap = remember(drawable, px) {
        if (drawable == null) {
            null
        } else {
            iconCache.getOrPut(drawable) { mutableMapOf() }
                .getOrPut(px) { drawable.toBitmap(px, px, Bitmap.Config.ARGB_8888).asImageBitmap() }
        }
    }
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(xpShape(appIconRadius(size)))
            .background(MiuixTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.size(size.dp),
                filterQuality = FilterQuality.High,
            )
        }
    }
}

private fun appIconRadius(size: Int): Dp {
    val rounded = (size * 0.3f / 4f).roundToInt() * 4
    return rounded.dp
}

@Composable
fun EntryRow(
    icon: Drawable?,
    title: String,
    subtitle: String,
    caption: String? = null,
    captionMaxLines: Int = 1,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val base = Modifier.fillMaxWidth()
    val modifier = when {
        onClick != null && onLongClick != null ->
            base.combinedClickable(onClick = onClick, onLongClick = onLongClick)

        onClick != null -> base.clickable { onClick() }
        else -> base
    }
    Row(
        modifier = modifier
            .heightIn(min = if (caption != null) RowMetrics.twoLine else RowMetrics.singleLine)
            .padding(
                start = PagePad.content,
                end = PagePad.content,
                top = Space.m,
                bottom = Space.m,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(icon, size = RowMetrics.iconInt)
        Spacer(Modifier.width(Space.l))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiuixText(
                    title,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                badge?.invoke()
            }
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(Space.xxs))
                MiuixText(
                    subtitle,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (caption != null) {
                Spacer(Modifier.height(Space.xxs))
                MiuixText(
                    caption,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = captionMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(Space.s))
            trailing()
        }
    }
}

@Composable
fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val state = rememberTextFieldState(value)
    val latestValue = rememberUpdatedState(value)
    val latestOnChange = rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != latestValue.value) latestOnChange.value(text)
        }
    }
    return state
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    outsidePadding: PaddingValues = PaddingValues(horizontal = PagePad.gutter, vertical = Space.xs),
    backdrop: Backdrop? = null,
) {
    val primary = MiuixTheme.colorScheme.primary
    val textColor = MiuixTheme.colorScheme.onSurface
    val hint = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val focusRequester = remember { FocusRequester() }
    val shape = RoundedCornerShape(20.dp)
    GlassFloatingToolbar(
        modifier = modifier.fillMaxWidth().padding(outsidePadding),
        backdrop = backdrop,
        cornerRadius = 20.dp,
        outSidePadding = PaddingValues(0.dp),
        style = GlassDefaults.style(LocalXpDark.current),
        shadow = null,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(shape)
                .clickable { focusRequester.requestFocus() }
                .padding(start = PagePad.content, end = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixIcon(
                Icons.Rounded.Search,
                contentDescription = null,
                modifier = Modifier.size(IconSize.medium),
                tint = hint,
            )
            Spacer(Modifier.width(Space.s))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    MiuixText(
                        placeholder,
                        style = MiuixTheme.textStyles.body2,
                        color = hint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    state = rememberSyncedTextFieldState(value, onValueChange),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MiuixTheme.textStyles.body2.copy(color = textColor),
                    cursorBrush = SolidColor(primary),
                )
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    MiuixIcon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.common_clear),
                        modifier = Modifier.size(IconSize.small),
                        tint = hint,
                    )
                }
            }
        }
    }
}

@Composable
fun GroupHeader(text: String) {
    SmallTitle(text)
}

@Composable
fun EmptyState(
    text: String,
    icon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.xl, vertical = ListMetrics.emptyVerticalPad),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(IconSize.emptyBox)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    MiuixIcon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(IconSize.emptyIcon),
                    )
                }
                Spacer(Modifier.height(Space.l))
            }
            MiuixText(
                text,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
            if (action != null) {
                Spacer(Modifier.height(Space.l))
                action()
            }
        }
    }
}

@Composable
fun PulsingDots(
    modifier: Modifier = Modifier,
    dotSize: Dp = ListMetrics.busyDotSize,
    spacing: Dp = Space.xs,
    color: Color = MiuixTheme.colorScheme.primary,
) {
    val reduced = LocalAnimationQuality.current == AnimationQuality.REDUCED
    val transition = rememberInfiniteTransition(label = "dots")
    val animatedPhase = transition.animateFloat(
        initialValue = 0f,
        targetValue = if (reduced) 0f else 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (reduced) Int.MAX_VALUE else 1080, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    Canvas(
        modifier = modifier.size(width = dotSize * 3 + spacing * 2, height = dotSize),
    ) {
        val radius = dotSize.toPx() / 2f
        val step = (dotSize + spacing).toPx()
        val centerY = size.height / 2f
        val current = animatedPhase.value
        repeat(3) { index ->
            val distance = ((current - index) % 3f + 3f) % 3f
            val lift = (1f - distance).coerceIn(0f, 1f)
            val alpha = 0.24f + 0.76f * lift
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = radius,
                center = Offset(index * step + radius, centerY),
            )
        }
    }
}

@Composable
fun BusyRow(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.content, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PulsingDots()
        Spacer(Modifier.width(Space.s))
        MiuixText(
            text,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
fun Spinner(
    modifier: Modifier = Modifier,
    size: Dp = IconSize.medium,
    color: Color = MiuixTheme.colorScheme.primary,
    strokeWidth: Dp = IconSize.stroke,
    durationMillis: Int = 850,
) {
    val reduced = LocalAnimationQuality.current == AnimationQuality.REDUCED
    val transition = rememberInfiniteTransition(label = "spinner")
    val angle = transition.animateFloat(
        initialValue = 0f,
        targetValue = if (reduced) 0f else 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (reduced) Int.MAX_VALUE else durationMillis,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "angle",
    )
    Canvas(modifier = modifier.size(size)) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2f
        drawArc(
            color = color.copy(alpha = Alpha.track),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke),
            style = Stroke(width = stroke),
        )
        drawArc(
            color = color,
            startAngle = angle.value - 90f,
            sweepAngle = 96f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}
