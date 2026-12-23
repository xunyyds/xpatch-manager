package io.xpatch.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.xpatch.R
import io.xpatch.data.SettingsStore
import io.xpatch.model.AppInfo
import io.xpatch.ui.components.AppListSkeleton
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.EntryRow
import io.xpatch.ui.components.GroupHeader
import io.xpatch.ui.components.SortMenu
import io.xpatch.ui.components.SortOption
import io.xpatch.ui.components.TrailingText
import io.xpatch.ui.format.formatTime
import io.xpatch.ui.format.readableSize
import io.xpatch.ui.format.tabularNumbers
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.ShapeTokens
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.xpShape
import io.xpatch.ui.util.PinyinIndex
import io.xpatch.ui.util.LocalTopBarPadding
import io.xpatch.ui.util.rememberListBottomPadding
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PickerScreen(
    apps: List<AppInfo>,
    query: String,
    onPick: (AppInfo) -> Unit,
    includeSystem: Boolean,
    onToggleSystem: (Boolean) -> Unit,
    loading: Boolean = false,
) {
    val background = MiuixTheme.colorScheme.surface
    val context = LocalContext.current
    val settingsStore = remember(context) { SettingsStore(context) }
    var sortId by remember { mutableStateOf(settingsStore.pickerSort()) }
    var reversed by remember { mutableStateOf(settingsStore.pickerSortReversed()) }
    val selectSort: (String) -> Unit = { id ->
        sortId = id
        settingsStore.setPickerSort(id)
    }
    val toggleReversed: () -> Unit = {
        val next = !reversed
        reversed = next
        settingsStore.setPickerSortReversed(next)
    }
    val options = listOf(
        SortOption("recent", stringResource(R.string.picker_sort_recent)),
        SortOption("letter", stringResource(R.string.picker_sort_letter)),
        SortOption("size", stringResource(R.string.picker_sort_size)),
    )

    val ordered = remember(apps, includeSystem, query, sortId, reversed) {
        apps
            .filter { includeSystem || !it.isSystem }
            .filter {
                query.isBlank() ||
                    it.label.contains(query, true) ||
                    it.packageName.contains(query, true)
            }
            .let { filtered ->
                when (sortId) {
                    "recent" -> filtered.sortedByDescending { it.installTime }
                    "letter" -> filtered.sortedBy { PinyinIndex.sortKey(it.label) }
                    "size" -> filtered.sortedBy { it.size }
                    else -> filtered
                }
            }
            .let { if (reversed) it.reversed() else it }
    }
    val groups: List<Pair<String, List<AppInfo>>> = remember(ordered, sortId, reversed) {
        if (sortId == "letter") {
            ordered.groupBy { letterOf(it.label) }
                .toList()
                .sortedWith(compareBy({ if (it.first == "#") 1 else 0 }, { it.first }))
                .let { if (reversed) it.reversed() else it }
        } else {
            emptyList()
        }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val letterHeaders = remember(groups) {
        var idx = 0
        groups.map { (letter, group) ->
            val header = idx
            idx += group.size + 1
            letter to header
        }
    }

    val sortLabel = (options.firstOrNull { it.id == sortId }?.label ?: stringResource(R.string.repo_sort_cd)) + if (reversed) " ↓" else " ↑"

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = LocalTopBarPadding.current + Space.xs,
                bottom = rememberListBottomPadding(false),
                end = if (letterHeaders.isNotEmpty()) Space.xl else 0.dp,
            ),
        ) {
            item(key = "picker-summary") {
                Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PagePad.content, vertical = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixText(
                stringResource(R.string.picker_total_apps, ordered.size),
                style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.weight(1f))
            SortMenu(
                options = options,
                selectedId = sortId,
                reversed = reversed,
                onSelect = { selectSort(it) },
                onReverse = { toggleReversed() },
                extra = { dismiss ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PagePad.content, vertical = Space.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.picker_show_system_apps),
                            modifier = Modifier.weight(1f),
                            style = MiuixTheme.textStyles.body2,
                        )
                        Switch(
                            checked = includeSystem,
                            onCheckedChange = { checked ->
                                onToggleSystem(checked)
                                dismiss()
                            },
                        )
                    }
                },
                trigger = { open ->
                    Box(
                        Modifier
                            .heightIn(min = ControlHeight.min)
                            .clip(xpShape(Radius.control))
                            .clickable { open() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            Modifier
                                .height(ControlHeight.compact)
                                .clip(xpShape(Radius.control))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = Space.m),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.repo_sort_cd),
                                modifier = Modifier.size(IconSize.small),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.width(Space.s))
                            Text(
                                sortLabel,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                            )
                        }
                    }
                },
            )
                }
            }
            if (loading && ordered.isEmpty()) {
                    item { GroupHeader(stringResource(R.string.home_please_wait)) }
                    item {
                        MiuixCard(
                            modifier = Modifier
                                .padding(horizontal = PagePad.gutter)
                                .padding(bottom = Space.m),
                        ) {
                            AppListSkeleton(rows = 6)
                        }
                    }
                } else if (ordered.isEmpty()) {
                    item { EmptyState(stringResource(R.string.picker_no_match), icon = Icons.Rounded.Apps) }
                } else if (sortId == "letter") {
                    groups.forEach { (letter, group) ->
                        stickyHeader(key = "letter-$letter") {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .background(background),
                            ) {
                                GroupHeader(letter)
                            }
                        }
                        itemsIndexed(
                            items = group,
                            key = { _, app -> app.packageName },
                            contentType = { _, _ -> "pickerApp" },
                        ) { index, app ->
                            PickerCardRow(index, group.lastIndex, app, sortId, onPick)
                        }
                    }
                } else {
                    itemsIndexed(
                        items = ordered,
                        key = { _, app -> app.packageName },
                        contentType = { _, _ -> "pickerApp" },
                    ) { index, app ->
                        PickerCardRow(index, ordered.lastIndex, app, sortId, onPick)
                    }
                }
            }
            if (letterHeaders.isNotEmpty()) {
                val activeLetter by remember(letterHeaders) {
                    derivedStateOf {
                        letterHeaders.lastOrNull { it.second <= listState.firstVisibleItemIndex }?.first
                    }
                }
                Column(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = Space.xs)
                        .clip(xpShape(Radius.control))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = Space.xs, vertical = Space.s),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    letterHeaders.forEach { (letter, header) ->
                        val active = letter == activeLetter
                        Text(
                            letter,
                            style = MiuixTheme.textStyles.footnote2,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) MiuixTheme.colorScheme.primary
                            else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier
                                .clip(xpShape(Radius.tag))
                                .clickable { scope.launch { listState.scrollToItem(header) } }
                                .padding(horizontal = Space.xs, vertical = Space.xxs),
                        )
                    }
                }
            }
        }
}

@Composable
private fun PickerCardRow(index: Int, lastIndex: Int, app: AppInfo, sortId: String, onPick: (AppInfo) -> Unit) {
    val shape = when {
        lastIndex == 0 -> ShapeTokens.card
        index == 0 -> xpShape(topStart = Radius.card, topEnd = Radius.card)
        index == lastIndex -> xpShape(bottomStart = Radius.card, bottomEnd = Radius.card)
        else -> xpShape(0.dp)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.gutter)
            .padding(bottom = if (index == lastIndex) Space.m else 0.dp)
            .clip(shape)
            .background(MiuixTheme.colorScheme.surface),
    ) {
        PickerRow(app, sortId) { onPick(app) }
    }
}

@Composable
private fun PickerRow(app: AppInfo, sortId: String, onPick: () -> Unit) {
    val patched = app.runtimeVersion > 0 || app.hookCore != null
    val patchedTag = stringResource(R.string.picker_patched_tag)
    val installedAtText = if (sortId == "recent" && app.installTime > 0L) {
        stringResource(R.string.picker_installed_at, formatTime(app.installTime))
    } else {
        null
    }
    EntryRow(
        icon = app.icon,
        title = app.label,
        subtitle = app.packageName,
        caption = buildList {
            if (patched) add(patchedTag)
            if (installedAtText != null) add(installedAtText)
        }.joinToString(" · ").takeIf { it.isNotEmpty() },
        onClick = onPick,
        trailing = if (sortId == "size") {
            { TrailingText(readableSize(app.size)) }
        } else {
            null
        },
    )
}

internal fun letterOf(label: String): String = PinyinIndex.key(label)
