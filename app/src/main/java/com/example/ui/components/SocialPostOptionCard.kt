package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.SocialPostOption
import com.example.ui.theme.LocalUltronThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SocialPostOptionCard(
    option: SocialPostOption,
    onUseThis: () -> Unit,
    onRegenerate: () -> Unit,
    onTranslate: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    val scoreColor = when {
        option.viralScore >= 85 -> tokens.success
        option.viralScore >= 70 -> tokens.primary
        else -> tokens.warning
    }

    Surface(
        shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(16.dp)),
        color = tokens.surfaceElevated,
        border = BorderStroke(tokens.borderThickness, tokens.primary.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("social_post_option_card_${option.id}")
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
                Text(
                    text = "OPTION ${option.id} · ${option.language.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = tokens.primary
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = scoreColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, scoreColor.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "Viral ${option.viralScore}/100",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = scoreColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Hook
            Text(
                text = option.hook,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = tokens.textPrimary
            )

            // Body
            Text(
                text = option.caption,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textPrimary.copy(alpha = 0.9f)
            )

            // CTA
            if (option.cta.isNotBlank()) {
                Text(
                    text = "CTA: ${option.cta}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = tokens.primary
                )
            }

            // Hashtags
            if (option.hashtags.isNotEmpty()) {
                Text(
                    text = option.hashtags.joinToString(" "),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.secondary
                )
            }

            // Visual idea + best time + viral reason
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = tokens.surface.copy(alpha = 0.7f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Visual: ${option.imageIdea}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                    Text(
                        text = "Best time: ${option.bestTime} · ${option.viralReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onUseThis,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.primary),
                    modifier = Modifier.height(48.dp).testTag("social_use_option_${option.id}")
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Use this")
                }
                OutlinedButton(
                    onClick = onCopy,
                    modifier = Modifier.height(48.dp).testTag("social_copy_option_${option.id}")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Copy")
                }
                OutlinedButton(
                    onClick = onTranslate,
                    modifier = Modifier.height(48.dp).testTag("social_translate_option_${option.id}")
                ) {
                    Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("BN↔EN")
                }
                OutlinedButton(
                    onClick = onRegenerate,
                    modifier = Modifier.height(48.dp).testTag("social_regen_option_${option.id}")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Regen")
                }
            }
        }
    }
}
