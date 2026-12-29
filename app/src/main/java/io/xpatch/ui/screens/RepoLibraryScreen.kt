package io.xpatch.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.xpatch.R
import io.xpatch.data.ModuleWatchStore
import io.xpatch.data.RepoStore
import io.xpatch.data.WatchChangeKind
import io.xpatch.data.WatchKind
import io.xpatch.ui.format.formatDateTime
import io.xpatch.ui.format.formatVersion
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.PullRefreshBox
import io.xpatch.ui.components.Spinner
import io.xpatch.ui.components.XpChip
import io.xpatch.ui.components.controlSurface
import io.xpatch.ui.util.LocalTopBarPadding
import io.xpatch.ui.util.rememberListBottomPadding
import io.xpatch.ui.util.rememberPageScrollState
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Suppress("DEPRECATION")
private fun repoScopeName(context: android.content.Context, target: String): String = try {
    val manager = context.packageManager
    manager.getApplicationInfo(target, 0).loadLabel(manager).toString().ifBlank { target }
} catch (error: android.content.pm.PackageManager.NameNotFoundException) {
    target
} catch (error: SecurityException) {
    target
}

@Composable
internal fun rememberRepoScopeName(target: String): String {
    val context = LocalContext.current
    return when (target) {
        "system" -> stringResource(R.string.repo_scope_system_full)
        "android" -> stringResource(R.string.repo_scope_framework_full)
        else -> key(target, LocalConfiguration.current.locales) {
            val label by produceState(target, context) {
                value = withContext(Dispatchers.IO) { repoScopeName(context, target) }
            }
            label
        }
    }
}

internal fun buildRepoLibrary(
    watch: ModuleWatchStore,
    index: RepoCatalog,
    edit: (LibraryEdit) -> Unit,
): RepoLibraryUi {
    val favorites = watch.favorites()
    val subscriptions = watch.subscriptions()
    val changes = watch.changes()
    fun removed(pkg: String) = index.isNotEmpty() && pkg !in index
    return RepoLibraryUi(
        favorites = favorites.map { saved ->
            val module = index[saved.packageName] ?: saved
            RepoLibraryRow(
                key = module.packageName,
                title = module.name,
                summary = listOf(formatVersion(module.version), module.packageName).filter { it.isNotBlank() }.joinToString(" · "),
                module = index[module.packageName],
                removed = removed(module.packageName),
                unread = false,
                onAction = { edit { removeFavorite(module.packageName) } },
            )
        },
        subscriptions = subscriptions.map { sub ->
            val scope = sub.kind == WatchKind.SCOPE
            val module = if (scope) null else index[sub.target] ?: sub.modules.firstOrNull()
            RepoLibraryRow(
                key = "${sub.kind}:${sub.target}",
                title = module?.name ?: sub.target,
                summary = sub.target,
                scopeTarget = if (scope) sub.target else null,
                module = if (scope) null else index[sub.target],
                removed = !scope && removed(sub.target),
                unread = sub.unread > 0,
                onAction = { edit { if (scope) unsubscribeScope(sub.target) else unsubscribeModule(sub.target) } },
            )
        },
        activity = changes.map { change ->
            val saved = change.module
            val previous = formatVersion(change.previousVersion)
            val version = formatVersion(saved.version)
            RepoLibraryRow(
                key = change.id.toString(),
                title = saved.name,
                summary = if (previous.isNotBlank() && version.isNotBlank()) "$previous → $version" else version,
                scopeTarget = change.target.takeIf { change.kind == WatchChangeKind.NEW_MODULE },
                changeTime = change.time,
                module = index[saved.packageName],
                removed = removed(saved.packageName),
                unread = !change.read,
                onAction = { edit { markRead(change.id) } },
            )
        },
        isFavorite = { pkg -> favorites.any { it.packageName == pkg } },
        isSubscribed = { pkg -> subscriptions.any { it.kind == WatchKind.MODULE && it.target == pkg } },
        isScopeSubscribed = { target -> subscriptions.any { it.kind == WatchKind.SCOPE && it.target == target } },
        onFavorite = { pkg, selected ->
            edit { current ->
                if (selected) current[pkg]?.let { addFavorite(it) } else removeFavorite(pkg)
            }
        },
        onSubscribe = { pkg, selected ->
            edit { current ->
                if (selected) current[pkg]?.let { subscribeModule(it) } else unsubscribeModule(pkg)
            }
        },
        onScopeSubscribe = { target, selected ->
            edit { current ->
                if (selected) subscribeScope(target, current.values.toList()) else unsubscribeScope(target)
            }
        },
        onReadAll = {
            val unreadIds = changes.filterNot { it.read }.mapTo(mutableSetOf()) { it.id }
            edit { markAllRead(unreadIds = unreadIds) }
        },
    )
}

internal class RepoLibraryUi(
    val favorites: List<RepoLibraryRow>,
    val subscriptions: List<RepoLibraryRow>,
    val activity: List<RepoLibraryRow>,
    val isFavorite: (String) -> Boolean,
    val isSubscribed: (String) -> Boolean,
    val isScopeSubscribed: (String) -> Boolean,
    val onFavorite: (String, Boolean) -> Unit,
    val onSubscribe: (String, Boolean) -> Unit,
    val onScopeSubscribe: (String, Boolean) -> Unit,
    val onReadAll: () -> Unit,
) {
    val unreadCount = activity.count { it.unread }
}

internal data class RepoLibraryRow(
    val key: String,
    val title: String,
    val summary: String,
    val scopeTarget: String? = null,
    val changeTime: Long? = null,
    val module: RepoStore.RepoModule?,
    val removed: Boolean,
    val unread: Boolean,
    val onAction: () -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RepoLibraryScreen(
    library: RepoLibraryUi?,
    storageFailed: Boolean,
    onRetryStorage: () -> Unit,
    refreshing: Boolean,
    refreshFailed: Boolean,
    onRefresh: () -> Unit,
    onOpenDetail: (RepoStore.RepoModule) -> Unit,
) {
    if (library == null) {
        Column(Modifier.fillMaxSize().padding(top = LocalTopBarPadding.current)) {
            if (storageFailed) {
                LibraryStatus(
                    stringResource(R.string.repo_library_storage_failed),
                    stringResource(R.string.action_retry),
                    onRetryStorage,
                )
            } else {
                Spinner()
            }
        }
        return
    }
    val unreadCount = library.unreadCount
    var tab by rememberSaveable { mutableIntStateOf(if (unreadCount > 0) 2 else 0) }
    val rows = when (tab) {
        0 -> library.favorites
        1 -> library.subscriptions
        else -> library.activity
    }
    Column(Modifier.fillMaxSize().padding(top = LocalTopBarPadding.current)) {
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup().padding(horizontal = PagePad.gutter, vertical = Space.s),
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            listOf(R.string.repo_library_favorites, R.string.repo_library_subscriptions, R.string.repo_library_feed)
                .forEachIndexed { index, label ->
                    val title = if (tab == index) "✓ " + stringResource(label) else stringResource(label)
                    XpChip(
                        text = if (index == 2 && unreadCount > 0) "$title · $unreadCount" else title,
                        selected = tab == index,
                        onClick = { tab = index },
                        modifier = Modifier.heightIn(min = RowMetrics.compact),
                    )
                }
        }
        PullRefreshBox(refreshing, onRefresh, Modifier.fillMaxSize(), topPadding = 0.dp) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = rememberPageScrollState(tab),
                contentPadding = PaddingValues(bottom = rememberListBottomPadding(false)),
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                if (storageFailed) {
                    item(key = "library:storage") {
                        LibraryStatus(
                            stringResource(R.string.repo_library_storage_failed),
                            stringResource(R.string.action_retry),
                            onRetryStorage,
                        )
                    }
                }
                if (refreshFailed) {
                    item(key = "library:failed") {
                        LibraryStatus(
                            stringResource(R.string.repo_library_failed),
                            stringResource(R.string.action_retry),
                            onRefresh,
                        )
                    }
                }
                if (tab == 2 && unreadCount > 0) {
                    item(key = "library:unread") {
                        LibraryStatus(
                            stringResource(R.string.repo_library_unread_count, unreadCount),
                            stringResource(R.string.repo_library_read_all),
                            library.onReadAll,
                        )
                    }
                }
                if (rows.isEmpty()) {
                    item(key = "library:empty:$tab") {
                        EmptyState(
                            stringResource(
                                when (tab) {
                                    0 -> R.string.repo_library_no_favorites
                                    1 -> R.string.repo_library_no_subscriptions
                                    else -> R.string.repo_library_no_feed
                                },
                            ),
                            icon = if (tab == 0) Icons.Rounded.Star else Icons.Rounded.Notifications,
                        )
                    }
                }
                items(rows, key = { "$tab:${it.key}" }) { row ->
                    LibraryItem(row, tab, onOpenDetail)
                }
            }
        }
    }
}

@Composable
private fun LibraryItem(row: RepoLibraryRow, tab: Int, onOpenDetail: (RepoStore.RepoModule) -> Unit) {
    val module = row.module?.takeUnless { row.removed }
    val open = if (module != null) {
        Modifier.clickable(role = Role.Button) {
            if (tab == 2 && row.unread) row.onAction()
            onOpenDetail(module)
        }
    } else {
        Modifier
    }
    MiuixCard(Modifier.fillMaxWidth().padding(horizontal = PagePad.gutter)) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().then(open).padding(horizontal = PagePad.content, vertical = Space.m),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    if (row.unread) {
                        Text(
                            stringResource(R.string.repo_library_unread),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                    val scopeName = row.scopeTarget?.let { rememberRepoScopeName(it) }
                    val title = if (tab == 1 && scopeName != null) scopeName else row.title
                    val summary = when {
                        row.changeTime != null -> {
                            val description = if (scopeName != null) {
                                stringResource(R.string.repo_library_new_module, scopeName)
                            } else {
                                stringResource(R.string.repo_library_new_version, row.summary)
                            }
                            "$description · ${formatDateTime(row.changeTime)}"
                        }
                        tab == 1 -> {
                            val label = stringResource(
                                if (scopeName != null) R.string.repo_library_scope_on else R.string.repo_library_subscribed,
                            )
                            if (title == row.summary) label else "$label · ${row.summary}"
                        }
                        else -> row.summary
                    }
                    Text(title, style = MiuixTheme.textStyles.body1)
                    if (summary.isNotBlank()) {
                        Text(
                            summary,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (row.removed) {
                        Text(
                            stringResource(R.string.repo_library_removed),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                if (module != null) {
                    Icon(
                        Icons.Rounded.ChevronRight,
                        null,
                        Modifier.size(IconSize.medium),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            if (tab != 2 || row.unread) {
                LibraryAction(
                    stringResource(
                        when (tab) {
                            0 -> R.string.repo_library_unfavorite
                            1 -> R.string.repo_library_unsubscribe
                            else -> R.string.repo_library_read
                        },
                    ),
                    row.onAction,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryStatus(text: String, action: String, onClick: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = PagePad.gutter),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text,
            style = MiuixTheme.textStyles.body2,
            modifier = Modifier.padding(horizontal = PagePad.content, vertical = Space.m),
        )
        LibraryAction(action, onClick)
    }
}

@Composable
private fun LibraryAction(text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = RowMetrics.compact)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = PagePad.content, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.primary)
    }
}

@Composable
internal fun RepoLibraryEntry(unreadCount: Int, onOpen: () -> Unit) {
    MiuixCard(Modifier.fillMaxWidth().padding(horizontal = PagePad.gutter)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = RowMetrics.singleLine)
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(horizontal = PagePad.content, vertical = Space.m),
            horizontalArrangement = Arrangement.spacedBy(Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Star, null, Modifier.size(IconSize.large), tint = MiuixTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.repo_library_title), style = MiuixTheme.textStyles.body1)
                if (unreadCount > 0) {
                    Text(
                        stringResource(R.string.repo_library_unread_count, unreadCount),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.primary,
                    )
                }
            }
            Icon(
                Icons.Rounded.ChevronRight,
                null,
                Modifier.size(IconSize.medium),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun LibraryToggle(checked: Boolean, icon: ImageVector, label: String, onChange: (Boolean) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val colors = MiuixTheme.colorScheme
    val content = if (checked) colors.onPrimaryContainer else colors.onSurface
    Row(
        Modifier
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                interactionSource = interaction,
                indication = null,
                onValueChange = onChange,
            )
            .controlSurface(interaction, if (checked) colors.primaryContainer else colors.surfaceContainerHigh)
            .heightIn(min = RowMetrics.compact)
            .padding(horizontal = Space.m, vertical = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (checked) Icons.Rounded.Check else icon, null, Modifier.size(IconSize.medium), tint = content)
        Text(label, style = MiuixTheme.textStyles.body2, color = content)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RepoLibraryActions(
    favorite: Boolean,
    subscribed: Boolean,
    onFavorite: (Boolean) -> Unit,
    onSubscribe: (Boolean) -> Unit,
) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = Space.m),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        LibraryToggle(
            favorite,
            Icons.Rounded.Star,
            stringResource(if (favorite) R.string.repo_library_favorited else R.string.repo_library_favorite),
            onFavorite,
        )
        LibraryToggle(
            subscribed,
            Icons.Rounded.Notifications,
            stringResource(if (subscribed) R.string.repo_library_subscribed else R.string.repo_library_subscribe),
            onSubscribe,
        )
    }
}

@Composable
internal fun RepoScopeSubscription(subscribed: Boolean, onSubscribe: (Boolean) -> Unit) {
    LibraryToggle(
        subscribed,
        Icons.Rounded.Notifications,
        stringResource(if (subscribed) R.string.repo_library_scope_on else R.string.repo_library_scope),
        onSubscribe,
    )
}
