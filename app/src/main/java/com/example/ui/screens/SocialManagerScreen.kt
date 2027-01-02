package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SocialPostEntity
import com.example.engine.SocialPlatform
import com.example.engine.SocialProfile
import com.example.engine.UltronSocialManagerEngine
import com.example.ui.components.SocialPostOptionCard
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.viewmodel.JarvisViewModel

@Composable
fun SocialManagerScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val posts by viewModel.socialPosts.collectAsStateWithLifecycle()
    val session by viewModel.socialSession.collectAsStateWithLifecycle()

    val profile = remember(settings.socialProfile) { SocialProfile.fromJson(settings.socialProfile) }
    val analytics = remember(posts) { UltronSocialManagerEngine.calculateAnalytics(posts) }

    var selectedPlatform by remember(settings.socialLastPlatform) {
        mutableStateOf(SocialPlatform.fromName(settings.socialLastPlatform))
    }
    var topicDraft by remember { mutableStateOf("") }
    var showProfileDialog by remember { mutableStateOf(false) }
    var statsPostTarget by remember { mutableStateOf<SocialPostEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("social_manager_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("social_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = tokens.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "SOCIAL MANAGER",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary
                )
                Text(
                    profile.chipLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = { showProfileDialog = true },
                modifier = Modifier.testTag("social_edit_profile_btn")
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Profile")
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Platform selector + topic input + generate
            item {
                Surface(
                    shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(18.dp)),
                    color = tokens.surface,
                    border = BorderStroke(tokens.borderThickness, tokens.primary.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SocialPlatform.entries.forEach { plat ->
                                val active = plat == selectedPlatform
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (active) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) tokens.primary else tokens.border),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clickable {
                                            selectedPlatform = plat
                                            viewModel.updateSettings { it.copy(socialLastPlatform = plat.name) }
                                        }
                                        .testTag("social_platform_${plat.name.lowercase()}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            plat.displayName,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (active) tokens.primary else tokens.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = topicDraft,
                            onValueChange = { topicDraft = it },
                            singleLine = true,
                            placeholder = { Text("Topic (optional, e.g. Android battery tips)") },
                            modifier = Modifier.fillMaxWidth().testTag("social_topic_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.generateSocialPostPack(
                                        platform = selectedPlatform,
                                        topic = topicDraft.trim(),
                                        goal = profile.goal
                                    )
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("social_generate_btn")
                            ) {
                                if (session.isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = tokens.surface)
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("3 Viral Posts")
                            }
                            OutlinedButton(
                                onClick = { viewModel.sendUserMessage("next post er idea dao ${selectedPlatform.displayName}") },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ideas")
                            }
                            OutlinedButton(
                                onClick = { viewModel.sendUserMessage("hashtag banao ${topicDraft.ifBlank { profile.niche }}") },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Tag, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Research summary + 3 generated option cards
            session.research?.let { res ->
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.surfaceElevated,
                        border = BorderStroke(1.dp, tokens.secondary.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("RESEARCH BRIEF (3 BULLETS)", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = tokens.secondary)
                            Text("• ${res.trendingBullet}", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                            Text("• ${res.historyBullet}", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                            Text("• ${res.avoidBullet}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                        }
                    }
                }
            }

            items(session.options, key = { "opt_${it.id}_${it.hook.hashCode()}" }) { opt ->
                SocialPostOptionCard(
                    option = opt,
                    onUseThis = { viewModel.useSocialPostOption(session.platform, opt) },
                    onRegenerate = { viewModel.generateSocialPostPack(session.platform, session.topic, session.goal) },
                    onTranslate = { viewModel.translateSocialOption(opt) },
                    onCopy = { viewModel.copySocialCaption(opt.fullCaptionText) }
                )
            }

            // Analytics card with Reach Bar Chart
            item {
                Surface(
                    shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(18.dp)),
                    color = tokens.surface,
                    border = BorderStroke(tokens.borderThickness, tokens.success.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("social_analytics_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Analytics, contentDescription = null, tint = tokens.success, modifier = Modifier.size(18.dp))
                                Text("PERFORMANCE & INSIGHTS", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = tokens.textPrimary)
                            }
                            Text("Avg ${analytics.avgReach} reach", style = MaterialTheme.typography.labelSmall, color = tokens.success)
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AnalyticsStatTile("Posts", analytics.totalPosts.toString(), Modifier.weight(1f))
                            AnalyticsStatTile("Total Reach", analytics.totalReach.toString(), Modifier.weight(1f))
                            AnalyticsStatTile("Likes", analytics.totalLikes.toString(), Modifier.weight(1f))
                        }

                        // Reach bar chart
                        val chartPosts = posts.take(7).reversed()
                        if (chartPosts.isNotEmpty()) {
                            val maxReach = chartPosts.maxOf { it.reach }.coerceAtLeast(1)
                            val barColor = tokens.primary
                            val trackColor = tokens.border.copy(alpha = 0.3f)
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(74.dp)
                                    .padding(top = 4.dp)
                            ) {
                                val slotWidth = size.width / chartPosts.size.coerceAtLeast(1)
                                val barWidth = (slotWidth * 0.56f).coerceAtLeast(10f)
                                chartPosts.forEachIndexed { idx, post ->
                                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                                    drawRoundRect(
                                        color = trackColor,
                                        topLeft = Offset(x, 0f),
                                        size = Size(barWidth, size.height),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                    val ratio = (post.reach.toFloat() / maxReach.toFloat()).coerceIn(0.06f, 1f)
                                    val bh = size.height * ratio
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(x, size.height - bh),
                                        size = Size(barWidth, bh),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                }
                            }
                        }

                        Text("Best hashtag: ${analytics.bestHashtag}", style = MaterialTheme.typography.bodySmall, color = tokens.primary)
                        Text("Best time: ${analytics.bestPostingTime}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                        Text("Next suggestion: ${analytics.nextPostSuggestion}", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Daily stats reminder", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                            Switch(
                                checked = settings.socialAutoReminder,
                                onCheckedChange = { enabled ->
                                    viewModel.updateSettings { it.copy(socialAutoReminder = enabled) }
                                }
                            )
                        }
                    }
                }
            }

            // Saved posts history
            item {
                Text(
                    "SAVED POSTS (${posts.size})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textSecondary
                )
            }

            if (posts.isEmpty()) {
                item {
                    Text(
                        "No posts saved yet. Generate your first viral pack above or ask Ultron in chat: \"Facebook-e giye ekta viral post koro\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            } else {
                items(posts, key = { it.id }) { post ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.surfaceElevated,
                        border = BorderStroke(1.dp, tokens.border.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${post.platform} · ${post.status}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (post.status == "POSTED") tokens.success else tokens.warning
                                )
                                Text("Score ${post.viralScore}", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                            }
                            Text(post.hook, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("Reach ${post.reach} · Likes ${post.likes} · Comments ${post.comments} · Shares ${post.shares}", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { statsPostTarget = post }) {
                                    Text("Log Stats")
                                }
                                TextButton(onClick = {
                                    viewModel.generateSocialPostPack(
                                        SocialPlatform.fromName(post.platform),
                                        post.topic.ifBlank { post.hook.take(40) },
                                        profile.goal
                                    )
                                }) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Rewrite")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        SocialProfileDialog(
            initial = profile,
            onDismiss = { showProfileDialog = false },
            onSave = { updated ->
                viewModel.updateSettings { it.copy(socialProfile = updated.toJson()) }
                showProfileDialog = false
            }
        )
    }

    statsPostTarget?.let { target ->
        SocialStatsLogDialog(
            post = target,
            onDismiss = { statsPostTarget = null },
            onSave = { reach, likes, comments, shares, url ->
                viewModel.updateSocialPostStats(target.id, reach, likes, comments, shares, url)
                statsPostTarget = null
            }
        )
    }
}

@Composable
private fun AnalyticsStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val tokens = LocalUltronThemeTokens.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = tokens.surfaceElevated,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = tokens.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
        }
    }
}

@Composable
private fun SocialProfileDialog(
    initial: SocialProfile,
    onDismiss: () -> Unit,
    onSave: (SocialProfile) -> Unit
) {
    var name by remember { mutableStateOf(initial.pageName) }
    var link by remember { mutableStateOf(initial.pageLink) }
    var niche by remember { mutableStateOf(initial.niche) }
    var audience by remember { mutableStateOf(initial.audience) }
    var tone by remember { mutableStateOf(initial.tone) }
    var language by remember { mutableStateOf(initial.language) }
    var goal by remember { mutableStateOf(initial.goal) }
    var frequency by remember { mutableStateOf(initial.frequency) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Brand Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Page / Account name") }, singleLine = true)
                OutlinedTextField(value = link, onValueChange = { link = it }, label = { Text("Page link (optional)") }, singleLine = true)
                OutlinedTextField(value = niche, onValueChange = { niche = it }, label = { Text("Niche / Topic") }, singleLine = true)
                OutlinedTextField(value = audience, onValueChange = { audience = it }, label = { Text("Target audience") }, singleLine = true)
                OutlinedTextField(value = tone, onValueChange = { tone = it }, label = { Text("Tone (funny/informative/etc.)") }, singleLine = true)
                OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Language (Banglish/Bangla/English/Hindi)") }, singleLine = true)
                OutlinedTextField(value = goal, onValueChange = { goal = it }, label = { Text("Goal (reach/sales/followers)") }, singleLine = true)
                OutlinedTextField(value = frequency, onValueChange = { frequency = it }, label = { Text("Posting frequency") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    SocialProfile(
                        pageName = name.trim(),
                        pageLink = link.trim(),
                        niche = niche.trim(),
                        audience = audience.trim(),
                        tone = tone.trim().ifBlank { "informative" },
                        language = language.trim().ifBlank { "Banglish" },
                        goal = goal.trim().ifBlank { "reach" },
                        frequency = frequency.trim().ifBlank { "3x/week" },
                        skipped = false
                    )
                )
            }) { Text("Save Profile") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SocialStatsLogDialog(
    post: SocialPostEntity,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int, Int, String) -> Unit
) {
    var reach by remember { mutableStateOf(post.reach.toString()) }
    var likes by remember { mutableStateOf(post.likes.toString()) }
    var comments by remember { mutableStateOf(post.comments.toString()) }
    var shares by remember { mutableStateOf(post.shares.toString()) }
    var url by remember { mutableStateOf(post.postUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Post Performance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = reach, onValueChange = { reach = it.filter(Char::isDigit) }, label = { Text("Reach") }, singleLine = true)
                OutlinedTextField(value = likes, onValueChange = { likes = it.filter(Char::isDigit) }, label = { Text("Likes") }, singleLine = true)
                OutlinedTextField(value = comments, onValueChange = { comments = it.filter(Char::isDigit) }, label = { Text("Comments") }, singleLine = true)
                OutlinedTextField(value = shares, onValueChange = { shares = it.filter(Char::isDigit) }, label = { Text("Shares") }, singleLine = true)
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Post link (optional)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    reach.toIntOrNull() ?: 0,
                    likes.toIntOrNull() ?: 0,
                    comments.toIntOrNull() ?: 0,
                    shares.toIntOrNull() ?: 0,
                    url.trim()
                )
            }) { Text("Save Stats") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
