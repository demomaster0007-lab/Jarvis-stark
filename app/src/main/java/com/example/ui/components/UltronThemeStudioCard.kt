package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ArcReactorConfig
import com.example.engine.ArcReactorPowerState
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.ThemeAnimationStyle
import com.example.ui.theme.ThemeCategory
import com.example.ui.theme.ThemeMaterial
import com.example.ui.theme.UltronCrimson
import com.example.ui.theme.UltronThemeLibrary
import com.example.ui.theme.UltronThemeSpec
import com.example.ui.theme.WallpaperFitMode
import com.example.ui.theme.WallpaperPreset

private enum class ThemeFilterTab(val label: String) {
    ALL("All (24+)"),
    FAVORITES("Favourites"),
    RECENTS("Recents"),
    WINDOWS("Windows"),
    FUTURISTIC("Futuristic"),
    PROFESSIONAL("Pro"),
    ENERGY("Energy"),
    CUSTOM("Custom")
}

private data class FlagshipMoodPreset(
    val label: String,
    val spec: UltronThemeSpec
)

/**
 * Studio-grade ULTRON Theme Studio:
 * - High-craft live miniature OS preview (procedural grid, desktop icons, glass window, Arc Reactor, taskbar)
 * - Live WCAG luminance contrast analyzer with 1-tap auto-fix
 * - Live design-token palette strip with exact hex codes
 * - 1-tap flagship mood presets + searchable category/favourite/recent gallery
 * - Independent Avatar Lighting & Arc Reactor palette sync toggles
 * - Material, animation, wallpaper & fine-grained sliders + JSON import/export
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
    val flagshipPresets = remember {
        listOf(
            FlagshipMoodPreset("ULTRON", UltronThemeLibrary.ULTRON_SIGNATURE),
            FlagshipMoodPreset("PRIME", UltronThemeLibrary.CRIMSON_REACTOR),
            FlagshipMoodPreset("STARK LAB", UltronThemeLibrary.STARK_INSPIRED),
            FlagshipMoodPreset("WIN 11", UltronThemeLibrary.WINDOWS_11_DARK),
            FlagshipMoodPreset("OBSIDIAN", UltronThemeLibrary.OBSIDIAN_BLACK),
            FlagshipMoodPreset("ARCTIC", UltronThemeLibrary.ARCTIC_WHITE)
        )
    }
    val filteredThemes = remember(allThemes, searchQuery, activeFilter, favoriteIds, recentIds) {
        val q = searchQuery.trim().lowercase()
        val base = when (activeFilter) {
            ThemeFilterTab.ALL -> allThemes
            ThemeFilterTab.FAVORITES -> allThemes.filter { it.id in favoriteIds }
            ThemeFilterTab.RECENTS -> recentIds.mapNotNull { id -> allThemes.firstOrNull { it.id == id } }
            ThemeFilterTab.WINDOWS -> allThemes.filter { it.category == ThemeCategory.WINDOWS }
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

    val contrast = remember(draft.textPrimaryHex, draft.surfaceHex) {
        UltronThemeSpec.contrastRatio(draft.textPrimaryColor, draft.surfaceColor)
    }
    val contrastBadgeLabel = when {
        contrast >= 7.0f -> "AAA ${"%.1f".format(contrast)}:1"
        contrast >= 4.5f -> "AA ${"%.1f".format(contrast)}:1"
        else -> "LOW ${"%.1f".format(contrast)}:1"
    }
    val contrastColor = when {
        contrast >= 7.0f -> JarvisEmerald
        contrast >= 4.5f -> JarvisAmber
        else -> UltronCrimson
    }
    val hasUnsavedChanges = draft != activeTheme

    HudGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ultron_theme_studio_card"),
        borderColor = tokens.primary.copy(alpha = 0.72f)
    ) {
        // Studio Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tokens.primary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.55f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(20.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "ULTRON THEME STUDIO (${allThemes.size} THEMES)",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${draft.name} • ${draft.material.label} • ${draft.animationStyle.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            StatusPill(
                label = if (draft.isLightTheme) "LIGHT OS" else "DARK OS",
                color = tokens.primary
            )
        }

        Spacer(Modifier.height(10.dp))

        // Live Studio Workstation Preview
        StudioWorkstationPreview(draft = draft)

        Spacer(Modifier.height(8.dp))

        // Live Token Palette Strip + WCAG Contrast Score
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tokens.surfaceElevated.copy(alpha = 0.8f),
            border = BorderStroke(1.dp, tokens.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("TOKEN PALETTE & READABILITY", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                        StatusPill(label = contrastBadgeLabel, color = contrastColor)
                    }
                    if (contrast < 4.5f) {
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable {
                                    val fixed = UltronThemeSpec.ensureReadableOn(draft.textPrimaryColor, draft.surfaceColor)
                                    val fixedHex = fixed.toArgb().toLong() and 0xFFFFFFFFL
                                    draft = draft.copy(textPrimaryHex = fixedHex)
                                    onStatusMessage("Contrast auto-corrected for sharp readability.")
                                }
                                .testTag("theme_autofix_contrast_btn"),
                            shape = RoundedCornerShape(8.dp),
                            color = contrastColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, contrastColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = "Auto-fix contrast", tint = contrastColor, modifier = Modifier.size(14.dp))
                                Text("AUTO-FIX", style = MaterialTheme.typography.labelSmall, color = contrastColor)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TokenSwatchChip("PRI", draft.primaryHex, Modifier.weight(1f))
                    TokenSwatchChip("SEC", draft.secondaryHex, Modifier.weight(1f))
                    TokenSwatchChip("ACC", draft.accentHex, Modifier.weight(1f))
                    TokenSwatchChip("SRF", draft.surfaceHex, Modifier.weight(1f))
                    TokenSwatchChip("TXT", draft.textPrimaryHex, Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 1-Tap Flagship Mood Presets
        Text("FLAGSHIP PRESETS", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            flagshipPresets.forEach { preset ->
                val isSelected = draft.id == preset.spec.id
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable {
                            draft = preset.spec
                            onApplyTheme(preset.spec)
                        }
                        .testTag("theme_flagship_${preset.spec.id}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) preset.spec.primaryColor.copy(alpha = 0.24f) else preset.spec.surfaceColor,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) preset.spec.primaryColor else preset.spec.borderColor
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(preset.spec.primaryColor)
                        )
                        Text(
                            preset.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = preset.spec.textPrimaryColor
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = tokens.primary) },
            placeholder = { Text("Search ${allThemes.size} themes or materials...", color = tokens.textMuted) },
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

        // Upgraded Studio Theme Gallery Cards
        if (filteredThemes.isEmpty()) {
            Text("No themes match this filter yet.", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted, modifier = Modifier.padding(vertical = 8.dp))
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                filteredThemes.forEach { spec ->
                    val isSelected = draft.id == spec.id
                    val isFav = spec.id in favoriteIds
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 166.dp, max = 186.dp)
                            .clickable {
                                draft = spec
                                onApplyTheme(spec)
                            }
                            .testTag("theme_card_${spec.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = spec.surfaceColor,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) spec.primaryColor else spec.borderColor
                        ),
                        shadowElevation = if (isSelected) 6.dp else 1.dp
                    ) {
                        Column {
                            // Material gradient mini-banner
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                spec.backgroundColor,
                                                spec.secondaryBgColor,
                                                spec.primaryColor.copy(alpha = 0.42f)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.align(Alignment.CenterStart),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(Modifier.size(11.dp).clip(CircleShape).background(spec.primaryColor))
                                    Box(Modifier.size(11.dp).clip(CircleShape).background(spec.secondaryColor))
                                    Box(Modifier.size(11.dp).clip(CircleShape).background(spec.accentColor))
                                }
                                if (isSelected) {
                                    Surface(
                                        modifier = Modifier.align(Alignment.CenterEnd),
                                        shape = RoundedCornerShape(6.dp),
                                        color = spec.primaryColor
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = "Active",
                                                tint = UltronThemeSpec.ensureReadableOn(Color.Black, spec.primaryColor),
                                                modifier = Modifier.size(10.dp)
                                            )
                                            Text(
                                                "ACTIVE",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                                color = UltronThemeSpec.ensureReadableOn(Color.Black, spec.primaryColor)
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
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
                                    }
                                    // Full 48.dp touch target for accessibility
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clickable { onToggleFavorite(spec.id) }
                                            .testTag("theme_fav_${spec.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                            contentDescription = "Favourite ${spec.name}",
                                            tint = if (isFav) JarvisAmber else spec.textMutedColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    spec.subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = spec.textSecondaryColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(end = 6.dp, bottom = 2.dp)
                                )
                                if (!spec.isBuiltIn) {
                                    Text(
                                        "DELETE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = UltronCrimson,
                                        modifier = Modifier
                                            .clickable { onDeleteCustomTheme(spec.id) }
                                            .padding(vertical = 4.dp)
                                    )
                                }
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
                    if (showFineTuning) "HIDE PRO TUNING (COLORS & SLIDERS)" else "OPEN PRO TUNING (COLORS, GLASS & MOTION)",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary
                )
            }
        }

        if (showFineTuning) {
            Spacer(Modifier.height(8.dp))
            ThemeColorSwatchRow("PRIMARY COLOUR", draft.primaryHex, tokens.textSecondary) {
                draft = draft.copy(primaryHex = it, borderHex = (it and 0x00FFFFFFL) or 0x62000000L, glowHex = it)
            }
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

        // Custom name + Rename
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
                color = if (hasUnsavedChanges) tokens.primary.copy(alpha = 0.34f) else tokens.primary.copy(alpha = 0.22f),
                border = BorderStroke(if (hasUnsavedChanges) 1.6.dp else 1.dp, tokens.primary)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        if (hasUnsavedChanges) "APPLY CHANGES" else "APPLY THEME",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable { onSaveCustomTheme(draft.copy(name = customName.ifBlank { "${draft.name} Custom" })) }
                    .testTag("theme_save_custom_btn"),
                shape = RoundedCornerShape(10.dp),
                color = JarvisEmerald.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, JarvisEmerald)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("SAVE CUSTOM", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = JarvisEmerald)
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
                border = BorderStroke(1.dp, UltronCrimson.copy(alpha = 0.7f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("RESET", style = MaterialTheme.typography.labelSmall, color = UltronCrimson)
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
private fun StudioWorkstationPreview(draft: UltronThemeSpec) {
    val previewShape = RoundedCornerShape(draft.cornerRadiusDp.coerceIn(4f, 20f).dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(152.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        draft.backgroundColor,
                        draft.secondaryBgColor,
                        draft.backgroundColor
                    )
                )
            )
            .border(draft.borderThicknessDp.dp, draft.borderColor, RoundedCornerShape(14.dp))
    ) {
        // Subtle procedural HUD grid / ambient glow backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridStep = 22.dp.toPx()
            val gridColor = draft.primaryColor.copy(alpha = (0.09f * draft.particleDensity.coerceIn(0.2f, 1f)))
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += gridStep
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += gridStep
            }
            // Ambient glow behind Arc Reactor
            drawCircle(
                color = draft.glowColor.copy(alpha = (0.20f * draft.glowIntensity).coerceIn(0f, 0.35f)),
                radius = 60.dp.toPx(),
                center = Offset(size.width - 52.dp.toPx(), size.height * 0.44f)
            )
        }

        // Mini desktop icon dock column (left edge)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(draft.primaryColor, draft.secondaryColor, draft.accentColor).forEach { tint ->
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(draft.surfaceColor.copy(alpha = 0.85f))
                        .border(0.8.dp, tint.copy(alpha = 0.85f), RoundedCornerShape(5.dp))
                )
            }
        }

        // Mini floating glass window preview (center)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 38.dp, bottom = 22.dp)
                .width(196.dp)
                .height(92.dp)
                .clip(previewShape)
                .background(draft.surfaceColor.copy(alpha = draft.windowTransparency))
                .border(draft.borderThicknessDp.dp, draft.primaryColor.copy(alpha = 0.82f), previewShape)
                .padding(9.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                        Box(Modifier.size(6.dp).clip(CircleShape).background(draft.accentColor))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(draft.secondaryColor))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(draft.primaryColor))
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Aa",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = when (draft.fontWeightLevel) {
                                0 -> FontWeight.Light
                                2 -> FontWeight.Bold
                                else -> FontWeight.Medium
                            }
                        ),
                        color = draft.primaryColor
                    )
                    Column {
                        Text(
                            draft.material.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                            color = draft.textPrimaryColor
                        )
                        Text(
                            "${draft.cornerRadiusDp.toInt()}dp • ${(draft.surfaceOpacity * 100).toInt()}% glass",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = draft.textSecondaryColor
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .height(14.dp)
                            .weight(1.3f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(draft.primaryColor.copy(alpha = 0.25f))
                            .border(0.8.dp, draft.primaryColor, RoundedCornerShape(4.dp))
                    )
                    Box(
                        modifier = Modifier
                            .height(14.dp)
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(draft.secondaryColor.copy(alpha = 0.28f))
                    )
                    Box(
                        modifier = Modifier
                            .height(14.dp)
                            .weight(0.6f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(draft.accentColor.copy(alpha = 0.35f))
                    )
                }
            }
        }

        // Live synced Arc Reactor preview
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp, bottom = 22.dp)
                .size(76.dp),
            contentAlignment = Alignment.Center
        ) {
            UltronArcReactorCanvas(
                config = ArcReactorConfig.DEFAULT.copy(
                    coreColorHex = draft.reactorCoreHex,
                    ringColorHex = draft.reactorRingHex,
                    glowIntensity = draft.glowIntensity.coerceIn(0.4f, 1.3f)
                ),
                powerState = ArcReactorPowerState.ACTIVE,
                modifier = Modifier.size(72.dp)
            )
        }

        // Mini Taskbar Preview
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(28.dp)
                .background(draft.backgroundColor.copy(alpha = draft.taskbarOpacity))
                .border(0.6.dp, draft.borderColor.copy(alpha = 0.55f))
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "ULTRON OS",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                color = draft.primaryColor
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(draft.primaryColor))
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(draft.secondaryColor))
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(draft.accentColor))
            }
            Text(
                "19:15",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontFamily = FontFamily.Monospace),
                color = draft.textSecondaryColor
            )
        }
    }
}

@Composable
private fun TokenSwatchChip(
    code: String,
    hex: Long,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color(hex.toInt()))
                .border(0.6.dp, tokens.border, RoundedCornerShape(5.dp))
        )
        Text(
            code,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
            color = tokens.textSecondary
        )
        Text(
            UltronThemeSpec.formatHex(hex),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp, fontFamily = FontFamily.Monospace),
            color = tokens.textMuted,
            maxLines = 1
        )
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
