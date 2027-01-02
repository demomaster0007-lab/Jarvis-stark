package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.GeminiTtsEngine
import com.example.viewmodel.JarvisViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val VoiceBgTop = Color(0xFF04060C)
private val VoiceBgBottom = Color(0xFF090F22)
private val VoiceGlowBlue = Color(0xFF2D6BFF)
private val VoiceGlowViolet = Color(0xFF7B4DFF)
private val VoiceConfirmBlue = Color(0xFF3B82F6)

/**
 * Gemini-style full-screen voice picker with horizontal carousel of 9 voices,
 * blur/fade neighbor styling, position dots, tap-to-preview, Speed slider (0.5x..2.0x),
 * Cancel (restores previous choice), and Confirm (saves + speaks sample).
 */
@Composable
fun ChooseVoiceScreen(
    viewModel: JarvisViewModel,
    onDone: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val reducedMotion = settings.reducedMotion || settings.animationLevel.equals("OFF", ignoreCase = true)

    val voices = GeminiTtsEngine.VOICE_PRESETS
    val initialVoiceName = remember { GeminiTtsEngine.resolveValidVoiceName(settings.geminiVoiceName) }
    val initialSpeed = remember { settings.speechSpeed.coerceIn(0.5f, 2.0f) }
    val initialIndex = remember {
        voices.indexOfFirst { it.id.equals(initialVoiceName, ignoreCase = true) }.coerceAtLeast(0)
    }

    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { voices.size })
    var selectedSpeed by remember { mutableFloatStateOf(initialSpeed) }
    val scope = rememberCoroutineScope()

    val cancelAndExit = {
        viewModel.stopSpeaking()
        onDone()
    }

    BackHandler(onBack = cancelAndExit)

    // Gently preview when the user settles on a new voice page
    var firstEmissionSkipped by remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (!firstEmissionSkipped) {
                    firstEmissionSkipped = true
                } else {
                    val preset = voices.getOrNull(page) ?: return@collect
                    viewModel.previewGeminiVoice(preset.id, selectedSpeed)
                }
            }
    }

    val activePulse by animateFloatAsState(
        targetValue = if (reducedMotion) 0f else if (isSpeaking) rmsLevel.coerceIn(0.18f, 1f) else 0.08f,
        animationSpec = tween(durationMillis = 120),
        label = "voice_picker_pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(VoiceBgTop, VoiceBgTop, VoiceBgBottom)
                )
            )
            .testTag("choose_voice_screen")
    ) {
        // Ambient soft blue -> violet bottom radial glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        VoiceGlowBlue.copy(alpha = 0.24f + activePulse * 0.14f),
                        VoiceGlowViolet.copy(alpha = 0.14f + activePulse * 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.96f),
                    radius = maxOf(w, h) * 0.62f
                ),
                center = Offset(w * 0.5f, h * 0.96f),
                radius = maxOf(w, h) * 0.62f
            )
            // Soft centered preview aura behind the active voice name
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        VoiceGlowBlue.copy(alpha = 0.10f + activePulse * 0.18f),
                        VoiceGlowViolet.copy(alpha = 0.08f + activePulse * 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.44f),
                    radius = minOf(w, h) * (0.34f + activePulse * 0.10f)
                ),
                center = Offset(w * 0.5f, h * 0.44f),
                radius = minOf(w, h) * (0.34f + activePulse * 0.10f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: title left, circular close button right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Choose a voice",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Light,
                        letterSpacing = 0.3.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.testTag("choose_voice_title")
                )
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                ) {
                    IconButton(
                        onClick = cancelAndExit,
                        modifier = Modifier.testTag("choose_voice_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close voice picker",
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Subtle audio-reactive voice emblem indicator
            Surface(
                shape = CircleShape,
                color = VoiceGlowBlue.copy(alpha = if (isSpeaking) 0.22f else 0.10f),
                border = BorderStroke(
                    width = 1.dp,
                    color = Color(0xFF93C5FD).copy(alpha = if (isSpeaking) 0.72f else 0.28f)
                ),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = if (isSpeaking) "Previewing voice" else "Tap voice name to preview",
                        tint = Color.White.copy(alpha = if (isSpeaking) 0.96f else 0.65f),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // Horizontal swipe carousel of voice names with blurred/half-visible neighbors
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 96.dp),
                pageSpacing = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .testTag("choose_voice_carousel")
            ) { page ->
                val preset = voices[page]
                val rawOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                val pageDistance = abs(rawOffset).coerceIn(0f, 1.5f)
                val alphaFactor = (1f - pageDistance * 0.62f).coerceIn(0.24f, 1f)
                val scaleFactor = (1f - pageDistance * 0.24f).coerceIn(0.72f, 1f)
                val blurDp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !reducedMotion) {
                    (pageDistance * 4.5f).dp
                } else {
                    0.dp
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scaleFactor
                            scaleY = scaleFactor
                            alpha = alphaFactor
                        }
                        .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            scope.launch {
                                if (pagerState.currentPage != page) {
                                    pagerState.animateScrollToPage(page)
                                }
                            }
                            viewModel.previewGeminiVoice(preset.id, selectedSpeed)
                        }
                        .testTag("voice_option_${preset.id.lowercase()}")
                ) {
                    Text(
                        text = preset.displayName,
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Thin,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = preset.styleHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB8C7E8).copy(alpha = if (pageDistance < 0.3f) 0.9f else 0.35f),
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Position indicator dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("choose_voice_dots")
            ) {
                voices.forEachIndexed { index, _ ->
                    val active = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(width = if (active) 20.dp else 7.dp, height = 7.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) Color.White else Color.White.copy(alpha = 0.28f)
                            )
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                                viewModel.previewGeminiVoice(voices[index].id, selectedSpeed)
                            }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Tap the voice name to preview",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.48f)
            )

            Spacer(Modifier.weight(1f))

            // Speed control card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(bottom = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Speed",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f))
                    ) {
                        Text(
                            text = GeminiTtsEngine.formatSpeedLabel(selectedSpeed),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("choose_voice_speed_pill")
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Slider(
                    value = selectedSpeed,
                    onValueChange = { raw ->
                        val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.5f, 2.0f)
                        selectedSpeed = snapped
                    },
                    onValueChangeFinished = {
                        val current = voices.getOrNull(pagerState.currentPage)
                        if (current != null) {
                            viewModel.previewGeminiVoice(current.id, selectedSpeed)
                        }
                    },
                    valueRange = 0.5f..2.0f,
                    steps = 29, // 0.05 increments between 0.5 and 2.0
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = VoiceConfirmBlue,
                        inactiveTrackColor = Color.White.copy(alpha = 0.20f),
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("choose_voice_speed_slider")
                )
            }

            // Bottom action row: Cancel (left) and Confirm (filled blue pill right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = cancelAndExit,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("choose_voice_cancel_btn")
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                Button(
                    onClick = {
                        val chosen = voices.getOrNull(pagerState.currentPage)?.id ?: "Zephyr"
                        viewModel.confirmGeminiVoice(chosen, selectedSpeed)
                        onDone()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoiceConfirmBlue,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 30.dp, vertical = 12.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("choose_voice_confirm_btn")
                ) {
                    Text(
                        text = "Confirm",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}
