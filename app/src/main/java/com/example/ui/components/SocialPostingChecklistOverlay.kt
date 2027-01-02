package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.SocialPostingFlowState
import com.example.engine.UltronSocialManagerEngine
import com.example.ui.theme.LocalUltronThemeTokens

@Composable
fun SocialPostingChecklistOverlay(
    state: SocialPostingFlowState,
    onNextStepSpeak: () -> Unit,
    onMarkPosted: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    var postUrlInput by remember(state.savedPostId) { mutableStateOf("") }

    AnimatedVisibility(
        visible = state.active,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(20.dp)),
                color = tokens.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.2.dp, tokens.primary.copy(alpha = 0.75f)),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .testTag("social_posting_checklist_overlay")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = tokens.primary.copy(alpha = 0.18f)
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = "Posting Guide",
                                    tint = tokens.primary,
                                    modifier = Modifier.padding(6.dp).size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "${state.platform.displayName.uppercase()} POST FLOW",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Tap Post yourself — Ultron guides each step",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close posting checklist", tint = tokens.textSecondary)
                        }
                    }

                    if (!state.awaitingPostLink) {
                        UltronSocialManagerEngine.CHECKLIST_STEPS.forEachIndexed { idx, label ->
                            val isDone = idx in state.completedSteps
                            val isCurrent = idx == state.currentStepIndex && !isDone
                            val displayLabel = if (idx == 1) "${state.platform.displayName} opened" else label
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = if (isDone) "Done" else "Pending",
                                    tint = when {
                                        isDone -> tokens.success
                                        isCurrent -> tokens.primary
                                        else -> tokens.textSecondary.copy(alpha = 0.35f)
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${idx + 1}. $displayLabel" + if (isDone) " ✓" else "",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (isCurrent || isDone) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = when {
                                        isDone -> tokens.success
                                        isCurrent -> tokens.primary
                                        else -> tokens.textSecondary
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onNextStepSpeak,
                                modifier = Modifier.weight(1f).testTag("social_next_step_btn")
                            ) {
                                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Next step", maxLines = 1)
                            }
                            Button(
                                onClick = { onMarkPosted("") },
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.success),
                                modifier = Modifier.weight(1f).testTag("social_mark_posted_btn")
                            ) {
                                Text("Post Done", maxLines = 1)
                            }
                        }
                    } else {
                        Text(
                            text = "Awesome! Post saved to your Social tracker. Optionally paste the post link below:",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textPrimary
                        )
                        OutlinedTextField(
                            value = postUrlInput,
                            onValueChange = { postUrlInput = it },
                            singleLine = true,
                            placeholder = { Text("https://... (optional)") },
                            modifier = Modifier.fillMaxWidth().testTag("social_post_link_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Skip")
                            }
                            Button(
                                onClick = { onMarkPosted(postUrlInput.trim()) },
                                modifier = Modifier.weight(1f).testTag("social_save_link_btn")
                            ) {
                                Text("Save Link")
                            }
                        }
                    }
                }
            }
        }
    }
}
