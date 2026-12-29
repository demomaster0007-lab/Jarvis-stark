package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.CreativeImageState
import com.example.viewmodel.JarvisViewModel

@Composable
fun CreativeStudioScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val busy by viewModel.creativeBusy.collectAsStateWithLifecycle()
    val textOutput by viewModel.creativeTextOutput.collectAsStateWithLifecycle()
    val imageState by viewModel.creativeImageState.collectAsStateWithLifecycle()

    val modes = listOf(
        "ARTWORK" to "Gemini Art",
        "STORY" to "Story / Script",
        "PRESENTATION" to "HTML Deck",
        "SUBTITLES" to "SRT Subtitles",
        "SVG" to "SVG Emblem"
    )
    var mode by remember { mutableStateOf("ARTWORK") }
    var prompt by remember { mutableStateOf("") }
    var toneOrStyle by remember { mutableStateOf("Futuristic Titanium Cinematic") }
    var useProQuality by remember { mutableStateOf(false) }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.let { referenceBitmap = it }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        val wideLandscape = maxWidth >= 700.dp

        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("creative_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = JarvisCyan)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("CREATIVE & DESIGN STUDIO", style = MaterialTheme.typography.headlineMedium, color = JarvisArcWhite)
                    Text("Gemini Imagen artwork, HTML slide decks, SRT subtitles & SVG logos", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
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
                            .testTag("creative_mode_$id")
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            @Composable
            fun ControlsPane(modifier: Modifier) {
                Column(
                    modifier = modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = prompt,
                                onValueChange = { prompt = it },
                                minLines = 3,
                                label = { Text("Creative Prompt") },
                                placeholder = {
                                    Text(
                                        when (mode) {
                                            "ARTWORK" -> "Describe the artwork or edit to perform on your reference image..."
                                            "PRESENTATION" -> "Topic & slide outline for interactive HTML5 deck..."
                                            "SUBTITLES" -> "Paste dialogue or narration script to convert into timed .srt cues..."
                                            "SVG" -> "Describe geometric logo or emblem shape..."
                                            else -> "Describe story plot, characters, or video script scenes..."
                                        },
                                        color = JarvisTextMuted
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().testTag("creative_prompt_input")
                            )

                            OutlinedTextField(
                                value = toneOrStyle,
                                onValueChange = { toneOrStyle = it },
                                singleLine = true,
                                label = { Text("Style / Tone") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (mode == "ARTWORK") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Studio Pro Quality (Imagen Pro)", style = MaterialTheme.typography.bodySmall, color = JarvisIce)
                                    Switch(checked = useProQuality, onCheckedChange = { useProQuality = it })
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Image, contentDescription = null, tint = JarvisAmber)
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (referenceBitmap == null) "REF PHOTO (OPTIONAL)" else "CHANGE REF PHOTO")
                                    }
                                    if (referenceBitmap != null) {
                                        OutlinedButton(
                                            onClick = { referenceBitmap = null },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) { Text("CLEAR") }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (mode == "ARTWORK") {
                                        viewModel.generateCreativeImage(prompt, referenceBitmap, useProQuality)
                                    } else {
                                        viewModel.generateCreativeContent(mode, prompt, toneOrStyle)
                                    }
                                },
                                enabled = prompt.isNotBlank() && !busy && imageState !is CreativeImageState.Loading,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("creative_generate_btn")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (mode == "ARTWORK") "GENERATE WITH GEMINI" else "GENERATE ${mode}")
                            }
                        }
                    }
                }
            }

            @Composable
            fun PreviewPane(modifier: Modifier) {
                Column(
                    modifier = modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (mode == "ARTWORK") {
                        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                when (val st = imageState) {
                                    CreativeImageState.Idle -> {
                                        Text("Generated artwork will appear here.", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                                    }
                                    CreativeImageState.Loading -> {
                                        CircularProgressIndicator(color = JarvisCyan)
                                        Text("Generating image with Firebase AI Logic...", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                    }
                                    is CreativeImageState.Error -> {
                                        Text(st.message, style = MaterialTheme.typography.bodySmall, color = UltronCrimson)
                                    }
                                    is CreativeImageState.Success -> {
                                        Text("Model: ${st.modelUsed}", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                                        Image(
                                            bitmap = st.bitmap.asImageBitmap(),
                                            contentDescription = "Generated artwork",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 320.dp)
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { viewModel.saveCreativeBitmapToVault(st.bitmap, "ultron_studio") },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.Save, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text("SAVE VAULT")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val f = viewModel.saveCreativeBitmapToVault(st.bitmap, "ultron_share")
                                                    if (f != null) viewModel.showBanner("Saved ${f.name}; share from File Core.")
                                                },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text("KEEP COPY")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("$mode OUTPUT", style = MaterialTheme.typography.labelMedium, color = JarvisCyan, fontWeight = FontWeight.Bold)
                                    if (busy) CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                                }
                                if (textOutput.isBlank()) {
                                    Text("Generated script, HTML deck, SRT cues, or SVG markup will appear here.", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                                } else {
                                    Text(textOutput, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val ext = when (mode) {
                                            "PRESENTATION" -> "html" to "text/html"
                                            "SUBTITLES" -> "srt" to "application/x-subrip"
                                            "SVG" -> "svg" to "image/svg+xml"
                                            else -> "md" to "text/markdown"
                                        }
                                        Button(
                                            onClick = {
                                                viewModel.exportTextAssetAndShare("ultron_${mode.lowercase()}.${ext.first}", ext.second, textOutput)
                                            },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("EXPORT .${ext.first.uppercase()}")
                                        }
                                        if (mode == "SUBTITLES") {
                                            OutlinedButton(
                                                onClick = { viewModel.loadSubtitleText(textOutput) },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                            ) { Text("LOAD IN VIDEO") }
                                        } else {
                                            OutlinedButton(
                                                onClick = { viewModel.addNote("NOTE", "$mode Draft", textOutput) },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                            ) { Text("SAVE NOTE") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (wideLandscape) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ControlsPane(Modifier.weight(0.95f).fillMaxHeight())
                    PreviewPane(Modifier.weight(1.05f).fillMaxHeight())
                }
            } else {
                Column(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlsPane(Modifier.weight(0.48f).fillMaxWidth())
                    PreviewPane(Modifier.weight(0.52f).fillMaxWidth())
                }
            }
        }
    }
}
