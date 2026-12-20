package io.xpatch.ui.screens

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.xpatch.BuildConfig
import io.xpatch.data.BackupArchive
import io.xpatch.data.LiquidGlassLevel
import io.xpatch.data.ManagerServices
import io.xpatch.data.ManagerSettings
import io.xpatch.data.PermissionCenter
import io.xpatch.data.SettingsStore
import io.xpatch.data.ShellStatus
import io.xpatch.data.SoftwareSource
import io.xpatch.data.ThemeColor
import io.xpatch.data.UserDirectory
import io.xpatch.data.XpUser
import io.xpatch.patch.InstallHelper
import io.xpatch.patch.PatchLog
import io.xpatch.ui.components.ColorHex
import io.xpatch.ui.components.DialogAction
import io.xpatch.ui.components.SettingGroup
import io.xpatch.ui.components.SettingItem
import io.xpatch.ui.components.SettingSelectRow
import io.xpatch.ui.components.SettingSwitchItem
import io.xpatch.ui.components.ThemeColorCarousel
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.components.XpTag
import io.xpatch.ui.components.userTargetText
import io.xpatch.ui.format.readableSize
import io.xpatch.ui.format.tabularNumbers
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.StrokeWidth
import io.xpatch.ui.theme.seedOf
import io.xpatch.ui.theme.xpShape
import io.xpatch.ui.util.rememberListBottomPadding
import io.xpatch.ui.util.rememberPageScrollState
import io.xpatch.ui.util.rememberShowMessage
import androidx.compose.ui.res.stringResource
import io.xpatch.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox as MiuixCheckbox
import top.yukonga.miuix.kmp.basic.ColorPicker
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowListPopup

@Composable
internal fun SettingsScreen(
    settings: ManagerSettings,
    defaultSignatureName: String,
    exportLabel: String,
    exportLost: Boolean,
    shellStatus: ShellStatus,
    onRequestShell: () -> Unit,
    onRecheckShell: () -> Unit,
    onOpenSignatures: () -> Unit,
    onThemeChange: (Int) -> Unit,
    onCustomSeedChange: (Long) -> Unit,
    onThemeColorChange: (ThemeColor) -> Unit,
    onMonetChange: (Boolean) -> Unit,
    onPaletteStyleChange: (Int) -> Unit,
    onOledDarkChange: (Boolean) -> Unit,
    onShowSystemChange: (Boolean) -> Unit,
    onBottomBarChange: (Int) -> Unit,
    onLiquidGlassLevelChange: (LiquidGlassLevel) -> Unit,
    onLogLevelChange: (Int) -> Unit,
    onSoftwareSourceChange: (SoftwareSource) -> Unit,
    onPickExportDir: () -> Unit,
    onClearExportDir: () -> Unit,
    onBackup: (Set<BackupArchive.Scope>) -> Unit,
    onRestoreBackup: () -> Unit,
    onHistoryLimitChange: (Int) -> Unit,
    onDeleteArtifactChange: (Boolean) -> Unit,
    onSkipDeletePromptChange: (Boolean) -> Unit,
    onFilePickerModeChange: (String) -> Unit,
    onInstallerChange: (String) -> Unit = {},
    installerLabel: String = "系统默认",
    onOpenDisclaimer: () -> Unit,
    onOpenAbout: () -> Unit,
    appearancePage: Boolean = false,
    onOpenAppearance: () -> Unit = {},
    users: List<XpUser> = emptyList(),
    onInstallUsersChange: (Set<Int>) -> Unit = {},
    onOpenUsers: () -> Unit = {},
    onLanguageChange: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var showLimitDialog by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showThemeColorDialog by remember { mutableStateOf(false) }
    var installerMenuOpen by remember { mutableStateOf(false) }
    var installUserMenuOpen by remember { mutableStateOf(false) }
    val multiUser = users.size > 1
    val effectiveMonet = settings.monet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val defaultInstallUsers = settings.installUsers.ifEmpty { setOf(UserDirectory.currentUserId()) }
    val installers = remember(context) { InstallHelper.listInstallers(context) }
    val languageSelectedIndex = when (settings.languageCode) {
        "en" -> 1
        "el" -> 2
        else -> 0
    }

    if (showThemeColorDialog) {
        ThemeColorDialog(
            current = settings.themeColor,
            customSeed = settings.customSeed,
            onDismiss = { showThemeColorDialog = false },
            onSelect = { color ->
                showThemeColorDialog = false
                onThemeColorChange(color)
                onCustomSeedChange(0L)
            },
            onCustom = { seed ->
                showThemeColorDialog = false
                onCustomSeedChange(seed)
            },
        )
    }
    if (showPermissionDialog) {
        PermissionCenterDialog(onDismiss = { showPermissionDialog = false })
    }
    if (showLimitDialog) {
        HistoryLimitDialog(
            current = settings.patchHistoryLimit,
            onDismiss = { showLimitDialog = false },
            onConfirm = { limit ->
                showLimitDialog = false
                onHistoryLimitChange(limit)
            },
        )
    }
    if (showBackupDialog) {
        BackupScopeDialog(
            onDismiss = { showBackupDialog = false },
            onConfirm = { scopes ->
                showBackupDialog = false
                onBackup(scopes)
            },
        )
    }

    LazyColumn(
        state = rememberPageScrollState(),
        contentPadding = PaddingValues(
            top = Space.s,
            bottom = rememberListBottomPadding(true),
        ),
    ) {
        item {
            SettingSelectRow(
                title = stringResource(R.string.settings_language),
                options = listOf(
                    stringResource(R.string.language_chinese),
                    stringResource(R.string.language_english),
                    stringResource(R.string.language_greek),
                ),
                selectedIndex = languageSelectedIndex,
                onSelect = { index ->
                    val code = when (index) {
                        1 -> "en"
                        2 -> "el"
                        else -> "zh"
                    }
                    onLanguageChange(code)
                },
            )
        }
        if (appearancePage) {
            item {
                SettingGroup("主题与配色") {
                    SettingSelectRow(
                        title = "主题",
                        options = listOf("跟随系统", "浅色", "深色"),
                        selectedIndex = settings.themeMode,
                        onSelect = onThemeChange,
                    )
                    SettingSelectRow(
                        title = "配色来源",
                        options = listOf("跟随壁纸", "主题色"),
                        selectedIndex = if (effectiveMonet) 0 else 1,
                        onSelect = { index -> onMonetChange(index == 0) },
                    )
                    if (!effectiveMonet) {
                        ThemeColorRow(
                            color = if (settings.customSeed != 0L) {
                                Color(settings.customSeed)
                            } else {
                                seedOf(settings.themeColor)
                            },
                            onClick = { showThemeColorDialog = true },
                        )
                    }
                    SettingSelectRow(
                        title = "配色风格",
                        subtitle = if (effectiveMonet) "切换主题色后生效" else null,
                        options = SettingsStore.PALETTE_OPTIONS.map { it.second },
                        selectedIndex = SettingsStore.PALETTE_OPTIONS
                            .indexOfFirst { it.first == settings.paletteStyle }
                            .coerceAtLeast(0),
                        enabled = !effectiveMonet,
                        onSelect = { index ->
                            onPaletteStyleChange(SettingsStore.PALETTE_OPTIONS[index].first)
                        },
                    )
                }
            }
            item {
                SettingGroup("界面") {
                    SettingSwitchItem(
                        title = "OLED 优化",
                        subtitle = "深色模式纯黑背景",
                        checked = settings.oledDark,
                        onCheckedChange = onOledDarkChange,
                    )
                    SettingSelectRow(
                        title = "底栏样式",
                        options = listOf("标准", "液态"),
                        selectedIndex = settings.bottomBarStyle,
                        onSelect = onBottomBarChange,
                    )
                    if (settings.bottomBarStyle == SettingsStore.BOTTOM_BAR_LIQUID) {
                        SettingSelectRow(
                            title = "液态通透度",
                            options = LiquidGlassLevel.entries.map { it.label },
                            selectedIndex = settings.liquidGlassLevel.index,
                            onSelect = { index ->
                                onLiquidGlassLevelChange(LiquidGlassLevel.entries[index])
                            },
                        )
                    }
                }
            }
        } else {
            item {
                SettingGroup("外观与显示") {
                    SettingItem(
                        title = "主题设置",
                        subtitle = "主题、配色与底栏",
                        arrow = true,
                        onClick = onOpenAppearance,
                    )
                    SettingSwitchItem(
                        title = "作用域显示系统应用",
                        checked = settings.showSystemApps,
                        onCheckedChange = onShowSystemChange,
                    )
                }
            }
            item {
                SettingGroup("权限与签名") {
                    ShellSettingsRows(
                        status = shellStatus,
                        onRequest = onRequestShell,
                        onRecheck = onRecheckShell,
                    )
                    SettingItem(
                        title = "权限管理",
                        arrow = true,
                        onClick = { showPermissionDialog = true },
                    )
                    SettingItem(
                        title = "签名管理",
                        value = defaultSignatureName,
                        arrow = true,
                        onClick = onOpenSignatures,
                    )
                    if (multiUser) {
                        SettingItem(
                            title = "用户",
                            subtitle = users.joinToString("、") { it.label },
                            arrow = true,
                            onClick = onOpenUsers,
                        )
                    }
                }
            }
            item {
                SettingGroup("打包与安装") {
                    SettingSelectRow(
                        title = "打包日志",
                        options = PatchLog.LEVEL_OPTIONS.map { it.second },
                        selectedIndex = settings.patchLogLevel,
                        onSelect = onLogLevelChange,
                    )
                    Box {
                        SettingItem(
                            title = "安装器",
                            value = installerLabel,
                            arrow = true,
                            onClick = { installerMenuOpen = true },
                        )
                        WindowListPopup(
                            show = installerMenuOpen,
                            onDismissRequest = { installerMenuOpen = false },
                        ) {
                            ListPopupColumn {
                                val items = listOf(
                                    DropdownItem(text = "系统默认", summary = "系统打开方式选择器"),
                                ) + installers.map { option ->
                                    DropdownItem(
                                        text = option.label,
                                        summary = if (option.isSystemInstaller) {
                                            option.packageName + "（系统安装器）"
                                        } else {
                                            option.packageName
                                        },
                                    )
                                }
                                items.forEachIndexed { index, item ->
                                    val pkg = if (index == 0) "" else installers[index - 1].packageName
                                    DropdownImpl(
                                        item = item,
                                        optionSize = items.size,
                                        isSelected = settings.installerPackage == pkg,
                                        index = index,
                                        onSelectedIndexChange = {
                                            installerMenuOpen = false
                                            onInstallerChange(pkg)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (multiUser) {
                        Box {
                            SettingItem(
                                title = "默认安装到",
                                value = userTargetText(defaultInstallUsers),
                                arrow = true,
                                onClick = { installUserMenuOpen = true },
                            )
                            WindowListPopup(
                                show = installUserMenuOpen,
                                onDismissRequest = { installUserMenuOpen = false },
                            ) {
                                ListPopupColumn {
                                    users.forEachIndexed { index, user ->
                                        val checked = user.id in defaultInstallUsers
                                        DropdownImpl(
                                            item = DropdownItem(text = user.label, summary = user.subtitle),
                                            optionSize = users.size,
                                            isSelected = checked,
                                            index = index,
                                            onSelectedIndexChange = {
                                                val next = if (checked && defaultInstallUsers.size > 1) {
                                                    defaultInstallUsers - user.id
                                                } else {
                                                    defaultInstallUsers + user.id
                                                }
                                                onInstallUsersChange(next)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    SettingSelectRow(
                        title = "软件源",
                        options = SoftwareSource.entries.map { it.label },
                        selectedIndex = SoftwareSource.entries.indexOf(settings.softwareSource),
                        onSelect = { index -> onSoftwareSourceChange(SoftwareSource.entries[index]) },
                    )
                    SettingSelectRow(
                        title = "文件选择器",
                        options = listOf("系统文件管理器", "内置文件管理器"),
                        selectedIndex = if (settings.filePickerMode == SettingsStore.PICKER_MODE_BUILTIN) 1 else 0,
                        onSelect = { index ->
                            onFilePickerModeChange(
                                if (index == 1) SettingsStore.PICKER_MODE_BUILTIN
                                else SettingsStore.PICKER_MODE_SYSTEM,
                            )
                        },
                    )
                }
            }
            item {
                SettingGroup("历史与备份") {
                    SettingItem(
                        title = "打包记录上限",
                        value = settings.patchHistoryLimit.toString() + " 条",
                        arrow = true,
                        onClick = { showLimitDialog = true },
                    )
                    SettingSwitchItem(
                        title = "删除记录时同时删除产物",
                        checked = settings.deleteArtifactOnRemove,
                        onCheckedChange = onDeleteArtifactChange,
                    )
                    SettingSwitchItem(
                        title = "删除时不再询问",
                        checked = settings.skipArtifactDeletePrompt,
                        onCheckedChange = onSkipDeletePromptChange,
                    )
                }
            }
            item {
                SettingGroup {
                    SettingItem(
                        title = "备份数据",
                        arrow = true,
                        onClick = { showBackupDialog = true },
                    )
                    SettingItem(
                        title = "从备份恢复",
                        arrow = true,
                        onClick = onRestoreBackup,
                    )
                    SettingItem(
                        title = "导出目录",
                        subtitle = if (exportLost) "权限失效，点击重选" else null,
                        value = if (exportLabel.isBlank()) "未设置" else exportLabel,
                        arrow = true,
                        onClick = onPickExportDir,
                        onLongClick = if (exportLabel.isNotBlank()) onClearExportDir else null,
                    )
                }
            }
            item {
                SettingGroup("其他") {
                    SettingItem(
                        title = "免责声明",
                        arrow = true,
                        onClick = onOpenDisclaimer,
                    )
                    SettingItem(
                        title = "关于",
                        subtitle = "v" + BuildConfig.VERSION_NAME,
                        arrow = true,
                        onClick = onOpenAbout,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeColorRow(color: Color, onClick: () -> Unit) {
    BasicComponent(
        title = "主题色",
        summary = null,
        enabled = true,
        insideMargin = PaddingValues(horizontal = PagePad.content, vertical = Space.m),
        endActions = {
            Text(
                ColorHex.format(color.toArgb().toLong() and 0xFFFFFFFFL),
                style = MiuixTheme.textStyles.body2.tabularNumbers(),
                color = color,
            )
            Spacer(Modifier.width(Space.s))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                modifier = Modifier.size(IconSize.medium),
            )
        },
        interactionSource = remember { MutableInteractionSource() },
        modifier = Modifier.clickable { onClick() },
    )
}

@Composable
private fun ThemeColorDialog(
    current: ThemeColor,
    customSeed: Long,
    onDismiss: () -> Unit,
    onSelect: (ThemeColor) -> Unit,
    onCustom: (Long) -> Unit,
) {
    val initialColor = remember {
        if (customSeed != 0L) Color(customSeed) else seedOf(current)
    }
    var pickerColor by remember { mutableStateOf(initialColor) }
    var customExpanded by remember { mutableStateOf(customSeed != 0L) }
    var draftColor by remember { mutableStateOf(current) }
    var draftCustomSeed by remember { mutableStateOf(customSeed) }
    var hexInvalid by remember { mutableStateOf(false) }
    val hexState = rememberTextFieldState(
        ColorHex.format(initialColor.toArgb().toLong() and 0xFFFFFFFFL),
    )
    val hexInteraction = remember { MutableInteractionSource() }
    val savedCustomActive = customSeed != 0L

    fun syncHex(color: Color) {
        val text = ColorHex.format(color.toArgb().toLong() and 0xFFFFFFFFL)
        if (hexState.text.toString() != text) hexState.setTextAndPlaceCursorAtEnd(text)
        hexInvalid = false
    }

    LaunchedEffect(hexState) {
        snapshotFlow { hexState.text.toString() }.collect { raw ->
            val parsed = ColorHex.parse(raw)
            if (parsed == null) {
                hexInvalid = true
            } else {
                hexInvalid = false
                val currentArgb = pickerColor.toArgb().toLong() and 0xFFFFFFFFL
                if (parsed != currentArgb) {
                    pickerColor = Color(parsed)
                    draftCustomSeed = parsed
                }
            }
        }
    }

    LaunchedEffect(hexInteraction) {
        hexInteraction.interactions.collect { interaction ->
            if (interaction is FocusInteraction.Unfocus) {
                val parsed = ColorHex.parse(hexState.text.toString())
                if (parsed != null) {
                    val canonical = ColorHex.format(parsed)
                    if (hexState.text.toString() != canonical) {
                        hexState.setTextAndPlaceCursorAtEnd(canonical)
                    }
                    hexInvalid = false
                }
            }
        }
    }

    XPatchDialog(
        onDismiss = onDismiss,
        title = "主题色",
        actions = listOf(
            DialogAction("取消", onClick = onDismiss),
            DialogAction("确定") {
                if (draftCustomSeed != 0L) onCustom(draftCustomSeed) else onSelect(draftColor)
            },
        ),
    ) {
        ThemeColorCarousel(
            initialIndex = ThemeColor.entries.indexOf(current),
            selectedIndex = if (draftCustomSeed == 0L) ThemeColor.entries.indexOf(draftColor) else null,
            onFocusSelected = { index ->
                val color = ThemeColor.entries[index]
                val seed = seedOf(color)
                draftColor = color
                draftCustomSeed = 0L
                pickerColor = seed
                syncHex(seed)
            },
        )
        Spacer(Modifier.height(Space.l))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.heightIn(min = RowMetrics.compact),
        ) {
            Text(
                "自定义颜色",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurface,
            )
            if (savedCustomActive) {
                Spacer(Modifier.width(Space.s))
                XpTag(
                    text = "当前",
                    color = MiuixTheme.colorScheme.primary,
                    container = MiuixTheme.colorScheme.primaryContainer,
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(IconSize.badge)
                    .clip(CircleShape)
                    .background(pickerColor)
                    .then(
                        if (draftCustomSeed != 0L) {
                            Modifier.border(StrokeWidth.stroke, MiuixTheme.colorScheme.primary, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
            )
            Spacer(Modifier.width(Space.s))
            MiuixTextField(
                state = hexState,
                modifier = Modifier.width(88.dp),
                insideMargin = DpSize(4.dp, 4.dp),
                colors = TextFieldDefaults.textFieldColors(
                    backgroundColor = Color.Transparent,
                    labelColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                ),
                label = "#AARRGGBB",
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                interactionSource = hexInteraction,
            )
            Spacer(Modifier.width(Space.s))
            TextButton(
                text = if (customExpanded) "收起" else "展开",
                onClick = { customExpanded = !customExpanded },
                colors = ButtonDefaults.textButtonColors(
                    color = Color.Transparent,
                    textColor = MiuixTheme.colorScheme.primary,
                ),
                textStyle = MiuixTheme.textStyles.footnote1,
            )
        }
        if (hexInvalid) {
            Spacer(Modifier.height(Space.xxs))
            Text(
                "颜色格式无效，请输入 6 或 8 位十六进制，如 #FF4CAF50",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.error,
            )
        }
        if (customExpanded) {
            Spacer(Modifier.height(Space.m))
            ColorPicker(
                color = pickerColor,
                showPreview = false,
                onColorChanged = { color ->
                    pickerColor = color
                    draftCustomSeed = color.toArgb().toLong() and 0xFFFFFFFFL
                    syncHex(color)
                },
            )
        }
    }
}

@Composable
private fun HistoryLimitDialog(
    current: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val textState = rememberTextFieldState(current.toString())
    val text = textState.text.toString()
    val parsed = text.trim().toIntOrNull()
    val valid = parsed != null && parsed in 1..500
    XPatchDialog(
        onDismiss = onDismiss,
        title = "记录上限",
        actions = listOf(
            DialogAction("取消", onClick = onDismiss),
            DialogAction("确定", enabled = valid) { parsed?.let(onConfirm) },
        ),
    ) {
        MiuixTextField(
            state = textState,
            modifier = Modifier.fillMaxWidth(),
            label = "1 - 500",
            useLabelAsPlaceholder = true,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            inputTransformation = InputTransformation {
                val original = asCharSequence().toString()
                val digits = limitDigits(original)
                if (digits != original) replace(0, length, digits)
            },
        )
        Spacer(Modifier.height(Space.s))
        Text(
            if (valid) "保留最近 $parsed 条" else "范围 1 - 500",
            style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun BackupScopeDialog(
    onDismiss: () -> Unit,
    onConfirm: (Set<BackupArchive.Scope>) -> Unit,
) {
    val context = LocalContext.current
    val archive = remember { BackupArchive(context) }
    var selected by remember { mutableStateOf(BackupArchive.Scope.default) }
    var usage by remember { mutableStateOf(emptyMap<BackupArchive.Scope, BackupArchive.Usage>()) }
    var scanning by remember { mutableStateOf(true) }
    LaunchedEffect(selected) {
        scanning = true
        usage = withContext(Dispatchers.IO) { archive.usage(selected) }
        scanning = false
    }
    val total = selected.sumOf { usage[it]?.bytes ?: 0L }
    val secondary = MiuixTheme.colorScheme.onSurfaceVariantSummary
    XPatchDialog(
        onDismiss = onDismiss,
        title = "备份范围",
        actions = listOf(
            DialogAction("取消", onClick = onDismiss),
            DialogAction("备份", enabled = selected.isNotEmpty()) { onConfirm(selected) },
        ),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                text = "全选",
                onClick = { selected = BackupArchive.Scope.entries.toSet() },
                textStyle = MiuixTheme.textStyles.footnote1,
                insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
            )
            TextButton(
                text = "清空",
                onClick = { selected = emptySet() },
                textStyle = MiuixTheme.textStyles.footnote1,
                insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (scanning) "统计中…" else readableSize(total),
                style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                color = secondary,
            )
        }
        BackupArchive.Scope.entries.forEach { scope ->
            val checked = scope in selected
            val info = usage[scope]
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(xpShape(Radius.control))
                    .clickable { selected = toggleBackupScope(selected, scope) }
                    .padding(vertical = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixCheckbox(
                    state = if (checked) ToggleableState.On else ToggleableState.Off,
                    onClick = null,
                )
                Spacer(Modifier.width(Space.xs))
                Column(Modifier.weight(1f)) {
                    Text(scope.title, style = MiuixTheme.textStyles.body2)
                    Text(
                        buildString {
                            append(scope.detail)
                            if (info != null && info.files > 0) {
                                append(" · ")
                                append(readableSize(info.bytes))
                                append(" · ")
                                append(info.files)
                                append(" 个文件")
                            }
                        },
                        style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                        color = secondary,
                    )
                }
            }
        }
        Spacer(Modifier.height(Space.s))
        Text(
            if (selected.isEmpty()) "未选择备份项" else "已选 " + selected.size + " 项 · " + readableSize(total),
            style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
            color = if (selected.isEmpty()) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun PermissionCenterDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val showMessage = rememberShowMessage()
    var refreshTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val items = remember(refreshTick) {
        val channel = ManagerServices.of(context).registry.refresh()
        PermissionCenter.required(
            context,
            shellAvailable = channel.available,
            shellGranted = channel.granted,
            shellStatus = channel.status,
        )
    }
    XPatchDialog(
        onDismiss = onDismiss,
        title = "权限管理",
        actions = listOf(
            DialogAction("系统设置") {
                PermissionCenter.openSettingsPage(context, PermissionCenter.Id.APP_LIST) { message ->
                    if (message != null) showMessage(message)
                }
            },
            DialogAction("关闭", onClick = onDismiss),
        ),
    ) {
        items.forEach { item ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = Space.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        item.title,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        item.reason,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.width(Space.s))
                if (item.granted) {
                    XpTag(
                        text = "已授权",
                        color = MiuixTheme.colorScheme.onPrimaryContainer,
                        container = MiuixTheme.colorScheme.primaryContainer,
                    )
                } else {
                    XpCompactButton(
                        text = when (item.kind) {
                            PermissionCenter.Kind.RUNTIME -> "申请"
                            PermissionCenter.Kind.PRIVILEGED -> "授权"
                            else -> "设置"
                        },
                        onClick = { openPermission(context, item, showMessage) },
                        container = MiuixTheme.colorScheme.errorContainer,
                        contentColor = MiuixTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

private fun openPermission(context: Context, item: PermissionCenter.Item, showMessage: (String) -> Unit) {
    when (item.kind) {
        PermissionCenter.Kind.RUNTIME -> {
            PermissionCenter.openSettingsPage(context, PermissionCenter.Id.STORAGE) { message ->
                if (message != null) showMessage(message)
            }
        }

        PermissionCenter.Kind.PRIVILEGED -> {
            val registry = ManagerServices.of(context).registry
            registry.requestPermission { granted ->
                if (!granted) {
                    val state = registry.state.value
                    when {
                        state.status == ShellStatus.NOT_INSTALLED -> {
                            if (!PermissionCenter.openShizuku(context)) {
                                showMessage("未找到可安装 Shizuku 的应用商店")
                            }
                        }

                        !registry.managerInstalled -> showMessage("Shizuku 未安装在当前用户")
                        state.available -> showMessage("Shizuku 未授权")
                        else -> showMessage("请先启动 Shizuku")
                    }
                }
            }
        }

        else -> {
            PermissionCenter.openSettingsPage(context, item.id) { message ->
                if (message != null) showMessage(message)
            }
        }
    }
}

private fun toggleBackupScope(
    current: Set<BackupArchive.Scope>,
    scope: BackupArchive.Scope,
): Set<BackupArchive.Scope> {
    if (scope in current) {
        val next = current - scope
        return if (scope == BackupArchive.Scope.HISTORY) next - BackupArchive.Scope.ARTIFACTS else next
    }
    return if (scope == BackupArchive.Scope.ARTIFACTS) {
        current + scope + BackupArchive.Scope.HISTORY
    } else {
        current + scope
    }
}

private fun limitDigits(input: String): String = input.filter { it.isDigit() }.take(3)
