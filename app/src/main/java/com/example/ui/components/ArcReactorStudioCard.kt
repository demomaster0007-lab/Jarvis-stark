package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ArcReactorConfig
import com.example.engine.ArcReactorCustomShape
import com.example.engine.ArcReactorDesign
import com.example.engine.ArcReactorDisplayMode
import com.example.engine.ArcReactorPowerState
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

/**
 * Full interactive ARC REACTOR STUDIO with live preview across all 10 designs,
 * all 9 power states, full color/physics sliders, Apply/Reset/Restore Default,
 * and persistent saved presets.
 */
@Composable
fun ArcReactorStudioCard(
    currentConfig: ArcReactorConfig,
    savedPresets: List<ArcReactorConfig>,
    onApply: (ArcReactorConfig) -> Unit,
    onSavePreset: (ArcReactorConfig) -> Unit,
    onDeletePreset: (ArcReactorConfig) -> Unit,
    onRestoreDefault: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember(currentConfig) { mutableStateOf(currentConfig) }
    var previewState by remember { mutableStateOf(ArcReactorPowerState.ACTIVE) }
    var activationKey by remember { mutableIntStateOf(0) }
    var activationProgress by remember { mutableFloatStateOf(1f) }

    HudGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("arc_reactor_studio_card"),
        borderColor = JarvisBorderBright
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("ARC REACTOR STUDIO (10 DESIGNS)", style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                Text(
                    "${draft.design.title} • ${draft.design.subtitle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(label = previewState.label.uppercase(), color = if (previewState == ArcReactorPowerState.WARNING) UltronCrimson else JarvisEmerald)
        }

        Spacer(Modifier.height(10.dp))

        // Live animated preview with 9-stage activation replay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF040A12)),
            contentAlignment = Alignment.Center
        ) {
            UltronArcReactorCanvas(
                config = draft,
                powerState = previewState,
                audioLevel = if (previewState == ArcReactorPowerState.SPEAKING) 0.65f else 0f,
                activationKey = activationKey,
                onActivationProgress = { activationProgress = it },
                modifier = Modifier.size(draft.sizeDp.coerceIn(72f, 148f).dp)
            )
            Text(
                text = reactorActivationStageLabel(activationProgress),
                style = MaterialTheme.typography.labelSmall,
                color = JarvisIce.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .height(48.dp)
                    .clickable { activationKey += 1 }
                    .testTag("reactor_replay_activation_btn"),
                shape = RoundedCornerShape(8.dp),
                color = JarvisGlass,
                border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.7f))
            ) {
                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    Text("REPLAY BOOT", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Power state preview chips (all 9 states)
        Text("PREVIEW POWER STATE", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ArcReactorPowerState.entries.forEach { st ->
                val active = previewState == st
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { previewState = st }
                        .testTag("reactor_state_${st.name}"),
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                    border = BorderStroke(1.dp, if (active) JarvisCyan else JarvisBorderSubtle)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(st.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextMuted)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // All 10 reactor designs
        Text("SELECT REACTOR DESIGN", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArcReactorDesign.entries.forEach { design ->
                val active = draft.design == design
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { draft = draft.copy(design = design, presetName = design.title) }
                        .testTag("reactor_design_${design.name}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                    border = BorderStroke(1.dp, if (active) JarvisCyan else JarvisBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(design.badge, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (active) JarvisArcWhite else JarvisIce)
                    }
                }
            }
        }

        if (draft.design == ArcReactorDesign.CUSTOM) {
            Spacer(Modifier.height(8.dp))
            Text("CUSTOM SHAPE", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ArcReactorCustomShape.entries.forEach { shape ->
                    val active = draft.customShape == shape
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { draft = draft.copy(customShape = shape) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisCyan else JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(shape.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextMuted)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("CORE COLOR", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArcReactorConfig.BUILT_IN_COLOR_SWATCHES.forEach { (name, hex) ->
                val selected = draft.coreColorHex == hex
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { draft = draft.copy(coreColorHex = hex) }
                        .testTag("reactor_core_color_$name"),
                    shape = CircleShape,
                    color = Color(hex.toInt()),
                    border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) Color.White else JarvisBorderSubtle)
                ) {}
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("OUTER RING COLOR", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArcReactorConfig.BUILT_IN_COLOR_SWATCHES.forEach { (name, hex) ->
                val selected = draft.ringColorHex == hex
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { draft = draft.copy(ringColorHex = hex) }
                        .testTag("reactor_ring_color_$name"),
                    shape = CircleShape,
                    color = Color(hex.toInt()),
                    border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) Color.White else JarvisBorderSubtle)
                ) {}
            }
        }

        Spacer(Modifier.height(8.dp))
        ReactorSliderRow("Size", "${draft.sizeDp.toInt()} dp", draft.sizeDp, 72f..300f) {
            draft = draft.copy(sizeDp = it)
        }
        ReactorSliderRow("Core Brightness", "${(draft.coreBrightness * 100).toInt()}%", draft.coreBrightness, 0.35f..1.20f) {
            draft = draft.copy(coreBrightness = it)
        }
        ReactorSliderRow("Glow Intensity", "${(draft.glowIntensity * 100).toInt()}%", draft.glowIntensity, 0.2f..1.5f) {
            draft = draft.copy(glowIntensity = it)
        }
        ReactorSliderRow("Rotation Speed", "${"%.1f".format(draft.rotationSpeed)}x", draft.rotationSpeed, 0.2f..2.0f) {
            draft = draft.copy(rotationSpeed = it)
        }
        ReactorSliderRow("Energy Pulse Speed", "${"%.1f".format(draft.pulseSpeed)}x", draft.pulseSpeed, 0.4f..1.8f) {
            draft = draft.copy(pulseSpeed = it)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Orbiting Particles", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            androidx.compose.material3.Switch(
                checked = draft.showParticles,
                onCheckedChange = { draft = draft.copy(showParticles = it) },
                modifier = Modifier.testTag("reactor_particles_switch")
            )
        }
        if (draft.showParticles) {
            ReactorSliderRow("Particle Intensity", "${(draft.particleIntensity * 100).toInt()}%", draft.particleIntensity, 0f..1f) {
                draft = draft.copy(particleIntensity = it)
            }
        }
        ReactorSliderRow("Horizontal Offset", "${draft.offsetXDp.toInt()} dp", draft.offsetXDp, -36f..36f) {
            draft = draft.copy(offsetXDp = it)
        }
        ReactorSliderRow("Vertical Offset", "${draft.offsetYDp.toInt()} dp", draft.offsetYDp, -36f..36f) {
            draft = draft.copy(offsetYDp = it)
        }
        ReactorSliderRow("Electrical Arcs", "${(draft.electricArcIntensity * 100).toInt()}%", draft.electricArcIntensity, 0f..1f) {
            draft = draft.copy(electricArcIntensity = it)
        }
        ReactorSliderRow("Backdrop Opacity", "${(draft.backgroundAlpha * 100).toInt()}%", draft.backgroundAlpha, 0f..1f) {
            draft = draft.copy(backgroundAlpha = it)
        }

        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ArcReactorDisplayMode.entries.forEach { mode ->
                val active = draft.displayMode == mode
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { draft = draft.copy(displayMode = mode) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                    border = BorderStroke(1.dp, if (active) JarvisCyan else JarvisBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(mode.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextMuted)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable { onApply(draft) }
                    .testTag("reactor_apply_btn"),
                shape = RoundedCornerShape(10.dp),
                color = JarvisCyan.copy(alpha = 0.24f),
                border = BorderStroke(1.dp, JarvisCyan)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("APPLY", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = JarvisArcWhite)
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable { onSavePreset(draft.copy(presetName = "${draft.design.badge} #${savedPresets.size + 1}")) }
                    .testTag("reactor_save_preset_btn"),
                shape = RoundedCornerShape(10.dp),
                color = JarvisEmerald.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, JarvisEmerald)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("SAVE PRESET", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable { draft = currentConfig }
                    .testTag("reactor_reset_btn"),
                shape = RoundedCornerShape(10.dp),
                color = JarvisGlass,
                border = BorderStroke(1.dp, JarvisBorderSubtle)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("RESET DRAFT", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable {
                        draft = ArcReactorConfig.DEFAULT
                        onRestoreDefault()
                    }
                    .testTag("reactor_restore_default_btn"),
                shape = RoundedCornerShape(10.dp),
                color = JarvisGlass,
                border = BorderStroke(1.dp, UltronCrimson.copy(alpha = 0.7f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("DEFAULT", style = MaterialTheme.typography.labelSmall, color = UltronCrimson)
                }
            }
        }

        if (savedPresets.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("SAVED PRESETS (${savedPresets.size})", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                savedPresets.forEach { preset ->
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                draft = preset
                                onApply(preset)
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, Color(preset.coreColorHex.toInt()).copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.coreColorHex.toInt()))
                            )
                            Text(preset.presetName, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite, maxLines = 1)
                            if (savedPresets.size > 1) {
                                Text(
                                    "×",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = UltronCrimson,
                                    modifier = Modifier
                                        .clickable { onDeletePreset(preset) }
                                        .padding(start = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReactorSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = JarvisCyan,
                activeTrackColor = JarvisCyan
            )
        )
    }
}
