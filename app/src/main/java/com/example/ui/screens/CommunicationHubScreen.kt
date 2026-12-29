package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.HudGlassCard
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel

@Composable
fun CommunicationHubScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val busy by viewModel.commBusy.collectAsStateWithLifecycle()
    val output by viewModel.commOutput.collectAsStateWithLifecycle()
    val riskReport by viewModel.commRiskReport.collectAsStateWithLifecycle()

    val modes = listOf(
        "DRAFT_EMAIL" to "Draft Email",
        "REWRITE" to "Rewrite Tone",
        "SUGGEST_REPLIES" to "Reply Ideas",
        "SUMMARIZE_THREAD" to "Summarize Thread",
        "RISK_SCAN" to "Scam / Link Scan"
    )
    val tones = listOf("Executive", "Friendly", "Concise", "Formal", "Assertive")

    var mode by remember { mutableStateOf("DRAFT_EMAIL") }
    var tone by remember { mutableStateOf("Executive") }
    var recipient by remember { mutableStateOf("") }
    var inputText by remember { mutableStateOf("") }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        val wideLandscape = maxWidth >= 700.dp

        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("comm_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = JarvisCyan)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("COMMUNICATION & MAIL HUB", style = MaterialTheme.typography.headlineMedium, color = JarvisArcWhite)
                    Text("Safe email drafts, thread summaries, reply coaching & phishing checks", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                modes.forEach { (id, label) ->
                    val active = mode == id
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { mode = id }
                            .testTag("comm_mode_$id")
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tones.forEach { t ->
                    val active = tone == t
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) JarvisEmerald.copy(alpha = 0.18f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisEmerald else JarvisBorderSubtle),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { tone = t }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text(t, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            @Composable
            fun ComposePane(modifier: Modifier) {
                Column(
                    modifier = modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = recipient,
                                onValueChange = { recipient = it },
                                singleLine = true,
                                label = { Text("Recipient Email (optional, for mail handoff)") },
                                modifier = Modifier.fillMaxWidth().testTag("comm_recipient_input")
                            )
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                minLines = 4,
                                label = { Text("Message, Thread, or Goal") },
                                placeholder = { Text("Paste a message thread, suspicious link, or describe the email to draft...", color = JarvisTextMuted) },
                                modifier = Modifier.fillMaxWidth().testTag("comm_body_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val clip = viewModel.deviceController.readClipboardText()
                                        if (clip.isNotBlank()) inputText = clip
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = null, tint = JarvisCyan)
                                    Spacer(Modifier.width(4.dp))
                                    Text("PASTE")
                                }
                                Button(
                                    onClick = { viewModel.draftOrRewriteCommunication(mode, tone, inputText) },
                                    enabled = !busy && inputText.isNotBlank(),
                                    modifier = Modifier.weight(1.4f).heightIn(min = 48.dp).testTag("comm_run_btn")
                                ) {
                                    if (busy) CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                                    else Text("PROCESS MESSAGE")
                                }
                            }
                        }
                    }
                }
            }

            @Composable
            fun ResultPane(modifier: Modifier) {
                Column(
                    modifier = modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    riskReport?.let { risk ->
                        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = UltronCrimson)
                                Text(risk, style = MaterialTheme.typography.bodySmall, color = JarvisAmber, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("OUTPUT DRAFT / ANALYSIS", style = MaterialTheme.typography.labelMedium, color = JarvisCyan, fontWeight = FontWeight.Bold)
                            Text(
                                text = output.ifBlank { "Drafts, tone rewrites, reply options, or scam scan findings will appear here." },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (output.isBlank()) JarvisTextMuted else JarvisArcWhite
                            )
                            if (output.isNotBlank()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.deviceController.copyToClipboard(output, "ULTRON Draft")
                                            viewModel.saveClipboardSnippet(output, pin = false, favorite = true)
                                            viewModel.showBanner("Copied & archived snippet.")
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("COPY")
                                    }
                                    Button(
                                        onClick = {
                                            val firstLine = output.lines().firstOrNull { it.startsWith("Subject:", true) }
                                                ?.substringAfter(":")?.trim().orEmpty().ifBlank { "ULTRON Draft" }
                                            viewModel.appLauncher.openEmailDraft(recipient.trim(), firstLine, output)
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Mail, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("OPEN MAIL APP")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (wideLandscape) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ComposePane(Modifier.weight(1f).fillMaxHeight())
                    ResultPane(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ComposePane(Modifier.weight(0.5f).fillMaxWidth())
                    ResultPane(Modifier.weight(0.5f).fillMaxWidth())
                }
            }
        }
    }
}
