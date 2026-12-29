package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ArcReactorConfig
import com.example.engine.ArcReactorPowerState
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.ThemeAnimationStyle
import com.example.ui.theme.ThemeCategory
import com.example.ui.theme.ThemeMaterial
import com.example.ui.theme.UltronThemeLibrary
import com.example.ui.theme.UltronThemeSpec
import com.example.ui.theme.WallpaperFitMode
import com.example.ui.theme.WallpaperPreset

private enum class ThemeFilterTab(val label: String) {
    ALL("All (20+)"),
    FAVORITES("Favourites"),
    RECENTS("Recents"),
    FUTURISTIC("Futuristic"),
    PROFESSIONAL("Pro"),
    ENERGY("Energy"),
    CUSTOM("Custom")
}

/**
 * Full-featured ULTRON Theme Studio:
 * - Live miniature preview of Desktop + Floating Window + Taskbar + Arc Reactor
 * - Search + category/favourite/recent filtering across all 20 built-in & custom themes
 * - One-tap Apply, Duplicate, Rename, Delete, Favourite, Import/Export JSON, Reset
 * - Independent Avatar Environment & Arc Reactor sync toggles
 * - Material style, Animation style, Wallpaper library + Device Photo picker
 * - Fine-grained visual customization sliders with per-section reset
 */
@Composable
fun UltronThemeStudioCard(
    activeTheme: UltronThemeSpec,
    customThemes: List<UltronThemeSpec>,
    favoriteIds: Set<String>,
    recentIds: List<String>,
    syncAvatar: Boolean,
    syncReactor: Boolean,
    onApplyTheme: (UltronThemeSpec) -> Unit,
    onSaveCustomTheme: (UltronThemeSpec) -> Unit,
    onDuplicateTheme: (UltronThemeSpec) -> Unit,
    onRenameCustomTheme: (String, String) -> Unit,
    onDeleteCustomTheme: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onImportJson: (String) -> Boolean,
    onExportJson: () -> String,
    onResetDefault: () -> Unit,
    onSetSyncAvatar: (Boolean) -> Unit,
    onSetSyncReactor: (Boolean) -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalUltronThemeTokens.current
    var draft by remember(activeTheme.id, activeTheme.name) { mutableStateOf(activeTheme) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(ThemeFilterTab.ALL) }
    var customName by remember(draft.id) { mutableStateOf(draft.name) }
    var importBuffer by remember { mutableStateOf("") }
    var showFineTuning by remember { mutableStateOf(false) }

    val wallpaperPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val updated = draft.copy(
                wallpaperPreset = WallpaperPreset.CUSTOM_URI,
                customWallpaperUri = uri.toString()
            )
            draft = updated
            onApplyTheme(updated)
            onStatusMessage("Custom wallpaper applied.")
        }
    }

    val allThemes = remember(customThemes) {
        UltronThemeLibrary.ALL_BUILT_IN + customThemes
    }
    val filteredThemes = remember(allThemes, searchQuery, activeFilter, favoriteIds, recentIds) {
        val q = searchQuery.trim().lowercase()
        val base = when (activeFilter) {
            ThemeFilterTab.ALL -> allThemes
            ThemeFilterTab.FAVORITES -> allThemes.filter { it.id in favoriteIds }
            ThemeFilterTab.RECENTS -> recentIds.mapNotNull { id -> allThemes.firstOrNull { it.id == id } }
            ThemeFilterTab.FUTURISTIC -> allThemes.filter { it.category == ThemeCategory.FUTURISTIC }
            ThemeFilterTab.PROFESSIONAL -> allThemes.filter { it.category == ThemeCategory.PROFESSIONAL }
            ThemeFilterTab.ENERGY -> allThemes.filter { it.category == ThemeCategory.ENERGY }
            ThemeFilterTab.CUSTOM -> customThemes
        }
        if (q.isBlank()) base
        else base.filter {
            it.name.lowercase().contains(q) ||
                it.subtitle.lowercase().contains(q) ||
                it.material.label.lowercase().contains(q)
        }
    }

    HudGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ultron_theme_studio_card"),
        borderColor = tokens.primary.copy(alpha = 0.72f)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("ULTRON THEME STUDIO (${allThemes.size} THEMES)", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                Text(
                    "${draft.name} • ${draft.material.label} • ${draft.animationStyle.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(
                label = if (draft.isLightTheme) "LIGHT OS" else "DARK OS",
                color = tokens.primary
            )
        }

        Spacer(Modifier.height(10.dp))

        // Live Miniature OS Preview (Desktop + Floating Window + Taskbar + Arc Reactor)
        val previewShape = RoundedCornerShape(draft.cornerRadiusDp.coerceIn(4f, 20f).dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(draft.backgroundColor, draft.secondaryBgColor)))
                .border(draft.borderThicknessDp.dp, draft.borderColor, RoundedCornerShape(12.dp))
        ) {
            // Mini floating window preview
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp, bottom = 22.dp)
                    .width(172.dp)
                    .height(78.dp)
                    .clip(previewShape)
                    .background(draft.surfaceColor.copy(alpha = draft.windowTransparency))
                    .border(draft.borderThicknessDp.dp, draft.primaryColor.copy(alpha = 0.75f), previewShape)
                    .padding(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            draft.name.take(18),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = draft.textPrimaryColor,
                            maxLines = 1
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(draft.secondaryColor))
                            Box(Modifier.size(6.dp).clip(CircleShape).background(draft.primaryColor))
                        }
                    }
                    Text(
                        "Material: ${draft.material.label}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = draft.textSecondaryColor
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .height(16.dp)
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(draft.primaryColor.copy(alpha = 0.25f))
                                .border(0.8.dp, draft.primaryColor, RoundedCornerShape(4.dp))
                        )
                        Box(
                            modifier = Modifier
                                .height(16.dp)
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(draft.secondaryColor.copy(alpha = 0.25f))
                        )
                    }
                }
            }

            // Live synced Arc Reactor preview inside desktop preview
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp, bottom = 18.dp)
                    .size(72.dp),
                contentAlignment = Alignment.Center
            ) {
                UltronArcReactorCanvas(
                    config = ArcReactorConfig.DEFAULT.copy(
                        coreColorHex = draft.reactorCoreHex,
                        ringColorHex = draft.reactorRingHex,
                        glowIntensity = draft.glowIntensity.coerceIn(0.4f, 1.3f)
                    ),
                    powerState = ArcReactorPowerState.ACTIVE,
                    modifier = Modifier.size(68.dp)
                )
            }

            // Mini taskbar preview
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(draft.backgroundColor.copy(alpha = draft.taskbarOpacity))
                    .border(0.6.dp, draft.borderColor.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ULTRON OS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = draft.primaryColor)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(draft.primaryColor))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(draft.secondaryColor))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(draft.accentColor))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = tokens.primary) },
            placeholder = { Text("Search 20+ themes or materials...", color = tokens.textMuted) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_search_input"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = tokens.primary,
                unfocusedBorderColor = tokens.border,
                focusedTextColor = tokens.textPrimary,
                unfocusedTextColor = tokens.textPrimary
            )
        )

        Spacer(Modifier.height(8.dp))

        // Category / Favourite / Recent filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ThemeFilterTab.entries.forEach { tab ->
                val selected = activeFilter == tab
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { activeFilter = tab }
                        .testTag("theme_filter_${tab.name}"),
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                    border = BorderStroke(1.dp, if (selected) tokens.primary else tokens.border)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(tab.label, style = MaterialTheme.typography.labelSmall, color = if (selected) tokens.textPrimary else tokens.textSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Scrollable Gallery of Themes
        if (filteredThemes.isEmpty()) {
            Text("No themes match this filter yet.", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted, modifier = Modifier.padding(vertical = 8.dp))
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filteredThemes.forEach { spec ->
                    val isSelected = draft.id == spec.id
                    val isFav = spec.id in favoriteIds
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 148.dp, max = 168.dp)
                            .clickable {
                                draft = spec
                                onApplyTheme(spec)
                            }
                            .testTag("theme_card_${spec.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = spec.surfaceColor,
                        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) spec.primaryColor else spec.borderColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.primaryColor))
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.secondaryColor))
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.accentColor))
                                }
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clickable { onToggleFavorite(spec.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                        contentDescription = "Favourite ${spec.name}",
                                        tint = if (isFav) Color(0xFFFFD54F) else spec.textMutedColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                spec.name,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = spec.textPrimaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${spec.category.label} • ${spec.material.label}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = spec.primaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!spec.isBuiltIn) {
                                Text(
                                    "DELETE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFF5252),
                                    modifier = Modifier.clickable { onDeleteCustomTheme(spec.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Independent Avatar & Arc Reactor sync switches
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Sync Avatar Lighting & Eye Color", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                Text("Turn off to preserve custom avatar look", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
            }
            Switch(
                checked = syncAvatar,
                onCheckedChange = onSetSyncAvatar,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = tokens.primary)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Sync Arc Reactor Colors", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                Text("Turn off to keep your Reactor Studio palette", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
            }
            Switch(
                checked = syncReactor,
                onCheckedChange = onSetSyncReactor,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = tokens.primary)
            )
        }

        Spacer(Modifier.height(8.dp))

        // Material & Animation identity pickers
        Text("SURFACE MATERIAL", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ThemeMaterial.entries.forEach { mat ->
                val sel = draft.material == mat
                Surface(
                    modifier = Modifier.height(48.dp).clickable { draft = draft.copy(material = mat) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (sel) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                    border = BorderStroke(1.dp, if (sel) tokens.primary else tokens.border)
                ) {
                    Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(mat.label, style = MaterialTheme.typography.labelSmall, color = if (sel) tokens.textPrimary else tokens.textSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("ANIMATION IDENTITY", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ThemeAnimationStyle.entries.forEach { anim ->
                val sel = draft.animationStyle == anim
                Surface(
                    modifier = Modifier.height(48.dp).clickable { draft = draft.copy(animationStyle = anim) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (sel) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                    border = BorderStroke(1.dp, if (sel) tokens.primary else tokens.border)
                ) {
                    Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(anim.label, style = MaterialTheme.typography.labelSmall, color = if (sel) tokens.textPrimary else tokens.textSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        // Wallpaper library + Device Photo Picker
        Text("WALLPAPER & BACKGROUND ENGINE", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WallpaperPreset.entries.forEach { wp ->
                val sel = draft.wallpaperPreset == wp
                Surface(
                    modifier = Modifier.height(48.dp).clickable {
                        if (wp == WallpaperPreset.CUSTOM_URI) {
                            wallpaperPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } else {
                            draft = draft.copy(wallpaperPreset = wp)
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = if (sel) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                    border = BorderStroke(1.dp, if (sel) tokens.primary else tokens.border)
                ) {
                    Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(wp.label, style = MaterialTheme.typography.labelSmall, color = if (sel) tokens.textPrimary else tokens.textSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WallpaperFitMode.entries.forEach { fit ->
                val sel = draft.wallpaperFit == fit
                Surface(
                    modifier = Modifier.weight(1f).height(48.dp).clickable { draft = draft.copy(wallpaperFit = fit) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (sel) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                    border = BorderStroke(1.dp, if (sel) tokens.primary else tokens.border)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(fit.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (sel) tokens.textPrimary else tokens.textSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        // Toggle fine-grained sliders panel (keeps Settings fast and scannable!)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable { showFineTuning = !showFineTuning }
                .testTag("theme_toggle_finetune_btn"),
            shape = RoundedCornerShape(10.dp),
            color = tokens.surfaceElevated,
            border = BorderStroke(1.dp, tokens.border)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    if (showFineTuning) "HIDE FINE-GRAINED CUSTOMIZATION" else "OPEN FINE-GRAINED CUSTOMIZATION (COLORS & SLIDERS)",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary
                )
            }
        }

        if (showFineTuning) {
            Spacer(Modifier.height(8.dp))
            ThemeColorSwatchRow("PRIMARY COLOUR", draft.primaryHex, tokens.textSecondary) { draft = draft.copy(primaryHex = it, borderHex = (it and 0x00FFFFFFL) or 0x62000000L, glowHex = it) }
            ThemeColorSwatchRow("SECONDARY COLOUR", draft.secondaryHex, tokens.textSecondary) { draft = draft.copy(secondaryHex = it) }
            ThemeColorSwatchRow("ACCENT COLOUR", draft.accentHex, tokens.textSecondary) { draft = draft.copy(accentHex = it) }

            ThemeSlider("Wallpaper Brightness", "${(draft.wallpaperBrightness * 100).toInt()}%", draft.wallpaperBrightness, 0.1f..1f, tokens.primary, tokens.textSecondary) { draft = draft.copy(wallpaperBrightness = it) }
            ThemeSlider("Wallpaper Dark Overlay", "${(draft.wallpaperOverlayAlpha * 100).toInt()}%", draft.wallpaperOverlayAlpha, 0f..0.92f, tokens.primary, tokens.textSecondary) { draft = draft.copy(wallpaperOverlayAlpha = it) }
            ThemeSlider("Wallpaper Blur (Android 12+)", "${(draft.wallpaperBlur * 16).toInt()} dp", draft.wallpaperBlur, 0f..1f, tokens.primary, tokens.textSecondary) { draft = draft.copy(wallpaperBlur = it) }
            ThemeSlider("Surface Opacity", "${(draft.surfaceOpacity * 100).toInt()}%", draft.surfaceOpacity, 0.35f..1f, tokens.primary, tokens.textSecondary) { draft = draft.copy(surfaceOpacity = it) }
            ThemeSlider("Window Opacity", "${(draft.windowTransparency * 100).toInt()}%", draft.windowTransparency, 0.45f..1f, tokens.primary, tokens.textSecondary) { draft = draft.copy(windowTransparency = it) }
            ThemeSlider("Taskbar Opacity", "${(draft.taskbarOpacity * 100).toInt()}%", draft.taskbarOpacity, 0.45f..1f, tokens.primary, tokens.textSecondary) { draft = draft.copy(taskbarOpacity = it) }
            ThemeSlider("Border Thickness", "${"%.1f".format(draft.borderThicknessDp)} dp", draft.borderThicknessDp, 0.5f..2.5f, tokens.primary, tokens.textSecondary) { draft = draft.copy(borderThicknessDp = it) }
            ThemeSlider("Corner Radius", "${draft.cornerRadiusDp.toInt()} dp", draft.cornerRadiusDp, 4f..24f, tokens.primary, tokens.textSecondary) { draft = draft.copy(cornerRadiusDp = it) }
            ThemeSlider("Glow Intensity", "${(draft.glowIntensity * 100).toInt()}%", draft.glowIntensity, 0f..1.4f, tokens.primary, tokens.textSecondary) { draft = draft.copy(glowIntensity = it) }
            ThemeSlider("Shadow Intensity", "${(draft.shadowIntensity * 100).toInt()}%", draft.shadowIntensity, 0f..1f, tokens.primary, tokens.textSecondary) { draft = draft.copy(shadowIntensity = it) }
            ThemeSlider("Animation Speed", "${"%.1f".format(draft.animationSpeed)}x", draft.animationSpeed, 0.2f..2.2f, tokens.primary, tokens.textSecondary) { draft = draft.copy(animationSpeed = it) }
            ThemeSlider("Particle Density", "${(draft.particleDensity * 100).toInt()}%", draft.particleDensity, 0f..1f, tokens.primary, tokens.textSecondary) { draft = draft.copy(particleDensity = it) }
            ThemeSlider("Font Scale", "${(draft.fontScale * 100).toInt()}%", draft.fontScale, 0.85f..1.20f, tokens.primary, tokens.textSecondary) { draft = draft.copy(fontScale = it) }
            ThemeSlider("Icon Scale", "${(draft.iconScale * 100).toInt()}%", draft.iconScale, 0.85f..1.25f, tokens.primary, tokens.textSecondary) { draft = draft.copy(iconScale = it) }
            ThemeSlider("UI Padding", "${draft.uiSpacingDp.toInt()} dp", draft.uiSpacingDp, 6f..20f, tokens.primary, tokens.textSecondary) { draft = draft.copy(uiSpacingDp = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "LIGHT FONT", 1 to "REGULAR", 2 to "MEDIUM/BOLD").forEach { (lvl, lbl) ->
                    val active = draft.fontWeightLevel == lvl
                    Surface(
                        modifier = Modifier.weight(1f).height(48.dp).clickable { draft = draft.copy(fontWeightLevel = lvl) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                        border = BorderStroke(1.dp, if (active) tokens.primary else tokens.border)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (active) tokens.textPrimary else tokens.textSecondary)
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                    draft = UltronThemeLibrary.resolveById(draft.id, customThemes)
                },
                shape = RoundedCornerShape(8.dp),
                color = tokens.surfaceElevated,
                border = BorderStroke(1.dp, tokens.border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("RESET SLIDERS FOR THIS THEME", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Custom name + Rename / Save Custom
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = customName,
                onValueChange = { customName = it },
                label = { Text("Theme Name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            if (!draft.isBuiltIn) {
                Surface(
                    modifier = Modifier.height(48.dp).clickable { onRenameCustomTheme(draft.id, customName) },
                    shape = RoundedCornerShape(8.dp),
                    color = tokens.surfaceElevated,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text("RENAME", style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Primary action row
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable { onApplyTheme(draft) }
                    .testTag("theme_apply_btn"),
                shape = RoundedCornerShape(10.dp),
                color = tokens.primary.copy(alpha = 0.24f),
                border = BorderStroke(1.dp, tokens.primary)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("APPLY THEME", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = tokens.textPrimary)
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable { onSaveCustomTheme(draft.copy(name = customName.ifBlank { "${draft.name} Custom" })) }
                    .testTag("theme_save_custom_btn"),
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF00E6A8).copy(alpha = 0.18f),
                border = BorderStroke(1.dp, Color(0xFF00E6A8))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("SAVE CUSTOM", style = MaterialTheme.typography.labelSmall, color = Color(0xFF00E6A8))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                modifier = Modifier.weight(1f).height(48.dp).clickable { onDuplicateTheme(draft) },
                shape = RoundedCornerShape(10.dp),
                color = tokens.surfaceElevated,
                border = BorderStroke(1.dp, tokens.border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("DUPLICATE", style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                }
            }
            Surface(
                modifier = Modifier.weight(1f).height(48.dp).clickable {
                    val json = onExportJson()
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("ULTRON Theme JSON", json))
                    importBuffer = json
                    onStatusMessage("Theme JSON copied to clipboard.")
                },
                shape = RoundedCornerShape(10.dp),
                color = tokens.surfaceElevated,
                border = BorderStroke(1.dp, tokens.border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("EXPORT JSON", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                }
            }
            Surface(
                modifier = Modifier.weight(1f).height(48.dp).clickable {
                    draft = UltronThemeLibrary.ULTRON_SIGNATURE
                    onResetDefault()
                },
                shape = RoundedCornerShape(10.dp),
                color = tokens.surfaceElevated,
                border = BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.7f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("RESET", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF5252))
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = importBuffer,
                onValueChange = { importBuffer = it },
                placeholder = { Text("Paste Theme JSON to import...", color = tokens.textMuted) },
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
            Surface(
                modifier = Modifier
                    .height(48.dp)
                    .clickable {
                        val ok = onImportJson(importBuffer)
                        onStatusMessage(if (ok) "Theme JSON imported & applied." else "Invalid theme JSON format.")
                    },
                shape = RoundedCornerShape(8.dp),
                color = tokens.primary.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, tokens.primary)
            ) {
                Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text("IMPORT", style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun ThemeColorSwatchRow(
    label: String,
    selectedHex: Long,
    labelColor: Color,
    onSelect: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = labelColor)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            UltronThemeSpec.BUILT_IN_COLOR_SWATCHES.forEach { (_, hex) ->
                val sel = selectedHex == hex
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onSelect(hex) },
                    shape = CircleShape,
                    color = Color(hex.toInt()),
                    border = BorderStroke(if (sel) 3.dp else 1.dp, if (sel) Color.White else Color.Gray.copy(alpha = 0.4f))
                ) {}
            }
        }
    }
}

@Composable
private fun ThemeSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    labelColor: Color,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = labelColor)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = accent)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
    }
}
