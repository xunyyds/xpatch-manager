package io.xpatch.ui.screens

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.xpatch.R
import io.xpatch.data.RuntimeLogStore
import io.xpatch.ui.components.BottomSheet
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.XpChip
import io.xpatch.ui.components.XpTag
import io.xpatch.ui.format.tabularNumbers
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.Space
import io.xpatch.ui.util.LocalTopBarPadding
import io.xpatch.ui.util.rememberListBottomPadding
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun LogModuleScreen(
    module: String,
    framework: Boolean,
    targets: List<String>,
    entries: List<RuntimeLogStore.Entry>,
    state: LogDetailState,
    listState: LazyListState,
    onCopy: (RuntimeLogStore.Entry) -> Unit,
) {
    var filterOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val filtered = remember(entries, state.query, state.day, state.timeOrder) {
        filterGroupEntries(
            entries = entries,
            query = state.query,
            day = state.day,
            timeOrder = state.timeOrder,
        )
    }
    val days = remember(entries) { daysOf(entries) }

    Box(Modifier.fillMaxSize()) {
        if (filtered.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(top = LocalTopBarPadding.current)) {
                EmptyState(
                    text = stringResource(if (state.filterActive) R.string.logmod_no_log_filtered else R.string.logmod_no_log),
                    icon = Icons.Rounded.BugReport,
                ) {
                    if (state.filterActive) {
                        MiuixTextButton(
                            text = stringResource(R.string.logs_reset_filters),
                            onClick = { state.reset() },
                            colors = ButtonDefaults.textButtonColors(
                                color = Color.Transparent,
                                textColor = MiuixTheme.colorScheme.primary,
                            ),
                        )
                    }
                }
            }
        } else {
            ModuleLogList(
                entries = filtered,
                state = state,
                listState = listState,
                modifier = Modifier.fillMaxSize(),
                onCopy = onCopy,
                header = {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectTapGestures(onDoubleTap = {
                                    scope.launch { listState.animateScrollToItem(0) }
                                })
                            },
                    ) {
                        ModuleSummaryCard(
                            module = module,
                            framework = framework,
                            targets = targets,
                            total = entries.size,
                            filteredCount = filtered.size,
                            filterActive = state.filterActive,
                            sortChanged = state.sortChanged,
                            onOpenFilter = { filterOpen = true },
                            onReset = { state.reset() },
                        )
                    }
                },
            )
        }
    }

    if (filterOpen) {
        LogDetailFilterPanel(
            state = state,
            days = days,
            onDismiss = { filterOpen = false },
            onReset = { state.reset() },
        )
    }
}

@Composable
private fun ModuleSummaryCard(
    module: String,
    framework: Boolean,
    targets: List<String>,
    total: Int,
    filteredCount: Int,
    filterActive: Boolean,
    sortChanged: Boolean,
    onOpenFilter: () -> Unit,
    onReset: () -> Unit,
) {
    MiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.gutter, vertical = Space.s),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PagePad.content, vertical = Space.s),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    module,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Space.s))
                XpTag(
                    text = stringResource(if (framework) R.string.logs_layer_framework else R.string.logs_layer_module),
                    color = if (framework) {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    } else {
                        MiuixTheme.colorScheme.onPrimaryContainer
                    },
                    container = if (framework) {
                        MiuixTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MiuixTheme.colorScheme.primaryContainer.copy(alpha = Alpha.containerSoft)
                    },
                )
                IconButton(
                    onClick = onOpenFilter,
                    backgroundColor = if (filterActive || sortChanged) {
                        MiuixTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    cornerRadius = Radius.control,
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.logmod_filter_cd),
                        modifier = Modifier.size(IconSize.medium),
                        tint = if (filterActive || sortChanged) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    targets.joinToString(stringResource(R.string.list_sep)),
                    style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Space.s))
                Text(
                    if (filteredCount == total) stringResource(R.string.logs_count_suffix_n, countText(total))
                    else countText(filteredCount) + " / " + stringResource(R.string.logs_count_suffix_n, countText(total)),
                    style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (filterActive) {
                    MiuixTextButton(
                        text = stringResource(R.string.logmod_reset),
                        onClick = onReset,
                        colors = ButtonDefaults.textButtonColors(
                            color = Color.Transparent,
                            textColor = MiuixTheme.colorScheme.primary,
                        ),
                        textStyle = MiuixTheme.textStyles.footnote1,
                        insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
                    )
                }
            }
        }
    }
}

@Composable
private fun ModuleLogList(
    entries: List<RuntimeLogStore.Entry>,
    state: LogDetailState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    onCopy: (RuntimeLogStore.Entry) -> Unit,
    header: @Composable () -> Unit = {},
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = LocalTopBarPadding.current + Space.xs,
            bottom = rememberListBottomPadding(false),
        ),
    ) {
        item(key = "logmod-summary") { header() }
        itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
            val previousDay = entries.getOrNull(index - 1)?.day
            if (entry.day != previousDay) {
                DayRow(entry.day)
            }
            LogListSurface {
                LogEntryItem(
                    entry = entry,
                    query = state.query,
                    expanded = state.expanded[entry.id] ?: false,
                    timeline = false,
                    onToggle = { state.toggleEntry(entry.id) },
                    onCopy = { onCopy(entry) },
                )
            }
        }
    }
}

@Composable
internal fun LogDetailFilterPanel(
    state: LogDetailState,
    days: List<String>,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
) {
    BottomSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.logmod_filter_title),
        onReset = onReset,
    ) {
        Spacer(Modifier.height(Space.s))
        FilterLabel(stringResource(R.string.logmod_filter_time_order))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            TimeOrder.entries.forEach { order ->
                FilterChip(
                    label = stringResource(order.labelRes),
                    count = null,
                    selected = state.timeOrder == order,
                    onClick = { state.timeOrder = order },
                )
            }
        }
        Spacer(Modifier.height(Space.l))
        FilterLabel(stringResource(R.string.logmod_filter_by_date))
        FlowRowCompat {
            FilterChip(
                label = stringResource(R.string.logs_level_all_short),
                count = null,
                selected = state.day == null,
                onClick = { state.day = null },
            )
            days.forEach { day ->
                FilterChip(
                    label = day,
                    count = null,
                    selected = state.day == day,
                    onClick = { state.day = day },
                )
            }
        }
    }
}

@Composable
private fun FilterLabel(text: String) {
    Text(
        text,
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier.padding(bottom = Space.s),
    )
}

@Composable
private fun FlowRowCompat(content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
        content = content,
    )
}

@Composable
private fun FilterChip(
    label: String? = null,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    XpChip(
        text = buildString {
            append(label.orEmpty())
            if (count != null) {
                append(" ")
                append(countText(count))
            }
        },
        selected = selected,
        onClick = onClick,
        selectedContainer = MiuixTheme.colorScheme.primaryContainer,
        selectedContent = MiuixTheme.colorScheme.onPrimaryContainer,
        textStyle = MiuixTheme.textStyles.footnote1.tabularNumbers(),
    )
}
