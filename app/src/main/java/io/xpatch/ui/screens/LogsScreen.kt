package io.xpatch.ui.screens

import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.xpatch.data.CrashCatalog
import io.xpatch.data.CrashExporter
import io.xpatch.data.CrashReport
import io.xpatch.data.EnvInfoCollector
import io.xpatch.data.PermissionCenter
import io.xpatch.data.RuntimeLogStore
import io.xpatch.data.XpUser
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.PullRefreshBox
import io.xpatch.ui.components.SearchField
import io.xpatch.ui.components.SegmentedControl
import io.xpatch.ui.components.Spinner
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.components.XpDiagnosticDialog
import io.xpatch.ui.components.XpTag
import io.xpatch.ui.format.tabularNumbers
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.AnimationQuality
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.ListMetrics
import io.xpatch.ui.theme.LocalAnimationQuality
import io.xpatch.ui.theme.Motion
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.ShapeTokens
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.adaptiveDialogContentHeight
import io.xpatch.ui.theme.xpShape
import io.xpatch.ui.util.rememberListBottomPadding
import io.xpatch.ui.util.rememberShowMessage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowListPopup

private const val RUNTIME_HEADER_KEY = "state:runtime-header"

@Composable
internal fun LogsScreen(
    runtime: RuntimeLogsState,
    crashes: List<CrashReport>,
    crashImportError: String? = null,
    state: LogsState,
    labelOf: (String) -> String,
    onRefreshRuntime: () -> Unit,
    onRequestStorage: () -> Unit,
    onLoadMoreRuntime: () -> Unit,
    onClearCrashes: suspend (own: Boolean, host: Boolean) -> Boolean,
    onRefreshCrashes: () -> Unit = {},
    onExport: (
        String,
        String,
        (suspend ((String) -> Unit) -> Unit)?,
        (suspend () -> File)?,
    ) -> Unit,
    onOpenModule: (LogGroup) -> Unit,
    listLogFiles: suspend () -> List<RuntimeLogStore.LogFileInfo> = { emptyList() },
    deleteLogFiles: suspend (List<String>) -> RuntimeLogStore.ClearResult =
        { RuntimeLogStore.ClearResult(0, 0, emptyList()) },
    users: List<XpUser> = emptyList(),
    viewUser: Int = 0,
    onViewUserChange: (Int) -> Unit = {},
    fullSearchStore: RuntimeLogStore? = null,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val showMessage = rememberShowMessage()
    val store = remember(fullSearchStore) { fullSearchStore ?: RuntimeLogStore() }

    var queryText by remember { mutableStateOf(state.query) }
    var crashQueryText by remember { mutableStateOf(state.crashQuery) }
    var menuOpen by remember { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<ClearOutcome?>(null) }
    var clearSheetOpen by remember { mutableStateOf(false) }
    var confirmCrashClear by remember { mutableStateOf(false) }
    var clearGroups by remember { mutableStateOf<List<ClearRuntimeGroup>>(emptyList()) }
    var crashUsage by remember { mutableStateOf(CrashCatalog.Usage(0, 0L, 0, 0L)) }
    var diagDetail by remember { mutableStateOf<String?>(null) }
    val appContext = LocalContext.current.applicationContext
    val expandedEntries = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(state.tab) {
        queryText = state.query
        crashQueryText = state.crashQuery
    }

    LaunchedEffect(queryText) {
        if (queryText == state.query) return@LaunchedEffect
        delay(LOGS_SEARCH_DEBOUNCE_MS)
        state.query = queryText
    }

    LaunchedEffect(crashQueryText) {
        if (crashQueryText == state.crashQuery) return@LaunchedEffect
        delay(LOGS_SEARCH_DEBOUNCE_MS)
        state.crashQuery = crashQueryText
    }

    var labels by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(runtime.entries) {
        val targets = runtime.entries.mapTo(LinkedHashSet()) { it.target }
        labels = withContext(Dispatchers.IO) {
            val cache = HashMap<String, String>(targets.size)
            targets.forEach { target -> cache[target] = labelOf(target) }
            cache
        }
    }
    val targetLabels = remember(labels) {
        val counts = labels.values.groupingBy { it }.eachCount()
        labels.filterValues { counts[it] == 1 }
    }

    val computed by produceState(
        initialValue = state.cachedBase,
        runtime.entries,
        labels,
        state.query,
        state.layer,
        state.apps,
        state.groupOrder,
        state.timeOrder,
    ) {
        val base = withContext(Dispatchers.Default) {
            filterLogs(
                entries = runtime.entries,
                labels = labels,
                query = state.query,
                layer = state.layer,
                apps = state.apps,
                groupOrder = state.groupOrder,
                timeOrder = state.timeOrder,
            )
        }
        if (state.cachedBase !== base) state.cachedBase = base
        value = base
    }
    val ready = computed ?: state.cachedBase
    val computing = computed == null && ready != null

    val searchQuery = state.query.trim()
    var fullSearch by remember { mutableStateOf<FullSearchResult?>(null) }
    var fullSearching by remember { mutableStateOf(false) }
    LaunchedEffect(searchQuery, state.layer, state.apps, runtime.snapshot?.readAtMillis) {
        fullSearch = null
        if (searchQuery.isEmpty() || runtime.snapshot?.hasMore != true) {
            fullSearching = false
            return@LaunchedEffect
        }
        fullSearching = true
        delay(LOGS_SEARCH_DEBOUNCE_MS)
        val snapshotLabels = labels
        fullSearch = withContext(Dispatchers.IO) {
            val hits = ArrayList<RuntimeLogStore.Entry>()
            store.scanAll(targets = emptyList()) { chunk ->
                for (entry in chunk) {
                    if (state.apps.isNotEmpty() && entry.target !in state.apps) continue
                    if (state.layer != LogLayer.All && layerOf(entry) != state.layer) continue
                    if (!matchesLog(entry, searchQuery, snapshotLabels)) continue
                    hits += entry
                }
            }
            FullSearchResult(
                entries = hits.sortedWith(compareByDescending { it.timeMillis }),
                query = searchQuery,
            )
        }
        fullSearching = false
    }

    val searchHits = fullSearch?.takeIf { it.query == searchQuery }
    val mergedRender by produceState<MergedLogsBase?>(
        initialValue = null,
        ready,
        searchHits,
        state.groupOrder,
        state.timeOrder,
    ) {
        val loaded = ready
        val hits = searchHits
        value = if (loaded == null || hits == null) {
            null
        } else {
            withContext(Dispatchers.Default) {
                MergedLogsBase(
                    query = hits.query,
                    base = mergeFullSearchBase(
                        loaded = loaded,
                        hits = hits.entries,
                        query = hits.query,
                        groupOrder = state.groupOrder,
                        timeOrder = state.timeOrder,
                    ),
                )
            }
        }
    }
    val searchMerged = mergedRender?.takeIf {
        it.query == searchQuery && state.tab == LogsTab.Runtime
    }
    val base = searchMerged?.base ?: ready
    val rows = remember(base, state.view) {
        base?.let { buildRows(it, state.view) }.orEmpty()
    }
    val needle = state.crashQuery.trim()
    val shownCrashes = remember(crashes, needle) {
        if (needle.isEmpty()) crashes else crashes.filter { crashMatches(it, needle) }
    }

    val listState = if (state.tab == LogsTab.Runtime) state.runtimeList else state.crashesList
    val atLatest by remember(listState, rows) {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            if (state.timeOrder == TimeOrder.NewestFirst) {
                val first = info.visibleItemsInfo.firstOrNull()
                if (first?.key == RUNTIME_HEADER_KEY) {
                    info.visibleItemsInfo.getOrNull(1)?.key == rows.firstOrNull()?.key
                } else {
                    first?.key == rows.firstOrNull()?.key && listState.firstVisibleItemScrollOffset < 8
                }
            } else {
                total == 0 || lastVisible >= total - 1
            }
        }
    }

    LaunchedEffect(ready?.newestKey, atLatest, state.tab) {
        val current = ready ?: return@LaunchedEffect
        if (state.tab == LogsTab.Runtime && atLatest && current.newestKey != null) {
            state.seenNewest = current.newestKey
        }
    }

    val newestKey = ready?.newestKey
    val hasNew = state.tab == LogsTab.Runtime &&
        newestKey != null &&
        state.seenNewest != null &&
        newestKey != state.seenNewest
    val totalLoaded = runtime.entries.size

    val exportOptions = remember(state.tab, base, shownCrashes, crashes, runtime.snapshot) {
        buildExportOptions(
            tab = state.tab,
            matched = base?.matched ?: 0,
            ordered = base?.ordered.orEmpty(),
            totalLoaded = runtime.entries.size,
            loadedEntries = runtime.entries,
            filteredCrashes = shownCrashes,
            allCrashes = crashes,
            store = store,
            crashArchive = { reports, name -> CrashExporter.build(appContext, reports, name) },
            fullExport = if (state.tab == LogsTab.Runtime) {
                { write ->
                    store.scanAll(targets = emptyList()) { chunk ->
                        chunk.sortedByDescending { it.timeMillis }.forEach { write(it.fullText) }
                    }
                }
            } else {
                null
            },
        )
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            LogsTopBar(
                tab = state.tab,
                filterActive = state.panelChanged,
                menuOpen = menuOpen,
                onMenuOpenChange = { menuOpen = it },
                exportOptions = exportOptions,
                canClear = if (state.tab == LogsTab.Runtime) totalLoaded > 0 || runtime.snapshot != null
                else crashes.isNotEmpty(),
                onTabChange = { state.tab = it },
                onOpenFilter = { filterOpen = true },
                onExport = { option ->
                    menuOpen = false
                    scope.launch {
                        if (option.archive != null) {
                            onExport(option.fileName, "", null, option.archive)
                        } else {
                            option.stream?.let { stream -> onExport(option.fileName, "", stream, null) }
                        }
                    }
                },
                onOpenEnvDiag = {
                    menuOpen = false
                    scope.launch {
                        diagDetail = withContext(Dispatchers.IO) {
                            val extras = buildMap {
                                put("已加载日志条数", totalLoaded.toString())
                                put("日志访问权限", runtime.hasAccess.toString())
                                put("失败文件数", (runtime.snapshot?.failures?.size ?: 0).toString())
                                put("崩溃记录数", crashes.size.toString())
                                runtime.error?.let { put("读取异常", it) }
                            }
                            buildString {
                                append(EnvInfoCollector.collect(appContext, extras))
                                val failures = runtime.snapshot?.failures.orEmpty()
                                if (failures.isNotEmpty()) {
                                    append("\n\n[读取失败文件]\n")
                                    failures.forEach { failure ->
                                        append(failure.path).append("\n-> ").append(failure.reason).append("\n")
                                    }
                                }
                            }
                        }
                    }
                },
                onClear = {
                    menuOpen = false
                    scope.launch {
                        if (state.tab == LogsTab.Runtime) {
                            val grouped = withContext(Dispatchers.IO) {
                                val files = listLogFiles()
                                files.groupBy { it.target }
                                    .map { (target, list) ->
                                        ClearRuntimeGroup(target = target, label = labelOf(target), files = list)
                                    }
                                    .sortedByDescending { it.bytes }
                            }
                            clearGroups = grouped
                            crashUsage = withContext(Dispatchers.IO) { CrashCatalog.usage(appContext) }
                            clearSheetOpen = true
                        } else {
                            crashUsage = withContext(Dispatchers.IO) { CrashCatalog.usage(appContext) }
                            confirmCrashClear = true
                        }
                    }
                },
                onDoubleTap = {
                    scope.launch { listState.animateScrollToItem(0) }
                },
            )

            if (state.tab == LogsTab.Runtime) {
                val snapshot = runtime.snapshot
                val truncated = snapshot?.headTruncated == true
                val readFailed = snapshot?.failures?.isNotEmpty() == true
                val privateDir = snapshot?.hasPrivateDir == true
                val showStatus = readFailed || (base != null &&
                    (totalLoaded > 0 || base.filtered || truncated || privateDir))
                var failureExpanded by remember(viewUser, snapshot?.failures) { mutableStateOf(false) }
                val reset = {
                    state.resetFilters()
                    queryText = ""
                }
                val header: @Composable () -> Unit = {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = PagePad.gutter),
                            horizontalArrangement = Arrangement.spacedBy(Space.s),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SearchField(
                                value = queryText,
                                onValueChange = { queryText = it },
                                placeholder = "搜索日志",
                                modifier = Modifier.weight(1f),
                                outsidePadding = PaddingValues(0.dp),
                            )
                            if (users.size > 1) {
                                LogUserMenu(users, viewUser, onViewUserChange)
                            }
                        }
                        if (showStatus) {
                            SlimStatusLine(
                                matched = base?.matched ?: totalLoaded,
                                loaded = totalLoaded,
                                filtered = base?.filtered == true,
                                snapshot = snapshot,
                                error = runtime.error,
                                expanded = failureExpanded,
                                onToggleFailure = { failureExpanded = !failureExpanded },
                                truncated = runtime.truncated,
                                refreshing = runtime.refreshing,
                                fullSearching = fullSearching,
                                fullSearchHits = searchMerged?.base?.matched,
                                privateDirHint = privateDir,
                                onReset = reset,
                                onReload = onRefreshRuntime,
                            )
                        }
                        if (snapshot != null && runtime.error != null && !readFailed) {
                            Box(Modifier.padding(horizontal = PagePad.gutter)) {
                                LogFailureCard(error = runtime.error, failures = emptyList(), onRetry = onRefreshRuntime)
                            }
                        }
                    }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val available = maxHeight - rememberListBottomPadding(true)
                    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                    val controls = ControlHeight.search + Space.s + RowMetrics.twoLine
                    val scrollHeader = available < controls * fontScale + RowMetrics.compact +
                        adaptiveDialogContentHeight(ListMetrics.logMaxHeightFraction)
                    Column(Modifier.fillMaxSize()) {
                        if (!scrollHeader) header()
                        RuntimeLogList(
                            runtime = runtime,
                            state = state,
                            rows = rows,
                            base = base,
                            computing = computing,
                            fullSearchActive = searchMerged != null,
                            listState = listState,
                            hasNew = hasNew,
                            expandedEntries = expandedEntries,
                            labelOf = labelOf,
                            targetLabels = targetLabels,
                            modifier = Modifier.weight(1f),
                            scrollingHeader = if (scrollHeader) header else null,
                            onToggleEntry = { id -> expandedEntries[id] = !(expandedEntries[id] ?: false) },
                            onOpenModule = onOpenModule,
                            onLoadMore = onLoadMoreRuntime,
                            onCopy = { entry ->
                                scope.launch {
                                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("XPatch", entry.fullText)))
                                }
                                showMessage("已复制 " + entry.timeText)
                            },
                            onRefresh = onRefreshRuntime,
                            onRequestStorage = onRequestStorage,
                            onJumpLatest = {
                                val index = if (state.timeOrder == TimeOrder.NewestFirst) 0 else rows.lastIndex
                                val offset = if (scrollHeader) 1 else 0
                                if (index >= 0) scope.launch { listState.animateScrollToItem(index + offset) }
                                state.seenNewest = ready?.newestKey
                            },
                            onReset = reset,
                        )
                    }
                }
            } else {
                SearchField(
                    value = crashQueryText,
                    onValueChange = { crashQueryText = it },
                    placeholder = "搜索崩溃",
                    outsidePadding = PaddingValues(horizontal = PagePad.gutter),
                )
                if (crashes.isNotEmpty()) {
                    SlimStatusLine(
                        matched = shownCrashes.size,
                        loaded = crashes.size,
                        filtered = needle.isNotEmpty(),
                        snapshot = null,
                        refreshing = false,
                        onReset = {
                            state.crashQuery = ""
                            crashQueryText = ""
                        },
                    )
                }
                CrashList(
                    crashes = shownCrashes,
                    crashImportError = crashImportError,
                    total = crashes.size,
                    query = needle,
                    listState = listState,
                    modifier = Modifier.weight(1f),
                    onRefresh = onRefreshCrashes,
                    onReset = {
                        state.crashQuery = ""
                        crashQueryText = ""
                    },
                )
            }
        }

        diagDetail?.let { detail ->
            XpDiagnosticDialog(
                title = "环境与诊断信息",
                summary = "运行环境与日志文件状态快照",
                code = if (runtime.snapshot?.failures?.isNotEmpty() == true) "LOG-PARTIAL" else "DIAG-OK",
                technicalDetail = detail,
                onDismiss = { diagDetail = null },
                onCopied = { showMessage("已复制诊断信息") },
            )
        }

        if (filterOpen) {
            FilterPanel(
                state = state,
                apps = ready?.apps.orEmpty(),
                onDismiss = { filterOpen = false },
                onReset = {
                    state.resetFilters()
                    queryText = ""
                },
            )
        }
        if (clearSheetOpen) {
            ClearLogsSheet(
                groups = clearGroups,
                ownCrashCount = crashUsage.ownCount,
                ownCrashBytes = crashUsage.ownBytes,
                hostCrashCount = crashUsage.hostCount,
                hostCrashBytes = crashUsage.hostBytes,
                onDismiss = { clearSheetOpen = false },
                onConfirm = { targets, clearOwn, clearHost ->
                    clearSheetOpen = false
                    scope.launch {
                        var ok = true
                        val messages = StringBuilder()
                        if (targets.isNotEmpty()) {
                            val paths = clearGroups
                                .filter { it.target in targets }
                                .flatMap { group -> group.files.map { it.path } }
                            val cleared = deleteLogFiles(paths)
                            ok = ok && cleared.ok
                            messages.append(
                                "运行日志：删除 " + cleared.deletedFiles + " 个文件（" +
                                    targets.size + " 个应用）",
                            )
                        }
                        if (clearOwn) {
                            val cleared = onClearCrashes(true, false)
                            ok = ok && cleared
                            messages.append(if (messages.isEmpty()) "" else "；").append("管理器崩溃已清理")
                        }
                        if (clearHost) {
                            val cleared = onClearCrashes(false, true)
                            ok = ok && cleared
                            messages.append(if (messages.isEmpty()) "" else "；").append("宿主崩溃已清理")
                        }
                        if (messages.isEmpty()) messages.append("未选择清理项")
                        crashUsage = withContext(Dispatchers.IO) { CrashCatalog.usage(appContext) }
                        outcome = ClearOutcome(
                            ok = ok,
                            title = if (ok) "清理完成" else "部分清理失败",
                            message = messages.toString(),
                        )
                        onRefreshRuntime()
                    }
                },
            )
        }

        if (confirmCrashClear) {
            ClearConfirmDialog(
                scope = clearScope(crashUsage),
                onConfirm = {
                    confirmCrashClear = false
                    scope.launch {
                        val ok = onClearCrashes(true, true)
                        crashUsage = withContext(Dispatchers.IO) { CrashCatalog.usage(appContext) }
                        outcome = ClearOutcome(
                            ok = ok,
                            title = if (ok) "清理完成" else "部分清理失败",
                            message = if (ok) "崩溃记录已清理" else "部分崩溃记录未能删除",
                        )
                        onRefreshRuntime()
                    }
                },
                onDismiss = { confirmCrashClear = false },
            )
        }

        outcome?.let { result ->
            ClearResultDialog(result = result, onDismiss = { outcome = null })
        }
    }
}

@Composable
private fun LogsTopBar(
    tab: LogsTab,
    filterActive: Boolean,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    exportOptions: List<LogExportOption>,
    canClear: Boolean,
    onTabChange: (LogsTab) -> Unit,
    onOpenFilter: () -> Unit,
    onExport: (LogExportOption) -> Unit,
    onOpenEnvDiag: () -> Unit,
    onClear: () -> Unit,
    onDoubleTap: () -> Unit = {},
) {
    val tabLabels = remember { LogsTab.entries.map { it.label } }
    Row(
        Modifier
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onDoubleTap() }) }
            .padding(start = PagePad.gutter, end = Space.s, top = Space.s, bottom = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SegmentedControl(
            options = tabLabels,
            selectedIndex = LogsTab.entries.indexOf(tab),
            modifier = Modifier.weight(1f),
        ) { index -> onTabChange(LogsTab.entries[index]) }
        TopBarIcon(
            icon = Icons.Rounded.Tune,
            description = "筛选与排序",
            highlighted = filterActive,
            onClick = onOpenFilter,
        )
        Box {
            TopBarIcon(
                icon = Icons.Rounded.MoreVert,
                description = "更多操作",
                highlighted = menuOpen,
                onClick = { onMenuOpenChange(true) },
            )
            LogMenu(menuOpen, onDismiss = { onMenuOpenChange(false) }) {
                exportOptions.forEach { option ->
                    LogMenuAction(option.label, enabled = option.hasContent) { onExport(option) }
                }
                LogMenuAction("环境与诊断", onClick = onOpenEnvDiag)
                LogMenuAction(
                    text = if (tab == LogsTab.Runtime) "清理运行日志" else "清理崩溃记录",
                    enabled = canClear,
                    destructive = true,
                    onClick = onClear,
                )
            }
        }
    }
}

@Composable
private fun LogUserMenu(users: List<XpUser>, viewUser: Int, onSelect: (Int) -> Unit) {
    val current = users.firstOrNull { it.id == viewUser }?.label ?: "用户 $viewUser"
    val keyboard = LocalSoftwareKeyboardController.current
    var open by remember { mutableStateOf(false) }
    val reduced = LocalAnimationQuality.current == AnimationQuality.REDUCED
    val arrow by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = if (reduced) snap() else Motion.control,
        label = "logUserArrow",
    )
    Box {
        MiuixButton(
            onClick = {
                keyboard?.hide()
                open = true
            },
            modifier = Modifier
                .widthIn(max = 112.dp)
                .height(ControlHeight.search)
                .semantics {
                    contentDescription = "切换日志用户，$current，ID $viewUser"
                    stateDescription = if (open) "已展开" else "已收起"
                },
            minWidth = RowMetrics.control,
            cornerRadius = Radius.card,
            colors = ButtonDefaults.buttonColors(
                color = MiuixTheme.colorScheme.surfaceContainerHigh,
                contentColor = MiuixTheme.colorScheme.onSurface,
            ),
            insideMargin = PaddingValues(horizontal = Space.m),
        ) {
            Text(
                text = current,
                style = MiuixTheme.textStyles.footnote1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(Space.s))
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(IconSize.small).graphicsLayer { rotationZ = arrow },
            )
        }
        LogMenu(open, onDismiss = { open = false }) {
            users.forEach { user ->
                LogMenuAction("${user.label}（${user.id}）", checked = user.id == viewUser) {
                    open = false
                    if (user.id != viewUser) onSelect(user.id)
                }
            }
        }
    }
}

@Composable
private fun LogMenu(show: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    WindowListPopup(
        show = show,
        popupPositionProvider = ListPopupDefaults.ContextMenuPositionProvider,
        alignment = PopupPositionProvider.Align.TopEnd,
        minWidth = 144.dp,
        maxHeight = adaptiveDialogContentHeight(ListMetrics.logMaxHeightFraction),
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .widthIn(max = 280.dp)
                .width(IntrinsicSize.Max)
                .verticalScroll(rememberScrollState())
                .padding(Space.xs),
        ) {
            content()
        }
    }
}

@Composable
private fun LogMenuAction(
    text: String,
    enabled: Boolean = true,
    destructive: Boolean = false,
    checked: Boolean? = null,
    onClick: () -> Unit,
) {
    MiuixButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics { if (checked != null) selected = checked },
        enabled = enabled,
        cornerRadius = Radius.control,
        colors = ButtonDefaults.buttonColors(
            color = Color.Transparent,
            contentColor = if (destructive) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface,
            disabledColor = Color.Transparent,
        ),
        insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.s),
    ) {
        Text(text, modifier = Modifier.weight(1f), style = MiuixTheme.textStyles.body2)
        if (checked == true) {
            Spacer(Modifier.width(Space.s))
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(IconSize.medium),
            )
        }
    }
}

@Composable
private fun TopBarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        backgroundColor = if (highlighted) MiuixTheme.colorScheme.primaryContainer else Color.Transparent,
        cornerRadius = Radius.control,
    ) {
        Icon(
            icon,
            contentDescription = description,
            modifier = Modifier.size(IconSize.large),
            tint = if (highlighted) MiuixTheme.colorScheme.onPrimaryContainer
            else MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun SlimStatusLine(
    matched: Int,
    loaded: Int,
    filtered: Boolean,
    snapshot: RuntimeLogStore.Snapshot?,
    refreshing: Boolean,
    error: String? = null,
    expanded: Boolean = false,
    onToggleFailure: () -> Unit = {},
    fullSearching: Boolean = false,
    fullSearchHits: Int? = null,
    privateDirHint: Boolean = false,
    truncated: Boolean = false,
    onReset: () -> Unit,
    onReload: () -> Unit = {},
) {
    val failures = snapshot?.failures.orEmpty()
    val reduced = LocalAnimationQuality.current == AnimationQuality.REDUCED
    var revealActions by remember(failures) { mutableStateOf(false) }
    var triggerWidth by remember { mutableIntStateOf(0) }
    var statusWidth by remember { mutableIntStateOf(0) }
    val countLine = buildString {
        val hits = fullSearchHits
        if (hits != null) {
            append("全部日志中匹配 ")
            append(countText(hits))
            append(" 条")
        } else if (filtered) {
            append("匹配 ")
            append(countText(matched))
            append(" / ")
            append(countText(loaded))
            append(" 条")
        } else {
            append(countText(loaded))
            append(" 条")
        }
    }
    val detailLine = buildString {
        if (fullSearching) {
            append("正在搜索全部日志…")
        }
        if (privateDirHint) {
            if (isNotEmpty()) append(" · ")
            append("私有目录日志需 Shizuku")
        }
        if (snapshot != null && headTruncatedOf(snapshot)) {
            if (isNotEmpty()) append(" · ")
            append("单文件较早内容已略过")
        }
        if (truncated) {
            if (isNotEmpty()) append(" · ")
            append("显示上限 ")
            append(countText(loaded))
            append(" 条")
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.gutter)
            .onSizeChanged { statusWidth = it.width },
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (failures.isNotEmpty() && !filtered && !truncated) {
                Arrangement.SpaceBetween
            } else {
                Arrangement.spacedBy(Space.s)
            },
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (failures.isNotEmpty()) {
                val keyboard = LocalSoftwareKeyboardController.current
                val arrow by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = if (reduced) snap() else Motion.control,
                    label = "logFailureArrow",
                )
                MiuixButton(
                    onClick = {
                        revealActions = !expanded
                        if (!expanded) keyboard?.hide()
                        onToggleFailure()
                    },
                    modifier = Modifier
                        .onSizeChanged { triggerWidth = it.width }
                        .semantics { stateDescription = if (expanded) "已展开" else "已收起" },
                    cornerRadius = Radius.control,
                    colors = ButtonDefaults.buttonColors(
                        color = Color.Transparent,
                        contentColor = MiuixTheme.colorScheme.error,
                    ),
                    insideMargin = PaddingValues(horizontal = Space.xs),
                ) {
                    Text(
                        countText(failures.size) + " 个文件读取失败",
                        style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                        color = MiuixTheme.colorScheme.error,
                    )
                    Icon(
                        Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.error,
                        modifier = Modifier.size(IconSize.small).graphicsLayer { rotationZ = arrow },
                    )
                }
            }
            Row(
                modifier = Modifier.padding(horizontal = Space.xs, vertical = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                if (refreshing) {
                    CircularProgressIndicator(Modifier.size(Space.m), strokeWidth = IconSize.stroke)
                }
                Text(
                    countLine,
                    style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (truncated) TinyTextButton("重新加载", onReload)
            if (filtered) TinyTextButton("重置筛选", onReset)
        }
        if (failures.isNotEmpty()) {
            val center = if (statusWidth > 0) triggerWidth * 0.5f / statusWidth else 0f
            val origin = TransformOrigin(
                pivotFractionX = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f - center else center,
                pivotFractionY = 0f,
            )
            AnimatedVisibility(
                visible = expanded,
                enter = if (reduced) EnterTransition.None else
                    expandVertically(tween(Motion.containerMs), expandFrom = Alignment.Top) +
                        scaleIn(tween(Motion.containerMs), initialScale = 0.4f, transformOrigin = origin) +
                        fadeIn(Motion.fadeIn),
                exit = if (reduced) ExitTransition.None else
                    shrinkVertically(tween(Motion.containerExitMs), shrinkTowards = Alignment.Top) +
                        scaleOut(tween(Motion.containerExitMs), targetScale = 0.4f, transformOrigin = origin) +
                        fadeOut(Motion.fadeOut),
                label = "logFailureDetails",
            ) {
                val actions = remember { BringIntoViewRequester() }
                LaunchedEffect(expanded, transition.currentState) {
                    if (expanded && revealActions && transition.currentState == EnterExitState.Visible) {
                        revealActions = false
                        actions.bringIntoView()
                    }
                }
                LogFailureCard(
                    error = error,
                    failures = failures,
                    onRetry = onReload,
                    actionsModifier = Modifier.bringIntoViewRequester(actions),
                )
            }
        }
        if (detailLine.isNotBlank()) {
            Text(
                detailLine,
                style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = Space.xs, vertical = Space.xxs),
            )
        }
    }
}

@Composable
private fun LogFailureCard(
    error: String?,
    failures: List<RuntimeLogStore.Failure>,
    onRetry: () -> Unit,
    actionsModifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val showMessage = rememberShowMessage()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = Space.xs)
            .heightIn(max = adaptiveDialogContentHeight(ListMetrics.logMaxHeightFraction))
            .clip(ShapeTokens.card)
            .background(MiuixTheme.colorScheme.errorContainer.copy(alpha = Alpha.containerSoft))
            .padding(start = PagePad.content, end = PagePad.content, top = Space.m, bottom = Space.xs),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            if (!error.isNullOrBlank()) {
                Text(error, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error)
            }
            failures.forEach { failure ->
                Column {
                    Text(
                        failure.path,
                        style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        failure.reason,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
            }
        }
        Spacer(Modifier.height(Space.xs))
        Row(
            actionsModifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.xs, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixTextButton(
                text = "复制报错",
                onClick = {
                    scope.launch {
                        val fullErrorText = buildString {
                            if (!error.isNullOrBlank()) appendLine(error)
                            failures.forEach { failure ->
                                appendLine(failure.path).append("-> ").appendLine(failure.reason)
                            }
                        }.trim()
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("XPatch", fullErrorText)))
                        showMessage("已复制报错详情")
                    }
                },
                colors = ButtonDefaults.textButtonColors(
                    color = Color.Transparent,
                    textColor = MiuixTheme.colorScheme.error,
                ),
                textStyle = MiuixTheme.textStyles.footnote1,
                insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
            )
            XpCompactButton(
                text = "重试",
                onClick = onRetry,
                container = MiuixTheme.colorScheme.surface,
                contentColor = MiuixTheme.colorScheme.error,
            )
        }
    }
}

@Composable
internal fun LoadMoreFooter(
    loadingMore: Boolean,
    hasMore: Boolean,
    pendingFiles: Int,
    onLoadMore: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.content, vertical = Space.l),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            loadingMore -> {
                CircularProgressIndicator(Modifier.size(Space.m), strokeWidth = IconSize.stroke)
                Spacer(Modifier.width(Space.s))
                Text(
                    "正在加载更早日志…",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            hasMore -> MiuixTextButton(
                text = "加载剩余 " + countText(pendingFiles) + " 个文件",
                onClick = onLoadMore,
                colors = ButtonDefaults.textButtonColors(
                    color = Color.Transparent,
                    textColor = MiuixTheme.colorScheme.primary,
                ),
                textStyle = MiuixTheme.textStyles.footnote1.tabularNumbers(),
            )

            else -> Text(
                "已加载全部日志",
                style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                color = MiuixTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
internal fun TinyTextButton(text: String, onClick: () -> Unit) {
    MiuixTextButton(
        text = text,
        onClick = onClick,
        cornerRadius = Radius.control,
        minWidth = ControlHeight.min,
        colors = ButtonDefaults.textButtonColors(
            color = Color.Transparent,
            textColor = MiuixTheme.colorScheme.primary,
        ),
        textStyle = MiuixTheme.textStyles.footnote2,
        insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
    )
}

@Composable
private fun RuntimeLogList(
    runtime: RuntimeLogsState,
    state: LogsState,
    rows: List<LogRow>,
    base: LogsBase?,
    fullSearchActive: Boolean = false,
    computing: Boolean,
    listState: LazyListState,
    hasNew: Boolean,
    expandedEntries: Map<String, Boolean>,
    labelOf: (String) -> String,
    targetLabels: Map<String, String>,
    modifier: Modifier = Modifier,
    scrollingHeader: (@Composable () -> Unit)?,
    onToggleEntry: (String) -> Unit,
    onOpenModule: (LogGroup) -> Unit,
    onLoadMore: () -> Unit,
    onCopy: (RuntimeLogStore.Entry) -> Unit,
    onRefresh: () -> Unit,
    onRequestStorage: () -> Unit,
    onJumpLatest: () -> Unit,
    onReset: () -> Unit,
) {
    PullRefreshBox(
        refreshing = runtime.refreshing,
        onRefresh = { if (!runtime.loading) onRefresh() },
        modifier = modifier.fillMaxSize(),
    ) {
        Box(Modifier.fillMaxSize()) {
            val bottom = rememberListBottomPadding(true)
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(bottom = if (scrollingHeader != null) bottom else 0.dp),
                contentPadding = PaddingValues(
                    top = Space.xs,
                    bottom = if (scrollingHeader == null) bottom else 0.dp,
                ),
            ) {
                if (scrollingHeader != null) {
                    item(key = RUNTIME_HEADER_KEY) { scrollingHeader() }
                }
                when {
                    !runtime.hasAccess -> item(key = "state:no-access") {
                        LogStateCard(
                            title = "无日志访问权限",
                            body = "需要「" + PermissionCenter.storageAccessName() + "」权限",
                            action = "去授权",
                            onAction = onRequestStorage,
                        )
                    }

                    runtime.snapshot == null && runtime.loading -> item(key = "state:loading") {
                        LogLoadingCard("正在读取日志…")
                    }

                    runtime.snapshot == null && runtime.error != null -> item(key = "state:error") {
                        LogStateCard(
                            title = "读取失败",
                            body = runtime.error,
                            action = "重试",
                            onAction = onRefresh,
                        )
                    }

                    runtime.entries.isEmpty() && rows.isEmpty() && runtime.error == null -> item(key = "state:empty") {
                        EmptyState(
                            if (runtime.snapshot?.failures.isNullOrEmpty()) "暂无运行日志" else "未读取到运行日志",
                            icon = Icons.Rounded.BugReport,
                        )
                    }

                    rows.isEmpty() && computing -> item(key = "state:computing") {
                        LogLoadingCard("正在筛选…")
                    }

                    rows.isEmpty() && runtime.error == null -> item(key = "state:no-match") {
                        EmptyResultCard(
                            query = base?.query.orEmpty(),
                            searchedAll = fullSearchActive,
                            onReset = onReset,
                        )
                    }

                    else -> items(
                        count = rows.size,
                        key = { index -> rows[index].key },
                        contentType = { index -> rows[index]::class },
                    ) { index ->
                        when (val row = rows[index]) {
                            is LogRow.Header -> LogListSurface {
                                ModuleHeaderRow(
                                    group = row.group,
                                    showTarget = base?.multiApp == true,
                                    labelOf = labelOf,
                                    targetLabels = targetLabels,
                                    onOpen = { onOpenModule(row.group) },
                                )
                            }

                            is LogRow.Day -> DayRow(row.day)

                            is LogRow.EntryRow -> LogListSurface {
                                LogEntryItem(
                                    entry = row.entry,
                                    query = base?.query.orEmpty(),
                                    expanded = expandedEntries[row.entry.id] ?: false,
                                    timeline = state.view == LogViewMode.Timeline,
                                    onToggle = { onToggleEntry(row.entry.id) },
                                    onCopy = { onCopy(row.entry) },
                                )
                            }
                        }
                    }
                }

                if (rows.isNotEmpty() && !fullSearchActive && (runtime.pendingFiles > 0 || runtime.loadingMore)) {
                    item(key = "state:load-more") {
                        LoadMoreFooter(
                            loadingMore = runtime.loadingMore,
                            hasMore = runtime.pendingFiles > 0,
                            pendingFiles = runtime.pendingFiles,
                            onLoadMore = onLoadMore,
                        )
                    }
                }
            }

            if (hasNew) {
                XpCompactButton(
                    text = if (state.timeOrder == TimeOrder.NewestFirst) "有新日志 ↑" else "有新日志 ↓",
                    onClick = onJumpLatest,
                    container = MiuixTheme.colorScheme.secondaryContainer,
                    contentColor = MiuixTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = PagePad.content, bottom = bottom),
                )
            }
        }
    }
}

@Composable
private fun CrashList(
    crashes: List<CrashReport>,
    crashImportError: String?,
    total: Int,
    query: String,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit,
    onReset: () -> Unit,
) {
    var crashRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(crashes, crashImportError) { crashRefreshing = false }
    PullRefreshBox(
        refreshing = crashRefreshing,
        onRefresh = {
            crashRefreshing = true
            onRefresh()
        },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = Space.xs,
                bottom = rememberListBottomPadding(true),
            ),
        ) {
            when {
                total == 0 || crashImportError != null -> item(key = "state:empty-crash") {
                    if (crashImportError != null) {
                        LogStateCard(
                            title = "崩溃导入失败",
                            body = crashImportError,
                            action = "重试",
                            onAction = onRefresh,
                        )
                    } else {
                        EmptyState("暂无崩溃记录", icon = Icons.Rounded.BugReport)
                    }
                }

                crashes.isEmpty() -> item(key = "state:no-match-crash") {
                    EmptyResultCard(query = query, onReset = onReset)
                }

                else -> items(
                    count = crashes.size,
                    key = { index -> "crash:" + crashes[index].path },
                ) { index ->
                    LogListSurface {
                        CrashCard(report = crashes[index], query = query)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LogListSurface(content: @Composable () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val background = if (colors.surfaceContainer == colors.background) {
        colors.surfaceContainerHigh
    } else {
        colors.surfaceContainer
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.gutter)
            .padding(bottom = Space.s)
            .clip(ShapeTokens.card)
            .background(background),
    ) {
        content()
    }
}

@Composable
private fun CrashCard(report: CrashReport, query: String) {
    var expanded by remember(report.path) { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val showMessage = rememberShowMessage()
    val source = remember(report.path) { CrashCatalog.hostPackageOf(report.path) ?: "管理器" }
    val time = remember(report.path) { CrashCatalog.timeText(CrashCatalog.timeOf(report)) }
    val highlight = MiuixTheme.colorScheme.primary
    val copyReport = remember(report) { formatCrashForCopy(report, source, time) }

    Column(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { expanded = !expanded },
                onLongClick = {
                    scope.launch {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("XPatch", copyReport)))
                    }
                    showMessage("已复制崩溃报告")
                },
            )
            .padding(start = PagePad.content, end = PagePad.content, top = Space.xs, bottom = Space.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            XpTag(
                text = CrashCatalog.kindName(report.kind),
                color = MiuixTheme.colorScheme.onPrimaryContainer,
                container = MiuixTheme.colorScheme.primaryContainer,
            )
            Spacer(Modifier.width(Space.s))
            Text(
                time,
                style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.weight(1f),
            )
            TinyTextButton("复制") {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("XPatch", copyReport)))
                }
                showMessage("已复制崩溃报告")
            }
        }
        Text(
            text = highlightMatches(report.title, query, highlight),
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.SemiBold,
            color = if (report.readable) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.error,
        )
        if (report.autoRemoved) {
            XpTag(
                text = "已自动移出作用域",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                container = MiuixTheme.colorScheme.surfaceContainerHigh,
            )
        }
        if (!report.readable) {
            Text(
                text = highlightMatches("无法解析 · " + report.error, query, highlight),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.error,
            )
        }
        if (expanded) {
            Spacer(Modifier.height(Space.s))
            report.fields.forEach { field -> DetailLine(field.label, field.value) }
            DetailLine("文件", report.path)
            if (report.body.isNotBlank()) {
                Spacer(Modifier.height(Space.s))
                Text(
                    text = report.body.trim(),
                    style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(xpShape(Radius.control))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .padding(Space.s),
                )
            }
        }
    }
}

private fun formatCrashForCopy(
    report: CrashReport,
    source: String,
    time: String,
): String = buildString {
    append("[").append(source).append("] ").append(time).append("\n")
    append("Path: ").append(report.path).append("\n")
    append(report.title).append("\n")
    report.fields.forEach { append(it.label).append(": ").append(it.value).append("\n") }
    if (report.body.isNotBlank()) append(report.body)
}
@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.padding(vertical = Space.xxs)) {
        Text(
            label,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.width(ListMetrics.labelWidth),
        )
        Text(value, style = MiuixTheme.textStyles.footnote2, modifier = Modifier.weight(1f))
    }
}

@Composable
internal fun LogStateCard(
    title: String,
    body: String,
    action: String?,
    onAction: () -> Unit,
) {
    MiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.gutter, vertical = Space.s),
    ) {
        Column(Modifier.padding(PagePad.content)) {
            Text(
                title,
                style = MiuixTheme.textStyles.subtitle,
                fontWeight = FontWeight.SemiBold,
            )
            if (body.isNotBlank()) {
                Spacer(Modifier.height(Space.xxs))
                Text(
                    body,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (action != null) {
                Spacer(Modifier.height(Space.m))
                XpCompactButton(text = action, onClick = onAction)
            }
        }
    }
}

@Composable
private fun LogLoadingCard(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.content, vertical = Space.xxl),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Spinner()
        Spacer(Modifier.width(Space.s))
        Text(
            text,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun EmptyResultCard(
    query: String,
    onReset: () -> Unit,
    searchedAll: Boolean = false,
) {
    EmptyState(
        text = buildString {
            append(if (query.isBlank()) "当前筛选无日志" else "无匹配「$query」的日志")
            if (searchedAll) append("\n已扫描全部日志文件")
        },
        icon = Icons.Rounded.BugReport,
    ) {
        XpCompactButton(text = "重置筛选", onClick = onReset)
    }
}

@Composable
private fun ModuleHeaderRow(
    group: LogGroup,
    showTarget: Boolean,
    labelOf: (String) -> String,
    targetLabels: Map<String, String>,
    onOpen: () -> Unit,
) {
    val title = if (group.framework) {
        LogLayer.Framework.label
    } else {
        remember(group.key) { labelOf(group.module) }
    }
    val subtitle = when {
        showTarget -> group.targets.joinToString("、") { target -> targetLabels[target] ?: target }
        !group.framework && title != group.module -> group.module
        else -> ""
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .heightIn(min = RowMetrics.singleLine)
            .padding(horizontal = PagePad.content, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(Space.xxs))
                Text(
                    subtitle,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            countText(group.entries.size) + " 条",
            style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(IconSize.medium),
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
internal fun DayRow(day: String) {
    Text(
        day,
        style = MiuixTheme.textStyles.footnote2,
        fontWeight = FontWeight.SemiBold,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.content, vertical = Space.xs),
    )
}

@Composable
internal fun LogEntryItem(
    entry: RuntimeLogStore.Entry,
    query: String,
    expanded: Boolean,
    timeline: Boolean,
    onToggle: () -> Unit,
    onCopy: () -> Unit,
) {
    val level = remember(entry.id) { levelOf(entry) }
    val isError = level == LogLevel.Error
    val truncated = remember(entry.id) { summaryTruncated(entry) }
    val levelTint = levelColor(level)
    val dotSize = if (isError) ListMetrics.busyDotSize else Space.xs
    val reduced = LocalAnimationQuality.current == AnimationQuality.REDUCED
    val description = remember(entry.id, timeline) {
        buildString {
            append(entry.timeText)
            append(' ')
            append(level.label)
            append(' ')
            if (timeline) {
                append(entry.module)
                append(' ')
                append(entry.target)
                append(' ')
            }
            if (entry.framework) append("框架层 ")
            append(entry.message.take(120))
        }
    }
    val highlight = MiuixTheme.colorScheme.primary
    val body = remember(entry.id, expanded, query, highlight, isError) {
        highlightMatches(
            if (expanded || isError) entry.message else summaryOf(entry),
            query,
            highlight,
        )
    }
    val detailText = remember(entry.id, expanded, query, highlight, isError) {
        if ((expanded || isError) && entry.hasDetail) highlightMatches(entry.detail, query, highlight) else null
    }
    Column(
        Modifier
            .fillMaxWidth()
            .animateContentSize(if (reduced) snap() else tween(Motion.normalMs))
            .combinedClickable(onClick = onToggle, onLongClick = onCopy)
            .semantics { contentDescription = description }
            .padding(start = PagePad.content, end = PagePad.content, bottom = Space.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(ListMetrics.busyDotSize),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(levelTint),
                )
            }
            Spacer(Modifier.width(Space.xs))
            Text(
                levelLetter(level),
                style = MiuixTheme.textStyles.footnote2.tabularNumbers().copy(
                    textAlign = TextAlign.Center,
                ),
                fontWeight = if (isError || level == LogLevel.Warn) FontWeight.SemiBold else FontWeight.Medium,
                color = levelTint,
                modifier = Modifier.width(Space.m),
            )
            Spacer(Modifier.width(Space.xs))
            Text(
                entry.timeText,
                style = MiuixTheme.textStyles.footnote2.tabularNumbers().copy(
                    fontFamily = FontFamily.Monospace,
                ),
                fontWeight = if (isError || level == LogLevel.Warn) FontWeight.SemiBold else FontWeight.Normal,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.weight(1f),
            )
            if (truncated && !isError) TinyTextButton(if (expanded) "收起" else "展开全文", onToggle)
            TinyTextButton("复制", onCopy)
        }
        if (timeline) {
            Text(
                entry.module + " · " + entry.target,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = body,
            style = MiuixTheme.textStyles.footnote1.copy(
                lineHeight = MiuixTheme.textStyles.footnote1.fontSize * 1.55f,
            ),
            modifier = Modifier.padding(top = Space.xxs),
            maxLines = if (expanded || isError) Int.MAX_VALUE else LOGS_SUMMARY_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        if (detailText != null) {
            Text(
                text = detailText,
                style = MiuixTheme.textStyles.footnote2.copy(
                    fontFamily = FontFamily.Monospace,
                    lineHeight = MiuixTheme.textStyles.footnote2.fontSize * 1.5f,
                ),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Space.xs)
                    .clip(xpShape(Radius.tag))
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = Space.s, vertical = Space.xs),
            )
        }
    }
}

internal fun countText(value: Int): String =
    String.format(java.util.Locale.US, "%,d", value)

internal fun headTruncatedOf(snapshot: RuntimeLogStore.Snapshot): Boolean =
    snapshot.headTruncated
