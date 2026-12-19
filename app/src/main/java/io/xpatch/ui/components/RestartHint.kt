package io.xpatch.ui.components
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import io.xpatch.R
import io.xpatch.data.RestartCenter
import io.xpatch.data.UserDirectory
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
@Composable
internal fun RestartListRows(
    requests: List<RestartCenter.Request>,
    enabled: Boolean = true,
    onRestart: (RestartCenter.Request) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        requests.forEach { request ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (request.userId == UserDirectory.currentUserId()) {
                            request.label
                        } else {
                            request.label + " · " + UserDirectory.labelOf(request.userId)
                        },
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = request.reason,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MiuixButton(
                    onClick = { onRestart(request) },
                    enabled = enabled,
                    colors = ButtonDefaults.buttonColors(
                        color = MiuixTheme.colorScheme.primaryContainer,
                        contentColor = MiuixTheme.colorScheme.primary,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.home_banner_restart),
                    )
                }
            }
        }
    }
}
