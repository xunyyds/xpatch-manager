package io.xpatch.ui.screens
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.xpatch.R
import io.xpatch.data.DownloadCenter
import io.xpatch.data.ModuleUpdate
import io.xpatch.data.RepoStore
import io.xpatch.ui.components.BottomSheet
import io.xpatch.ui.components.DialogAction
import io.xpatch.ui.components.ExpandChevron
import io.xpatch.ui.components.ExpandCollapse
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.GroupHeader
import io.xpatch.ui.components.PullRefreshBox
import io.xpatch.ui.components.SearchField
import io.xpatch.ui.components.SegmentedControl
import io.xpatch.ui.components.SortMenu
import io.xpatch.ui.components.SortOption
import io.xpatch.ui.components.Spinner
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.components.XpChip
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.components.XpPrimaryButton
import io.xpatch.ui.components.XpTag
import io.xpatch.ui.components.centerInRoot
import io.xpatch.ui.components.markdownItems
import io.xpatch.ui.components.rememberMarkdownBlocks
import io.xpatch.ui.format.daysAgo
import io.xpatch.ui.format.formatTime
import io.xpatch.ui.format.formatVersion
import io.xpatch.ui.format.readableSize
import io.xpatch.ui.format.tabularNumbers
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.ListMetrics
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.ShapeTokens
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.StrokeWidth
import io.xpatch.ui.theme.adaptiveDialogListHeight
import io.xpatch.ui.theme.xpShape
import io.xpatch.ui.util.LocalTopBarPadding
import io.xpatch.ui.util.rememberListBottomPadding
import io.xpatch.ui.util.rememberPageScrollState
import io.xpatch.ui.util.rememberShowMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.theme.MiuixTheme
private const val SCOPE_SYSTEM = "system"
private const val SCOPE_FRAMEWORK = "android"

private data class RepoSortChoice(val code: Int, val labelRes: Int)

private val RepoSortPrimary = listOf(
    RepoSortChoice(0, R.string.repo_sort_update_first),
    RepoSortChoice(1, R.string.repo_sort_recent),
    RepoSortChoice(3, R.string.repo_sort_module_name),
    RepoSortChoice(7, R.string.repo_sort_scope_count),
)

private val RepoSortMore = listOf(
    RepoSortChoice(2, R.string.repo_sort_install_time),
    RepoSortChoice(4, R.string.repo_sort_downloaded_first),
    RepoSortChoice(5, R.string.repo_sort_create_time),
    RepoSortChoice(6, R.string.repo_sort_version),
    RepoSortChoice(8, R.string.repo_sort_pkg_az),
)

private val RepoSortAll = RepoSortPrimary + RepoSortMore

internal data class RepoInstalledApp(
    val versionName: String?,
    val versionCode: Long?,
    val lastUpdateTime: Long,
)

internal data class RepoInstallSnapshot(
    val installed: Map<String, RepoInstalledApp> = emptyMap(),
    val cache: RepoStore.CacheSnapshot = RepoStore.CacheSnapshot.Empty,
    val badge: Int = 0,
) {
    fun versionNameOf(pkg: String): String? = installed[pkg]?.versionName

    fun versionCodeOf(pkg: String): Long? = installed[pkg]?.versionCode

    fun lastUpdateTimeOf(pkg: String): Long = installed[pkg]?.lastUpdateTime ?: 0L

    fun isCached(module: RepoStore.RepoModule): Boolean = cache.isCached(module)

    companion object {
        val Empty = RepoInstallSnapshot()
    }
}

private fun statusOf(module: RepoStore.RepoModule, snapshot: RepoInstallSnapshot): Int {
    val installed = snapshot.versionNameOf(module.packageName) ?: return if (snapshot.isCached(module)) 2 else 3
    val code = snapshot.versionCodeOf(module.packageName)
    return if (ModuleUpdate.isUpdate(module.version, module.versionCode, installed, code)) 1 else 0
}

private data class RepoQuery(
    val modules: List<RepoStore.RepoModule>,
    val query: String,
    val broadSearch: Boolean,
    val sort: Int,
    val descending: Boolean,
    val chip89: Boolean,
    val chip100: Boolean,
    val chipLsp: Boolean,
    val recentDays: Int,
    val statuses: Set<Int>,
    val authorFilter: String?,
    val scopeTarget: String?,
    val snapshot: RepoInstallSnapshot,
)

private class ReadmeTextCache(private val maxSize: Int = 300) {
    private val map = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>): Boolean =
            size > maxSize
    }

    @Synchronized
    fun textOf(pkg: String, load: (String) -> String?): String {
        map[pkg]?.let { return it }
        val text = load(pkg) ?: ""
        map[pkg] = text
        return text
    }
}

private suspend fun computeOrdered(
    input: RepoQuery,
    readmeCache: ReadmeTextCache,
    readmeText: (String) -> String?,
): List<RepoStore.RepoModule> {
    val lowered = input.query.trim().lowercase()
    val cutoff = if (input.recentDays > 0) {
        System.currentTimeMillis() - input.recentDays * 86_400_000L
    } else {
        0L
    }
    val matched = ArrayList<RepoStore.RepoModule>(input.modules.size)
    val readmeCandidates = ArrayList<RepoStore.RepoModule>()

    for (module in input.modules) {
        if (input.chip89 && !module.supports89) continue
        if (input.chip100 && !module.supports100) continue
        if (input.chipLsp && module.lspMax <= 0) continue
        if (cutoff > 0L && module.updateTime < cutoff) continue
        if (input.statuses.isNotEmpty() && statusOf(module, input.snapshot) !in input.statuses) continue
        if (input.authorFilter != null && module.author != input.authorFilter) continue
        if (input.scopeTarget != null &&
            !(module.scope89.contains(input.scopeTarget) || module.scope100.contains(input.scopeTarget))
        ) {
            continue
        }
        if (lowered.isEmpty()) {
            matched.add(module)
            continue
        }
        if (module.name.contains(lowered, true) ||
            module.packageName.contains(lowered, true) ||
            module.author.contains(lowered, true) ||
            module.summary.contains(lowered, true)
        ) {
            matched.add(module)
            continue
        }
        if (!input.broadSearch || lowered.length < 2) continue
        readmeCandidates.add(module)
    }

    if (readmeCandidates.isNotEmpty()) {
        val hits = withContext(Dispatchers.IO) {
            val out = ArrayList<RepoStore.RepoModule>(readmeCandidates.size)
            for (module in readmeCandidates) {
                currentCoroutineContext().ensureActive()
                val text = readmeCache.textOf(module.packageName, readmeText)
                if (text.lowercase().contains(lowered)) out.add(module)
            }
            out
        }
        matched.addAll(hits)
    }

    return sortModules(matched, input)
}

private fun sortModules(
    list: List<RepoStore.RepoModule>,
    input: RepoQuery,
): List<RepoStore.RepoModule> {
    if (list.size < 2) return list
    val lowerNames = HashMap<String, String>(list.size * 2)
    for (module in list) lowerNames[module.packageName] = module.name.lowercase()
    fun nameOf(module: RepoStore.RepoModule): String = lowerNames[module.packageName] ?: module.name

    val ordered = when (input.sort) {
        1 -> list.sortedByDescending { it.updateTime }
        2 -> list.sortedByDescending { input.snapshot.lastUpdateTimeOf(it.packageName) }
        3 -> list.sortedBy { nameOf(it) }
        4 -> list.sortedWith(
            compareByDescending<RepoStore.RepoModule> { input.snapshot.isCached(it) }
                .thenBy { nameOf(it) },
        )
        5 -> list.sortedByDescending { it.createTime }
        6 -> list.sortedByDescending { it.versionCode }
        7 -> list.sortedByDescending { it.scope89.size + it.scope100.size }
        8 -> list.sortedBy { it.packageName }
        else -> list.sortedWith(
            compareByDescending<RepoStore.RepoModule> { statusOf(it, input.snapshot) == 1 }
                .thenBy { nameOf(it) },
        )
    }
    return if (input.descending) ordered.asReversed() else ordered
}

@Composable
internal fun RepoPageScreen(
    library: RepoLibraryUi?,
    onOpenLibrary: () -> Unit,
    modules: List<RepoStore.RepoModule>,
    busy: Boolean,
    snapshot: RepoInstallSnapshot,
    readmeText: (String) -> String?,
    downloadTaskIds: Map<String, Long>,
    downloadTask: (Long) -> DownloadCenter.Task?,
    query: String,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenDetail: (RepoStore.RepoModule) -> Unit,
    onAction: (RepoStore.RepoModule, Offset) -> Unit,
) {
    var broadSearch by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var descending by rememberSaveable { mutableStateOf(false) }
    var chip89 by rememberSaveable { mutableStateOf(false) }
    var chip100 by rememberSaveable { mutableStateOf(false) }
    var chipLsp by rememberSaveable { mutableStateOf(false) }
    var recentDays by rememberSaveable { mutableIntStateOf(0) }
    var statuses by rememberSaveable { mutableStateOf(emptySet<Int>()) }
    var authorFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var scopeTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var filterSheet by remember { mutableStateOf(false) }
    var scopePicker by remember { mutableStateOf(false) }
    var authorPicker by remember { mutableStateOf(false) }

    val debouncedQuery by produceState(initialValue = query, query) {
        delay(160)
        value = query
    }

    val readmeCache = remember { ReadmeTextCache() }
    val authors = remember(modules) {
        modules.map { it.author }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val repoQuery = RepoQuery(
        modules = modules,
        query = debouncedQuery,
        broadSearch = broadSearch,
        sort = sort,
        descending = descending,
        chip89 = chip89,
        chip100 = chip100,
        chipLsp = chipLsp,
        recentDays = recentDays,
        statuses = statuses,
        authorFilter = authorFilter,
        scopeTarget = scopeTarget,
        snapshot = snapshot,
    )
    val ordered by produceState(initialValue = modules, repoQuery) {
        value = withContext(Dispatchers.Default) {
            computeOrdered(repoQuery, readmeCache, readmeText)
        }
    }

    val activeFilterCount = (if (chip89) 1 else 0) + (if (chip100) 1 else 0) +
        (if (chipLsp) 1 else 0) + (if (recentDays > 0) 1 else 0) + statuses.size +
        (if (authorFilter != null) 1 else 0) + (if (scopeTarget != null) 1 else 0) +
        (if (broadSearch) 1 else 0)
    val filtersActive = activeFilterCount > 0

    fun clearFilters() {
        chip89 = false
        chip100 = false
        chipLsp = false
        recentDays = 0
        statuses = emptySet()
        authorFilter = null
        scopeTarget = null
        broadSearch = false
    }

    Column(Modifier.fillMaxSize()) {
        if (activeFilterCount > 0) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = LocalTopBarPadding.current)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = PagePad.gutter)
                    .padding(bottom = Space.xs),
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (chip89) RepoActiveFilterChip("XP89") { chip89 = false }
                if (chip100) RepoActiveFilterChip("XP100") { chip100 = false }
                if (chipLsp) RepoActiveFilterChip("LSPatch") { chipLsp = false }
                if (recentDays > 0) {
                    RepoActiveFilterChip(
                        if (recentDays == 7) stringResource(R.string.repo_time_7d) else stringResource(R.string.repo_time_30d),
                    ) { recentDays = 0 }
                }
                statuses.sorted().forEach { code ->
                    RepoActiveFilterChip(repoStatusLabel(code)) { statuses = statuses - code }
                }
                scopeTarget?.let { target ->
                    RepoActiveFilterChip(scopeLabel(target)) { scopeTarget = null }
                }
                authorFilter?.let { author ->
                    RepoActiveFilterChip(author) { authorFilter = null }
                }
                if (broadSearch) RepoActiveFilterChip(stringResource(R.string.repo_filter_readme)) { broadSearch = false }
                MiuixTextButton(
                    text = stringResource(R.string.repo_filter_clear_all),
                    onClick = { clearFilters() },
                    colors = ButtonDefaults.textButtonColors(
                        color = Color.Transparent,
                        textColor = MiuixTheme.colorScheme.primary,
                    ),
                    textStyle = MiuixTheme.textStyles.footnote1,
                    insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
                )
            }
        }

        if (filterSheet) {
            RepoFilterSheet(
                library = library,
                chip89 = chip89, onChip89 = { chip89 = it },
                chip100 = chip100, onChip100 = { chip100 = it },
                chipLsp = chipLsp, onChipLsp = { chipLsp = it },
                recentDays = recentDays, onRecentDays = { recentDays = it },
                statuses = statuses, onStatuses = { statuses = it },
                authorFilter = authorFilter, onClearAuthor = { authorFilter = null },
                scopeTarget = scopeTarget, onClearScope = { scopeTarget = null }, onPickScope = { scopePicker = true },
                broadSearch = broadSearch, onBroadSearch = { broadSearch = it },
                resultCount = ordered.size,
                onPickAuthor = { authorPicker = true },
                onDismiss = { filterSheet = false },
                onReset = { clearFilters() },
            )
        }

        if (scopePicker) {
            ScopePickerDialog(
                onDismiss = { scopePicker = false },
                onPick = { target ->
                    scopeTarget = target
                    scopePicker = false
                },
            )
        }
        if (authorPicker) {
            AuthorPickerDialog(
                authors = authors,
                selected = authorFilter,
                onDismiss = { authorPicker = false },
                onPick = {
                    authorFilter = it
                    authorPicker = false
                },
            )
        }

        PullRefreshBox(
            refreshing = busy,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
                    ) {
            LazyColumn(
                state = rememberPageScrollState(),
                contentPadding = PaddingValues(top = LocalTopBarPadding.current + Space.xs, bottom = rememberListBottomPadding(false)),
            ) {
                item(key = "repo:library") {
                    RepoLibraryEntry(library?.unreadCount ?: 0, onOpenLibrary)
                }
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(end = PagePad.content),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            GroupHeader(
                                stringResource(R.string.repo_count_total, ordered.size),
                            )
                        }
                        RepoIconAction(
                            icon = Icons.Rounded.Tune,
                            contentDescription = if (activeFilterCount > 0) {
                                stringResource(R.string.repo_filter_count, activeFilterCount)
                            } else {
                                stringResource(R.string.repo_filter_cd)
                            },
                            onClick = { filterSheet = true },
                            active = filtersActive,
                            badge = activeFilterCount,
                        )
                        Spacer(Modifier.width(Space.s))
                        RepoSortMenu(
                            selectedCode = sort,
                            descending = descending,
                            onSelect = { sort = it },
                            onDescendingChange = { descending = it },
                        )
                    }
                }
                when {
                    modules.isEmpty() -> item {
                        EmptyState(stringResource(R.string.repo_empty_pull_refresh), icon = Icons.Rounded.Extension)
                    }

                    ordered.isEmpty() -> item {
                        EmptyState(stringResource(R.string.repo_empty_no_match), icon = Icons.Rounded.Extension)
                    }

                    else -> itemsIndexed(
                        items = ordered,
                        key = { _, m -> m.packageName },
                        contentType = { _, _ -> "repoModule" },
                    ) { index, module ->
                        val shape = when {
                            ordered.size == 1 -> ShapeTokens.card
                            index == 0 -> xpShape(topStart = Radius.card, topEnd = Radius.card)
                            index == ordered.lastIndex -> xpShape(bottomStart = Radius.card, bottomEnd = Radius.card)
                            else -> xpShape(0.dp)
                        }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PagePad.gutter)
                                .clip(shape)
                                .background(MiuixTheme.colorScheme.surface),
                        ) {
                            val id = downloadTaskIds[RepoStore.DownloadEntry.keyOf(module.packageName, module.version)]
                            RepoModuleRow(
                                module = module,
                                installedVersion = snapshot.versionNameOf(module.packageName),
                                installedVersionCode = snapshot.versionCodeOf(module.packageName),
                                cached = snapshot.isCached(module),
                                downloadTask = id?.let(downloadTask),
                                onOpen = { onOpenDetail(module) },
                                onAction = { onAction(module, it) },
                                onAuthor = { authorFilter = module.author },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoSortMenu(
    selectedCode: Int,
    descending: Boolean,
    onSelect: (Int) -> Unit,
    onDescendingChange: (Boolean) -> Unit,
) {
    var moreExpanded by remember { mutableStateOf(false) }
    val primaryOptions = RepoSortPrimary.map {
        SortOption(it.code.toString(), stringResource(it.labelRes))
    }
    SortMenu(
        options = primaryOptions,
        selectedId = selectedCode.toString(),
        reversed = descending,
        onSelect = { onSelect(it.toInt()) },
        onReverse = { onDescendingChange(!descending) },
        extra = { dismiss ->
            GlassPopupItem(
                text = stringResource(R.string.repo_sort_more) + " ›",
                selected = RepoSortMore.any { it.code == selectedCode },
                onClick = { moreExpanded = !moreExpanded },
            )
            ExpandCollapse(visible = moreExpanded) {
                RepoSortMore.forEach { item ->
                    val active = item.code == selectedCode
                    GlassPopupItem(
                        text = if (active) {
                            stringResource(item.labelRes) + " " + (if (descending) "↓" else "↑")
                        } else {
                            stringResource(item.labelRes)
                        },
                        selected = active,
                        onClick = {
                            dismiss()
                            moreExpanded = false
                            if (active) onDescendingChange(!descending) else onSelect(item.code)
                        },
                    )
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(
                    horizontal = GlassPopupDefaults.DividerPaddingHorizontal,
                    vertical = GlassPopupDefaults.DividerPaddingVertical,
                ),
                thickness = GlassPopupDefaults.DividerThickness,
            )
            GlassPopupItem(
                text = stringResource(R.string.repo_sort_descending),
                selected = descending,
                onClick = {
                    onDescendingChange(!descending)
                    dismiss()
                },
            )
        },
        trigger = { open ->
            RepoIconAction(
                icon = Icons.AutoMirrored.Rounded.Sort,
                contentDescription = stringResource(R.string.repo_sort_cd),
                onClick = {
                    moreExpanded = false
                    open()
                },
            )
        },
    )
}

@Composable
private fun RepoIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    badge: Int = 0,
) {
    val container = if (active) {
        MiuixTheme.colorScheme.primaryContainer
    } else {
        MiuixTheme.colorScheme.surfaceContainerHigh
    }
    val tint = if (active) {
        MiuixTheme.colorScheme.onPrimaryContainer
    } else {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    Box(
        modifier = Modifier
            .size(ControlHeight.min)
            .clip(xpShape(Radius.control))
            .background(container)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(IconSize.medium),
            tint = tint,
        )
        if (badge > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = Space.xxs, end = Space.xxs)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badge.coerceAtMost(99).toString(),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun RepoActiveFilterChip(text: String, onRemove: () -> Unit) {
    XpChip(text = "$text ×", selected = true, onClick = onRemove)
}

@Composable
private fun repoStatusLabel(code: Int): String = when (code) {
    0 -> stringResource(R.string.repo_state_installed)
    1 -> stringResource(R.string.repo_state_update_available)
    2 -> stringResource(R.string.repo_state_downloaded)
    3 -> stringResource(R.string.repo_state_not_installed)
    else -> ""
}

@Composable
private fun AuthorPickerDialog(
    authors: List<String>,
    selected: String?,
    onDismiss: () -> Unit,
    onPick: (String?) -> Unit,
) {
    XPatchDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.repo_filter_author),
        actions = listOf(DialogAction(stringResource(R.string.action_cancel), onClick = onDismiss)),
    ) {
        LazyColumn(Modifier.fillMaxWidth().height(adaptiveDialogListHeight())) {
            item(key = "__all") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = RowMetrics.compact)
                        .clickable { onPick(null) }
                        .padding(horizontal = Space.s, vertical = Space.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.repo_filter_author_any),
                        style = MiuixTheme.textStyles.body2,
                        color = if (selected == null) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                        fontWeight = if (selected == null) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
            items(authors, key = { it }) { author ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = RowMetrics.compact)
                        .clickable { onPick(author) }
                        .padding(horizontal = Space.s, vertical = Space.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        author,
                        style = MiuixTheme.textStyles.body2,
                        color = if (author == selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                        fontWeight = if (author == selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadProgressRing(task: DownloadCenter.Task) {
    val showMessage = rememberShowMessage()
    val progress = task.percent.coerceIn(0, 100)
    val status = stringResource(if (task.paused) R.string.repo_task_paused else R.string.repo_task_downloading)
    IconButton(
        onClick = { showMessage("$status $progress%") },
        modifier = Modifier
            .size(width = ListMetrics.labelWidth, height = ControlHeight.min)
            .semantics {
                contentDescription = status
                progressBarRangeInfo = ProgressBarRangeInfo(progress.toFloat(), 0f..100f)
            },
    ) {
        CircularProgressIndicator(
            progress = { progress / 100f },
            modifier = Modifier.size(IconSize.badge),
            strokeWidth = StrokeWidth.stroke,
        )
    }
}

@Composable
private fun ScopePickerDialog(
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    val context = LocalContext.current
    var pick by remember { mutableStateOf("") }
    var options by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    val systemScopeLabel = stringResource(R.string.repo_scope_system_full)
    val frameworkScopeLabel = stringResource(R.string.repo_scope_framework_full)

    LaunchedEffect(Unit) {
        options = withContext(Dispatchers.IO) {
            runCatching {
                @Suppress("DEPRECATION")
                context.packageManager.getInstalledPackages(0)
                    .mapNotNull { info ->
                        val label = info.applicationInfo?.loadLabel(context.packageManager)?.toString()
                            ?: return@mapNotNull null
                        label to info.packageName
                    }
                    .sortedBy { it.first.lowercase() }
            }.getOrDefault(emptyList())
        }
    }

    XPatchDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.repo_filter_by_scope_title),
        actions = listOf(DialogAction(stringResource(R.string.action_cancel), onClick = onDismiss)),
    ) {
        SearchField(pick, { pick = it }, stringResource(R.string.repo_search_app_placeholder), outsidePadding = PaddingValues(0.dp))
        Spacer(Modifier.height(Space.s))
        LazyColumn(Modifier.fillMaxWidth().height(adaptiveDialogListHeight())) {
            val fixed = listOf(SCOPE_SYSTEM to systemScopeLabel, SCOPE_FRAMEWORK to frameworkScopeLabel)
                .filter { (pkg, label) -> pkg.contains(pick, true) || label.contains(pick, true) }
            items(fixed, key = { "fixed:" + it.first }) { (pkg, label) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = RowMetrics.compact)
                        .clickable { onPick(pkg) }
                        .padding(horizontal = Space.s, vertical = Space.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MiuixTheme.textStyles.body2)
                }
            }
            val apps = options.filter { (label, pkg) -> (label + pkg).contains(pick, true) }
            items(apps, key = { it.second }) { (label, pkg) ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = RowMetrics.compact)
                        .clickable { onPick(pkg) }
                        .padding(horizontal = Space.s, vertical = Space.m),
                ) {
                    Text(label, style = MiuixTheme.textStyles.body2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        pkg,
                        style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
private fun scopeLabel(target: String): String = when (target) {
    SCOPE_SYSTEM -> stringResource(R.string.repo_scope_system)
    SCOPE_FRAMEWORK -> stringResource(R.string.repo_scope_framework)
    else -> target.substringAfterLast('.').ifBlank { target }
}

@Composable
internal fun RepoModuleRow(
    module: RepoStore.RepoModule,
    installedVersion: String?,
    installedVersionCode: Long? = null,
    cached: Boolean,
    downloadTask: DownloadCenter.Task? = null,
    onOpen: () -> Unit,
    onAction: (Offset) -> Unit,
    onAuthor: (() -> Unit)? = null,
) {
    val updateAvailable = installedVersion != null && ModuleUpdate.isUpdate(
        module.version,
        module.versionCode,
        installedVersion,
        installedVersionCode,
    )
    val state = when {
        downloadTask != null || updateAvailable -> ""
        installedVersion != null -> stringResource(R.string.repo_state_installed)
        cached -> stringResource(R.string.repo_state_downloaded)
        else -> ""
    }
    val actionLabel = when {
        installedVersion != null && !updateAvailable -> null
        cached -> R.string.repo_action_install
        updateAvailable -> R.string.repo_action_update
        else -> R.string.repo_action_download
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = RowMetrics.twoLine)
            .clickable { onOpen() }
            .padding(horizontal = PagePad.content, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    module.name,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Space.s))
                Text(
                    formatVersion(module.version),
                    style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            val summary = module.summary.ifBlank { module.packageName }
            if (summary.isNotBlank()) {
                Spacer(Modifier.height(Space.xxs))
                Text(
                    summary,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(Space.xxs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (module.author.isNotBlank()) {
                    Text(
                        module.author,
                        style = MiuixTheme.textStyles.footnote2,
                        color = if (onAuthor != null) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(enabled = onAuthor != null) { onAuthor?.invoke() },
                    )
                    if (module.updateTime > 0L) {
                        Text(
                            " · ",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                if (module.updateTime > 0L) {
                    Text(
                        stringResource(R.string.time_days_ago, daysAgo(module.updateTime)),
                        style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (state.isNotBlank()) {
                    if (module.author.isNotBlank() || module.updateTime > 0L) {
                        Text(
                            " · ",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Text(
                        state,
                        style = MiuixTheme.textStyles.footnote2,
                        color = if (updateAvailable) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.width(Space.m))
        if (downloadTask != null) {
            DownloadProgressRing(downloadTask)
        } else if (actionLabel != null) {
            var buttonCenter by remember { mutableStateOf(Offset.Unspecified) }
            XpCompactButton(
                text = stringResource(actionLabel),
                onClick = { onAction(buttonCenter) },
                container = if (cached) {
                    MiuixTheme.colorScheme.surfaceContainerHigh
                } else {
                    MiuixTheme.colorScheme.primaryContainer
                },
                contentColor = if (cached) {
                    MiuixTheme.colorScheme.onSurface
                } else {
                    MiuixTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier
                    .widthIn(min = ListMetrics.labelWidth)
                    .onGloballyPositioned { buttonCenter = it.centerInRoot() },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepoFilterSheet(
    library: RepoLibraryUi?,
    chip89: Boolean,
    onChip89: (Boolean) -> Unit,
    chip100: Boolean,
    onChip100: (Boolean) -> Unit,
    chipLsp: Boolean,
    onChipLsp: (Boolean) -> Unit,
    recentDays: Int,
    onRecentDays: (Int) -> Unit,
    statuses: Set<Int>,
    onStatuses: (Set<Int>) -> Unit,
    authorFilter: String?,
    onClearAuthor: () -> Unit,
    scopeTarget: String?,
    onClearScope: () -> Unit,
    onPickScope: () -> Unit,
    broadSearch: Boolean,
    onBroadSearch: (Boolean) -> Unit,
    resultCount: Int,
    onPickAuthor: () -> Unit,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
) {
    var moreExpanded by remember {
        mutableStateOf(authorFilter != null || scopeTarget != null || broadSearch)
    }
    BottomSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.repo_filter_title),
        onReset = onReset,
    ) {
        PanelRow(stringResource(R.string.repo_filter_status)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.s),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                listOf(0 to stringResource(R.string.repo_state_installed), 1 to stringResource(R.string.repo_state_update_available), 2 to stringResource(R.string.repo_state_downloaded), 3 to stringResource(R.string.repo_state_not_installed)).forEach { (code, label) ->
                    XpChip(
                        text = label,
                        selected = code in statuses,
                        onClick = {
                            onStatuses(if (code in statuses) statuses - code else statuses + code)
                        },
                        selectedContainer = MiuixTheme.colorScheme.tertiaryContainer,
                        selectedContent = MiuixTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
        PanelRow(stringResource(R.string.repo_filter_framework_support)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.s),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                XpChip(
                    text = "XP89",
                    selected = chip89,
                    onClick = { onChip89(!chip89) },
                    selectedContainer = MiuixTheme.colorScheme.tertiaryContainer,
                    selectedContent = MiuixTheme.colorScheme.onTertiaryContainer,
                )
                XpChip(
                    text = "XP100",
                    selected = chip100,
                    onClick = { onChip100(!chip100) },
                    selectedContainer = MiuixTheme.colorScheme.tertiaryContainer,
                    selectedContent = MiuixTheme.colorScheme.onTertiaryContainer,
                )
                XpChip(
                    text = "LSPatch",
                    selected = chipLsp,
                    onClick = { onChipLsp(!chipLsp) },
                    selectedContainer = MiuixTheme.colorScheme.tertiaryContainer,
                    selectedContent = MiuixTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
        PanelRow(stringResource(R.string.repo_filter_update_time)) {
            SegmentedControl(
                options = listOf(stringResource(R.string.repo_time_any), stringResource(R.string.repo_time_7d), stringResource(R.string.repo_time_30d)),
                selectedIndex = when (recentDays) {
                    7 -> 1
                    30 -> 2
                    else -> 0
                },
                modifier = Modifier.fillMaxWidth(),
            ) { index -> onRecentDays(listOf(0, 7, 30)[index]) }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { moreExpanded = !moreExpanded }
                .padding(top = Space.m, bottom = Space.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.repo_filter_more),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.weight(1f),
            )
            ExpandChevron(
                expanded = moreExpanded,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        ExpandCollapse(visible = moreExpanded) {
            PanelRow(stringResource(R.string.repo_filter_scope)) {
                if (scopeTarget != null) {
                    val label = rememberRepoScopeName(scopeTarget)
                    Text(label, style = MiuixTheme.textStyles.body2)
                    if (label != scopeTarget) {
                        Text(
                            scopeTarget,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                    verticalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    if (scopeTarget != null) {
                        MiuixTextButton(
                            text = stringResource(R.string.repo_filter_clear),
                            onClick = { onClearScope() },
                            colors = ButtonDefaults.textButtonColors(
                                color = Color.Transparent,
                                textColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            ),
                            textStyle = MiuixTheme.textStyles.footnote1,
                        )
                    }
                    XpCompactButton(text = stringResource(R.string.repo_filter_pick_app), onClick = onPickScope)
                }
                if (library != null && scopeTarget != null) {
                    Spacer(Modifier.height(Space.s))
                    RepoScopeSubscription(library.isScopeSubscribed(scopeTarget)) {
                        library.onScopeSubscribe(scopeTarget, it)
                    }
                }
            }
            PanelRow(stringResource(R.string.repo_filter_author)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        authorFilter ?: stringResource(R.string.repo_filter_author_any),
                        style = MiuixTheme.textStyles.body2,
                        color = if (authorFilter != null) {
                            MiuixTheme.colorScheme.onSurface
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (authorFilter != null) {
                        MiuixTextButton(
                            text = stringResource(R.string.repo_filter_clear),
                            onClick = { onClearAuthor() },
                            colors = ButtonDefaults.textButtonColors(
                                color = Color.Transparent,
                                textColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            ),
                            textStyle = MiuixTheme.textStyles.footnote1,
                        )
                    }
                    XpCompactButton(text = stringResource(R.string.logspanel_select), onClick = onPickAuthor)
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.repo_filter_readme),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = broadSearch, onCheckedChange = onBroadSearch)
            }
        }
        Spacer(Modifier.height(Space.l))
        XpPrimaryButton(
            text = if (resultCount == 0) {
                stringResource(R.string.repo_filter_no_result)
            } else {
                stringResource(R.string.repo_filter_apply, resultCount)
            },
            onClick = onDismiss,
            enabled = resultCount > 0,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PanelRow(label: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = Space.m)) {
        Text(
            label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(bottom = Space.s),
        )
        content()
    }
}

@Composable
internal fun DownloadsScreen(
    modules: List<RepoStore.RepoModule>,
    entries: List<RepoStore.DownloadEntry>,
    snapshot: RepoInstallSnapshot,
    busy: Boolean,
    onInstall: (RepoStore.DownloadEntry) -> Unit,
    onDelete: (RepoStore.DownloadEntry) -> Unit,
    onClearAll: () -> Unit,
    onOpenRepo: () -> Unit,
    onOpenDetail: (RepoStore.RepoModule) -> Unit,
) {
    val modulesByPackage = remember(modules) { modules.associateBy { it.packageName } }
    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) {
        XPatchDialog(
            onDismiss = { confirmClear = false },
            title = stringResource(R.string.repo_clear_downloads_title),
            actions = listOf(
                DialogAction(stringResource(R.string.action_cancel), onClick = { confirmClear = false }),
                DialogAction(stringResource(R.string.settings_backup_clear), destructive = true, onClick = {
                    confirmClear = false
                    onClearAll()
                }),
            ),
        ) {
            Text(
                stringResource(R.string.repo_clear_downloads_summary, entries.size, readableSize(entries.sumOf { it.size })),
                style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
            )
        }
    }

    Column(Modifier.fillMaxSize().padding(top = LocalTopBarPadding.current)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PagePad.content, vertical = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.repo_downloads_summary, entries.size, readableSize(entries.sumOf { it.size })),
                style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.weight(1f),
            )
            MiuixTextButton(
                text = stringResource(R.string.repo_clear_all),
                onClick = { confirmClear = true },
                enabled = entries.isNotEmpty(),
                textStyle = MiuixTheme.textStyles.footnote1,
                insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
            )
        }
        LazyColumn(
            state = rememberPageScrollState(),
            contentPadding = PaddingValues(bottom = rememberListBottomPadding(false)),
        ) {
            if (entries.isEmpty()) {
                item {
                    EmptyState(stringResource(R.string.repo_empty_downloads), icon = Icons.Rounded.Download) {
                        XpCompactButton(text = stringResource(R.string.repo_go_repo), onClick = onOpenRepo)
                    }
                }
            } else {
                itemsIndexed(
                    items = entries,
                    key = { _, e -> e.key },
                    contentType = { _, _ -> "downloadEntry" },
                ) { index, entry ->
                    val module = modulesByPackage[entry.packageName]
                    val installed = snapshot.versionNameOf(entry.packageName)
                    val code = snapshot.versionCodeOf(entry.packageName)
                    val outdated = module != null &&
                        ModuleUpdate.isUpdate(module.version, module.versionCode, installed, code)
                    val shape = when {
                        entries.size == 1 -> ShapeTokens.card
                        index == 0 -> xpShape(topStart = Radius.card, topEnd = Radius.card)
                        index == entries.lastIndex -> xpShape(bottomStart = Radius.card, bottomEnd = Radius.card)
                        else -> xpShape(0.dp)
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PagePad.gutter)
                            .clip(shape)
                            .background(MiuixTheme.colorScheme.surface),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(enabled = module != null) { module?.let(onOpenDetail) }
                                .padding(horizontal = PagePad.content, vertical = Space.m),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        module?.name ?: entry.fileName,
                                        style = MiuixTheme.textStyles.body1,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (outdated) {
                                        Spacer(Modifier.width(Space.xs))
                                        XpTag(
                                            text = stringResource(R.string.repo_update_available_tag, formatVersion(module.version)),
                                            color = MiuixTheme.colorScheme.onPrimaryContainer,
                                            container = MiuixTheme.colorScheme.primaryContainer,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(Space.xxs))
                                Text(
                                    entry.packageName,
                                    style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Spacer(Modifier.height(Space.xxs))
                                val status = if (!installed.isNullOrBlank()) {
                                    stringResource(R.string.repo_installed_version, formatVersion(installed))
                                } else {
                                    stringResource(R.string.repo_state_not_installed)
                                }
                                Text(
                                    listOf(
                                        formatVersion(entry.version),
                                        readableSize(entry.size),
                                        formatTime(entry.time),
                                        status,
                                    ).joinToString(" · "),
                                    style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Spacer(Modifier.width(Space.s))
                            MiuixTextButton(
                                text = stringResource(R.string.repo_action_delete),
                                onClick = { onDelete(entry) },
                                enabled = !busy,
                                colors = ButtonDefaults.textButtonColors(
                                    color = Color.Transparent,
                                    textColor = MiuixTheme.colorScheme.error,
                                ),
                                textStyle = MiuixTheme.textStyles.footnote1,
                                insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
                            )
                            XpCompactButton(
                                text = stringResource(R.string.repo_action_install),
                                onClick = { onInstall(entry) },
                                enabled = !busy,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RepoDetailScreen(
    library: RepoLibraryUi?,
    module: RepoStore.RepoModule,
    installed: String?,
    installedVersionCode: Long?,
    cached: Boolean,
    busy: Boolean,
    readme: String?,
    downloadTaskIds: Map<String, Long>,
    downloadTask: (Long) -> DownloadCenter.Task?,
    versions: List<RepoStore.RemoteVersion> = emptyList(),
    versionsLoading: Boolean = false,
    onLoadVersions: (() -> Unit)? = null,
    onOpenVersion: ((RepoStore.RemoteVersion) -> Unit)? = null,
    onAction: () -> Unit,
    onOpenGitHub: () -> Unit,
) {
    val installedMatch = installed != null &&
        !ModuleUpdate.isUpdate(module.version, module.versionCode, installed, installedVersionCode)
    val actionLabel = stringResource(
        when {
            cached -> R.string.repo_action_install
            !installedMatch && installed != null -> R.string.repo_action_update
            else -> R.string.repo_action_download
        },
    )
    val blocks = rememberMarkdownBlocks(readme)
    var showVersions by remember { mutableStateOf(false) }

    if (showVersions) {
        RepoVersionsSheet(
            versions = versions,
            loading = versionsLoading,
            module = module,
            downloadTaskIds = downloadTaskIds,
            downloadTask = downloadTask,
            busy = busy,
            onRetry = { onLoadVersions?.invoke() },
            onPick = { version -> onOpenVersion?.invoke(version) },
            onDismiss = { showVersions = false },
        )
    }

    Column(Modifier.fillMaxSize().padding(top = LocalTopBarPadding.current)) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = Space.s, bottom = Space.l),
        ) {
            item(key = "detail:header") {
                MiuixCard(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PagePad.gutter)
                        .padding(bottom = Space.m),
                ) {
                    Column(Modifier.padding(PagePad.content)) {
                        Text(module.name, style = MiuixTheme.textStyles.headline2)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                module.packageName,
                                style = MiuixTheme.textStyles.footnote1.copy(fontFamily = FontFamily.Monospace),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(Space.s))
                            IconButton(onClick = onOpenGitHub, cornerRadius = Radius.control) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_github),
                                    contentDescription = stringResource(R.string.repo_open_github_cd),
                                    modifier = Modifier.size(IconSize.medium),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            XpTag(
                                text = formatVersion(module.version),
                                color = MiuixTheme.colorScheme.onPrimaryContainer,
                                container = MiuixTheme.colorScheme.primaryContainer.copy(alpha = Alpha.containerSoft),
                            )
                            if (module.author.isNotBlank()) {
                                Spacer(Modifier.width(Space.s))
                                Text(
                                    module.author,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (installed != null) {
                            Spacer(Modifier.height(Space.s))
                            Text(
                                (if (installedMatch) stringResource(R.string.repo_installed_latest, formatVersion(installed))
                                else stringResource(R.string.repo_installed_outdated, formatVersion(installed))),
                                style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                                fontWeight = if (installedMatch) FontWeight.Normal else FontWeight.Medium,
                                color = if (installedMatch) {
                                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                                } else {
                                    MiuixTheme.colorScheme.primary
                                },
                            )
                        }
                        val times = mutableListOf<String>()
                        if (module.createTime > 0L) times.add(stringResource(R.string.repo_time_created, formatTime(module.createTime)))
                        if (module.updateTime > 0L) times.add(stringResource(R.string.repo_time_updated, stringResource(R.string.time_days_ago, daysAgo(module.updateTime))))
                        if (times.isNotEmpty()) {
                            Spacer(Modifier.height(Space.xs))
                            Text(
                                times.joinToString(" · "),
                                style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (library != null) {
                            RepoLibraryActions(
                                favorite = library.isFavorite(module.packageName),
                                subscribed = library.isSubscribed(module.packageName),
                                onFavorite = { library.onFavorite(module.packageName, it) },
                                onSubscribe = { library.onSubscribe(module.packageName, it) },
                            )
                        }
                    }
                    if (onLoadVersions != null) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = RowMetrics.compact)
                                .clickable {
                                    showVersions = true
                                    if (versions.isEmpty() && !versionsLoading) onLoadVersions()
                                }
                                .padding(horizontal = PagePad.content, vertical = Space.m),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.repo_versions_title),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                Icons.Rounded.ChevronRight,
                                null,
                                Modifier.size(IconSize.medium),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }

            item(key = "detail:compat") { CompatibilityCard(module) }

            if (module.summary.isNotBlank()) {
                item(key = "detail:summary") {
                    GroupHeader(stringResource(R.string.repo_section_summary))
                    MiuixCard(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PagePad.gutter)
                            .padding(bottom = Space.m),
                    ) {
                        Text(
                            module.summary,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(PagePad.content),
                        )
                    }
                }
            }

            if (!readme.isNullOrBlank()) {
                item(key = "detail:readme") { GroupHeader(stringResource(R.string.repo_section_readme)) }
                markdownItems(blocks, horizontalPadding = PagePad.gutter)
            }
        }
        XpPrimaryButton(
            text = actionLabel,
            onClick = onAction,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PagePad.gutter, vertical = Space.m),
            busy = busy || RepoStore.DownloadEntry.keyOf(module.packageName, module.version) in downloadTaskIds,
        )
    }
}

@Composable
private fun RepoVersionsSheet(
    versions: List<RepoStore.RemoteVersion>,
    loading: Boolean,
    module: RepoStore.RepoModule,
    downloadTaskIds: Map<String, Long>,
    downloadTask: (Long) -> DownloadCenter.Task?,
    busy: Boolean,
    onRetry: () -> Unit,
    onPick: (RepoStore.RemoteVersion) -> Unit,
    onDismiss: () -> Unit,
) {
    BottomSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.repo_versions_title),
    ) {
        Spacer(Modifier.height(Space.s))
        when {
            loading -> {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = Space.xl),
                    contentAlignment = Alignment.Center,
                ) {
                    Spinner()
                }
            }

            versions.isEmpty() -> {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = Space.l),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(R.string.repo_no_versions),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(Space.s))
                    XpCompactButton(text = stringResource(R.string.action_retry), onClick = onRetry)
                }
            }

            else -> {
                versions.forEach { version ->
                    val isCurrent = version.version == module.version
                    val id = downloadTaskIds[RepoStore.DownloadEntry.keyOf(module.packageName, version.version)]
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = RowMetrics.compact)
                            .clip(xpShape(Radius.tag))
                            .clickable(enabled = !busy && !isCurrent && id == null) { onPick(version) }
                            .padding(horizontal = Space.xs, vertical = Space.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                formatVersion(version.version),
                                style = MiuixTheme.textStyles.body2.tabularNumbers(),
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCurrent) {
                                    MiuixTheme.colorScheme.primary
                                } else {
                                    MiuixTheme.colorScheme.onSurface
                                },
                            )
                            val meta = mutableListOf<String>()
                            if (version.updateTime > 0L) meta.add(stringResource(R.string.time_days_ago, daysAgo(version.updateTime)))
                            if (isCurrent) meta.add(stringResource(R.string.repo_current_version))
                            if (meta.isNotEmpty()) {
                                Text(
                                    meta.joinToString(" · "),
                                    style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        if (id != null) {
                            downloadTask(id)?.let { DownloadProgressRing(it) }
                        } else if (!isCurrent) {
                            XpCompactButton(
                                text = stringResource(R.string.repo_action_download),
                                onClick = { onPick(version) },
                                modifier = Modifier.widthIn(min = ListMetrics.labelWidth),
                                enabled = !busy,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompatibilityCard(module: RepoStore.RepoModule) {
    val scopes = (module.scope89 + module.scope100).distinct()
    val supports = mutableListOf<String>()
    if (module.supports89) supports.add("XP89")
    if (module.supports100) supports.add("XP100")
    if (module.lspMax > 0) supports.add("LSPatch≤" + module.lspMax)
    if (module.legacyMax > 0) supports.add("Legacy≤" + module.legacyMax)
    GroupHeader(stringResource(R.string.repo_compatibility_title))
    MiuixCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.gutter)
            .padding(bottom = Space.m),
    ) {
        Column(Modifier.padding(PagePad.content)) {
            if (supports.isNotEmpty()) {
                Text(
                    supports.joinToString(" · "),
                    style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (scopes.isNotEmpty()) {
                if (supports.isNotEmpty()) Spacer(Modifier.height(Space.s))
                Text(
                    stringResource(R.string.repo_scope_count_summary, scopes.size, scopes.joinToString(stringResource(R.string.list_sep))),
                    style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
