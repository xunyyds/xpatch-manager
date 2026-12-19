package io.xpatch.ui.components
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.xpatch.R
import top.yukonga.miuix.kmp.basic.PullToRefresh
@Composable
internal fun PullRefreshBox(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    PullToRefresh(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        refreshTexts = PULL_REFRESH_TEXTS,
        content = content,
    )
}

private val PULL_REFRESH_TEXTS = listOf(
    stringResource(R.string.pull_refresh_pull),
    stringResource(R.string.pull_refresh_release),
    stringResource(R.string.pull_refresh_refreshing),
    stringResource(R.string.pull_refresh_complete),
)
