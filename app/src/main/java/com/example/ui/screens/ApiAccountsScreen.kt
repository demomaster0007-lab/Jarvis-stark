package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.AccountLifecycleGuide
import com.example.engine.AccountManagementAssistant
import com.example.engine.UltronApiIntegrationHub
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.MetricRow
import com.example.ui.components.SectionHeaderText
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel

@Composable
fun ApiAccountsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val connections by viewModel.oauthConnections.collectAsStateWithLifecycle()
    val oauthBusy by viewModel.oauthBusy.collectAsStateWithLifecycle()
    val lastApiOutput by viewModel.lastApiOutput.collectAsStateWithLifecycle()

    var googleClientId by remember { mutableStateOf("") }
    var aiProviderType by remember(settings.externalAiProviderType) { mutableStateOf(settings.externalAiProviderType) }
    var aiEndpoint by remember(settings.externalAiEndpoint) { mutableStateOf(settings.externalAiEndpoint) }
    var aiModel by remember(settings.externalAiModel) { mutableStateOf(settings.externalAiModel) }
    var aiApiKey by remember { mutableStateOf("") }
    var metaToken by remember { mutableStateOf("") }
    var weatherCity by remember { mutableStateOf("Kolkata") }
    var confirmGuide by remember { mutableStateOf<Pair<AccountLifecycleGuide, Boolean>?>(null) } // guide to isPermanentDelete

    val vaultReady = viewModel.secureVault.isHardwareKeystoreActive

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HudSubScreenHeader(
            title = "API & Account Hub",
            subtitle = "OAuth 2.0 PKCE, AndroidKeyStore Vault, AI Providers & Account Control",
            onBack = onBack
        )

        // 1. KeyStore Vault Status
        SectionHeaderText("Encrypted Credential Vault")
        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
            MetricRow(
                "AndroidKeyStore Cipher",
                if (vaultReady) "AES-256-GCM HARDWARE ACTIVE" else "SOFTWARE KEYSTORE MODE",
                if (vaultReady) JarvisEmerald else JarvisAmber
            )
            MetricRow(
                "Stored Vault Keys",
                "${viewModel.secureVault.listStoredKeys().size} encrypted credential(s)",
                JarvisCyan
            )
            Text(
                "Access tokens, refresh tokens, and custom AI API keys are encrypted via KeyStore and never saved in plaintext logs or Room.",
                style = MaterialTheme.typography.bodySmall,
                color = JarvisTextMuted
            )
        }

        // 2. Live Connected Accounts List
        SectionHeaderText("Connected Cloud & Service Accounts")
        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
            if (connections.isEmpty()) {
                Text(
                    "No external OAuth 2.0 or custom API services connected yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JarvisTextSecondary
                )
            } else {
                connections.forEach { conn ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(conn.displayName, style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                            Text(
                                "${conn.status} • ${conn.accountEmail.ifBlank { conn.providerId }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (conn.status == "CONNECTED") JarvisEmerald else JarvisAmber
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { viewModel.verifyOAuthConnection(conn.providerId) }
                                    .testTag("verify_conn_${conn.providerId}"),
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisCyan.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisBorderBright)
                            ) {
                                Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("CHECK", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { viewModel.disconnectOAuthProvider(conn.providerId) }
                                    .testTag("disconnect_conn_${conn.providerId}"),
                                shape = RoundedCornerShape(8.dp),
                                color = UltronCrimson.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, UltronCrimson.copy(alpha = 0.7f))
                            ) {
                                Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("REVOKE", style = MaterialTheme.typography.labelSmall, color = UltronCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Google OAuth 2.0 PKCE + Live APIs (Calendar, Drive, Encrypted Memory Sync)
        SectionHeaderText("Google Workspace OAuth 2.0 (PKCE)")
        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = googleClientId,
                onValueChange = { googleClientId = it },
                label = { Text("Google OAuth Client ID (ultron://oauth2redirect)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("google_client_id_input")
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.startGoogleOAuthPkce(googleClientId) }
                        .testTag("launch_google_pkce_btn"),
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisCyan.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, JarvisBorderBright)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(if (oauthBusy) "WORKING..." else "CONNECT GOOGLE PKCE", style = MaterialTheme.typography.labelMedium, color = JarvisArcWhite)
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.syncEncryptedMemoriesToDrive() }
                        .testTag("sync_memories_drive_btn"),
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisEmerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.65f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("SYNC ENCRYPTED MEMORIES", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.fetchGoogleCalendarSample() }
                        .testTag("fetch_gcal_btn"),
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("TEST CALENDAR API", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.fetchGoogleDriveSample() }
                        .testTag("fetch_gdrive_btn"),
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("TEST DRIVE API", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                    }
                }
            }
        }

        // 4. Multi-Provider AI Brain Routing (Firebase Gemini + OpenAI-Compatible / Ollama)
        SectionHeaderText("Multi-Provider AI Routing & Failover")
        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "GEMINI_FIREBASE" to "Firebase Gemini",
                    "OPENAI_COMPATIBLE" to "OpenAI API",
                    "OLLAMA_LOCAL" to "Local Ollama"
                ).forEach { (id, label) ->
                    val selected = aiProviderType == id
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { aiProviderType = id }
                            .testTag("ai_provider_$id"),
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) JarvisCyan.copy(alpha = 0.20f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (selected) JarvisBorderBright else JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                        }
                    }
                }
            }
                Spacer(Modifier.height(6.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable {
                            aiProviderType = "GEMINI_FIREBASE"
                            aiEndpoint = "https://api.groq.com/openai/v1/chat/completions"
                            aiModel = "llama-3.3-70b-versatile"
                        }
                        .testTag("ai_provider_groq_backup"),
                    shape = RoundedCornerShape(8.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderBright)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "Preset: Gemini Main + Groq Backup (Free)",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisCyan
                        )
                    }
                }
            if (aiProviderType != "GEMINI_FIREBASE" || aiEndpoint.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = aiEndpoint,
                    onValueChange = { aiEndpoint = it },
                    label = { Text("Backup / Endpoint URL (e.g. Groq or Ollama)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("external_ai_endpoint_input")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = aiModel,
                    onValueChange = { aiModel = it },
                    label = { Text("Model ID (e.g. llama-3.3-70b-versatile)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("external_ai_model_input")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = aiApiKey,
                    onValueChange = { aiApiKey = it },
                    label = { Text("API Key (stored encrypted in KeyStore)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("external_ai_key_input")
                )
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable {
                        viewModel.saveExternalAiProviderConfig(aiProviderType, aiEndpoint, aiModel, aiApiKey)
                        aiApiKey = ""
                    }
                    .testTag("save_ai_provider_btn"),
                shape = RoundedCornerShape(10.dp),
                color = JarvisEmerald.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.7f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("SAVE AI PROVIDER ROUTING", style = MaterialTheme.typography.labelMedium, color = JarvisEmerald)
                }
            }
        }

        // 5. Meta Graph Token & Live Open-Meteo Probe
        SectionHeaderText("Social Graph & Live Weather API")
        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = metaToken,
                onValueChange = { metaToken = it },
                label = { Text("Meta Graph Access Token (optional)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable {
                            viewModel.saveDirectApiConnection(
                                providerId = UltronApiIntegrationHub.PROVIDER_META,
                                displayName = "Meta / Instagram Graph",
                                accountLabel = "Graph API User",
                                scopes = "public_profile",
                                token = metaToken
                            )
                            metaToken = ""
                        }
                        .testTag("save_meta_token_btn"),
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisCyan.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, JarvisBorderBright)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("LINK META TOKEN", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                    }
                }
                OutlinedTextField(
                    value = weatherCity,
                    onValueChange = { weatherCity = it },
                    label = { Text("City") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { viewModel.fetchOpenMeteoWeather(weatherCity) }
                        .testTag("test_weather_api_btn"),
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text("WEATHER", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                    }
                }
            }
            if (lastApiOutput.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(lastApiOutput, style = MaterialTheme.typography.bodySmall, color = JarvisCyan)
            }
        }

        // 6. Account & Data Management Assistant
        SectionHeaderText("Account & Data Management Assistant")
        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { AccountManagementAssistant.openAndroidSystemAccounts(context) }
                        .testTag("open_android_accounts_btn"),
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderBright)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("DEVICE ACCOUNTS", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { AccountManagementAssistant.openAppPrivacyPermissions(context) }
                        .testTag("open_app_privacy_settings_btn"),
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("ULTRON PERMISSIONS", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "ULTRON never bypasses passwords, OTPs, or 2FA. Use these official step-by-step account management workflows with mandatory confirmation:",
                style = MaterialTheme.typography.bodySmall,
                color = JarvisTextMuted
            )
            Spacer(Modifier.height(6.dp))
            AccountManagementAssistant.SUPPORTED_GUIDES.forEach { guide ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(guide.serviceName, style = MaterialTheme.typography.titleSmall, color = JarvisArcWhite)
                        Text(guide.backupExportNote, style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { confirmGuide = guide to false }
                                .testTag("deactivate_guide_${guide.serviceId}"),
                            shape = RoundedCornerShape(8.dp),
                            color = JarvisAmber.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, JarvisAmber.copy(alpha = 0.6f))
                        ) {
                            Box(Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                                Text("DEACTIVATE", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { confirmGuide = guide to true }
                                .testTag("delete_guide_${guide.serviceId}"),
                            shape = RoundedCornerShape(8.dp),
                            color = UltronCrimson.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, UltronCrimson.copy(alpha = 0.7f))
                        ) {
                            Box(Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                                Text("DELETE", style = MaterialTheme.typography.labelSmall, color = UltronCrimson)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    confirmGuide?.let { (guide, isDelete) ->
        AlertDialog(
            onDismissRequest = { confirmGuide = null },
            title = {
                Text(
                    if (isDelete) "Confirm Opening Official ${guide.serviceName} Deletion Portal"
                    else "Official ${guide.serviceName} Deactivation & Data Guide"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Backup Note: ${guide.backupExportNote}", style = MaterialTheme.typography.bodySmall)
                    Text("Consequences:", style = MaterialTheme.typography.labelMedium, color = UltronCrimson)
                    guide.consequences.forEach { c ->
                        Text("• $c", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Official Steps:", style = MaterialTheme.typography.labelMedium, color = JarvisCyan)
                    guide.steps.forEach { s ->
                        Text(s, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val url = if (isDelete) guide.officialDeleteUrl else guide.officialDeactivateUrl
                    confirmGuide = null
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                }) {
                    Text(if (isDelete) "OPEN OFFICIAL PORTAL" else "CONTINUE", color = if (isDelete) UltronCrimson else JarvisCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmGuide = null }) { Text("CANCEL") }
            }
        )
    }
}
