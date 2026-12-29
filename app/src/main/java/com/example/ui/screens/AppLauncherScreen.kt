package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.InstalledAppInfo
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.SectionHeaderText
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.viewmodel.JarvisViewModel

@Composable
fun AppLauncherScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val apps by viewModel.installedApps.collectAsStateWithLifecycle()
    val frequent by viewModel.frequentApps.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    val filtered = remember(apps, query) {
        if (query.isBlank()) apps
        else apps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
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
                title = "App Launcher",
                subtitle = "${apps.size} launchable apps discovered",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { viewModel.loadInstalledApps() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh apps", tint = JarvisCyan)
                    }
                }
            )

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = JarvisCyan) },
                placeholder = { Text("Search apps, web, or YouTube...", color = JarvisTextMuted) },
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
                    Surface(
                        modifier = Modifier.weight(1f).height(48.dp).clickable { viewModel.appLauncher.searchImages(query) },
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("IMAGES", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                        }
                    }
                }
            }

            if (frequent.isNotEmpty() && query.isBlank()) {
                Spacer(Modifier.height(if (compactHeight) 6.dp else 10.dp))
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
                                    viewModel.launchApp(InstalledAppInfo(entry.packageName, entry.appLabel))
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

            Spacer(Modifier.height(if (compactHeight) 6.dp else 10.dp))
            SectionHeaderText("Installed Applications", Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(4.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
            ) {
                gridItems(filtered, key = { it.packageName }) { app ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.launchApp(app) },
                        shape = RoundedCornerShape(12.dp),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, JarvisBorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = JarvisArcWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { viewModel.launchAppInFloatingMode(app) },
                                modifier = Modifier.testTag("float_app_${app.packageName}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureInPictureAlt,
                                    contentDescription = "Open ${app.label} floating",
                                    tint = JarvisIce
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.Launch, contentDescription = "Launch ${app.label}", tint = JarvisCyan)
                        }
                    }
                }
            }
        }
    }
}
