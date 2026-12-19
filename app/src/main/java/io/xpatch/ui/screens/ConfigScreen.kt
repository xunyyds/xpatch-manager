package io.xpatch.ui.screens

import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import io.xpatch.data.HookCore
import io.xpatch.data.PatchRecord
import io.xpatch.data.SettingsStore
import io.xpatch.data.SignatureStore
import io.xpatch.data.UserDirectory
import io.xpatch.data.XpUser
import io.xpatch.patch.PatchOptions
import io.xpatch.R
import io.xpatch.ui.components.AppIcon
import androidx.compose.ui.res.stringResource
import io.xpatch.ui.components.DialogAction
import io.xpatch.ui.components.SettingGroup
import io.xpatch.ui.components.SettingItem
import io.xpatch.ui.components.SettingSwitchItem
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.components.XpDiagnosticDialog
import io.xpatch.ui.components.XpPrimaryButton
import io.xpatch.ui.components.rememberSyncedTextFieldState
import io.xpatch.ui.components.userTargetText
import io.xpatch.ui.format.formatDateTime
import io.xpatch.ui.format.readableSize
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.ShapeTokens
import io.xpatch.ui.theme.Space
import io.xpatch.ui.util.rememberShowMessage
import java.io.File
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowListPopup

internal const val NO_SIGN_ID = "__no_sign__"

private val NO_SIGN_PROFILE = SignatureStore.Profile(id = NO_SIGN_ID, name = "不签名", kind = SignatureStore.Kind.BUILTIN)

private data class BypassMode(
	    val key: String,
	    val nameKey: Int,
	    val descKey: Int,
	    val sigMode: String,
	    val bypassLevel: Int,
	)

	private val BYPASS_MODES = listOf(
	    BypassMode("none", R.string.config_bypass_none_name, R.string.config_bypass_none_desc, SettingsStore.SIG_MODE_OFF, 3),
	    BypassMode("nosource", R.string.config_bypass_nosource_name, R.string.config_bypass_nosource_desc, SettingsStore.SIG_MODE_JAVA, 0),
	    BypassMode("basic", R.string.config_bypass_basic_name, R.string.config_bypass_basic_desc, SettingsStore.SIG_MODE_JAVA, 3),
	    BypassMode("strict", R.string.config_bypass_strict_name, R.string.config_bypass_strict_desc, SettingsStore.SIG_MODE_JAVA, 2),
	    BypassMode("plt", R.string.config_bypass_plt_name, R.string.config_bypass_plt_desc, SettingsStore.SIG_MODE_JAVA, 4),
	    BypassMode("file", R.string.config_bypass_file_name, R.string.config_bypass_file_desc, SettingsStore.SIG_MODE_JAVA_FILE, 2),
	    BypassMode("seccomp", R.string.config_bypass_seccomp_name, R.string.config_bypass_seccomp_desc, SettingsStore.SIG_MODE_JAVA, 1),
	    BypassMode("extreme", R.string.config_bypass_extreme_name, R.string.config_bypass_extreme_desc, SettingsStore.SIG_MODE_DEEP, 3),
	)

private fun bypassModeKey(sigMode: String, bypassLevel: Int): String? =
    BYPASS_MODES.firstOrNull { it.sigMode == sigMode && it.bypassLevel == bypassLevel }?.key

private fun hookCoreDesc(context: android.content.Context, core: HookCore): String = when (core) {
    HookCore.XPLANT -> context.getString(R.string.config_hook_xplant)
    HookCore.NOINLINE -> context.getString(R.string.config_hook_noinline)
    HookCore.PINE -> context.getString(R.string.config_hook_pine)
}

@Composable
internal fun ConfigScreen(
    target: PatchTarget,
    defaults: io.xpatch.data.ManagerSettings,
    signatures: List<SignatureStore.Profile>,
    defaultSignatureId: String,
    busy: Boolean,
    onStart: (PatchOptions) -> Unit,
    onPickSignature: (SignatureStore.Profile) -> Unit,
    onForceOverwriteChange: (Boolean) -> Unit,
    onSignatureModeChange: (sigMode: String, bypassLevel: Int) -> Unit,
    onObfuscateChange: (obfuscate: Boolean, keepCrash: Boolean) -> Unit,
    forceOverwriteReady: Boolean,
    forceOverwriteBlockReason: String,
    findReusable: (PatchOptions) -> PatchRecord?,
    onReuse: (PatchRecord) -> Unit,
    onlineCapsule: OnlineCapsuleState? = null,
    onlineCapsulePercent: Int? = null,
    onOnlineCapsuleClick: () -> Unit = {},
    users: List<XpUser> = emptyList(),
) {
    var hookCore by remember { mutableStateOf(defaults.hookCore) }
    var bypass by remember { mutableStateOf(defaults.signatureBypassLevel) }
    var injectSignature by remember { mutableStateOf(defaults.injectSignature) }
    var fileProvider by remember { mutableStateOf(defaults.fileProvider) }
    var forceOverwrite by remember { mutableStateOf(defaults.forceOverwrite) }
    var sigMode by remember { mutableStateOf(defaults.sigMode) }
    var injectObfuscate by remember { mutableStateOf(defaults.injectObfuscate) }
    var injectKeepCrashPermission by remember { mutableStateOf(defaults.injectKeepCrashPermission) }
    var forceOverwriteError by remember { mutableStateOf<String?>(null) }
    var hookMenuOpen by remember { mutableStateOf(false) }
    var bypassMenuOpen by remember { mutableStateOf(false) }
    var userMenuOpen by remember { mutableStateOf(false) }
    var moreExpanded by remember { mutableStateOf(false) }
    var targetUsers by remember(defaults.installUsers) {
        mutableStateOf(
            defaults.installUsers.ifEmpty { setOf(UserDirectory.currentUserId()) }
                .filter { id -> users.isEmpty() || users.any { it.id == id } }
                .toSet()
                .ifEmpty { setOf(UserDirectory.currentUserId()) },
        )
    }
    val bypassKey = bypassModeKey(sigMode, bypass)
    val bypassMode = BYPASS_MODES.firstOrNull { it.key == bypassKey }
    val bypassTitle = bypassMode?.let { stringResource(it.nameKey) } ?: stringResource(R.string.config_bypass_custom)
    val installedName = when (target) {
        is PatchTarget.Installed -> target.app.versionName
        is PatchTarget.FromFile -> target.versionName
    }.orEmpty()
    val installedCode = when (target) {
        is PatchTarget.Installed -> target.app.versionCode
        is PatchTarget.FromFile -> target.versionCode
    } ?: 0
    var versionName by remember { mutableStateOf("") }
    var versionCode by remember { mutableStateOf("") }

    val name = when (target) {
        is PatchTarget.Installed -> target.app.label
        is PatchTarget.FromFile -> target.label
    }
    val packageName = when (target) {
        is PatchTarget.Installed -> target.app.packageName
        is PatchTarget.FromFile -> target.packageName ?: target.file.name
    }
    val icon = when (target) {
        is PatchTarget.Installed -> target.app.icon
        is PatchTarget.FromFile -> target.icon
    }
    val sourceSize = when (target) {
        is PatchTarget.Installed -> runCatching { File(target.app.apkPath).length() }.getOrDefault(0L)
        is PatchTarget.FromFile -> runCatching { target.file.length() }.getOrDefault(0L)
    }
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val showMessage = rememberShowMessage()
    val estimatedSize = remember(context, sourceSize) { estimateApkSize(context, sourceSize) }
    val selectedProfile = when {
        injectSignature || forceOverwrite -> signatures.firstOrNull { it.id == defaultSignatureId }
            ?: signatures.firstOrNull()
        else -> null
    }
    val options = PatchOptions(
        hookCore = hookCore,
        bypassLevel = bypass,
        injectSignature = selectedProfile != null,
        fileProvider = fileProvider,
        signatureProfile = selectedProfile,
        forceOverwrite = forceOverwrite,
        versionName = versionName.trim().ifBlank { null },
        versionCode = versionCode.trim().toIntOrNull(),
        sigMode = sigMode,
        obfuscate = injectObfuscate,
        obfuscateKeepCrashPermission = injectKeepCrashPermission,
        installUsers = targetUsers,
    )
    val reusable = findReusable(options)
    var reuseConfirm by remember { mutableStateOf<PatchRecord?>(null) }

    Column(Modifier.fillMaxSize()) {
        if (onlineCapsule != null && onlineCapsule != OnlineCapsuleState.HIDDEN) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PagePad.gutter, vertical = Space.xs),
                contentAlignment = Alignment.Center,
            ) {
                OnlineStatusCapsule(
                    percent = onlineCapsulePercent,
                    state = onlineCapsule,
                    onClick = onOnlineCapsuleClick,
                )
            }
        }
        AppHeaderCard(icon, name, packageName) {
            scope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("XPatch", packageName)))
            }
            showMessage(stringResource(R.string.config_copied_package, packageName))
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = Space.m),
        ) {
            if (reusable != null) {
                item(key = "reusable") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PagePad.gutter)
                            .padding(bottom = Space.m)
                            .clip(ShapeTokens.card)
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                            .clickable {
                                scope.launch {
                                    clipboard.setClipEntry(
                                        ClipEntry(ClipData.newPlainText("XPatch", reusable.apkPath)),
                                    )
                                }
                                showMessage(stringResource(R.string.config_copied_artifact_path))
                            }
                            .padding(horizontal = PagePad.content, vertical = Space.m),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.config_reusable_artifact, formatDateTime(reusable.time), readableSize(reusable.apkSize)),
                                style = MiuixTheme.textStyles.body2,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(Space.xxs))
                            Text(
                                reusable.optionSummary,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(Space.xxs))
                            Text(
                                reusable.apkPath,
                                style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Spacer(Modifier.width(Space.s))
                        XpCompactButton(
                            text = stringResource(R.string.config_reuse),
                            onClick = { onReuse(reusable) },
                        )
                    }
                }
            }
            item {
                SettingGroup {
                    if (users.size > 1) {
                        Box {
                            SettingItem(
                                title = stringResource(R.string.config_install_to),
                                value = userTargetText(targetUsers),
                                arrow = true,
                                onClick = { userMenuOpen = true },
                            )
                            WindowListPopup(
                                show = userMenuOpen,
                                onDismissRequest = { userMenuOpen = false },
                            ) {
                                ListPopupColumn {
                                    users.forEachIndexed { index, user ->
                                        val selected = user.id in targetUsers
                                        DropdownImpl(
                                            item = DropdownItem(text = user.label, summary = user.subtitle),
                                            optionSize = users.size,
                                            isSelected = selected,
                                            index = index,
                                            onSelectedIndexChange = {
                                                targetUsers = if (selected && targetUsers.size > 1) {
                                                    targetUsers - user.id
                                                } else {
                                                    targetUsers + user.id
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Box {
                        SettingItem(
                            title = stringResource(R.string.config_hook_core_title),
                            value = hookCore.label,
                            arrow = true,
                            onClick = { hookMenuOpen = true },
                        )
                        WindowListPopup(
                            show = hookMenuOpen,
                            onDismissRequest = { hookMenuOpen = false },
                        ) {
                            ListPopupColumn {
                                HookCore.entries.forEachIndexed { index, entry ->
                                    DropdownImpl(
                                        item = DropdownItem(text = entry.label, summary = hookCoreDesc(context, entry)),
                                        optionSize = HookCore.entries.size,
                                        isSelected = entry == hookCore,
                                        index = index,
                                        onSelectedIndexChange = {
                                            hookCore = entry
                                            hookMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Box {
                        SettingItem(
                            title = stringResource(R.string.config_sign_bypass_title),
                            value = bypassTitle,
                            arrow = true,
                            onClick = { bypassMenuOpen = true },
                        )
                        WindowListPopup(
                            show = bypassMenuOpen,
                            onDismissRequest = { bypassMenuOpen = false },
                        ) {
                            ListPopupColumn {
                                BYPASS_MODES.forEachIndexed { index, mode ->
                                    DropdownImpl(
                                    item = DropdownItem(text = stringResource(mode.nameKey), summary = stringResource(mode.descKey)),
                                    optionSize = BYPASS_MODES.size,
                                        isSelected = mode.key == bypassKey,
                                        index = index,
                                        onSelectedIndexChange = {
                                            sigMode = mode.sigMode
                                            bypass = mode.bypassLevel
                                            onSignatureModeChange(mode.sigMode, mode.bypassLevel)
                                            bypassMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                    SignatureRow(
                        signatures = signatures,
                        selectedId = if (selectedProfile != null) defaultSignatureId else NO_SIGN_ID,
                        allowNoSign = !forceOverwrite,
                        onSelect = { profile ->
                            if (profile.id == NO_SIGN_ID) {
                                injectSignature = false
                            } else {
                                injectSignature = true
                                onPickSignature(profile)
                            }
                        },
                    )
                }
            }
            item { MoreHeader(moreExpanded) { moreExpanded = !moreExpanded } }
            item {
                AnimatedVisibility(visible = moreExpanded) {
                    Column {
                        SettingGroup(stringResource(R.string.config_version_info)) {
                            VersionRow(
                                title = stringResource(R.string.config_version_name),
                                placeholder = if (installedName.isBlank()) stringResource(R.string.config_keep_original) else installedName,
                                value = versionName,
                                onValueChange = { versionName = it },
                            )
                            VersionRow(
                                title = stringResource(R.string.config_version_code),
                                placeholder = if (installedCode > 0) installedCode.toString() else stringResource(R.string.config_keep_original),
                                value = versionCode,
                                onValueChange = { versionCode = it.filter { ch -> ch.isDigit() } },
                                digitsOnly = true,
                            )
                        }
                        SettingGroup(stringResource(R.string.config_packaging_options)) {
                            SettingSwitchItem(
                                title = stringResource(R.string.config_file_provider),
                                subtitle = stringResource(R.string.config_file_provider_sub),
                                checked = fileProvider,
                                onCheckedChange = { fileProvider = it },
                            )
                            SettingSwitchItem(
                                title = stringResource(R.string.config_path_obfuscation),
                                subtitle = stringResource(R.string.config_path_obfuscation_sub),
                                checked = injectObfuscate,
                                onCheckedChange = { on ->
                                    injectObfuscate = on
                                    onObfuscateChange(on, injectKeepCrashPermission)
                                },
                            )
                            if (injectObfuscate) {
                                SettingSwitchItem(
                                    title = stringResource(R.string.config_keep_crash_permission),
                                    subtitle = stringResource(R.string.config_keep_crash_permission_sub),
                                    checked = injectKeepCrashPermission,
                                    onCheckedChange = { on ->
                                        injectKeepCrashPermission = on
                                        onObfuscateChange(injectObfuscate, on)
                                    },
                                )
                            }
                            SettingSwitchItem(
                                title = stringResource(R.string.config_force_overlay_install),
                                subtitle = stringResource(R.string.config_force_overlay_install_sub),
                                checked = forceOverwrite,
                                onCheckedChange = { on ->
                                    if (on && !forceOverwriteReady) {
                                        forceOverwriteError = forceOverwriteBlockReason.ifBlank {
                                            context.getString(R.string.config_force_overlay_not_supported)
                                        }
                                    } else {
                                        forceOverwrite = on
                                        onForceOverwriteChange(on)
                                    }
                                },
                            )
                            if (forceOverwrite && !forceOverwriteReady) {
                                NoteText(forceOverwriteBlockReason, inset = PagePad.content)
                            }
                        }
                    }
                }
            }
        }
        if (estimatedSize > 0L) {
            NoteText(stringResource(R.string.config_estimated_size, readableSize(estimatedSize)))
        }
        StartButton(busy) {
            if (reusable != null) {
                reuseConfirm = reusable
            } else {
                onStart(options)
            }
        }
    }

    forceOverwriteError?.let { reason ->
        XpDiagnosticDialog(
            title = stringResource(R.string.config_cannot_force_overlay),
            summary = reason,
            code = "ENV-SHIZUKU",
            technicalDetail = "ForceOverwrite requires active Shizuku binder permission.\nBlockReason: $reason",
            onDismiss = { forceOverwriteError = null },
        )
    }

    reuseConfirm?.let { record ->
        XPatchDialog(
            onDismiss = { reuseConfirm = null },
            title = stringResource(R.string.config_existing_artifact),
            actions = listOf(
                DialogAction(stringResource(R.string.config_cancel)) { reuseConfirm = null },
                DialogAction(stringResource(R.string.config_repackage)) {
                    reuseConfirm = null
                    onStart(options)
                },
                DialogAction(stringResource(R.string.config_reuse_artifact)) {
                    reuseConfirm = null
                    onReuse(record)
                },
            ),
        ) {
            Column {
                Text(
                    formatDateTime(record.time) + " · " + readableSize(record.apkSize),
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(Space.xs))
                Text(
                    record.optionSummary,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(Space.xs))
                Text(
                    record.apkPath,
                    style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun AppHeaderCard(
    icon: android.graphics.drawable.Drawable?,
    name: String,
    packageName: String,
    onCopyPkg: () -> Unit,
) {
    MiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.gutter, vertical = Space.m),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onCopyPkg)
                .padding(horizontal = PagePad.content, vertical = Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(icon, size = RowMetrics.iconLargeInt)
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                MiuixText(
                    name,
                    style = MiuixTheme.textStyles.title3,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(Space.xxs))
                MiuixText(
                    packageName,
                    style = MiuixTheme.textStyles.footnote1.copy(fontFamily = FontFamily.Monospace),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun SignatureRow(
    signatures: List<SignatureStore.Profile>,
    selectedId: String,
    allowNoSign: Boolean = true,
    onSelect: (SignatureStore.Profile) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedIsNone = selectedId == NO_SIGN_ID
    val current = signatures.firstOrNull { it.id == selectedId }
    val offset = if (allowNoSign) 1 else 0
    val displayValue = when {
        selectedIsNone || current == null -> stringResource(R.string.config_nosign_profile_name)
        else -> current.name
    }
    val subtitle = when {
        selectedIsNone || current == null -> stringResource(R.string.config_keep_original_package_signature)
        current.kind == SignatureStore.Kind.BUILTIN -> stringResource(R.string.config_builtin_cert)
        else -> stringResource(R.string.config_custom_cert)
    }
    Box {
        SettingItem(
            title = stringResource(R.string.config_cert_title),
            subtitle = subtitle,
            value = displayValue,
            arrow = true,
            onClick = { expanded = true },
        )
        val options = remember(signatures, allowNoSign) {
            (if (allowNoSign) listOf(stringResource(R.string.config_nosign_profile_name)) else emptyList<String>()) + signatures.map { it.name }
        }
        WindowListPopup(
            show = expanded,
            onDismissRequest = { expanded = false },
        ) {
            ListPopupColumn {
                options.forEachIndexed { index, label ->
                    val summary = when {
                        index < offset -> stringResource(R.string.config_keep_original_signature)
                        signatures.getOrNull(index - offset)?.kind == SignatureStore.Kind.BUILTIN -> stringResource(R.string.config_builtin_cert)
                        else -> stringResource(R.string.config_custom_cert)
                    }
                    DropdownImpl(
                        item = DropdownItem(text = label, summary = summary),
                        optionSize = options.size,
                        isSelected = if (index < offset) {
                            selectedIsNone
                        } else {
                            signatures.getOrNull(index - offset)?.id == selectedId
                        },
                        index = index,
                        onSelectedIndexChange = {
                            expanded = false
                            if (index < offset) {
                                onSelect(NO_SIGN_PROFILE)
                            } else {
                                signatures.getOrNull(index - offset)?.let(onSelect)
                            }
                        },
                    )
                }
            }
        }
    }
}

private val digitsOnlyInputTransformation = object : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val current = asCharSequence()
        val filtered = current.filter { ch -> ch.isDigit() }
        if (filtered.length != current.length) replace(0, length, filtered)
    }
}

@Composable
private fun VersionRow(
    title: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    digitsOnly: Boolean = false,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.content, vertical = Space.m),
    ) {
        MiuixText(
            title,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(Space.s))
        MiuixTextField(
            state = rememberSyncedTextFieldState(value, onValueChange),
            modifier = Modifier.fillMaxWidth(),
            label = placeholder,
            useLabelAsPlaceholder = true,
            lineLimits = TextFieldLineLimits.SingleLine,
            inputTransformation = if (digitsOnly) digitsOnlyInputTransformation else InputTransformation,
        )
    }
}

@Composable
private fun MoreHeader(expanded: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = PagePad.content + PagePad.gutter, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.config_more_options),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (expanded) stringResource(R.string.config_collapse) else stringResource(R.string.config_expand),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.width(Space.xs))
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.size(IconSize.small),
        )
    }
}

@Composable
private fun NoteText(text: String, inset: Dp = PagePad.content + PagePad.gutter) {
    MiuixText(
        text,
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier.padding(start = inset, end = inset, top = Space.xxs, bottom = Space.s),
    )
}

@Composable
private fun StartButton(busy: Boolean, onClick: () -> Unit) {
    XpPrimaryButton(
        text = stringResource(R.string.config_package),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = PagePad.gutter, end = PagePad.gutter, top = Space.s, bottom = Space.m),
        busy = busy,
    )
}

private fun estimateApkSize(
    context: android.content.Context,
    sourceSize: Long,
): Long {
    if (sourceSize <= 0L) return 0L
    return sourceSize + injectedAssetBytes(context)
}

private fun injectedAssetBytes(context: android.content.Context): Long {
    val names = listOf(
        "xp/runtime.dex",
        "xp/hook_core.dex",
        "xp/hook_core.so",
        "xp/hook_core_x86_64.so",
        "xp/stub.dex",
        "xp/xp89.dex",
        "xp/xp100.dex",
        "xp/xp101.dex",
        "xp/xp102.dex",
        "xp/file_provider.dex",
    )
    return names.sumOf { name ->
        runCatching { context.assets.open(name).use { it.available().toLong() } }.getOrDefault(0L)
    }
}
