package io.xpatch.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import io.xpatch.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.AnimationQuality
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.LocalAnimationQuality
import io.xpatch.ui.theme.LocalXpDark
import io.xpatch.ui.theme.Motion
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.SheetMetrics
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.xpShape
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val LocalSheetDismiss = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
internal fun BottomSheet(
    onDismiss: () -> Unit,
    header: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val reduced = LocalAnimationQuality.current == AnimationQuality.REDUCED
    val dark = LocalXpDark.current
    val latestDismiss by rememberUpdatedState(onDismiss)
    val scope = rememberCoroutineScope()
    var offsetFraction by remember { mutableFloatStateOf(if (reduced) 0f else 1f) }
    var sheetHeight by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var motion by remember { mutableStateOf<Job?>(null) }

    fun settle(close: Boolean) {
        if (closing) return
        closing = close
        dragging = false
        motion?.cancel()
        motion = scope.launch {
            val target = if (close) 1f else 0f
            if (reduced || offsetFraction == target) {
                offsetFraction = target
            } else {
                animate(
                    initialValue = offsetFraction,
                    targetValue = target,
                    animationSpec = tween(
                        durationMillis = if (close) Motion.containerExitMs else Motion.containerMs,
                        easing = FastOutSlowInEasing,
                    ),
                ) { value, _ -> offsetFraction = value }
            }
            if (close) latestDismiss()
        }
    }

    LaunchedEffect(Unit) { settle(false) }
    val closeSheet = { settle(true) }
    val dragState = rememberDraggableState { delta ->
        if (!closing && sheetHeight > 0f) {
            offsetFraction = (offsetFraction + delta / sheetHeight).coerceIn(0f, 1f)
        }
    }

    Dialog(
        onDismissRequest = closeSheet,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            scrimAlpha = 0f,
        ),
    ) {
        val view = LocalView.current
        @Suppress("DEPRECATION")
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setDimAmount(0f)
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            window.isNavigationBarContrastEnforced = false
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }

        BackHandler(onBack = closeSheet)

        val scrim = MiuixTheme.colorScheme.windowDimming
        val sheetShape = xpShape(topStart = Radius.dialog, topEnd = Radius.dialog)
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(scrim.copy(alpha = Alpha.scrim * (1f - offsetFraction))) },
        ) {
            val maxSheetHeight = maxHeight * SheetMetrics.maxHeightFraction
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .imePadding(),
            ) {
                Spacer(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(reduced) { detectTapGestures { closeSheet() } },
                )
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxSheetHeight)
                        .onSizeChanged { sheetHeight = it.height.toFloat() }
                        .graphicsLayer { translationY = offsetFraction * size.height }
                        .clip(sheetShape)
                        .background(MiuixTheme.colorScheme.surface)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                        )
                        .padding(horizontal = PagePad.content),
                ) {
                    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                    val pinHeader = maxHeight >= SheetMetrics.handleHitHeight +
                        (ControlHeight.min + RowMetrics.compact) * fontScale
                    val interaction = remember { MutableInteractionSource() }
                    Column(Modifier.fillMaxWidth()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(SheetMetrics.handleHitHeight)
                                .semantics { contentDescription = stringResource(R.string.sheet_collapse_panel) }
                                .draggable(
                                    state = dragState,
                                    orientation = Orientation.Vertical,
                                    enabled = !closing,
                                    onDragStarted = {
                                        if (!closing) {
                                            motion?.cancel()
                                            dragging = true
                                        }
                                    },
                                    onDragStopped = {
                                        settle(offsetFraction > SheetMetrics.dismissFraction)
                                    },
                                )
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    enabled = !closing,
                                    role = Role.Button,
                                    onClick = closeSheet,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .width(SheetMetrics.handleWidth)
                                    .height(SheetMetrics.handleHeight)
                                    .controlSurface(
                                        interaction = interaction,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(
                                            alpha = if (dragging) Alpha.containerSoft else Alpha.handle,
                                        ),
                                        outline = xpShape(SheetMetrics.handleHeight / 2),
                                    ),
                            )
                        }
                        CompositionLocalProvider(LocalSheetDismiss provides closeSheet) {
                            if (pinHeader) header()
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = Space.m),
                            ) {
                                if (!pinHeader) header()
                                content()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SheetHeader(
    title: String,
    onReset: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val sheetDismiss = LocalSheetDismiss.current
    val closeSheet: () -> Unit = {
        if (sheetDismiss != null) sheetDismiss() else onDismiss()
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MiuixTheme.textStyles.subtitle,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onReset != null) {
            MiuixTextButton(
                text = stringResource(R.string.sheet_reset),
                onClick = {
                    onReset()
                    closeSheet()
                },
                colors = ButtonDefaults.textButtonColors(
                    color = Color.Transparent,
                    textColor = MiuixTheme.colorScheme.primary,
                ),
                textStyle = MiuixTheme.textStyles.footnote1,
                insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
            )
            Spacer(Modifier.width(Space.xs))
        }
        MiuixTextButton(
            text = stringResource(R.string.sheet_done),
            onClick = closeSheet,
            colors = ButtonDefaults.textButtonColors(
                color = Color.Transparent,
                textColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            ),
            textStyle = MiuixTheme.textStyles.footnote1,
            insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
        )
    }
}
