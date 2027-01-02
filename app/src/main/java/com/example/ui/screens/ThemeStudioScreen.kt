package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.UltronOptionChipRow
import com.example.ui.components.UltronScaleCard
import com.example.ui.components.UltronSettingsSectionHeader
import com.example.ui.components.UltronTopBar
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronExperienceMode
import com.example.ui.theme.UltronModeBundle
import com.example.ui.theme.UltronPanelStyle
import com.example.ui.theme.UltronThemeLibrary
import com.example.ui.theme.UltronThemeSpec
import com.example.viewmodel.JarvisViewModel

@Composable
fun ThemeStudioScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tokens = LocalUltronThemeTokens.current

    val customThemes = remember(settings.customThemesJson) {
        UltronThemeSpec.deserializeList(settings.customThemesJson)
    }
    val currentSpec = remember(settings.hudTheme, settings.activeThemeJson, customThemes) {
        if (settings.activeThemeJson.isNotBlank()) {
            UltronThemeSpec.deserialize(
                settings.activeThemeJson,
                UltronThemeLibrary.resolveById(settings.hudTheme, customThemes)
            )
        } else {
            UltronThemeLibrary.resolveById(settings.hudTheme, customThemes)
        }
    }
    val activeMode = remember(settings.activeExperienceMode) {
        UltronExperienceMode.fromId(settings.activeExperienceMode)
    }

    var draftSpec by remember(currentSpec.id) { mutableStateOf(currentSpec) }
    var draftRadius by remember(currentSpec.id) { mutableFloatStateOf(currentSpec.cornerRadiusDp.coerceIn(0f, 28f)) }
    var draftThemeMode by remember(settings.themeMode) { mutableStateOf(settings.themeMode) }
    var draftFontSize by remember(settings.fontSizePreset) { mutableStateOf(settings.fontSizePreset) }
    var draftAnimLevel by remember(settings.animationLevel) { mutableStateOf(settings.animationLevel) }
    var draftBgStyle by remember(settings.backgroundStyle) { mutableStateOf(settings.backgroundStyle) }
    var draftPanelStyle by remember(settings.panelStyle) { mutableStateOf(settings.panelStyle) }
    var draftGlassBlur by remember(settings.glassBlurEnabled) { mutableStateOf(settings.glassBlurEnabled) }

    var showSaveCustomDialog by remember { mutableStateOf(false) }
    var customNameInput by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<UltronThemeSpec?>(null) }
    var renameInput by remember { mutableStateOf("") }

    val customAccents = remember {
        listOf(
            0xFF4F8CFFL to "Arc Blue",
            0xFF8FE9FFL to "Ice Cyan",
            0xFF38BDF8L to "JARVIS Blue",
            0xFFFF4D5AL to "Crimson",
            0xFFC8D4E3L to "Platinum",
            0xFF8B7CFFL to "Quantum Purple",
            0xFF6B8BB8L to "Graphite Blue",
            0xFF2ECC71L to "Emerald",
            0xFFFFB020L to "Amber",
            0xFFFFFFFFL to "White"
        )
    }

    if (showSaveCustomDialog) {
        AlertDialog(
            onDismissRequest = { showSaveCustomDialog = false },
            containerColor = tokens.surfaceElevated,
            title = { Text("Save Custom Theme", color = tokens.textPrimary) },
            text = {
                OutlinedTextField(
                    value = customNameInput,
                    onValueChange = { customNameInput = it.take(32) },
                    label = { Text("Theme name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_theme_name_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = customNameInput.trim().ifBlank { "${draftSpec.name} Custom" }
                        val saved = draftSpec.copy(
                            id = "CUSTOM_${System.currentTimeMillis()}",
                            name = name,
                            isBuiltIn = false,
                            cornerRadiusDp = draftRadius
                        )
                        viewModel.saveCustomTheme(saved)
                        showSaveCustomDialog = false
                        customNameInput = ""
                    },
                    modifier = Modifier.testTag("custom_theme_save_confirm")
                ) { Text("Save", color = tokens.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveCustomDialog = false }) { Text("Cancel", color = tokens.textSecondary) }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = tokens.surfaceElevated,
            title = { Text("Rename Theme", color = tokens.textPrimary) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it.take(32) },
                    label = { Text("New name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_theme_rename_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameCustomTheme(target.id, renameInput)
                        renameTarget = null
                    },
                    modifier = Modifier.testTag("custom_theme_rename_confirm")
                ) { Text("Rename", color = tokens.primary) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = tokens.textSecondary) }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Theme Studio",
            subtitle = "JARVIS & ULTRON modes, ${UltronThemeLibrary.ALL_BUILT_IN.size} presets & custom tokens",
            onBack = onBack,
            rightIcon = Icons.Default.RestartAlt,
            rightContentDescription = "Reset default theme",
            onRightClick = {
                draftSpec = UltronThemeLibrary.ARC_REACTOR_CYAN
                draftRadius = UltronThemeLibrary.ARC_REACTOR_CYAN.cornerRadiusDp
                draftThemeMode = "DARK"
                draftFontSize = "MEDIUM"
                draftAnimLevel = "NORMAL"
                draftBgStyle = "GRADIENT"
                draftPanelStyle = UltronPanelStyle.GLASS_TRANSLUCENT.id
                draftGlassBlur = true
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ONE-TAP MODE BUNDLES (JARVIS vs ULTRON)
            UltronSettingsSectionHeader("Experience Mode")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UltronExperienceMode.entries.forEach { mode ->
                    val selected = activeMode == mode
                    val rawBundle = if (mode == UltronExperienceMode.JARVIS) settings.jarvisModeBundleJson else settings.ultronModeBundleJson
                    val bundle = UltronModeBundle.deserialize(rawBundle, mode)
                    val modeAccent = if (mode == UltronExperienceMode.JARVIS) Color(0xFF4F8CFF) else Color(0xFFFF4D5A)
                    UltronScaleCard(
                        onClick = { viewModel.applyExperienceMode(mode) },
                        selected = selected,
                        borderColor = if (selected) modeAccent.copy(alpha = 0.85f) else tokens.borderSubtleHairline,
                        containerColor = tokens.surface,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("experience_mode_${mode.id.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                mode.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.textPrimary
                            )
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = "Active mode", tint = modeAccent, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            mode.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Saved: ${bundle.themeId.replace('_', ' ')}",
                            style = MaterialTheme.typography.labelSmall,
                            color = modeAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // LIVE PREVIEW CARD + CONTRAST WARNING
            UltronSettingsSectionHeader("Live Preview")
            val previewShape = RoundedCornerShape(draftRadius.dp)
            val previewPrimary = draftSpec.primaryColor
            val previewBg = if (draftThemeMode == "LIGHT" && !draftSpec.isLightTheme) {
                UltronThemeLibrary.ICE_WHITE.surfaceColor
            } else draftSpec.surfaceColor
            val rawContrast = UltronThemeSpec.contrastRatio(draftSpec.textPrimaryColor, previewBg)
            val lowContrast = rawContrast < 4.5f
            val previewText = UltronThemeSpec.ensureReadableOn(draftSpec.textPrimaryColor, previewBg)
            val contrastLabel = "Contrast %.1f:1".format(rawContrast)
            val contrastColor = if (!lowContrast) tokens.success else tokens.error

            Surface(
                shape = previewShape,
                color = previewBg.copy(alpha = if (draftGlassBlur) 0.92f else 1.0f),
                border = BorderStroke(1.dp, previewPrimary.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_studio_live_preview")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(previewPrimary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Palette, null, tint = previewPrimary, modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text(draftSpec.name, style = MaterialTheme.typography.titleMedium, color = previewText)
                                Text(
                                    "Radius ${draftRadius.toInt()}dp • $draftBgStyle • ${UltronPanelStyle.fromId(draftPanelStyle).label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = previewText.copy(alpha = 0.65f)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = contrastColor.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, contrastColor.copy(alpha = 0.4f))
                        ) {
                            Text(
                                contrastLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = contrastColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (lowContrast) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(tokens.error.copy(alpha = 0.12f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("theme_contrast_warning")
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = "Low contrast warning", tint = tokens.error, modifier = Modifier.size(16.dp))
                            Text(
                                "Text contrast is below 4.5:1 — readable ink will be enforced automatically.",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.error
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        draftSpec.swatchColors().forEach { c ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(c)
                                    .border(0.5.dp, previewText.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }

            // 8 SIGNATURE PRESETS
            UltronSettingsSectionHeader("Signature Presets (8)")
            ThemeGridSection(
                themes = UltronThemeLibrary.FINAL_EIGHT,
                selectedId = draftSpec.id,
                tagPrefix = "final_theme",
                onSelect = { spec ->
                    draftSpec = spec
                    draftRadius = spec.cornerRadiusDp.coerceIn(14f, 18f)
                    draftThemeMode = if (spec.isLightTheme) "LIGHT" else "DARK"
                }
            )

            // 4 PROFESSIONAL FILM-ACCURATE PALETTES
            UltronSettingsSectionHeader("Professional Palettes (4)")
            ThemeGridSection(
                themes = UltronThemeLibrary.PROFESSIONAL_FOUR,
                selectedId = draftSpec.id,
                tagPrefix = "pro_theme",
                onSelect = { spec ->
                    draftSpec = spec
                    draftRadius = spec.cornerRadiusDp.coerceIn(14f, 18f)
                    draftThemeMode = if (spec.isLightTheme) "LIGHT" else "DARK"
                }
            )

            // 10 FLAGSHIP THEMES GALLERY
            UltronSettingsSectionHeader("Additional Themes (10)")
            ThemeGridSection(
                themes = UltronThemeLibrary.FLAGSHIP_TEN,
                selectedId = draftSpec.id,
                tagPrefix = "flagship_theme",
                onSelect = { spec ->
                    draftSpec = spec
                    draftRadius = spec.cornerRadiusDp.coerceIn(0f, 28f)
                    draftThemeMode = if (spec.isLightTheme) "LIGHT" else "DARK"
                    if (spec.id == "NEON_GRID") draftBgStyle = "GRID"
                    if (spec.id == "GLASS_FROST") draftGlassBlur = true
                }
            )

            // CUSTOM THEMES CRUD MANAGER
            UltronSettingsSectionHeader("Custom Themes (${customThemes.size})")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        customNameInput = ""
                        showSaveCustomDialog = true
                    },
                    shape = RoundedCornerShape(tokens.cornerRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.surfaceElevated,
                        contentColor = tokens.textPrimary
                    ),
                    border = BorderStroke(1.dp, tokens.borderSubtleHairline),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("custom_theme_save_new_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save As New", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { viewModel.duplicateTheme(draftSpec) },
                    shape = RoundedCornerShape(tokens.cornerRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.surfaceElevated,
                        contentColor = tokens.textPrimary
                    ),
                    border = BorderStroke(1.dp, tokens.borderSubtleHairline),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("custom_theme_duplicate_btn")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Duplicate", style = MaterialTheme.typography.labelLarge)
                }
            }
            if (customThemes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    customThemes.forEach { custom ->
                        val active = draftSpec.id == custom.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = tokens.surface,
                            border = BorderStroke(1.dp, if (active) custom.primaryColor else tokens.borderSubtleHairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    draftSpec = custom
                                    draftRadius = custom.cornerRadiusDp.coerceIn(0f, 28f)
                                    draftThemeMode = if (custom.isLightTheme) "LIGHT" else "DARK"
                                }
                                .testTag("custom_theme_item_${custom.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(custom.primaryColor)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    custom.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        renameInput = custom.name
                                        renameTarget = custom
                                    },
                                    modifier = Modifier.testTag("custom_theme_rename_${custom.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Rename ${custom.name}", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { viewModel.deleteCustomTheme(custom.id) },
                                    modifier = Modifier.testTag("custom_theme_delete_${custom.id}")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete ${custom.name}", tint = tokens.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // APPEARANCE & PANEL STYLE
            UltronSettingsSectionHeader("Appearance Mode")
            UltronOptionChipRow(
                options = listOf("SYSTEM" to "System", "DARK" to "Dark", "LIGHT" to "Light"),
                selectedId = draftThemeMode,
                onSelect = { draftThemeMode = it },
                testTagPrefix = "theme_mode"
            )

            UltronSettingsSectionHeader("Panel Style")
            UltronOptionChipRow(
                options = UltronPanelStyle.entries.map { it.id to it.label },
                selectedId = draftPanelStyle,
                onSelect = { draftPanelStyle = it },
                testTagPrefix = "panel_style"
            )

            // CUSTOM ACCENT COLOR
            UltronSettingsSectionHeader("Custom Accent Color")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                customAccents.forEach { (hex, label) ->
                    val active = (draftSpec.primaryHex and 0xFFFFFFL) == (hex and 0xFFFFFFL)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(hex.toInt()))
                            .border(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) tokens.textPrimary else tokens.border,
                                shape = CircleShape
                            )
                            .clickable {
                                draftSpec = draftSpec.copy(
                                    id = "CUSTOM_${draftSpec.id.removePrefix("CUSTOM_")}",
                                    isBuiltIn = false,
                                    primaryHex = hex,
                                    glowHex = hex,
                                    borderHex = (0x66L shl 24) or (hex and 0xFFFFFFL),
                                    reactorCoreHex = hex
                                )
                            }
                            .testTag("accent_swatch_${label.lowercase().replace(' ', '_')}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (active) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = label,
                                tint = UltronThemeSpec.ensureReadableOn(Color(0xFF05080F), Color(hex.toInt())),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // CORNER RADIUS (0 - 28dp)
            UltronSettingsSectionHeader("Corner Radius • ${draftRadius.toInt()} dp")
            Slider(
                value = draftRadius,
                onValueChange = { draftRadius = it },
                valueRange = 0f..28f,
                colors = SliderDefaults.colors(thumbColor = tokens.primary, activeTrackColor = tokens.primary),
                modifier = Modifier.testTag("theme_radius_slider")
            )

            // FONT SIZE / ANIMATION / BACKGROUND
            UltronSettingsSectionHeader("Font Size")
            UltronOptionChipRow(
                options = listOf("SMALL" to "Small", "MEDIUM" to "Medium", "LARGE" to "Large"),
                selectedId = draftFontSize,
                onSelect = { draftFontSize = it },
                testTagPrefix = "font_size"
            )

            UltronSettingsSectionHeader("Animation Level")
            UltronOptionChipRow(
                options = listOf("OFF" to "Off", "NORMAL" to "Normal", "FULL" to "Full"),
                selectedId = draftAnimLevel,
                onSelect = { draftAnimLevel = it },
                testTagPrefix = "anim_level"
            )

            UltronSettingsSectionHeader("Background Style")
            UltronOptionChipRow(
                options = listOf("SOLID" to "Solid", "GRADIENT" to "Gradient", "GRID" to "Grid", "PHOTO" to "Photo"),
                selectedId = draftBgStyle,
                onSelect = { draftBgStyle = it },
                testTagPrefix = "bg_style"
            )

            // GLASS BLUR TOGGLE (honest API 31+ status)
            Surface(
                shape = RoundedCornerShape(tokens.cornerRadius),
                color = tokens.surface,
                border = BorderStroke(1.dp, tokens.borderSubtleHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Glass Blur Effect",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = tokens.textPrimary
                        )
                        Text(
                            if (tokens.blurSupported) "Real blur enabled on Android 12+ glass panels"
                            else "This Android version uses translucent glass fill fallback",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textMuted
                        )
                    }
                    Switch(
                        checked = draftGlassBlur,
                        onCheckedChange = { draftGlassBlur = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = tokens.primary),
                        modifier = Modifier.testTag("theme_glass_blur_switch")
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // SAVE & APPLY BUTTON
            Button(
                onClick = {
                    val savedSpec = draftSpec.copy(cornerRadiusDp = draftRadius)
                    viewModel.setPanelStyle(draftPanelStyle)
                    viewModel.updateSettings {
                        it.copy(
                            hudTheme = savedSpec.id,
                            activeThemeJson = savedSpec.serialize(),
                            themeMode = draftThemeMode,
                            fontSizePreset = draftFontSize,
                            animationLevel = draftAnimLevel,
                            reducedMotion = draftAnimLevel == "OFF",
                            backgroundStyle = draftBgStyle,
                            panelStyle = draftPanelStyle,
                            glassBlurEnabled = draftGlassBlur
                        )
                    }
                    viewModel.showBanner("Theme saved: ${savedSpec.name}")
                },
                shape = RoundedCornerShape(tokens.cornerRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("theme_studio_save_btn")
            ) {
                Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save & Apply Theme", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ThemeGridSection(
    themes: List<UltronThemeSpec>,
    selectedId: String,
    tagPrefix: String,
    onSelect: (UltronThemeSpec) -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        themes.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { spec ->
                    val selected = selectedId == spec.id
                    UltronScaleCard(
                        onClick = { onSelect(spec) },
                        selected = selected,
                        borderColor = if (selected) spec.primaryColor.copy(alpha = 0.85f) else tokens.borderSubtleHairline,
                        containerColor = spec.surfaceColor,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("${tagPrefix}_${spec.id.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                spec.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = spec.textPrimaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(Icons.Default.Check, "Selected", tint = spec.primaryColor, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            spec.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = spec.textMutedColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            spec.swatchColors().forEach { sw ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(sw)
                                        .border(0.5.dp, spec.textPrimaryColor.copy(alpha = 0.14f), RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
