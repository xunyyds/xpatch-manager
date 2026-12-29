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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.xpatch.BuildConfig
import io.xpatch.data.AppLanguage
import io.xpatch.data.BackupArchive
import io.xpatch.data.ColorPickerStyle
import io.xpatch.data.LiquidGlassLevel
import io.xpatch.data.ManagerServices
import io.xpatch.data.ManagerSettings
import io.xpatch.data.PaletteStyle
import io.xpatch.data.PermissionCenter
import io.xpatch.data.SettingsStore
import io.xpatch.data.ShellStatus
import io.xpatch.data.SoftwareSource
import io.xpatch.data.ThemeColor
import io.xpatch.data.ThemeColorSpec
import io.xpatch.data.UserDirectory
import io.xpatch.data.XpUser
import io.xpatch.patch.InstallHelper
import io.xpatch.patch.PatchLog
import io.xpatch.ui.components.ColorHex
import io.xpatch.ui.components.DialogAction
import io.xpatch.ui.components.ExpandCollapse
import io.xpatch.ui.components.SettingGroup
import io.xpatch.ui.components.SettingItem
import io.xpatch.ui.components.SettingSelectRow
import io.xpatch.ui.components.SettingSwitchItem
import io.xpatch.ui.components.ThemeColorCarousel
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.components.XpTag
import io.xpatch.ui.components.glassMenuAnchor
import io.xpatch.ui.components.rememberGlassMenuController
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
import io.xpatch.ui.util.LocalTopBarPadding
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
import top.yukonga.miuix.kmp.basic.ColorSpace
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
    onUseDynamicColorChange: (Boolean) -> Unit,
    onUseMonetChange: (Boolean) -> Unit,
    onPaletteStyleChange: (PaletteStyle) -> Unit,
    onColorSpecChange: (ThemeColorSpec) -> Unit,
    onColorPickerStyleChange: (ColorPickerStyle) -> Unit,
    onOledDarkChange: (Boolean) -> Unit,
    onUseBlurChange: (Boolean) -> Unit,
    onBottomBarChange: (Int) -> Unit,
    onLiquidGlassLevelChange: (LiquidGlassLevel) -> Unit,
    onShowSystemChange: (Boolean) -> Unit,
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
    installerLabel: String,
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
    val uriHandler = LocalUriHandler.current
    var showLimitDialog by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showThemeColorDialog by remember { mutableStateOf(false) }
    val glassMenu = rememberGlassMenuController()
    var installerMenuBounds by remember { mutableStateOf(Rect.Zero) }
    var installUserMenuBounds by remember { mutableStateOf(Rect.Zero) }
    val multiUser = users.size > 1
    val effectiveDynamic = settings.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val defaultInstallUsers = settings.installUsers.ifEmpty { setOf(UserDirectory.currentUserId()) }
    val installUsersNow = rememberUpdatedState(defaultInstallUsers)
    val installers = remember(context) { InstallHelper.listInstallers(context) }
    val languageCodes = listOf(AppLanguage.SYSTEM_CODE) + AppLanguage.entries.map { it.code }
    val languageOptions = listOf(stringResource(R.string.language_follow_system)) +
        AppLanguage.entries.map { stringResource(it.labelRes) }
    val languageSelectedIndex = languageCodes.indexOf(AppLanguage.normalizeCode(settings.languageCode))

    if (showThemeColorDialog) {
        ThemeColorDialog(
            current = settings.themeColor,
            customSeed = settings.customSeed,
            pickerStyle = settings.colorPickerStyle,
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
            top = LocalTopBarPadding.current + Space.s,
            bottom = rememberListBottomPadding(true),
        ),
    ) {
        if (appearancePage) {
            item {
                SettingGroup(stringResource(R.string.settings_group_theme)) {
                    SettingSelectRow(
                        title = stringResource(R.string.settings_theme),
                        options = listOf(stringResource(R.string.settings_theme_system), stringResource(R.string.settings_theme_light), stringResource(R.string.settings_theme_dark)),
                        selectedIndex = settings.themeMode,
                        onSelect = onThemeChange,
                    )
                    SettingSwitchItem(
                        title = stringResource(R.string.settings_use_color),
                        checked = settings.useMonet,
                        onCheckedChange = onUseMonetChange,
                    )
                    if (settings.useMonet) {
                        SettingSelectRow(
                            title = stringResource(R.string.settings_color_source),
                            options = listOf(stringResource(R.string.settings_color_source_wallpaper), stringResource(R.string.settings_theme_color)),
                            selectedIndex = if (effectiveDynamic) 0 else 1,
                            onSelect = { index -> onUseDynamicColorChange(index == 0) },
                        )
                        if (!effectiveDynamic) {
                            ThemeColorRow(
                                color = if (settings.customSeed != 0L) {
                                    Color(settings.customSeed)
                                } else {
                                    seedOf(settings.themeColor)
                                },
                                onClick = { showThemeColorDialog = true },
                            )
                            SettingSelectRow(
                                title = stringResource(R.string.settings_color_picker_style),
                                options = ColorPickerStyle.entries.map { stringResource(it.labelRes) },
                                selectedIndex = ColorPickerStyle.entries.indexOf(settings.colorPickerStyle),
                                onSelect = { index -> onColorPickerStyleChange(ColorPickerStyle.entries[index]) },
                            )
                        }
                        SettingSelectRow(
                            title = stringResource(R.string.settings_palette_style),
                            options = PaletteStyle.entries.map { stringResource(it.labelRes) },
                            selectedIndex = PaletteStyle.entries.indexOf(settings.paletteStyle),
                            onSelect = { index ->
                                onPaletteStyleChange(PaletteStyle.entries[index])
                            },
                        )
                        val specs = settings.paletteStyle.supportedSpecs
                        SettingSelectRow(
                            title = stringResource(R.string.settings_color_spec),
                            subtitle = if (specs.size == 1) {
                                stringResource(
                                    if (specs.last() == ThemeColorSpec.SPEC_2026) {
                                        R.string.settings_color_spec_only_2026
                                    } else {
                                        R.string.settings_color_spec_only_2021
                                    },
                                )
                            } else {
                                null
                            },
                            options = specs.map { stringResource(it.labelRes) },
                            selectedIndex = specs
                                .indexOf(settings.paletteStyle.effectiveSpec(settings.colorSpec))
                                .coerceAtLeast(0),
                            enabled = specs.size > 1,
                            onSelect = { index -> onColorSpecChange(specs[index]) },
                        )
                    }
                }
            }
            item {
                SettingGroup(stringResource(R.string.settings_group_interface)) {
                    SettingSwitchItem(
                        title = stringResource(R.string.settings_oled_title),
                        subtitle = stringResource(R.string.settings_oled_sub),
                        checked = settings.oledDark,
                        onCheckedChange = onOledDarkChange,
                    )
                    SettingSelectRow(
                        title = stringResource(R.string.settings_bottom_bar),
                        options = listOf(
                            stringResource(R.string.settings_bottom_bar_standard),
                            stringResource(R.string.settings_bottom_bar_liquid),
                        ),
                        selectedIndex = settings.bottomBarStyle,
                        onSelect = onBottomBarChange,
                    )
                    if (settings.bottomBarStyle == SettingsStore.BOTTOM_BAR_LIQUID) {
                        SettingSelectRow(
                            title = stringResource(R.string.settings_liquid_glass_level),
                            options = LiquidGlassLevel.entries.map { stringResource(it.labelRes) },
                            selectedIndex = settings.liquidGlassLevel.index,
                            onSelect = { index ->
                                onLiquidGlassLevelChange(LiquidGlassLevel.entries[index])
                            },
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        SettingSwitchItem(
                            title = stringResource(R.string.settings_use_blur),
                            checked = settings.useBlur,
                            onCheckedChange = onUseBlurChange,
                        )
                    }
                }
            }
        } else {
            item {
                SettingGroup(stringResource(R.string.settings_group_language)) {
                    SettingSelectRow(
                        title = stringResource(R.string.settings_language),
                        options = languageOptions,
                        selectedIndex = languageSelectedIndex,
                        onSelect = { index ->
                            onLanguageChange(languageCodes[index])
                        },
                    )
                    SettingItem(
                        title = stringResource(R.string.settings_contribute_translation),
                        arrow = true,
                        onClick = { runCatching { uriHandler.openUri("https://github.com/xunyyds/xpatch-translations") } },
                    )
                }
            }
            item {
                SettingGroup(stringResource(R.string.settings_group_display)) {
                    SettingItem(
                        title = stringResource(R.string.settings_theme_settings),
                        arrow = true,
                        onClick = onOpenAppearance,
                    )
                    SettingSwitchItem(
                        title = stringResource(R.string.settings_show_system_apps),
                        checked = settings.showSystemApps,
                        onCheckedChange = onShowSystemChange,
                    )
                }
            }
            item {
                SettingGroup(stringResource(R.string.settings_group_permission)) {
                    ShellSettingsRows(
                        status = shellStatus,
                        onRequest = onRequestShell,
                        onRecheck = onRecheckShell,
                    )
                    SettingItem(
                        title = stringResource(R.string.settings_permission_manager),
                        arrow = true,
                        onClick = { showPermissionDialog = true },
                    )
                    SettingItem(
                        title = stringResource(R.string.settings_signature_manager),
                        value = defaultSignatureName,
                        arrow = true,
                        onClick = onOpenSignatures,
                    )
                    if (multiUser) {
                        SettingItem(
                            title = stringResource(R.string.settings_users),
                            subtitle = users.joinToString(stringResource(R.string.list_sep)) { it.label(context) },
                            arrow = true,
                            onClick = onOpenUsers,
                        )
                    }
                }
            }
            item {
                SettingGroup(stringResource(R.string.settings_group_patch_install)) {
                    SettingSelectRow(
                        title = stringResource(R.string.settings_patch_log),
                        options = PatchLog.LEVEL_OPTIONS.map { stringResource(it.second) },
                        selectedIndex = settings.patchLogLevel,
                        onSelect = onLogLevelChange,
                    )
                    Box(Modifier.glassMenuAnchor { installerMenuBounds = it }) {
                        SettingItem(
                            title = stringResource(R.string.settings_installer),
                            value = installerLabel,
                            arrow = true,
                            onClick = {
                                glassMenu.show(installerMenuBounds) {
                                    GlassPopupItem(
                                        text = stringResource(R.string.system_default),
                                        summary = stringResource(R.string.settings_installer_default_summary),
                                        selected = settings.installerPackage.isEmpty(),
                                        onClick = {
                                            glassMenu.dismiss()
                                            onInstallerChange("")
                                        },
                                    )
                                    installers.forEach { option ->
                                        GlassPopupItem(
                                            text = option.label,
                                            summary = if (option.isSystemInstaller) {
                                                stringResource(R.string.settings_system_installer_suffix, option.packageName)
                                            } else {
                                                option.packageName
                                            },
                                            selected = settings.installerPackage == option.packageName,
                                            onClick = {
                                                glassMenu.dismiss()
                                                onInstallerChange(option.packageName)
                                            },
                                        )
                                    }
                                }
                            },
                        )
                    }
                    if (multiUser) {
                        Box(Modifier.glassMenuAnchor { installUserMenuBounds = it }) {
                            SettingItem(
                                title = stringResource(R.string.settings_install_to_default),
                                value = userTargetText(defaultInstallUsers),
                                arrow = true,
                                onClick = {
                                    glassMenu.show(installUserMenuBounds) {
                                        users.forEach { user ->
                                            val checked = user.id in installUsersNow.value
                                            GlassPopupItem(
                                                text = user.label(context),
                                                summary = user.subtitle(context),
                                                selected = checked,
                                                onClick = {
                                                    val current = installUsersNow.value
                                                    val next = if (checked && current.size > 1) {
                                                        current - user.id
                                                    } else {
                                                        current + user.id
                                                    }
                                                    onInstallUsersChange(next)
                                                },
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                    SettingSelectRow(
                        title = stringResource(R.string.settings_software_source),
                        options = SoftwareSource.entries.map { stringResource(it.labelRes) },
                        selectedIndex = SoftwareSource.entries.indexOf(settings.softwareSource),
                        onSelect = { index -> onSoftwareSourceChange(SoftwareSource.entries[index]) },
                    )
                    SettingSelectRow(
                        title = stringResource(R.string.settings_file_picker),
                        options = listOf(stringResource(R.string.settings_file_picker_system), stringResource(R.string.settings_file_picker_builtin)),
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
                SettingGroup(stringResource(R.string.settings_group_history)) {
                    SettingItem(
                        title = stringResource(R.string.settings_history_limit),
                        value = stringResource(R.string.settings_history_limit_value, settings.patchHistoryLimit),
                        arrow = true,
                        onClick = { showLimitDialog = true },
                    )
                    SettingSwitchItem(
                        title = stringResource(R.string.settings_delete_with_artifact),
                        checked = settings.deleteArtifactOnRemove,
                        onCheckedChange = onDeleteArtifactChange,
                    )
                    SettingSwitchItem(
                        title = stringResource(R.string.settings_delete_no_ask),
                        checked = settings.skipArtifactDeletePrompt,
                        onCheckedChange = onSkipDeletePromptChange,
                    )
                }
            }
            item {
                SettingGroup {
                    SettingItem(
                        title = stringResource(R.string.settings_backup_data),
                        arrow = true,
                        onClick = { showBackupDialog = true },
                    )
                    SettingItem(
                        title = stringResource(R.string.backup_restore_title),
                        arrow = true,
                        onClick = onRestoreBackup,
                    )
                    SettingItem(
                        title = stringResource(R.string.settings_export_dir),
                        subtitle = if (exportLost) stringResource(R.string.settings_export_dir_lost) else null,
                        value = if (exportLabel.isBlank()) stringResource(R.string.settings_not_set) else exportLabel,
                        arrow = true,
                        onClick = onPickExportDir,
                        onLongClick = if (exportLabel.isNotBlank()) onClearExportDir else null,
                    )
                }
            }
            item {
                SettingGroup(stringResource(R.string.settings_group_other)) {
                    SettingItem(
                        title = stringResource(R.string.page_disclaimer_title),
                        arrow = true,
                        onClick = onOpenDisclaimer,
                    )
                    SettingItem(
                        title = stringResource(R.string.page_about_title),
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
        title = stringResource(R.string.settings_theme_color),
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
    pickerStyle: ColorPickerStyle,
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
        title = stringResource(R.string.settings_theme_color),
        actions = listOf(
            DialogAction(stringResource(R.string.action_cancel), onClick = onDismiss),
            DialogAction(stringResource(R.string.action_confirm)) {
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
                stringResource(R.string.settings_custom_color),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurface,
            )
            if (savedCustomActive) {
                Spacer(Modifier.width(Space.s))
                XpTag(
                    text = stringResource(R.string.settings_current),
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
                text = if (customExpanded) stringResource(R.string.config_collapse) else stringResource(R.string.config_expand),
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
                stringResource(R.string.settings_hex_invalid),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.error,
            )
        }
        ExpandCollapse(visible = customExpanded) {
            Spacer(Modifier.height(Space.m))
            ColorPicker(
                color = pickerColor,
                colorSpace = pickerStyle.toColorSpace(),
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

private fun ColorPickerStyle.toColorSpace(): ColorSpace = when (this) {
    ColorPickerStyle.HSV -> ColorSpace.HSV
    ColorPickerStyle.OKHSV -> ColorSpace.OKHSV
    ColorPickerStyle.OKLAB -> ColorSpace.OKLAB
    ColorPickerStyle.OKLCH -> ColorSpace.OKLCH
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
        title = stringResource(R.string.settings_history_limit_dialog_title),
        actions = listOf(
            DialogAction(stringResource(R.string.action_cancel), onClick = onDismiss),
            DialogAction(stringResource(R.string.action_confirm), enabled = valid) { parsed?.let(onConfirm) },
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
            if (valid) stringResource(R.string.settings_history_limit_keep, parsed) else stringResource(R.string.settings_history_limit_range),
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
        title = stringResource(R.string.settings_backup_scope),
        actions = listOf(
            DialogAction(stringResource(R.string.action_cancel), onClick = onDismiss),
            DialogAction(stringResource(R.string.settings_backup_action), enabled = selected.isNotEmpty()) { onConfirm(selected) },
        ),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                text = stringResource(R.string.settings_backup_select_all),
                onClick = { selected = BackupArchive.Scope.entries.toSet() },
                textStyle = MiuixTheme.textStyles.footnote1,
                insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
            )
            TextButton(
                text = stringResource(R.string.settings_backup_clear),
                onClick = { selected = emptySet() },
                textStyle = MiuixTheme.textStyles.footnote1,
                insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (scanning) stringResource(R.string.settings_backup_scanning) else readableSize(total),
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
                    Text(stringResource(scope.titleRes), style = MiuixTheme.textStyles.body2)
                    Text(
                        buildString {
                            append(stringResource(scope.detailRes))
                            if (info != null && info.files > 0) {
                                append(" · ")
                                append(readableSize(info.bytes))
                                append(" · ")
                                append(stringResource(R.string.settings_backup_files_count, info.files))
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
            if (selected.isEmpty()) stringResource(R.string.settings_backup_none) else stringResource(R.string.settings_backup_selected, selected.size, readableSize(total)),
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
        title = stringResource(R.string.settings_permission_manager),
        actions = listOf(
            DialogAction(stringResource(R.string.settings_permission_system_settings)) {
                PermissionCenter.openSettingsPage(context, PermissionCenter.Id.APP_LIST) { message ->
                    if (message != null) showMessage(message)
                }
            },
            DialogAction(stringResource(R.string.action_close), onClick = onDismiss),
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
                        text = stringResource(R.string.settings_permission_granted),
                        color = MiuixTheme.colorScheme.onPrimaryContainer,
                        container = MiuixTheme.colorScheme.primaryContainer,
                    )
                } else {
                    XpCompactButton(
                        text = when (item.kind) {
                            PermissionCenter.Kind.RUNTIME -> stringResource(R.string.settings_permission_request)
                            PermissionCenter.Kind.PRIVILEGED -> stringResource(R.string.settings_permission_grant)
                            else -> stringResource(R.string.settings_permission_settings)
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
                                showMessage(context.getString(R.string.msg_shizuku_store_not_found))
                            }
                        }

                        !registry.managerInstalled -> showMessage(context.getString(R.string.shell_not_installed_current_user))
                        state.available -> showMessage(context.getString(R.string.shell_no_permission))
                        else -> showMessage(context.getString(R.string.msg_shizuku_start_first))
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
