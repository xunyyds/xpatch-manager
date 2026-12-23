package io.xpatch.ui.screens

import android.content.ClipData
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.xpatch.R
import io.xpatch.data.ModuleApiStore
import io.xpatch.data.UserDirectory
import io.xpatch.data.XpUser
import io.xpatch.model.AppInfo
import io.xpatch.model.ModuleInfo
import io.xpatch.ui.components.AppIcon
import io.xpatch.ui.components.ExpandChevron
import io.xpatch.ui.components.ExpandCollapse
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.GroupHeader
import io.xpatch.ui.components.SearchField
import io.xpatch.ui.components.SortMenu
import io.xpatch.ui.components.SortOption
import io.xpatch.ui.components.SwitchableEntryRow
import io.xpatch.ui.components.UserTabs
import io.xpatch.ui.components.XpChip
import io.xpatch.ui.components.XpTag
import io.xpatch.ui.components.glassMenuAnchor
import io.xpatch.ui.components.rememberGlassMenuController
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.LocalOs4Backdrop
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.xpShape
import io.xpatch.ui.util.LocalTopBarPadding
import io.xpatch.ui.util.rememberPageScrollState
import io.xpatch.ui.util.rememberShowMessage
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ModuleScopeScreen(
    module: ModuleInfo,
    apps: List<AppInfo>,
    scopeOf: () -> Set<String>,
    onToggle: (AppInfo, Boolean) -> Unit,
    users: List<XpUser> = emptyList(),
    viewUser: Int = 0,
    onViewUserChange: (Int) -> Unit = {},
) {
    val scope = scopeOf()
    val selectedCount = apps.count { it.packageName in scope }
    val ordered = remember(apps, module.recommendedApps) {
        apps.sortedWith(
            compareByDescending<AppInfo> { it.packageName in module.recommendedApps }
                .thenBy { it.label },
        )
    }
    LazyColumn(contentPadding = PaddingValues(top = LocalTopBarPadding.current + Space.s, bottom = Space.xl)) {
        item {
            ModuleHeader(
                module = module,
                metaLine = moduleMetaLine(
                    "v" + module.versionName,
                    "API " + module.apiLevel,
                    stringResource(R.string.scope_selected_apps, selectedCount),
                ),
            )
        }
        item { GroupHeader(stringResource(R.string.scope_group_apps)) }
        if (users.size > 1) {
            item {
                UserTabs(
                    users = users,
                    selected = viewUser,
                    onSelect = onViewUserChange,
                    modifier = Modifier
                        .padding(horizontal = PagePad.gutter)
                        .padding(bottom = Space.m),
                )
            }
        }
        if (apps.isEmpty()) {
            item { EmptyState(stringResource(R.string.scope_no_patched_apps)) }
        } else {
            item {
                MiuixCard(
                    modifier = Modifier
                        .padding(horizontal = PagePad.gutter)
                        .padding(bottom = Space.m),
                ) {
                    ordered.forEach { app ->
                        ScopeAppRow(
                            app = app,
                            checked = app.packageName in scope,
                            onToggle = onToggle,
                        )
                    }
                }
            }
        }
        item { ModuleInfoCard(module) }
        if (module.description.isNotBlank()) {
            item { ModuleIntro(module) }
        }
    }
}

@Composable
private fun ScopeAppRow(
    app: AppInfo,
    checked: Boolean,
    onToggle: (AppInfo, Boolean) -> Unit,
) {
    SwitchableEntryRow(
        icon = app.icon,
        title = app.label,
        subtitle = app.packageName,
        checked = checked,
        onCheckedChange = { onToggle(app, it) },
    )
}

internal data class AppScopeMeta(val installTime: String, val apkSize: String)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppScopeScreen(
    app: AppInfo,
    meta: AppScopeMeta?,
    modules: List<ModuleInfo>,
    apiOf: (ModuleInfo) -> Int,
    onApiChange: (ModuleInfo, Int) -> Unit,
    onLaunch: () -> Unit,
    onForceStop: () -> Unit,
    onRestart: () -> Unit,
    onDexopt: () -> Unit,
    onAppInfo: () -> Unit,
    onViewLogs: () -> Unit,
    onUpdateCore: () -> Unit,
    onRestore: () -> Unit,
    inScope: (ModuleInfo) -> Boolean,
    onToggle: (ModuleInfo, Boolean) -> Unit,
    onOpenModule: (ModuleInfo) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    sort: Int,
    onSortChange: (Int) -> Unit,
    reversed: Boolean,
    onReversedChange: (Boolean) -> Unit,
    users: List<XpUser> = emptyList(),
    viewUser: Int = 0,
    scopeReady: Boolean = true,
    dexoptBlockReason: String? = null,
) {
    val listState = rememberPageScrollState()
    val background = MiuixTheme.colorScheme.surface
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showMessage = rememberShowMessage()
    val copiedPackageText = stringResource(R.string.logs_copied_entry, app.packageName)
    val sortOptions = listOf(
        SortOption("0", stringResource(R.string.scope_sort_default)),
        SortOption("1", stringResource(R.string.scope_sort_name)),
        SortOption("2", stringResource(R.string.scope_sort_letter)),
    )
    val collator = remember { Collator.getInstance(Locale.CHINA) }
    val enabledFlags = modules.associate { it.packageName to inScope(it) }
    val recommendedFlags = modules.associate { it.packageName to (app.packageName in it.recommendedApps) }

    val modulePackages = remember(modules) { modules.map { it.packageName }.toSet() }
    val settledState = remember(app.packageName, viewUser, modulePackages) { mutableStateOf(enabledFlags) }
    val settlingPackages = remember(app.packageName, modulePackages) { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    var pendingPackage by remember { mutableStateOf<String?>(null) }
    var scopeFilter by remember { mutableIntStateOf(0) }
    var detailsExpanded by remember { mutableStateOf(false) }
    val settledEnabled = settledState.value

    val onModuleToggle: (ModuleInfo, Boolean) -> Unit = { module, enabled ->
        settlingPackages[module.packageName] = enabled
        onToggle(module, enabled)
    }
    val onSwitchSettled: (String) -> Unit = { pkg ->
        pendingPackage = pkg
    }
    LaunchedEffect(enabledFlags) {
        settledState.value = enabledFlags.mapValues { (pkg, enabled) ->
            if (pkg in settlingPackages) settledState.value[pkg] ?: enabled else enabled
        }
    }
    LaunchedEffect(pendingPackage) {
        val pkg = pendingPackage ?: return@LaunchedEffect
        pendingPackage = null
        settlingPackages.remove(pkg)
        if (settledState.value[pkg] == enabledFlags[pkg]) return@LaunchedEffect
        settledState.value = settledState.value + (pkg to (enabledFlags[pkg] == true))
    }

    val listed = modules
        .filter { module ->
            query.isBlank() ||
                module.label.contains(query, ignoreCase = true) ||
                module.packageName.contains(query, ignoreCase = true)
        }
        .filter { module ->
            when (scopeFilter) {
                1 -> settledEnabled[module.packageName] == true
                2 -> recommendedFlags[module.packageName] == true
                else -> true
            }
        }
        .let { source ->
            when (sort) {
                1 -> source.sortedBy { it.label.lowercase() }
                2 -> source.sortedWith(compareBy(collator) { it.label })
                else -> source
            }
        }
        .let { if (reversed) it.asReversed() else it }
        .sortedWith(
            compareByDescending<ModuleInfo> { settledEnabled[it.packageName] == true }
                .thenByDescending { recommendedFlags[it.packageName] == true },
        )

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = LocalTopBarPadding.current + Space.s, bottom = Space.xl),
    ) {
        item(key = "app-overview") {
            MiuixCard(
                modifier = Modifier
                    .padding(horizontal = PagePad.gutter)
                    .padding(bottom = Space.m),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PagePad.content, vertical = Space.m),
                    verticalAlignment = Alignment.Top,
                ) {
                    AppIcon(app.icon, size = RowMetrics.iconLargeInt)
                    Spacer(Modifier.width(Space.m))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                app.label,
                                style = MiuixTheme.textStyles.title3,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(Modifier.width(Space.s))
                            XpTag(
                                text = runtimeLabel(app),
                                color = MiuixTheme.colorScheme.onPrimaryContainer,
                                container = MiuixTheme.colorScheme.primaryContainer.copy(alpha = Alpha.containerSoft),
                            )
                        }
                        Spacer(Modifier.height(Space.xxs))
                        Text(
                            app.versionName.ifBlank { stringResource(R.string.scope_version_undeclared) } + " (${app.versionCode})" +
                                if (meta?.apkSize != null) " · ${meta.apkSize}" else "",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(Space.xxs))
                        Text(
                            app.packageName,
                            style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.clickable {
                                scope.launch {
                                    clipboard.setClipEntry(
                                        ClipEntry(ClipData.newPlainText("XPatch", app.packageName)),
                                    )
                                }
                                showMessage(copiedPackageText)
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PagePad.content)
                        .padding(bottom = Space.s),
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    QuickActionTile(
                        icon = Icons.Rounded.PlayArrow,
                        label = stringResource(R.string.scope_action_launch),
                        onClick = onLaunch,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.Stop,
                        label = stringResource(R.string.scope_action_stop),
                        onClick = onForceStop,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.Refresh,
                        label = stringResource(R.string.scope_action_restart),
                        onClick = onRestart,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.BugReport,
                        label = stringResource(R.string.tab_logs),
                        onClick = onViewLogs,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = RowMetrics.compact)
                        .clickable { detailsExpanded = !detailsExpanded }
                        .padding(horizontal = PagePad.content, vertical = Space.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.scope_app_details_line, app.enabledModules),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ExpandChevron(
                        expanded = detailsExpanded,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        contentDescription = stringResource(if (detailsExpanded) R.string.config_collapse else R.string.config_expand),
                        size = IconSize.medium,
                    )
                }

                ExpandCollapse(visible = detailsExpanded) {
                    Column(Modifier.fillMaxWidth()) {
                        DetailRow(stringResource(R.string.scope_install_time), meta?.installTime ?: stringResource(R.string.scope_unknown))
                        if (users.size > 1) {
                            DetailRow(stringResource(R.string.scope_user), UserDirectory.labelOf(context, viewUser))
                        }
                        Spacer(Modifier.height(Space.s))
                        ActionRow(stringResource(R.string.scope_action_dexopt), onDexopt, dexoptBlockReason, enabled = dexoptBlockReason == null)
                        ActionRow(stringResource(R.string.scope_action_app_info), onAppInfo)
                        ActionRow(stringResource(R.string.scope_action_update_core), onUpdateCore)
                        ActionRow(stringResource(R.string.scope_action_restore), onRestore)
                    }
                }
            }
        }

        stickyHeader(key = "modules-header") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(background)
                    .padding(bottom = Space.xs),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(end = PagePad.gutter),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        SearchField(
                            query, onQueryChange, stringResource(R.string.scope_search_placeholder),
                            outsidePadding = PaddingValues(horizontal = PagePad.gutter),
                            backdrop = LocalOs4Backdrop.current,
                        )
                    }
                    SortMenu(
                        options = sortOptions,
                        selectedId = sort.toString(),
                        reversed = reversed,
                        onSelect = { onSortChange(it.toInt()) },
                        onReverse = { onReversedChange(!reversed) },
                        trigger = { open ->
                            IconButton(
                                onClick = open,
                                backgroundColor = MiuixTheme.colorScheme.surfaceContainerHighest,
                                cornerRadius = Radius.control,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = stringResource(R.string.repo_sort_cd),
                                    modifier = Modifier.size(IconSize.medium),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                )
                            }
                        },
                    )
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(end = PagePad.content),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        GroupHeader(
                            if (query.isNotBlank() || scopeFilter != 0) {
                                stringResource(R.string.scope_matched_modules, listed.size)
                            } else {
                                stringResource(R.string.scope_all_modules, listed.size)
                            },
                        )
                    }
                    Text(
                        sortOptions[sort].label + if (reversed) " ↓" else " ↑",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                ScopeFilterRow(
                    selected = scopeFilter,
                    total = modules.size,
                    enabled = if (scopeReady) settledEnabled.count { it.value } else 0,
                    recommended = recommendedFlags.count { it.value },
                    onSelect = { scopeFilter = it },
                )
            }
        }

        if (modules.isEmpty()) {
            item { EmptyState(stringResource(R.string.scope_no_installed_module), icon = Icons.Rounded.Extension) }
        } else if (listed.isEmpty()) {
            item { EmptyState(stringResource(R.string.scope_no_matched_module), icon = Icons.Rounded.Extension) }
        } else if (sort == 2) {
            val groups = listed.groupBy { letterOf(it.label) }
                .toList()
                .sortedWith(compareBy({ if (it.first == "#") 1 else 0 }, { it.first }))
                .let { if (reversed) it.reversed() else it }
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
                item(key = "card-$letter") {
                    MiuixCard(
                        modifier = Modifier
                            .padding(horizontal = PagePad.gutter)
                            .padding(bottom = Space.m),
                    ) {
                        group.forEach { module ->
                            ScopeModuleRow(
                                module = module,
                                checked = inScope(module),
                                recommended = recommendedFlags[module.packageName] == true,
                                api = apiOf(module) to { api -> onApiChange(module, api) },
                                onOpen = { onOpenModule(module) },
                                onSwitchSettled = { onSwitchSettled(module.packageName) },
                                onToggle = { onModuleToggle(module, it) },
                            )
                        }
                    }
                }
            }
        } else {
            item {
                MiuixCard(
                    modifier = Modifier
                        .padding(horizontal = PagePad.gutter)
                        .padding(bottom = Space.m),
                ) {
                    listed.forEach { module ->
                        ScopeModuleRow(
                            module = module,
                            checked = inScope(module),
                            recommended = recommendedFlags[module.packageName] == true,
                            api = apiOf(module) to { api -> onApiChange(module, api) },
                            onOpen = { onOpenModule(module) },
                            onSwitchSettled = { onSwitchSettled(module.packageName) },
                            onToggle = { onModuleToggle(module, it) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(xpShape(Radius.control))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(vertical = Space.s),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MiuixTheme.colorScheme.primary,
            modifier = Modifier.size(IconSize.medium),
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun ScopeModuleRow(
    module: ModuleInfo,
    checked: Boolean,
    recommended: Boolean,
    api: Pair<Int, (Int) -> Unit>,
    onOpen: () -> Unit,
    onSwitchSettled: () -> Unit = {},
    onToggle: (Boolean) -> Unit,
) {
    val levels = ModuleApiStore.supportedLevels(module.availableApiLevels)
    val selectedApi = ModuleApiStore.resolveApi(api.first, module.availableApiLevels, module.autoApiLevel)
    val glassMenu = rememberGlassMenuController()
    var apiMenuBounds by remember(module.packageName) { mutableStateOf(Rect.Zero) }
    val scope = rememberCoroutineScope()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowMetrics.twoLine)
            .clickable { onOpen() }
            .padding(horizontal = PagePad.content, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(module.icon, size = RowMetrics.iconInt)
        Spacer(Modifier.width(Space.l))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    module.label,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (recommended) {
                    Spacer(Modifier.width(Space.s))
                    XpTag(
                        text = stringResource(R.string.scope_recommended_tag),
                        color = MiuixTheme.colorScheme.onTertiaryContainer,
                        container = MiuixTheme.colorScheme.tertiaryContainer,
                    )
                }
            }
            Spacer(Modifier.height(Space.xxs))
            Text(
                buildString {
                    append(module.packageName)
                    if (module.versionName.isNotBlank()) {
                        append(" · ")
                        append(module.versionName)
                    }
                },
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (levels.isEmpty()) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    stringResource(R.string.scope_api_unrecognized),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = Space.s, vertical = Space.s),
                )
            } else {
                Spacer(Modifier.height(Space.s))
                Box(Modifier.glassMenuAnchor { apiMenuBounds = it }) {
                    Row(
                        modifier = Modifier
                            .height(ControlHeight.tag)
                            .clip(xpShape(Radius.tag))
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                            .clickable {
                                glassMenu.show(apiMenuBounds) {
                                    levels.forEach { level ->
                                        GlassPopupItem(
                                            text = if (level == levels.firstOrNull()) {
                                                stringResource(R.string.scope_api_highest, level)
                                            } else {
                                                "API $level"
                                            },
                                            selected = level == selectedApi,
                                            onClick = {
                                                glassMenu.dismiss()
                                                api.second(level)
                                            },
                                        )
                                    }
                                }
                            }
                            .padding(horizontal = Space.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "API $selectedApi",
                            style = MiuixTheme.textStyles.footnote2,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(Space.xxs))
                        ExpandChevron(
                            expanded = false,
                            tint = MiuixTheme.colorScheme.primary,
                            contentDescription = stringResource(R.string.scope_select_api_cd),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(Space.m))
        Switch(
            checked = checked,
            onCheckedChange = { value ->
                onToggle(value)
                scope.launch {
                    delay(350L)
                    onSwitchSettled()
                }
            },
        )
    }
}

private const val LATEST_RUNTIME_VERSION = 43

@Composable
internal fun runtimeLabel(app: AppInfo): String {
    if (app.runtimeVersion <= 0) return stringResource(R.string.scope_runtime_unpatched)
    val core = app.hookCore ?: stringResource(R.string.scope_unknown)
    val version = "v" + app.runtimeVersion
    return if (app.runtimeVersion < LATEST_RUNTIME_VERSION) stringResource(R.string.scope_runtime_outdated, core, version) else "$core $version"
}

@Composable
internal fun DetailRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.content, vertical = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style = MiuixTheme.textStyles.footnote1,
            modifier = Modifier.weight(2f),
        )
    }
}

@Composable
internal fun ActionRow(
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    ArrowPreference(
        title = title,
        summary = subtitle,
        onClick = if (enabled) onClick else null,
        enabled = enabled,
    )
}

@Composable
private fun ScopeFilterRow(
    selected: Int,
    total: Int,
    enabled: Int,
    recommended: Int,
    onSelect: (Int) -> Unit,
) {
    val labels = listOf(stringResource(R.string.scope_filter_all, total), stringResource(R.string.scope_filter_enabled, enabled), stringResource(R.string.scope_filter_recommended, recommended))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.gutter, vertical = Space.xs),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        labels.forEachIndexed { index, label ->
            val on = index == selected
            val recommendedChip = index == 2
            XpChip(
                text = label,
                selected = on,
                onClick = { onSelect(index) },
                selectedContainer = if (recommendedChip) {
                    MiuixTheme.colorScheme.surfaceContainerHighest
                } else {
                    MiuixTheme.colorScheme.primary
                },
                selectedContent = if (recommendedChip) {
                    MiuixTheme.colorScheme.onSurface
                } else {
                    MiuixTheme.colorScheme.onPrimary
                },
                textStyle = MiuixTheme.textStyles.footnote1,
            )
        }
    }
}
