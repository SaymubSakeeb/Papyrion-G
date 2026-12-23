package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PapyrionUserSettings
import com.example.data.model.DefaultPreviewMode
import com.example.data.model.ExportNamingOption
import com.example.data.model.FontScaleOption
import com.example.data.model.ImageQualityOption
import com.example.data.model.ThemeMode
import com.example.ui.theme.papyrionCalmSpring
import com.example.ui.theme.papyrionExpressiveSpring
import com.example.ui.theme.papyrionSheetClearance
import com.example.ui.theme.pressScale
import com.example.ui.theme.rememberConsumeSheetVerticalScrollConnection
import com.example.ui.theme.rememberPapyrionHaptics
import com.example.ui.theme.rememberReducedMotion
import com.example.util.MediaInputLoader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PapyrionSettingsSheet(
    settings: PapyrionUserSettings,
    localNoteCount: Int,
    cloudNoteCount: Int,
    isSignedIn: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectFontScale: (FontScaleOption) -> Unit,
    onSelectDefaultPreviewMode: (DefaultPreviewMode) -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onToggleShowTokenStats: (Boolean) -> Unit,
    onSelectImageQuality: (ImageQualityOption) -> Unit,
    onSelectExportNaming: (ExportNamingOption) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = rememberPapyrionHaptics()
    val reducedMotion = rememberReducedMotion()
    val scrollState = rememberScrollState()
    val consumeSheetScroll = rememberConsumeSheetVerticalScrollConnection()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val segmentedColors = SegmentedButtonDefaults.colors(
        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.papyrionSheetClearance(),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Papyrion Settings",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Appearance, transcription workflow, capture, and storage",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(
                    alpha = if (scrollState.canScrollBackward) 0.55f else 0.3f
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .nestedScroll(consumeSheetScroll)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp)
                    .padding(top = 14.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {

            // 1. APPEARANCE SECTION
            SettingsSectionCard(
                title = "Appearance",
                icon = Icons.Outlined.Palette
            ) {
                Text(
                    text = "Theme Mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val firstRow = listOf(ThemeMode.SYSTEM to "Follow device", ThemeMode.LIGHT to "Warm ivory")
                val secondRow = listOf(ThemeMode.DARK to "Midnight slate", ThemeMode.AMOLED to "Pure black")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(firstRow, secondRow).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { (mode, subtitle) ->
                                ThemeChoiceTile(
                                    mode = mode,
                                    subtitle = subtitle,
                                    selected = settings.themeMode == mode,
                                    reducedMotion = reducedMotion,
                                    onClick = {
                                        haptic.tick()
                                        onSelectThemeMode(mode)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_mode_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                SettingsSwitchRow(
                    title = "Dynamic Color (Material You)",
                    subtitle = if (supportsDynamicColor) {
                        "Adapt accent colors from your device wallpaper"
                    } else {
                        "Requires Android 12 or newer"
                    },
                    checked = settings.dynamicColor && supportsDynamicColor,
                    enabled = supportsDynamicColor,
                    onCheckedChange = onToggleDynamicColor,
                    testTag = "dynamic_color_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FormatSize,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Note & Code Text Size",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        FontScaleOption.entries.forEachIndexed { index, option ->
                            SegmentedButton(
                                selected = settings.fontScale == option,
                                onClick = {
                                    haptic.tick()
                                    onSelectFontScale(option)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = FontScaleOption.entries.size
                                ),
                                colors = segmentedColors,
                                label = { Text(option.label) },
                                modifier = Modifier.testTag("font_scale_${option.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 2. CONVERSION & OUTPUT SECTION
            SettingsSectionCard(
                title = "Conversion & Output",
                icon = Icons.Outlined.AutoAwesome
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Default Preview Mode",
                        style = MaterialTheme.typography.labelLarge
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        DefaultPreviewMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = settings.defaultPreviewMode == mode,
                                onClick = {
                                    haptic.tick()
                                    onSelectDefaultPreviewMode(mode)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = DefaultPreviewMode.entries.size
                                ),
                                colors = segmentedColors,
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("default_preview_${mode.name.lowercase()}")
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                SettingsSwitchRow(
                    title = "Auto-Save Converted Notes",
                    subtitle = "Automatically archive each finished note to your Library",
                    checked = settings.autoSaveNotes,
                    enabled = true,
                    onCheckedChange = onToggleAutoSave,
                    testTag = "auto_save_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                SettingsSwitchRow(
                    title = "Show Token & Line Stats",
                    subtitle = "Display token estimates and line counts on notes and cards",
                    checked = settings.showTokenStats,
                    enabled = true,
                    onCheckedChange = onToggleShowTokenStats,
                    testTag = "show_token_stats_switch"
                )
            }

            // 3. CAPTURE & EXPORT SECTION
            SettingsSectionCard(
                title = "Capture & Export",
                icon = Icons.Outlined.HighQuality
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Scan Image Resolution",
                        style = MaterialTheme.typography.labelLarge
                    )
                    ImageQualityOption.entries.forEach { option ->
                        val selected = settings.imageQuality == option
                        val tileColor by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            animationSpec = papyrionCalmSpring(reducedMotion),
                            label = "quality_tile_color"
                        )
                        val tileCorner by animateDpAsState(
                            targetValue = if (selected) 16.dp else 12.dp,
                            animationSpec = papyrionExpressiveSpring(reducedMotion),
                            label = "quality_tile_corner"
                        )
                        Surface(
                            onClick = {
                                haptic.tick()
                                onSelectImageQuality(option)
                            },
                            color = tileColor,
                            shape = RoundedCornerShape(tileCorner),
                            border = if (selected) {
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressScale(0.97f)
                                .testTag("image_quality_${option.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = {
                                        haptic.tick()
                                        onSelectImageQuality(option)
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = option.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Export .md Filename",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ExportNamingOption.entries.forEachIndexed { index, option ->
                            SegmentedButton(
                                selected = settings.exportNaming == option,
                                onClick = {
                                    haptic.tick()
                                    onSelectExportNaming(option)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ExportNamingOption.entries.size
                                ),
                                colors = segmentedColors,
                                label = { Text(option.label) },
                                modifier = Modifier.testTag("export_naming_${option.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = "Example: ${settings.exportNaming.example}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 4. STORAGE & CACHE SECTION
            SettingsSectionCard(
                title = "Storage & Cache",
                icon = Icons.Outlined.Storage
            ) {
                Text(
                    text = if (isSignedIn) {
                        "Cloud Sync active: $cloudNoteCount cloud note(s), $localNoteCount local note(s). Use the account button in the top bar to switch accounts or sign out."
                    } else {
                        "Guest / Local Mode: $localNoteCount note(s) stored on this device. Use Sign in in the top bar anytime to enable cloud sync."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = {
                        haptic.tap()
                        val deleted = MediaInputLoader.clearCameraCache(context)
                        val msg = if (deleted > 0) {
                            "Cleared $deleted temporary scan image(s)."
                        } else {
                            "Temporary scan cache is already clean."
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressScale(0.96f)
                        .testTag("clear_scan_cache_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CleaningServices,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear Temporary Camera Cache")
                }
            }

            // 5. SUPPORT SECTION
            val supportUrl = stringResource(R.string.support_url)
            val supportLinkError = stringResource(R.string.settings_buy_me_a_coffee_error)
            SettingsSectionCard(
                title = stringResource(R.string.settings_support_section_title),
                icon = Icons.Outlined.LocalCafe
            ) {
                Surface(
                    onClick = {
                        haptic.tap()
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(supportUrl))
                            context.startActivity(intent)
                        }.onFailure {
                            Toast.makeText(context, supportLinkError, Toast.LENGTH_SHORT).show()
                        }
                    },
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressScale(0.96f)
                        .testTag("buy_me_a_coffee_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.LocalCafe,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_buy_me_a_coffee_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(R.string.settings_buy_me_a_coffee_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "Open external link",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            content()
        }
    }
}

@Composable
private fun ThemeChoiceTile(
    mode: ThemeMode,
    subtitle: String,
    selected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = when (mode) {
        ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
        ThemeMode.LIGHT -> Icons.Outlined.LightMode
        ThemeMode.DARK -> Icons.Outlined.DarkMode
        ThemeMode.AMOLED -> Icons.Outlined.Contrast
    }
    val tileColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = papyrionCalmSpring(reducedMotion),
        label = "theme_tile_color"
    )
    val tileCorner by animateDpAsState(
        targetValue = if (selected) 16.dp else 12.dp,
        animationSpec = papyrionExpressiveSpring(reducedMotion),
        label = "theme_tile_corner"
    )
    Surface(
        onClick = onClick,
        color = tileColor,
        shape = RoundedCornerShape(tileCorner),
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = modifier.pressScale(0.97f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val haptic = rememberPapyrionHaptics()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { newValue ->
                haptic.tick()
                onCheckedChange(newValue)
            },
            enabled = enabled,
            modifier = Modifier.testTag(testTag)
        )
    }
}
