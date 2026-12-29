package com.example.engine

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.core.isFirebaseReady
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

private const val MUSIC_TAG = "AiMusicGenerator"
private const val SAMPLE_RATE = 44100

data class MusicGenerationRequest(
    val prompt: String,
    val genre: String = "Auto",
    val mood: String = "Auto",
    val language: String = "auto",
    val instrument: String = "Auto",
    val tempoBpm: Int = 0,
    val durationSeconds: Int = 24,
    val vocalGender: String = "FEMALE", // "FEMALE" | "MALE"
    val instrumentalOnly: Boolean = false
)

data class MusicCompositionPlan(
    val title: String,
    val language: String, // "bn" | "hi" | "en"
    val genre: String,
    val mood: String,
    val bpm: Int,
    val scaleType: String, // "MAJOR" | "MINOR" | "PENTATONIC" | "RAGA_BHUPALI" | "EDM_MINOR"
    val instrumentPreset: String, // "PIANO" | "PAD" | "GUITAR" | "FLUTE" | "DJ_SYNTH"
    val drumGroove: String, // "NONE" | "LOFI" | "POP" | "DJ_EDM" | "DHOL" | "CINEMATIC"
    val rootMidi: Int,
    val lyrics: String,
    val verseLines: List<String>,
    val aiComposed: Boolean
)

data class GeneratedMusicResult(
    val trackId: String,
    val title: String,
    val artist: String,
    val genre: String,
    val mood: String,
    val language: String,
    val bpm: Int,
    val durationMs: Long,
    val filePath: String,
    val uriString: String,
    val lyrics: String,
    val hasVocalMix: Boolean,
    val statusNote: String
)

class AiMusicGeneratorEngine(private val context: Context) {

    val outputDir: File by lazy {
        File(context.filesDir, "ultron_generated_music").apply { mkdirs() }
    }

    private val compositionSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Poetic original song title (2-5 words)"),
            "language" to Schema.enumeration(listOf("en", "hi", "bn"), "Detected song language"),
            "genre" to Schema.string("Musical genre e.g. Romantic, Sad, DJ EDM, Cinematic, Classical, Devotional, Bhojpuri Folk, Ambient"),
            "mood" to Schema.string("Emotional mood"),
            "bpm" to Schema.integer("Tempo BPM between 65 and 138"),
            "scaleType" to Schema.enumeration(
                listOf("MAJOR", "MINOR", "PENTATONIC", "RAGA_BHUPALI", "EDM_MINOR"),
                "Musical scale for harmony"
            ),
            "instrumentPreset" to Schema.enumeration(
                listOf("PIANO", "PAD", "GUITAR", "FLUTE", "DJ_SYNTH"),
                "Primary lead & chord timbre"
            ),
            "drumGroove" to Schema.enumeration(
                listOf("NONE", "LOFI", "POP", "DJ_EDM", "DHOL", "CINEMATIC"),
                "Percussion rhythm pattern"
            ),
            "rootMidi" to Schema.integer("MIDI root note between 55 and 67 (e.g. 60 for C4)"),
            "lyrics" to Schema.string("Original 4-8 line lyrics in the requested language script (Bengali script for bn, Devanagari for hi, English for en), no emojis"),
            "verseLines" to Schema.array(
                items = Schema.string(),
                description = "4 to 6 short singable phrases extracted from lyrics"
            )
        )
    )

    private val primaryComposer by lazy {
        Firebase.ai.generativeModel(
            modelName = JarvisAiEngine.MODEL_HYDROGEN,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = compositionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackComposer by lazy {
        Firebase.ai.generativeModel(
            modelName = JarvisAiEngine.MODEL_FLASH_LITE,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = compositionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    suspend fun generateMusic(
        request: MusicGenerationRequest,
        onStageProgress: (String) -> Unit = {}
    ): Result<GeneratedMusicResult> = withContext(Dispatchers.Default) {
        runCatching {
            onStageProgress("Composing melody, chords & lyrics...")
            val plan = composePlan(request)

            val durationSec = request.durationSeconds.coerceIn(10, 45)
            onStageProgress("Synthesizing ${plan.instrumentPreset.lowercase()} instrumentation (${plan.bpm} BPM)...")
            val stereoPcm = synthesizeInstrumentalPcm(plan, durationSec)

            var vocalMixed = false
            var vocalNote = "Pure instrumental composition"
            if (!request.instrumentalOnly && plan.verseLines.isNotEmpty()) {
                onStageProgress("Rendering ${request.vocalGender.lowercase()} AI vocal phrasing...")
                val vocalFiles = synthesizeVocalClips(
                    lines = plan.verseLines.take(4),
                    language = plan.language,
                    vocalGender = request.vocalGender
                )
                if (vocalFiles.isNotEmpty()) {
                    vocalMixed = mixVocalClipsIntoStereoPcm(
                        stereoPcm = stereoPcm,
                        vocalClips = vocalFiles,
                        durationSec = durationSec
                    )
                    vocalFiles.forEach { runCatching { it.delete() } }
                    vocalNote = if (vocalMixed) {
                        "${request.vocalGender.lowercase().replaceFirstChar { it.uppercase() }} vocal synthesis mixed over track"
                    } else {
                        "Instrumental mix (device TTS voice audio unavailable)"
                    }
                } else {
                    vocalNote = "Instrumental mix (install offline TTS voice for vocal layering)"
                }
            }

            onStageProgress("Mastering 44.1 kHz stereo WAV audio...")
            val safeName = plan.title.lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "ultron_track" }
            val trackId = "gen_${UUID.randomUUID().toString().take(10)}"
            val outFile = File(outputDir, "${safeName}_${trackId.takeLast(5)}.wav")
            writeStereoWavFile(outFile, stereoPcm, SAMPLE_RATE)

            GeneratedMusicResult(
                trackId = trackId,
                title = plan.title,
                artist = "ULTRON Studio (${if (request.instrumentalOnly) "Instrumental" else request.vocalGender})",
                genre = plan.genre,
                mood = plan.mood,
                language = plan.language,
                bpm = plan.bpm,
                durationMs = durationSec * 1000L,
                filePath = outFile.absolutePath,
                uriString = Uri.fromFile(outFile).toString(),
                lyrics = if (request.instrumentalOnly) "Instrumental arrangement (${plan.genre} • ${plan.bpm} BPM)" else plan.lyrics,
                hasVocalMix = vocalMixed,
                statusNote = buildString {
                    append(if (plan.aiComposed) "AI-composed score" else "On-device score engine")
                    append(" • ")
                    append(vocalNote)
                }
            )
        }
    }

    private suspend fun composePlan(request: MusicGenerationRequest): MusicCompositionPlan {
        val inferred = buildHeuristicPlan(request)
        if (!isFirebaseReady(context)) return inferred

        val promptText = buildString {
            appendLine("Compose a coherent original song arrangement for this user request:")
            appendLine("Prompt: \"${request.prompt}\"")
            appendLine("Requested Genre: ${request.genre}")
            appendLine("Requested Mood: ${request.mood}")
            appendLine("Preferred Language: ${request.language}")
            appendLine("Preferred Instrument: ${request.instrument}")
            if (request.tempoBpm > 0) appendLine("Target Tempo BPM: ${request.tempoBpm}")
            appendLine("Vocal Voice: ${if (request.instrumentalOnly) "Instrumental Only" else request.vocalGender}")
            appendLine("Note: Write Bengali lyrics in Bengali script, Hindi/Bhojpuri in Devanagari, and English in English.")
        }

        val rawJson = runCatching {
            try {
                withTimeout(18_000L) {
                    val sb = StringBuilder()
                    primaryComposer.generateContentStream(promptText).collect { c ->
                        sb.append(c.text.orEmpty())
                    }
                    sb.toString()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                withTimeout(22_000L) {
                    val sb = StringBuilder()
                    fallbackComposer.generateContentStream(promptText).collect { c ->
                        sb.append(c.text.orEmpty())
                    }
                    sb.toString()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is RequestTimeoutException || e is QuotaExceededException ||
                    (e is ServerException && ("429" in e.message.orEmpty() || "503" in e.message.orEmpty()))
                ) {
                    withTimeout(22_000L) {
                        val sb = StringBuilder()
                        fallbackComposer.generateContentStream(promptText).collect { c ->
                            sb.append(c.text.orEmpty())
                        }
                        sb.toString()
                    }
                } else {
                    Log.w(MUSIC_TAG, "Gemini music composer failed; using local musical planner", e)
                    ""
                }
            }
        }.getOrDefault("")

        if (rawJson.isBlank()) return inferred
        return runCatching {
            val obj = JSONObject(rawJson)
            val linesArr = obj.optJSONArray("verseLines")
            val lines = if (linesArr != null) {
                (0 until linesArr.length()).mapNotNull { i ->
                    linesArr.optString(i).trim().takeIf { it.isNotBlank() }
                }
            } else {
                inferred.verseLines
            }
            val requestedBpm = if (request.tempoBpm in 55..170) request.tempoBpm else obj.optInt("bpm", inferred.bpm).coerceIn(64, 148)
            MusicCompositionPlan(
                title = obj.optString("title", inferred.title).ifBlank { inferred.title },
                language = obj.optString("language", inferred.language).ifBlank { inferred.language },
                genre = if (request.genre != "Auto") request.genre else obj.optString("genre", inferred.genre),
                mood = if (request.mood != "Auto") request.mood else obj.optString("mood", inferred.mood),
                bpm = requestedBpm,
                scaleType = obj.optString("scaleType", inferred.scaleType),
                instrumentPreset = if (request.instrument != "Auto") mapInstrumentOverride(request.instrument) else obj.optString("instrumentPreset", inferred.instrumentPreset),
                drumGroove = obj.optString("drumGroove", inferred.drumGroove),
                rootMidi = obj.optInt("rootMidi", inferred.rootMidi).coerceIn(52, 68),
                lyrics = obj.optString("lyrics", inferred.lyrics).ifBlank { inferred.lyrics },
                verseLines = lines.ifEmpty { inferred.verseLines },
                aiComposed = true
            )
        }.getOrElse { inferred }
    }

    private fun mapInstrumentOverride(choice: String): String {
        val u = choice.uppercase()
        return when {
            "PIANO" in u -> "PIANO"
            "FLUTE" in u || "BANSURI" in u -> "FLUTE"
            "GUITAR" in u -> "GUITAR"
            "DJ" in u || "EDM" in u || "SAW" in u -> "DJ_SYNTH"
            else -> "PAD"
        }
    }

    private suspend fun synthesizeVocalClips(
        lines: List<String>,
        language: String,
        vocalGender: String
    ): List<File> = withTimeoutOrNull(9_000L) {
        suspendCancellableCoroutine { cont ->
            var ttsRef: TextToSpeech? = null
            val locale = when (language.lowercase()) {
                "bn" -> Locale.forLanguageTag("bn-IN")
                "hi" -> Locale.forLanguageTag("hi-IN")
                else -> Locale.US
            }
            val tempDir = File(context.cacheDir, "ultron_vocal_tmp").apply { mkdirs() }
            val generated = mutableListOf<File>()
            val expectedCount = lines.size
            var completedCount = 0

            val engine = TextToSpeech(context.applicationContext) { status ->
                val tts = ttsRef
                if (status != TextToSpeech.SUCCESS || tts == null) {
                    if (cont.isActive) cont.resume(emptyList())
                    runCatching { tts?.shutdown() }
                    return@TextToSpeech
                }
                val langSupport = tts.isLanguageAvailable(locale)
                if (langSupport >= TextToSpeech.LANG_AVAILABLE) {
                    tts.language = locale
                } else {
                    tts.language = Locale.US
                }
                // Pick matching male/female profile voice when available
                runCatching {
                    val wantFemale = !vocalGender.equals("MALE", ignoreCase = true)
                    val matchingVoice = tts.voices?.firstOrNull { v ->
                        val sameLang = v.locale?.language == tts.language?.language
                        val n = v.name.lowercase()
                        val matchesGender = if (wantFemale) ("female" in n || "#f" in n) else ("male" in n || "#m" in n)
                        sameLang && matchesGender
                    }
                    if (matchingVoice != null) tts.voice = matchingVoice
                    tts.setPitch(if (wantFemale) 1.12f else 0.88f)
                    tts.setSpeechRate(0.92f)
                }

                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        completedCount += 1
                        if (completedCount >= expectedCount && cont.isActive) {
                            runCatching { tts.shutdown() }
                            cont.resume(generated.filter { it.exists() && it.length() > 44L })
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        completedCount += 1
                        if (completedCount >= expectedCount && cont.isActive) {
                            runCatching { tts.shutdown() }
                            cont.resume(generated.filter { it.exists() && it.length() > 44L })
                        }
                    }
                })

                lines.forEachIndexed { idx, line ->
                    val out = File(tempDir, "line_${System.currentTimeMillis()}_$idx.wav")
                    generated.add(out)
                    val params = Bundle().apply {
                        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.9f)
                    }
                    tts.synthesizeToFile(line, params, out, "v_$idx")
                }
            }
            ttsRef = engine
            cont.invokeOnCancellation {
                runCatching { engine.shutdown() }
                generated.forEach { runCatching { it.delete() } }
            }
        }
    }.orEmpty()

    companion object {
        fun buildHeuristicPlan(request: MusicGenerationRequest): MusicCompositionPlan {
            val lower = request.prompt.lowercase()
            val lang = when {
                request.language != "auto" -> request.language
                listOf("bengali", "bangla", "বাংলা", "গান", "প্রেম").any { it in lower } -> "bn"
                listOf("hindi", "bhojpuri", "हिंदी", "भोजपुरी", "गाना", "pyaar", "dard").any { it in lower } -> "hi"
                "english" in lower -> "en"
                listOf("ekta", "gaan", "banao").any { it in lower } -> "bn"
                listOf("gaana", "bajao").any { it in lower } -> "hi"
                else -> "en"
            }
            val genre = when {
                request.genre != "Auto" -> request.genre
                "dj" in lower || "edm" in lower || "party" in lower -> "DJ EDM"
                "bhojpuri" in lower -> "Bhojpuri Folk"
                "romantic" in lower || "love" in lower -> "Romantic"
                "sad" in lower || "dard" in lower -> "Sad Acoustic"
                "devotional" in lower || "bhajan" in lower -> "Devotional"
                "cinematic" in lower || "epic" in lower -> "Cinematic"
                "classical" in lower -> "Classical"
                "relax" in lower || "ambient" in lower || "calm" in lower -> "Ambient Chill"
                else -> "Melodic Pop"
            }
            val bpm = if (request.tempoBpm in 55..170) {
                request.tempoBpm
            } else {
                when {
                    "dj" in genre.lowercase() || "edm" in genre.lowercase() -> 126
                    "bhojpuri" in genre.lowercase() -> 114
                    "sad" in genre.lowercase() || "ambient" in genre.lowercase() -> 74
                    "romantic" in genre.lowercase() -> 86
                    "cinematic" in genre.lowercase() -> 96
                    else -> 102
                }
            }
            val scaleType = when {
                "sad" in genre.lowercase() -> "MINOR"
                "dj" in genre.lowercase() -> "EDM_MINOR"
                "bhojpuri" in genre.lowercase() || "devotional" in genre.lowercase() || "classical" in genre.lowercase() -> "RAGA_BHUPALI"
                "romantic" in genre.lowercase() -> "PENTATONIC"
                else -> "MAJOR"
            }
            val instrument = when {
                request.instrument != "Auto" -> when {
                    "piano" in request.instrument.lowercase() -> "PIANO"
                    "flute" in request.instrument.lowercase() -> "FLUTE"
                    "guitar" in request.instrument.lowercase() -> "GUITAR"
                    "dj" in request.instrument.lowercase() || "synth" in request.instrument.lowercase() -> "DJ_SYNTH"
                    else -> "PAD"
                }
                "dj" in genre.lowercase() -> "DJ_SYNTH"
                "sad" in genre.lowercase() -> "PIANO"
                "romantic" in genre.lowercase() -> "GUITAR"
                "bhojpuri" in genre.lowercase() || "devotional" in genre.lowercase() || "classical" in genre.lowercase() -> "FLUTE"
                else -> "PAD"
            }
            val groove = when {
                "dj" in genre.lowercase() -> "DJ_EDM"
                "bhojpuri" in genre.lowercase() -> "DHOL"
                "ambient" in genre.lowercase() || "devotional" in genre.lowercase() -> "NONE"
                "sad" in genre.lowercase() || "romantic" in genre.lowercase() -> "LOFI"
                "cinematic" in genre.lowercase() -> "CINEMATIC"
                else -> "POP"
            }
            val lines = when (lang) {
                "bn" -> listOf(
                    "রাতের আকাশে ভাসে নীল তারার আলো",
                    "নীরব সুরে বাজে মনের কথাগুলো",
                    "স্বপ্নের পথে হাঁটে নতুন এক দিন",
                    "আলট্রন সুরে আজ বাঁধা এই মন"
                )
                "hi" -> listOf(
                    "नीले आसमान में गूंजे नया तराना",
                    "धड़कनों के संग चले यादों का अफसाना",
                    "खामोश रातों में रोशनी सी छाई",
                    "हर धुन में बसी एक नई कहानी"
                )
                else -> listOf(
                    "Neon horizons glow across the midnight sky",
                    "Echoes in the rhythm lift the quiet night",
                    "Pulse of silver thunder keeps the dream alive",
                    "Spinning through the starlight into morning light"
                )
            }
            val title = when (lang) {
                "bn" -> "Neel Akasher Sur"
                "hi" -> "Naya Taraana"
                else -> "Neon Skyline Echo"
            }
            return MusicCompositionPlan(
                title = title,
                language = lang,
                genre = genre,
                mood = if (request.mood != "Auto") request.mood else genre,
                bpm = bpm,
                scaleType = scaleType,
                instrumentPreset = instrument,
                drumGroove = groove,
                rootMidi = if (scaleType == "MINOR" || scaleType == "EDM_MINOR") 57 else 60,
                lyrics = lines.joinToString("\n"),
                verseLines = lines,
                aiComposed = false
            )
        }

        private fun scaleIntervals(scaleType: String): IntArray = when (scaleType) {
            "MINOR" -> intArrayOf(0, 2, 3, 5, 7, 8, 10, 12)
            "EDM_MINOR" -> intArrayOf(0, 2, 3, 5, 7, 8, 10, 12)
            "PENTATONIC" -> intArrayOf(0, 2, 4, 7, 9, 12, 14, 16)
            "RAGA_BHUPALI" -> intArrayOf(0, 2, 4, 7, 9, 12, 14, 16)
            else -> intArrayOf(0, 2, 4, 5, 7, 9, 11, 12)
        }

        private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

        /**
         * Pure DSP stereo multi-track synthesizer (chord pad/piano + bass + arpeggio lead + drum synthesis).
         * Returns interleaved stereo float buffer [-1.0..1.0].
         */
        fun synthesizeInstrumentalPcm(
            plan: MusicCompositionPlan,
            durationSeconds: Int
        ): DoubleArray {
            val totalFrames = durationSeconds.coerceIn(5, 60) * SAMPLE_RATE
            val out = DoubleArray(totalFrames * 2)
            val scale = scaleIntervals(plan.scaleType)
            val beatSec = 60.0 / plan.bpm.coerceIn(60, 155)
            val beatFrames = (beatSec * SAMPLE_RATE).roundToInt().coerceAtLeast(1)
            val stepFrames = (beatFrames / 2).coerceAtLeast(1) // 8th-note resolution

            val chordDegrees = intArrayOf(0, 4, 2, 3) // I - V - iii - IV / vi feel
            val melodyPattern = when (plan.scaleType) {
                "RAGA_BHUPALI" -> intArrayOf(0, 2, 3, 4, 3, 2, 4, 5)
                "EDM_MINOR" -> intArrayOf(0, 4, 3, 4, 5, 4, 2, 0)
                else -> intArrayOf(0, 2, 4, 3, 5, 4, 2, 1)
            }

            // Render chords + bass per beat
            var frame = 0
            var beatIndex = 0
            while (frame < totalFrames) {
                val chordRootDeg = chordDegrees[(beatIndex / 4) % chordDegrees.size]
                val bassMidi = plan.rootMidi - 12 + scale[chordRootDeg % scale.size]
                val chordNotes = intArrayOf(
                    plan.rootMidi + scale[chordRootDeg % scale.size],
                    plan.rootMidi + scale[(chordRootDeg + 2) % scale.size],
                    plan.rootMidi + scale[(chordRootDeg + 4) % scale.size]
                )
                val endChord = minOf(totalFrames, frame + beatFrames)
                val bassHz = midiToHz(bassMidi)
                val padGain = if (plan.drumGroove == "NONE") 0.24 else 0.17

                if (beatIndex % 2 == 0) {
                    val chordDur = minOf(totalFrames, frame + beatFrames * 2) - frame
                    for (i in 0 until chordDur) {
                        val t = i.toDouble() / SAMPLE_RATE
                        val env = (1.0 - exp(-t * 18.0)) * exp(-t * 1.4)
                        var sigL = 0.0
                        var sigR = 0.0
                        for (cIdx in chordNotes.indices) {
                            val hz = midiToHz(chordNotes[cIdx])
                            val pan = (cIdx - 1) * 0.22
                            val voice = when (plan.instrumentPreset) {
                                "DJ_SYNTH" -> 0.65 * sin(2 * PI * hz * t) + 0.35 * sin(2 * PI * hz * 1.004 * t)
                                "PIANO" -> 0.7 * sin(2 * PI * hz * t) + 0.22 * sin(2 * PI * hz * 2.0 * t) * exp(-t * 3.5)
                                else -> 0.8 * sin(2 * PI * hz * t) + 0.2 * sin(2 * PI * hz * 2.0 * t)
                            }
                            sigL += voice * (1.0 - pan * 0.35)
                            sigR += voice * (1.0 + pan * 0.35)
                        }
                        val bass = sin(2 * PI * bassHz * t) * exp(-t * 2.2) * 0.26
                        val idx = (frame + i) * 2
                        out[idx] += (sigL * padGain * env) + bass
                        out[idx + 1] += (sigR * padGain * env) + bass
                    }
                }

                // Drum groove on beat & half-beat
                renderBeatPercussion(out, frame, beatFrames, beatIndex, plan.drumGroove, totalFrames)
                frame = endChord
                beatIndex++
            }

            // Render expressive melody line across 8th-note grid
            var sFrame = 0
            var stepIdx = 0
            while (sFrame < totalFrames) {
                val rest = (stepIdx % 4 == 3 && plan.drumGroove != "DJ_EDM")
                if (!rest) {
                    val deg = melodyPattern[stepIdx % melodyPattern.size]
                    val midi = plan.rootMidi + 12 + scale[deg % scale.size]
                    val hz = midiToHz(midi)
                    val len = minOf(totalFrames - sFrame, (stepFrames * 1.4).toInt())
                    for (i in 0 until len) {
                        val t = i.toDouble() / SAMPLE_RATE
                        val voice = when (plan.instrumentPreset) {
                            "FLUTE" -> {
                                val vib = 1.0 + 0.004 * sin(2 * PI * 5.2 * t)
                                val env = (1.0 - exp(-t * 14.0)) * exp(-t * 2.4)
                                (0.78 * sin(2 * PI * hz * vib * t) + 0.16 * sin(4 * PI * hz * t)) * env * 0.24
                            }
                            "GUITAR" -> {
                                val env = exp(-t * 6.5) * (1.0 - exp(-t * 95.0))
                                (0.65 * sin(2 * PI * hz * t) + 0.25 * sin(4 * PI * hz * t) + 0.10 * sin(6 * PI * hz * t)) * env * 0.25
                            }
                            "DJ_SYNTH" -> {
                                val env = (1.0 - exp(-t * 60.0)) * exp(-t * 5.5)
                                (0.55 * sin(2 * PI * hz * t) + 0.30 * sin(2 * PI * hz * 1.007 * t) + 0.20 * sin(4 * PI * hz * t)) * env * 0.24
                            }
                            else -> {
                                val env = (1.0 - exp(-t * 75.0)) * exp(-t * 4.2)
                                (0.72 * sin(2 * PI * hz * t) + 0.22 * sin(4 * PI * hz * t) * exp(-t * 6.0)) * env * 0.24
                            }
                        }
                        val idx = (sFrame + i) * 2
                        out[idx] += voice * 0.92
                        out[idx + 1] += voice * 1.05
                    }
                }
                sFrame += stepFrames
                stepIdx++
            }

            // Soft fade-in (0.4s) & fade-out (1.2s) + warm tanh limiter
            val fadeInSamples = minOf(totalFrames / 8, (0.4 * SAMPLE_RATE).toInt())
            val fadeOutSamples = minOf(totalFrames / 4, (1.2 * SAMPLE_RATE).toInt())
            for (f in 0 until totalFrames) {
                val gain = when {
                    f < fadeInSamples -> f.toDouble() / fadeInSamples.coerceAtLeast(1)
                    f >= totalFrames - fadeOutSamples -> (totalFrames - f).toDouble() / fadeOutSamples.coerceAtLeast(1)
                    else -> 1.0
                }
                val lIdx = f * 2
                out[lIdx] = tanh(out[lIdx] * gain * 0.92)
                out[lIdx + 1] = tanh(out[lIdx + 1] * gain * 0.92)
            }
            return out
        }

        private fun renderBeatPercussion(
            out: DoubleArray,
            startFrame: Int,
            beatFrames: Int,
            beatIndex: Int,
            groove: String,
            totalFrames: Int
        ) {
            if (groove == "NONE") return
            val hasKick = when (groove) {
                "DJ_EDM" -> true
                "DHOL" -> beatIndex % 2 == 0 || beatIndex % 4 == 3
                "CINEMATIC" -> beatIndex % 4 == 0
                else -> beatIndex % 2 == 0
            }
            if (hasKick) {
                val kickLen = minOf(totalFrames - startFrame, (0.16 * SAMPLE_RATE).toInt())
                val startHz = if (groove == "DHOL") 140.0 else 115.0
                val endHz = if (groove == "DHOL") 62.0 else 44.0
                var phase = 0.0
                for (i in 0 until kickLen) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = endHz + (startHz - endHz) * exp(-t * 28.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val env = exp(-t * (if (groove == "DJ_EDM") 16.0 else 20.0))
                    val sample = sin(phase) * env * 0.34
                    val idx = (startFrame + i) * 2
                    out[idx] += sample
                    out[idx + 1] += sample
                }
            }

            // Off-beat hi-hat shimmer for POP / DJ_EDM / LOFI
            if (groove == "DJ_EDM" || groove == "POP" || groove == "LOFI") {
                val hatStart = startFrame + (beatFrames / 2)
                if (hatStart < totalFrames) {
                    val hatLen = minOf(totalFrames - hatStart, (0.045 * SAMPLE_RATE).toInt())
                    var lcg = (beatIndex * 1103515245 + 12345)
                    for (i in 0 until hatLen) {
                        lcg = lcg * 1664525 + 1013904223
                        val white = ((lcg ushr 16) and 0xFFFF) / 32768.0 - 1.0
                        val t = i.toDouble() / SAMPLE_RATE
                        val env = exp(-t * 85.0)
                        val hi = white * env * (if (groove == "LOFI") 0.045 else 0.075)
                        val idx = (hatStart + i) * 2
                        out[idx] += hi
                        out[idx + 1] += hi * 0.9
                    }
                }
            }
        }

        private fun mixVocalClipsIntoStereoPcm(
            stereoPcm: DoubleArray,
            vocalClips: List<File>,
            durationSec: Int
        ): Boolean {
            if (vocalClips.isEmpty()) return false
            val totalFrames = stereoPcm.size / 2
            val startOffsetFrames = (1.5 * SAMPLE_RATE).toInt().coerceAtMost(totalFrames / 4)
            val usableFrames = (totalFrames - startOffsetFrames - SAMPLE_RATE).coerceAtLeast(1)
            val slotFrames = (usableFrames / vocalClips.size).coerceAtLeast(SAMPLE_RATE)
            var mixedAny = false

            vocalClips.forEachIndexed { idx, file ->
                val clipSamples = readWavMonoResampled(file, SAMPLE_RATE) ?: return@forEachIndexed
                if (clipSamples.isEmpty()) return@forEachIndexed
                mixedAny = true
                val baseFrame = startOffsetFrames + idx * slotFrames
                val maxPlay = minOf(clipSamples.size, totalFrames - baseFrame)
                for (i in 0 until maxPlay) {
                    val fIdx = (baseFrame + i) * 2
                    val vocal = clipSamples[i] * 0.72
                    // Gently duck instrumental bed during sung/spoken phrases
                    stereoPcm[fIdx] = tanh(stereoPcm[fIdx] * 0.65 + vocal)
                    stereoPcm[fIdx + 1] = tanh(stereoPcm[fIdx + 1] * 0.65 + vocal)
                }
            }
            return mixedAny
        }

        private fun readWavMonoResampled(file: File, targetRate: Int): DoubleArray? {
            if (!file.exists() || file.length() <= 44L) return null
            return runCatching {
                val bytes = file.readBytes()
                if (bytes.size < 44) return null
                val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                val channels = bb.getShort(22).toInt().coerceIn(1, 2)
                val srcRate = bb.getInt(24).coerceIn(8000, 96000)
                val bitsPerSample = bb.getShort(34).toInt()
                if (bitsPerSample != 16) return null

                // Scan for "data" chunk offset cleanly
                var pos = 12
                var dataStart = 44
                var dataLen = bytes.size - 44
                while (pos + 8 <= bytes.size) {
                    val id = String(bytes, pos, 4)
                    val sz = bb.getInt(pos + 4).coerceAtLeast(0)
                    if (id == "data") {
                        dataStart = pos + 8
                        dataLen = minOf(sz, bytes.size - dataStart)
                        break
                    }
                    pos += 8 + sz
                }
                val frameBytes = channels * 2
                val frameCount = (dataLen / frameBytes).coerceAtLeast(0)
                if (frameCount == 0) return null
                val mono = DoubleArray(frameCount)
                for (f in 0 until frameCount) {
                    val off = dataStart + f * frameBytes
                    val s0 = bb.getShort(off).toDouble() / 32768.0
                    mono[f] = if (channels == 2) {
                        val s1 = bb.getShort(off + 2).toDouble() / 32768.0
                        (s0 + s1) * 0.5
                    } else s0
                }
                if (srcRate == targetRate) return mono
                val outLen = ((frameCount.toLong() * targetRate) / srcRate).toInt().coerceAtLeast(1)
                DoubleArray(outLen) { outIdx ->
                    val srcPos = outIdx.toDouble() * srcRate / targetRate
                    val i0 = srcPos.toInt().coerceIn(0, frameCount - 1)
                    val i1 = (i0 + 1).coerceIn(0, frameCount - 1)
                    val frac = srcPos - i0
                    mono[i0] * (1.0 - frac) + mono[i1] * frac
                }
            }.getOrNull()
        }

        fun writeStereoWavFile(file: File, stereoPcm: DoubleArray, sampleRate: Int) {
            file.parentFile?.mkdirs()
            val numSamples = stereoPcm.size
            val dataBytes = numSamples * 2
            val byteRate = sampleRate * 2 * 2
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray())
                putInt(36 + dataBytes)
                put("WAVE".toByteArray())
                put("fmt ".toByteArray())
                putInt(16) // PCM fmt chunk size
                putShort(1) // PCM format
                putShort(2) // Stereo
                putInt(sampleRate)
                putInt(byteRate)
                putShort(4) // Block align
                putShort(16) // Bits per sample
                put("data".toByteArray())
                putInt(dataBytes)
            }.array()

            BufferedOutputStream(FileOutputStream(file)).use { out ->
                out.write(header)
                val pcmBytes = ByteArray(dataBytes)
                for (i in 0 until numSamples) {
                    val v = (stereoPcm[i].coerceIn(-1.0, 1.0) * 32767.0).roundToInt().toShort()
                    pcmBytes[i * 2] = (v.toInt() and 0xFF).toByte()
                    pcmBytes[i * 2 + 1] = ((v.toInt() shr 8) and 0xFF).toByte()
                }
                out.write(pcmBytes)
            }
        }
    }
}
