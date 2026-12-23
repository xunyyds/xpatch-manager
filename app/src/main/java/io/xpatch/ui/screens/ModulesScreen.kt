package io.xpatch.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import io.xpatch.R
import io.xpatch.data.DownloadCenter
import io.xpatch.data.ModuleUpdate
import io.xpatch.data.RepoUpdateItem
import io.xpatch.data.RepoUpdateSummary
import io.xpatch.data.RepoStore
import io.xpatch.model.ModuleInfo
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.EntryRow
import io.xpatch.ui.components.GroupHeader
import io.xpatch.ui.components.PullRefreshBox
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.components.controlSurface
import io.xpatch.ui.theme.AnimationQuality
import io.xpatch.ui.theme.LocalAnimationQuality
import io.xpatch.ui.theme.Motion
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.xpShape
import io.xpatch.ui.util.LocalTopBarPadding
import io.xpatch.ui.util.rememberListBottomPadding
import io.xpatch.ui.util.rememberPageScrollState
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ModulesScreen(
    modules: List<ModuleInfo>,
    query: String,
    onOpen: (ModuleInfo) -> Unit,
    onOpenRepo: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
) {
    InstalledModulesSection(
        modules = modules,
        query = query,
        onOpen = onOpen,
        onOpenRepo = onOpenRepo,
        refreshing = refreshing,
        onRefresh = onRefresh,
    )
}

@Composable
private fun InstalledModulesSection(
    modules: List<ModuleInfo>,
    query: String,
    onOpen: (ModuleInfo) -> Unit,
    onOpenRepo: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
) {
    val filtered = remember(modules, query) {
        if (query.isBlank()) modules else modules.filter {
            it.label.contains(query, true) || it.packageName.contains(query, true)
        }
    }
    PullRefreshBox(
        refreshing = refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = rememberPageScrollState(),
            contentPadding = PaddingValues(
                top = LocalTopBarPadding.current,
                bottom = rememberListBottomPadding(true),
            ),
        ) {
            item {
                GroupHeader(
                    if (query.isBlank()) {
                        stringResource(R.string.scope_all_modules, filtered.size)
                    } else {
                        stringResource(R.string.scope_matched_modules, filtered.size)
                    },
                )
            }
            if (filtered.isEmpty()) {
                item {
                    if (modules.isEmpty()) {
                        EmptyState(stringResource(R.string.scope_no_installed_module), icon = Icons.Rounded.Extension) {
                            XpCompactButton(text = stringResource(R.string.modules_go_repo), onClick = onOpenRepo)
                        }
                    } else {
                        EmptyState(stringResource(R.string.scope_no_matched_module), icon = Icons.Rounded.Extension)
                    }
                }
            }
            if (filtered.isNotEmpty()) {
                item {
                    MiuixCard(
                        modifier = Modifier
                            .padding(horizontal = PagePad.gutter)
                            .padding(bottom = Space.m),
                    ) {
                        filtered.forEach { module ->
                            ModuleRow(module, onOpen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ModuleRow(
    module: ModuleInfo,
    onOpen: (ModuleInfo) -> Unit,
) {
    EntryRow(
        icon = module.icon,
        title = module.label,
        subtitle = moduleSubtitle(module),
        caption = module.packageName,
        onClick = { onOpen(module) },
    )
}

@Composable
internal fun moduleSubtitle(module: ModuleInfo): String {
    val parts = mutableListOf<String>()
    if (module.versionName.isNotBlank()) parts.add(module.versionName)
    parts.add(stringResource(R.string.modules_enabled_apps, module.enabledApps))
    return parts.joinToString(" · ")
}
