package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PapyrionUserSettings
import com.example.data.model.AiTierRank
import com.example.data.model.PapyrionAiTier
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.papyrionCalmSpring
import com.example.ui.theme.papyrionExpressiveSpring
import com.example.ui.theme.papyrionSheetClearance
import com.example.ui.theme.pressScale
import com.example.ui.theme.rememberConsumeSheetVerticalScrollConnection
import com.example.ui.theme.rememberPapyrionHaptics
import com.example.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PapyrionAiEngineSheet(
    settings: PapyrionUserSettings,
    personalTiers: List<PapyrionAiTier>,
    builtInTiers: List<PapyrionAiTier>,
    activeTier: PapyrionAiTier,
    isRefreshingModels: Boolean,
    engineMessage: String?,
    onSelectTier: (String) -> Unit,
    onSwitchToSwiftTier: () -> Unit,
    onRefreshModels: () -> Unit,
    onAddPersonalApiKey: (label: String, apiKey: String) -> Unit,
    onSelectPersonalApiKey: (keyId: String) -> Unit,
    onRemovePersonalApiKey: (keyId: String) -> Unit,
    onClearAllPersonalApiKeys: () -> Unit,
    onClearEngineMessage: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = rememberPapyrionHaptics()
    val reducedMotion = rememberReducedMotion()
    val scrollState = rememberScrollState()
    val consumeSheetScroll = rememberConsumeSheetVerticalScrollConnection()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(settings.cooldownUntilEpochMs) {
        if (settings.cooldownUntilEpochMs > System.currentTimeMillis()) {
            while (true) {
                nowMs = System.currentTimeMillis()
                if (nowMs >= settings.cooldownUntilEpochMs) break
                delay(1000L)
            }
        }
    }

    val hasPersonalKeys = settings.hasPersonalApiKeys
    val activeKey = settings.activePersonalApiKey
    val cooldownRemainingSec = ((settings.cooldownUntilEpochMs - nowMs) / 1000L).coerceAtLeast(0L)

    var newKeyLabelDraft by remember { mutableStateOf("") }
    var newKeyDraft by remember { mutableStateOf("") }
    var showNewApiKey by remember { mutableStateOf(false) }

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
                            imageVector = Icons.Outlined.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "AI Engine",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Manage API keys, Personal Tiers 1–3, and Built-In fallback",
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

            if (engineMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = engineMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = onClearEngineMessage) {
                            Text(
                                text = "Dismiss",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // CARD 1: ENGINE MODE
            EngineSectionCard(
                title = "Engine Mode",
                icon = Icons.Outlined.Shield
            ) {
                Surface(
                    color = if (hasPersonalKeys && activeTier.isPersonalTier) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (hasPersonalKeys && activeTier.isPersonalTier) {
                            val keyLabel = activeKey?.label ?: "Personal Key"
                            "Personal Pool Active • $keyLabel (${settings.personalApiKeys.size} key${if (settings.personalApiKeys.size == 1) "" else "s"})"
                        } else {
                            "Shared App Pool Active • Built-In AI"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasPersonalKeys && activeTier.isPersonalTier) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Text(
                    text = if (hasPersonalKeys) {
                        "Conversions run directly on your selected default API key with automatic backup switching across your saved keys if needed."
                    } else {
                        "Built-in AI shares one community pool across users. Add one or more free API keys below to unlock Personal Tiers 1–3 with dedicated speed and backup key switching."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (cooldownRemainingSec > 0L) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Rate limit cooldown",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Pool busy (429): ${cooldownRemainingSec}s cooldown",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.testTag("cooldown_countdown_text")
                                )
                            }
                            Text(
                                text = "Shared traffic peaked temporarily. Wait a moment, switch to Tier 1, or use your own API key below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            if (activeTier.rank != AiTierRank.FAST) {
                                FilledTonalButton(
                                    onClick = {
                                        haptic.tap()
                                        onSwitchToSwiftTier()
                                    },
                                    modifier = Modifier
                                        .pressScale(0.96f)
                                        .testTag("cooldown_switch_swift_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Bolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (hasPersonalKeys) "Switch to Personal Tier 1" else "Switch to Papyrion Swift")
                                }
                            }
                        }
                    }
                }
            }

            // CARD 2: SEPARATED & HIGHLIGHTED PERSONAL TIERS (1, 2, 3) VS BUILT-IN DEFAULTS
            EngineSectionCard(
                title = "Choose AI Tier",
                icon = Icons.Outlined.AutoAwesome,
                trailingAction = {
                    OutlinedButton(
                        onClick = {
                            haptic.tap()
                            onRefreshModels()
                        },
                        enabled = !isRefreshingModels,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .testTag("refresh_ai_tiers_button")
                    ) {
                        if (isRefreshingModels) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Syncing...", style = MaterialTheme.typography.labelMedium)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Refresh AI tiers",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Refresh", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            ) {
                // HIGHLIGHTED SECTION: YOUR PERSONAL AI TIERS (3 TIERS ONLY)
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("personal_tiers_section")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Your Personal Tiers",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (hasPersonalKeys) "Dedicated Pool" else "Unlock Below",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (personalTiers.isNotEmpty()) {
                            Text(
                                text = "Dedicated tiers powered by your personal API keys for faster, reliable note conversion.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                personalTiers.forEach { tier ->
                                    TierOptionCard(
                                        tier = tier,
                                        isSelected = tier.id == activeTier.id,
                                        isHighlightedPersonal = true,
                                        reducedMotion = reducedMotion,
                                        onSelect = {
                                            haptic.tick()
                                            onSelectTier(tier.id)
                                        }
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Add your own free API key in the section below to unlock Personal Tier 1, Tier 2, and Tier 3 for dedicated speed and backup key support.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                // SEPARATED SECTION: BUILT-IN DEFAULT APP TIERS
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Built-In Default Tiers",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Shared Pool",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    builtInTiers.forEach { tier ->
                        TierOptionCard(
                            tier = tier,
                            isSelected = tier.id == activeTier.id,
                            isHighlightedPersonal = false,
                            reducedMotion = reducedMotion,
                            onSelect = {
                                haptic.tick()
                                onSelectTier(tier.id)
                            }
                        )
                    }
                }
            }

            // CARD 3: MULTIPLE PERSONAL API KEYS MANAGER
            EngineSectionCard(
                title = "Use Your Own API Keys",
                icon = Icons.Outlined.Key,
                trailingAction = if (settings.personalApiKeys.size > 1) {
                    {
                        TextButton(
                            onClick = {
                                haptic.reject()
                                onClearAllPersonalApiKeys()
                            },
                            modifier = Modifier.testTag("clear_all_keys_button")
                        ) {
                            Text("Clear All", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else null
            ) {
                Text(
                    text = "Add one or more personal API keys and pick your default key. If your active key hits a limit or fails during a batch, Papyrion silently switches to another saved key—and uses your default key again for the next batch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (settings.personalApiKeys.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Saved Keys (${settings.personalApiKeys.size}) • Tap to choose default",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        settings.personalApiKeys.forEachIndexed { idx, entry ->
                            val isSelected = entry.id == settings.selectedPersonalKeyId
                            val keyCardColor by animateColorAsState(
                                targetValue = if (isSelected) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                animationSpec = papyrionCalmSpring(reducedMotion),
                                label = "key_card_color"
                            )
                            val keyCardCorner by animateDpAsState(
                                targetValue = if (isSelected) 18.dp else 12.dp,
                                animationSpec = papyrionExpressiveSpring(reducedMotion),
                                label = "key_card_corner"
                            )
                            Surface(
                                onClick = {
                                    haptic.tick()
                                    onSelectPersonalApiKey(entry.id)
                                },
                                color = keyCardColor,
                                shape = RoundedCornerShape(keyCardCorner),
                                border = if (isSelected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressScale(0.97f)
                                    .testTag("saved_api_key_${idx + 1}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = {
                                            haptic.tick()
                                            onSelectPersonalApiKey(entry.id)
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = entry.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onTertiaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            if (isSelected) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "Default",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onTertiary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = entry.maskedKey,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            haptic.reject()
                                            onRemovePersonalApiKey(entry.id)
                                        },
                                        modifier = Modifier.testTag("remove_api_key_${idx + 1}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Remove ${entry.label}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }

                Text(
                    text = if (hasPersonalKeys) "Add Another API Key" else "Add Your API Key",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = newKeyLabelDraft,
                    onValueChange = { newKeyLabelDraft = it },
                    label = { Text("Key label (optional)") },
                    placeholder = { Text("e.g. Primary Key, Backup Key") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("personal_api_key_label_input")
                )

                OutlinedTextField(
                    value = newKeyDraft,
                    onValueChange = { newKeyDraft = it },
                    label = { Text("API Key") },
                    placeholder = { Text("Paste key (stays strictly on this device)") },
                    singleLine = true,
                    visualTransformation = if (showNewApiKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showNewApiKey = !showNewApiKey }) {
                            Icon(
                                imageVector = if (showNewApiKey) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = if (showNewApiKey) "Hide API key" else "Show API key"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("personal_api_key_input")
                )

                Button(
                    onClick = {
                        haptic.confirm()
                        val keyToSave = newKeyDraft
                        val labelToSave = newKeyLabelDraft
                        newKeyDraft = ""
                        newKeyLabelDraft = ""
                        onAddPersonalApiKey(labelToSave, keyToSave)
                    },
                    enabled = newKeyDraft.trim().isNotBlank() && !isRefreshingModels,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .pressScale(0.96f)
                        .testTag("save_personal_key_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (hasPersonalKeys) "Add & Verify Backup Key" else "Save & Unlock Personal Tiers")
                }

                Text(
                    text = "Stored only locally on this device and never uploaded or synced to Cloud Sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TierOptionCard(
    tier: PapyrionAiTier,
    isSelected: Boolean,
    isHighlightedPersonal: Boolean,
    reducedMotion: Boolean,
    onSelect: () -> Unit
) {
    val haptic = rememberPapyrionHaptics()
    var isDetailsExpanded by remember(tier.id) { mutableStateOf(false) }

    val cardColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer
            isHighlightedPersonal -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = papyrionCalmSpring(reducedMotion),
        label = "tier_card_color"
    )
    val cardCorner by animateDpAsState(
        targetValue = if (isSelected) 18.dp else 12.dp,
        animationSpec = papyrionExpressiveSpring(reducedMotion),
        label = "tier_card_corner"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (isDetailsExpanded) 180f else 0f,
        animationSpec = papyrionCalmSpring(reducedMotion),
        label = "tier_chevron_rotation"
    )

    Surface(
        onClick = onSelect,
        color = cardColor,
        shape = RoundedCornerShape(cardCorner),
        border = when {
            isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            isHighlightedPersonal -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            else -> null
        },
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(0.97f)
            .testTag("ai_tier_option_${tier.id}")
    ) {
        Column(
            modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = isSelected,
                    onClick = onSelect
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = tier.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isHighlightedPersonal || isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        haptic.tick()
                        isDetailsExpanded = !isDetailsExpanded
                    },
                    modifier = Modifier.testTag("toggle_tier_details_${tier.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = if (isDetailsExpanded) {
                            "Hide details for ${tier.displayName}"
                        } else {
                            "Show details for ${tier.displayName}"
                        },
                        tint = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isDetailsExpanded,
                enter = expandVertically(papyrionCalmSpring(reducedMotion)) + fadeIn(),
                exit = shrinkVertically(papyrionCalmSpring(reducedMotion)) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 52.dp, end = 14.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = when (tier.rank) {
                                AiTierRank.ADVANCED -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                AiTierRank.BALANCED -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                AiTierRank.FAST -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = tier.rank.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (isHighlightedPersonal) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiary,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Your Key",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = tier.capabilityLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    Text(
                        text = tier.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSelected) {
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

@Composable
private fun EngineSectionCard(
    title: String,
    icon: ImageVector,
    trailingAction: (@Composable () -> Unit)? = null,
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
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 36.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                if (trailingAction != null) {
                    trailingAction()
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            content()
        }
    }
}
