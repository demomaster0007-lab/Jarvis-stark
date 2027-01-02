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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.toArgb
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

    val currentSpec = remember(settings.hudTheme, settings.activeThemeJson, settings.customThemesJson) {
        val customs = UltronThemeSpec.deserializeList(settings.customThemesJson)
        if (settings.activeThemeJson.isNotBlank()) {
            UltronThemeSpec.deserialize(settings.activeThemeJson, UltronThemeLibrary.resolveById(settings.hudTheme, customs))
        } else {
            UltronThemeLibrary.resolveById(settings.hudTheme, customs)
        }
    }

    var draftSpec by remember(currentSpec.id) { mutableStateOf(currentSpec) }
    var draftRadius by remember(currentSpec.id) { mutableFloatStateOf(currentSpec.cornerRadiusDp.coerceIn(0f, 28f)) }
    var draftThemeMode by remember(settings.themeMode) { mutableStateOf(settings.themeMode) }
    var draftFontSize by remember(settings.fontSizePreset) { mutableStateOf(settings.fontSizePreset) }
    var draftAnimLevel by remember(settings.animationLevel) { mutableStateOf(settings.animationLevel) }
    var draftBgStyle by remember(settings.backgroundStyle) { mutableStateOf(settings.backgroundStyle) }
    var draftGlassBlur by remember(settings.glassBlurEnabled) { mutableStateOf(settings.glassBlurEnabled) }

    val customAccents = remember {
        listOf(
            0xFF00E5FF to "Cyan",
            0xFFA8F5FF to "Ice",
            0xFFFF2D55 to "Crimson",
            0xFFA855F7 to "Violet",
            0xFF2EF2A4 to "Mint",
            0xFFFFB300 to "Amber",
            0xFFFF2A85 to "Neon Pink",
            0xFF3B82F6 to "Royal Blue",
            0xFFFFFFFF to "White",
            0xFF10B981 to "Emerald"
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Theme Studio",
            subtitle = "10 themes, live preview & custom tokens",
            onBack = onBack,
            rightIcon = Icons.Default.RestartAlt,
            rightContentDescription = "Reset default theme",
            onRightClick = {
                draftSpec = UltronThemeLibrary.ULTRON_OBSIDIAN
                draftRadius = UltronThemeLibrary.ULTRON_OBSIDIAN.cornerRadiusDp
                draftThemeMode = "DARK"
                draftFontSize = "MEDIUM"
                draftAnimLevel = "NORMAL"
                draftBgStyle = "GRADIENT"
                draftGlassBlur = true
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LIVE PREVIEW CARD
            UltronSettingsSectionHeader("Live Preview")
            val previewShape = RoundedCornerShape(draftRadius.dp)
            val previewPrimary = draftSpec.primaryColor
            val previewBg = if (draftThemeMode == "LIGHT" && !draftSpec.isLightTheme) {
                UltronThemeLibrary.PAPER_LIGHT.surfaceColor
            } else draftSpec.surfaceColor
            val previewText = UltronThemeSpec.ensureReadableOn(draftSpec.textPrimaryColor, previewBg)
            Surface(
                shape = previewShape,
                color = previewBg.copy(alpha = if (draftGlassBlur) 0.86f else 1.0f),
                border = BorderStroke(1.5.dp, previewPrimary.copy(alpha = 0.72f)),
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
                                    .clip(CircleShape)
                                    .background(previewPrimary.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Palette, null, tint = previewPrimary, modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text(draftSpec.name, style = MaterialTheme.typography.titleMedium, color = previewText)
                                Text(
                                    "Radius ${draftRadius.toInt()}dp • $draftBgStyle • Blur ${if (draftGlassBlur) "ON" else "OFF"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = previewText.copy(alpha = 0.72f)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(draftRadius.coerceAtMost(14f).dp),
                            color = previewPrimary
                        ) {
                            Text(
                                "PREVIEW",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = UltronThemeSpec.ensureReadableOn(Color(0xFF04080E), previewPrimary),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        draftSpec.swatchColors().forEach { c ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(c)
                                    .border(0.5.dp, previewText.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                            )
                        }
                    }
                }
            }

            // 10 FLAGSHIP THEMES GALLERY
            UltronSettingsSectionHeader("10 Flagship Themes")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UltronThemeLibrary.FLAGSHIP_TEN.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { spec ->
                            val selected = draftSpec.id == spec.id
                            UltronScaleCard(
                                onClick = {
                                    draftSpec = spec
                                    draftRadius = spec.cornerRadiusDp.coerceIn(0f, 28f)
                                    draftThemeMode = if (spec.isLightTheme) "LIGHT" else "DARK"
                                    if (spec.id == "NEON_GRID") draftBgStyle = "GRID"
                                    if (spec.id == "GLASS_FROST") draftGlassBlur = true
                                },
                                borderColor = if (selected) spec.primaryColor else tokens.border,
                                containerColor = spec.backgroundColor.copy(alpha = 0.96f),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("flagship_theme_${spec.id.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        spec.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = spec.textPrimaryColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Icon(Icons.Default.Check, "Selected", tint = spec.primaryColor, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(
                                    spec.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = spec.textSecondaryColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    spec.swatchColors().forEach { sw ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(14.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(sw)
                                                .border(0.5.dp, spec.textPrimaryColor.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // THEME MODE
            UltronSettingsSectionHeader("Appearance Mode")
            UltronOptionChipRow(
                options = listOf("SYSTEM" to "System", "DARK" to "Dark", "LIGHT" to "Light"),
                selectedId = draftThemeMode,
                onSelect = { draftThemeMode = it },
                testTagPrefix = "theme_mode"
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
                                width = if (active) 3.dp else 1.dp,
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
                                tint = UltronThemeSpec.ensureReadableOn(Color(0xFF05070A), Color(hex.toInt())),
                                modifier = Modifier.size(20.dp)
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

            // FONT SIZE
            UltronSettingsSectionHeader("Font Size")
            UltronOptionChipRow(
                options = listOf("SMALL" to "Small", "MEDIUM" to "Medium", "LARGE" to "Large"),
                selectedId = draftFontSize,
                onSelect = { draftFontSize = it },
                testTagPrefix = "font_size"
            )

            // ANIMATION LEVEL
            UltronSettingsSectionHeader("Animation Level")
            UltronOptionChipRow(
                options = listOf("OFF" to "Off", "NORMAL" to "Normal", "FULL" to "Full"),
                selectedId = draftAnimLevel,
                onSelect = { draftAnimLevel = it },
                testTagPrefix = "anim_level"
            )

            // BACKGROUND STYLE
            UltronSettingsSectionHeader("Background Style")
            UltronOptionChipRow(
                options = listOf("SOLID" to "Solid", "GRADIENT" to "Gradient", "GRID" to "Grid", "PHOTO" to "Photo"),
                selectedId = draftBgStyle,
                onSelect = { draftBgStyle = it },
                testTagPrefix = "bg_style"
            )

            // GLASS BLUR TOGGLE
            Surface(
                shape = RoundedCornerShape(tokens.cornerRadius),
                color = tokens.surface,
                border = BorderStroke(tokens.borderThickness, tokens.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Glass Blur Effect", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                        Text("Translucent frosted glass cards across screens", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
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
                    viewModel.updateSettings {
                        it.copy(
                            hudTheme = savedSpec.id,
                            activeThemeJson = savedSpec.serialize(),
                            themeMode = draftThemeMode,
                            fontSizePreset = draftFontSize,
                            animationLevel = draftAnimLevel,
                            reducedMotion = draftAnimLevel == "OFF",
                            backgroundStyle = draftBgStyle,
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
                Text("Save & Apply Theme", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
