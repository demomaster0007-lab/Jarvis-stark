package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.JarvisTools
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.MetricRow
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
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel
import kotlinx.coroutines.delay

@Composable
fun AssistantToolsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val weather by viewModel.weatherReport.collectAsStateWithLifecycle()
    val currency by viewModel.currencyResult.collectAsStateWithLifecycle()
    val wiki by viewModel.wikiResult.collectAsStateWithLifecycle()
    val webSummary by viewModel.webSummaryText.collectAsStateWithLifecycle()
    val busy by viewModel.toolsBusy.collectAsStateWithLifecycle()

    var city by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("100") }
    var fromCurr by remember { mutableStateOf("USD") }
    var toCurr by remember { mutableStateOf("INR") }
    var wikiQuery by remember { mutableStateOf("") }
    var webUrl by remember { mutableStateOf("") }
    var translateInput by remember { mutableStateOf("") }
    var translateTarget by remember { mutableStateOf("Bengali") }
    var translatedOutput by remember { mutableStateOf("") }
    var calcExpr by remember { mutableStateOf("(250 * 4) + 120") }
    var calcOut by remember { mutableStateOf("") }
    var unitVal by remember { mutableStateOf("10") }
    var unitOut by remember { mutableStateOf("") }

    // Stopwatch
    var swRunning by remember { mutableStateOf(false) }
    var swMillis by remember { mutableLongStateOf(0L) }
    LaunchedEffect(swRunning) {
        while (swRunning) {
            delay(100L)
            swMillis += 100L
        }
    }

    // Countdown timer
    var timerSeconds by remember { mutableIntStateOf(60) }
    var timerRunning by remember { mutableStateOf(false) }
    LaunchedEffect(timerRunning) {
        while (timerRunning && timerSeconds > 0) {
            delay(1000L)
            timerSeconds -= 1
            if (timerSeconds == 0) {
                timerRunning = false
                viewModel.deviceController.vibratePulse(400L)
                viewModel.showBanner("Timer complete.")
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HudSubScreenHeader("Assistant Tools", "Real-time intelligence, math, timers & utilities", onBack)

            if (busy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = JarvisCyan)
            }

            // Daily Briefing
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .height(50.dp)
                    .clickable { viewModel.runDailyBriefing() }
                    .testTag("run_briefing_btn"),
                shape = RoundedCornerShape(12.dp),
                color = JarvisCyan.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, JarvisBorderBright)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("PLAY LIVE DAILY BRIEFING", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                }
            }

            @Composable
            fun WeatherSection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Live Weather (Open-Meteo)", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = city,
                                onValueChange = { city = it },
                                placeholder = { Text("City (blank = GPS)", color = JarvisTextMuted) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = JarvisCyan,
                                    unfocusedBorderColor = JarvisBorderSubtle,
                                    focusedTextColor = JarvisArcWhite,
                                    unfocusedTextColor = JarvisTextPrimary
                                )
                            )
                            ActionMiniBtn("FETCH") { viewModel.checkWeather(city) }
                        }
                        weather?.let { w ->
                            Spacer(Modifier.height(8.dp))
                            MetricRow(w.locationName, "${w.temperatureC}°C • ${w.condition}", JarvisCyan)
                            MetricRow("Feels Like / Humidity", "${w.feelsLikeC}°C • ${w.humidityPercent}%")
                            MetricRow("Wind Speed", "${w.windKph} km/h (${w.source})")
                        }
                    }
                }
            }

            @Composable
            fun CurrencySection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Currency Converter (Live Rates)", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amt") }, singleLine = true, modifier = Modifier.weight(1.1f))
                            OutlinedTextField(value = fromCurr, onValueChange = { fromCurr = it }, label = { Text("From") }, singleLine = true, modifier = Modifier.weight(0.9f))
                            OutlinedTextField(value = toCurr, onValueChange = { toCurr = it }, label = { Text("To") }, singleLine = true, modifier = Modifier.weight(0.9f))
                        }
                        Spacer(Modifier.height(8.dp))
                        ActionMiniBtn("CONVERT LIVE", Modifier.fillMaxWidth()) { viewModel.convertCurrency(amount, fromCurr, toCurr) }
                        currency?.let { c ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "${"%.2f".format(c.amount)} ${c.from} = ${"%.2f".format(c.converted)} ${c.to} (rate ${"%.4f".format(c.rate)})",
                                style = MaterialTheme.typography.labelLarge,
                                color = JarvisEmerald
                            )
                        }
                    }
                }
            }

            @Composable
            fun WebSection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Web Intelligence & Summary", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = wikiQuery,
                                onValueChange = { wikiQuery = it },
                                placeholder = { Text("Wikipedia topic...", color = JarvisTextMuted) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            ActionMiniBtn("LOOKUP") { viewModel.researchWikipedia(wikiQuery) }
                        }
                        wiki?.let { r ->
                            Spacer(Modifier.height(8.dp))
                            Text(r.title, style = MaterialTheme.typography.titleMedium, color = JarvisCyan)
                            Text(r.summary, style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = webUrl,
                                onValueChange = { webUrl = it },
                                placeholder = { Text("https://example.com", color = JarvisTextMuted) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            ActionMiniBtn("SUMMARIZE") { viewModel.summarizeWebsite(webUrl) }
                        }
                        if (webSummary.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(webSummary, style = MaterialTheme.typography.bodyMedium, color = JarvisIce)
                        }
                    }
                }
            }

            @Composable
            fun TranslatorSection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Multilingual Translator (Gemini)", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        OutlinedTextField(
                            value = translateInput,
                            onValueChange = { translateInput = it },
                            placeholder = { Text("Text to translate...", color = JarvisTextMuted) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Bengali", "Hindi", "English").forEach { lang ->
                                Surface(
                                    modifier = Modifier.weight(1f).height(48.dp).clickable {
                                        translateTarget = lang
                                        viewModel.translateWithGemini(translateInput, lang) { translatedOutput = it }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (translateTarget == lang) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(lang.uppercase(), style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                    }
                                }
                            }
                        }
                        if (translatedOutput.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(translatedOutput, style = MaterialTheme.typography.bodyLarge, color = JarvisEmerald)
                        }
                    }
                }
            }

            @Composable
            fun CalcSection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Calculator & Unit Converter", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = calcExpr, onValueChange = { calcExpr = it }, label = { Text("Expression") }, singleLine = true, modifier = Modifier.weight(1f))
                            ActionMiniBtn("CALC") {
                                calcOut = JarvisTools.evaluateExpression(calcExpr)
                                    .fold(onSuccess = { "= $it" }, onFailure = { "Error: ${it.message}" })
                            }
                        }
                        if (calcOut.isNotBlank()) {
                            Text(calcOut, style = MaterialTheme.typography.titleLarge, color = JarvisCyan, modifier = Modifier.padding(top = 6.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = unitVal, onValueChange = { unitVal = it }, label = { Text("km -> mi / C -> F") }, singleLine = true, modifier = Modifier.weight(1f))
                            ActionMiniBtn("CONVERT") {
                                val v = unitVal.toDoubleOrNull() ?: 0.0
                                val mi = JarvisTools.convertUnit(v, "km", "mi", "Length")
                                val f = JarvisTools.convertUnit(v, "C", "F", "Temperature")
                                val lb = JarvisTools.convertUnit(v, "kg", "lb", "Weight")
                                unitOut = "${"%.2f".format(v)} km = ${"%.2f".format(mi)} mi  •  ${"%.1f".format(v)}°C = ${"%.1f".format(f)}°F  •  ${"%.1f".format(v)} kg = ${"%.2f".format(lb)} lb"
                            }
                        }
                        if (unitOut.isNotBlank()) {
                            Text(unitOut, style = MaterialTheme.typography.bodyMedium, color = JarvisIce, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }

            @Composable
            fun TimerSection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Chronometer & Timer", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        val swSec = swMillis / 1000
                        val swStr = "%02d:%02d.%d".format(swSec / 60, swSec % 60, (swMillis % 1000) / 100)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("STOPWATCH", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                                Text(swStr, style = MaterialTheme.typography.headlineMedium, color = JarvisArcWhite)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ActionMiniBtn(if (swRunning) "PAUSE" else "START") { swRunning = !swRunning }
                                ActionMiniBtn("RESET") { swRunning = false; swMillis = 0L }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("COUNTDOWN TIMER", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                                Text("%02d:%02d".format(timerSeconds / 60, timerSeconds % 60), style = MaterialTheme.typography.headlineMedium, color = JarvisCyan)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ActionMiniBtn(if (timerRunning) "STOP" else "START") { timerRunning = !timerRunning }
                                ActionMiniBtn("+60s") { timerSeconds += 60 }
                            }
                        }
                    }
                }
            }

            if (wideLandscape) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WeatherSection(Modifier.weight(1f))
                    CurrencySection(Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WebSection(Modifier.weight(1f))
                    TranslatorSection(Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CalcSection(Modifier.weight(1f))
                    TimerSection(Modifier.weight(1f))
                }
            } else {
                WeatherSection(Modifier.fillMaxWidth())
                CurrencySection(Modifier.fillMaxWidth())
                WebSection(Modifier.fillMaxWidth())
                TranslatorSection(Modifier.fillMaxWidth())
                CalcSection(Modifier.fillMaxWidth())
                TimerSection(Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ActionMiniBtn(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(48.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = JarvisCyan.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, JarvisBorderBright)
    ) {
        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
        }
    }
}
