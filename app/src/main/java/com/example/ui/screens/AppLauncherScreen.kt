package com.example.ui.screens

import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.FreeformCompatCategory
import com.example.engine.InstalledAppInfo
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.SectionHeaderText
import com.example.ui.components.StatusPill
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class AppFilterTab(val label: String) {
    ALL("ALL"),
    SYSTEM("SYSTEM"),
    USER("USER"),
    FREEFORM("FREEFORM"),
    RESTRICTED("RESTRICTED")
}

@Composable
fun AppLauncherScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val apps by viewModel.installedApps.collectAsStateWithLifecycle()
    val frequent by viewModel.frequentApps.collectAsStateWithLifecycle()
    val compatRecords by viewModel.freeformCompatRecords.collectAsStateWithLifecycle()
    val deviceCaps by viewModel.deviceFreeformCaps.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(AppFilterTab.ALL) }
    val defaultRoles = remember(apps) { viewModel.appLauncher.inspectDefaultRoles() }

    LaunchedEffect(Unit) {
        viewModel.refreshFreeformCapabilities()
    }

    val filtered = remember(apps, query, activeFilter, compatRecords) {
        apps.filter { app ->
            val matchesQuery = query.isBlank() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true) ||
                app.category.label.contains(query, ignoreCase = true)
            val rec = compatRecords[app.packageName]
            val matchesFilter = when (activeFilter) {
                AppFilterTab.ALL -> true
                AppFilterTab.SYSTEM -> app.isSystemApp
                AppFilterTab.USER -> !app.isSystemApp
                AppFilterTab.FREEFORM -> rec?.category == FreeformCompatCategory.A_NATIVE_FREEFORM || app.supportsMultiWindowManifest
                AppFilterTab.RESTRICTED -> rec?.category == FreeformCompatCategory.C_UNSUPPORTED || !app.supportsMultiWindowManifest
            }
            matchesQuery && matchesFilter
        }
    }

    val systemCount = remember(apps) { apps.count { it.isSystemApp } }
    val freeformReadyCount = remember(apps, compatRecords) {
        apps.count { it.supportsMultiWindowManifest || compatRecords[it.packageName]?.category == FreeformCompatCategory.A_NATIVE_FREEFORM }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val cols = when {
            maxWidth >= 800.dp -> 3
            maxWidth >= 600.dp -> 2
            else -> 1
        }
        val compactHeight = maxHeight < 520.dp

        Column(modifier = Modifier.fillMaxSize()) {
            HudSubScreenHeader(
                title = "Universal App Launcher",
                subtitle = "${apps.size} apps • $systemCount system • $freeformReadyCount multi-window ready",
                onBack = onBack,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val report = viewModel.buildFreeformCompatReportText()
                                viewModel.deviceController.copyToClipboard("ULTRON Freeform Report", report)
                                viewModel.showBanner("Copied Category A/B/C compatibility report.")
                            },
                            modifier = Modifier.testTag("copy_compat_report_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy compatibility report", tint = JarvisEmerald)
                        }
                        IconButton(onClick = {
                            viewModel.refreshFreeformCapabilities()
                            viewModel.loadInstalledApps()
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh apps", tint = JarvisCyan)
                        }
                    }
                }
            )

            // Device Freeform Capability Banner + Default Role Handlers
            HudGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("freeform_caps_card"),
                borderColor = if (deviceCaps.canAttemptNativeFreeform) JarvisEmerald.copy(alpha = 0.55f) else JarvisAmber.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (deviceCaps.canAttemptNativeFreeform) "FREEFORM LAUNCH READY" else "ENABLE DEVELOPER FREEFORM",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (deviceCaps.canAttemptNativeFreeform) JarvisEmerald else JarvisAmber
                        )
                        Text(
                            text = deviceCaps.summaryText,
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                viewModel.appLauncher.openSystemSettings(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                            }
                            .testTag("open_dev_options_btn"),
                        shape = RoundedCornerShape(8.dp),
                        color = JarvisCyan.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, JarvisBorderBright)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text("DEV OPTIONS", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                        }
                    }
                }
                if (defaultRoles.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        defaultRoles.forEach { (role, handler) ->
                            StatusPill(label = "$role: $handler", color = JarvisIce)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = JarvisCyan) },
                placeholder = { Text("Search apps, categories, web, or YouTube...", color = JarvisTextMuted) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .testTag("app_search_input"),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JarvisCyan,
                    unfocusedBorderColor = JarvisBorderSubtle,
                    focusedContainerColor = JarvisGlass,
                    unfocusedContainerColor = JarvisGlass,
                    focusedTextColor = JarvisArcWhite,
                    unfocusedTextColor = JarvisTextPrimary
                )
            )

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppFilterTab.entries.forEach { tab ->
                    val active = activeFilter == tab
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { activeFilter = tab }
                            .testTag("app_filter_${tab.name.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisCyan else JarvisBorderSubtle)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text(tab.label, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextMuted)
                        }
                    }
                }
            }

            if (query.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f).height(48.dp).clickable { viewModel.appLauncher.searchWeb(query) },
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, JarvisBorderBright)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("WEB SEARCH", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f).height(48.dp).clickable { viewModel.appLauncher.searchYouTube(query) },
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("YOUTUBE", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                        }
                    }
                }
            }

            if (frequent.isNotEmpty() && query.isBlank() && activeFilter == AppFilterTab.ALL) {
                Spacer(Modifier.height(if (compactHeight) 4.dp else 8.dp))
                SectionHeaderText("Frequently Launched", Modifier.padding(horizontal = 4.dp))
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    frequent.forEach { entry ->
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable {
                                    viewModel.launchAppInFloatingMode(InstalledAppInfo(entry.packageName, entry.appLabel))
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.45f))
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text("${entry.appLabel} (${entry.launchCount})", style = MaterialTheme.typography.labelMedium, color = JarvisArcWhite)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (compactHeight) 4.dp else 8.dp))
            SectionHeaderText("Installed Applications (${filtered.size})", Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(4.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
            ) {
                gridItems(filtered, key = { it.packageName }) { app ->
                    val rec = compatRecords[app.packageName]
                    val (badgeText, badgeColor) = when (rec?.category) {
                        FreeformCompatCategory.A_NATIVE_FREEFORM -> "CAT A • FLOAT" to JarvisEmerald
                        FreeformCompatCategory.B_PARTIAL_ALT -> "CAT B • MULTI-WIN" to JarvisAmber
                        FreeformCompatCategory.C_UNSUPPORTED -> "CAT C • FULLSCREEN" to JarvisCoral
                        else -> if (app.supportsMultiWindowManifest) "MW READY" to JarvisCyan else "NON-RESIZE" to JarvisAmber
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.launchAppInFloatingMode(app) },
                        shape = RoundedCornerShape(12.dp),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, JarvisBorderSubtle)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppIconBadge(viewModel = viewModel, packageName = app.packageName, label = app.label)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = JarvisArcWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${if (app.isSystemApp) "SYS • " else ""}${app.category.label} • ${app.packageName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = JarvisTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    StatusPill(label = badgeText, color = badgeColor)
                                }
                                IconButton(
                                    onClick = { viewModel.launchAppInFloatingMode(app) },
                                    modifier = Modifier.testTag("float_app_${app.packageName}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureInPictureAlt,
                                        contentDescription = "Launch ${app.label} floating",
                                        tint = JarvisIce
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.launchApp(app) },
                                    modifier = Modifier.testTag("open_app_${app.packageName}")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Launch,
                                        contentDescription = "Open ${app.label} fullscreen",
                                        tint = JarvisCyan
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.appLauncher.openAppInfo(app.packageName) },
                                    modifier = Modifier.testTag("info_app_${app.packageName}")
                                ) {
                                    Icon(Icons.Default.Info, contentDescription = "App Info ${app.label}", tint = JarvisTextMuted)
                                }
                                IconButton(
                                    onClick = { viewModel.appLauncher.openPlayStore(app.packageName) },
                                    modifier = Modifier.testTag("store_app_${app.packageName}")
                                ) {
                                    Icon(Icons.Default.Storefront, contentDescription = "Play Store ${app.label}", tint = JarvisEmerald)
                                }
                                if (!app.isSystemApp) {
                                    IconButton(
                                        onClick = { viewModel.appLauncher.requestUninstall(app.packageName) },
                                        modifier = Modifier.testTag("uninstall_app_${app.packageName}")
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Uninstall ${app.label}", tint = JarvisCoral)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIconBadge(viewModel: JarvisViewModel, packageName: String, label: String) {
    var bmp by remember(packageName) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(packageName) {
        bmp = withContext(Dispatchers.IO) {
            runCatching {
                viewModel.appLauncher.loadAppIcon(packageName)?.toBitmap(width = 72, height = 72)
            }.getOrNull()
        }
    }
    val localBmp = bmp
    if (localBmp != null) {
        Image(
            bitmap = localBmp.asImageBitmap(),
            contentDescription = "$label icon",
            modifier = Modifier.size(36.dp)
        )
    } else {
        Icon(
            imageVector = Icons.Default.Apps,
            contentDescription = "$label icon",
            tint = JarvisCyan,
            modifier = Modifier.size(32.dp)
        )
    }
}
