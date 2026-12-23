package io.xpatch.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.xpatch.BuildConfig
import io.xpatch.R
import io.xpatch.data.UpdateChecker
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.ExpandCollapse
import io.xpatch.ui.components.GroupHeader
import io.xpatch.ui.components.MarkdownView
import io.xpatch.ui.components.PullRefreshBox
import io.xpatch.ui.components.Spinner
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.components.XpTag
import io.xpatch.ui.components.rememberMarkdownBlocks
import io.xpatch.ui.format.formatIsoDate
import io.xpatch.ui.format.formatVersion
import io.xpatch.ui.format.tabularNumbers
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Space
import io.xpatch.ui.util.LocalTopBarPadding
import io.xpatch.ui.util.rememberListBottomPadding
import io.xpatch.ui.util.rememberPageScrollState
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ReleasesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var releases by remember { mutableStateOf<List<UpdateChecker.ReleaseInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        runCatching { UpdateChecker.history(context, force = reloadKey > 0) }
            .onSuccess { releases = it }
            .onFailure {
                releases = emptyList()
                error = it.message ?: context.getString(R.string.releases_fetch_failed)
            }
        loading = false
    }

    PullRefreshBox(
        refreshing = loading && releases.isNotEmpty(),
        onRefresh = { reloadKey++ },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = rememberPageScrollState(),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = LocalTopBarPadding.current + Space.s,
                bottom = rememberListBottomPadding(false),
            ),
        ) {
            item {
                GroupHeader(stringResource(R.string.releases_header, formatVersion(BuildConfig.VERSION_NAME)))
            }
            when {
                loading && releases.isEmpty() -> item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PagePad.content, vertical = Space.xl),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Spinner()
                        Spacer(Modifier.width(Space.m))
                        MiuixText(
                            stringResource(R.string.releases_loading),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }

                error != null -> item {
                    MiuixCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PagePad.gutter),
                    ) {
                        Column(Modifier.padding(PagePad.content)) {
                            MiuixText(
                                error.orEmpty(),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.error,
                            )
                            Spacer(Modifier.height(Space.s))
                            XpCompactButton(text = stringResource(R.string.releases_reload), onClick = { reloadKey++ })
                        }
                    }
                }

                releases.isEmpty() -> item {
                    EmptyState(stringResource(R.string.releases_empty), icon = Icons.Rounded.History)
                }

                else -> itemsIndexed(releases, key = { _, release -> release.tagName }) { _, release ->
                    MiuixCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PagePad.gutter)
                            .padding(bottom = Space.m),
                    ) {
                        ReleaseEntry(release = release)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseEntry(
    release: UpdateChecker.ReleaseInfo,
) {
    var expanded by remember(release.tagName) { mutableStateOf(false) }
    val blocks = rememberMarkdownBlocks(release.notes)
    val preview = remember(release.notes) {
        release.notes.lineSequence()
            .filter { it.isNotBlank() }
            .take(3)
            .joinToString(" ") { it.trimStart('#', ' ', '-', '*') }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.content, vertical = Space.m),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiuixText(
                formatVersion(release.version),
                style = MiuixTheme.textStyles.title3.tabularNumbers(),
                color = MiuixTheme.colorScheme.onSurface,
            )
            if (release.prerelease) {
                Spacer(Modifier.width(Space.s))
                XpTag(
                    text = stringResource(R.string.releases_prerelease_tag),
                    color = MiuixTheme.colorScheme.onTertiaryContainer,
                    container = MiuixTheme.colorScheme.tertiaryContainer,
                )
            }
            Spacer(Modifier.weight(1f))
            if (release.publishedAt.isNotBlank()) {
                MiuixText(
                    formatIsoDate(release.publishedAt),
                    style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        Spacer(Modifier.height(Space.s))
        if (release.notes.isBlank()) {
            MiuixText(
                stringResource(R.string.releases_no_notes),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        } else {
            ExpandCollapse(visible = expanded) {
                Column {
                    MarkdownView(blocks)
                    MiuixTextButton(
                        text = stringResource(R.string.logs_collapse_short),
                        onClick = { expanded = false },
                        textStyle = MiuixTheme.textStyles.footnote1,
                        insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
                    )
                }
            }
            ExpandCollapse(visible = !expanded) {
                Column {
                    MiuixText(
                        preview,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MiuixTextButton(
                        text = stringResource(R.string.logs_expand_full),
                        onClick = { expanded = true },
                        textStyle = MiuixTheme.textStyles.footnote1,
                        insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
                    )
                }
            }
        }
    }
}
