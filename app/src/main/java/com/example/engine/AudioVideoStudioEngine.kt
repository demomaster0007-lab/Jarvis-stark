package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

data class SubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class EqualizerState(
    val supported: Boolean = false,
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val minBandMb: Int = -1500,
    val maxBandMb: Int = 1500,
    val bassStrength: Int = 0, // 0..1000
    val statusNote: String = "Equalizer ready when audio session is active."
)

/**
 * Real Android MediaRecorder audio capture into the app-private vault (.m4a AAC)
 * with live max-amplitude polling for waveform UI.
 */
class AudioRecorderController(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    fun startRecording(outFile: File): Result<File> = runCatching {
        stopRecording()
        outFile.parentFile?.mkdirs()
        @Suppress("DEPRECATION")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioEncodingBitRate(128_000)
        mr.setAudioSamplingRate(44_100)
        mr.setOutputFile(outFile.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        currentFile = outFile
        outFile
    }

    fun readAmplitudeNormalized(): Float {
        val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        return (amp / 32767f).coerceIn(0f, 1f)
    }

    fun stopRecording(): File? {
        val target = currentFile
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        currentFile = null
        return target?.takeIf { it.exists() && it.length() > 0L }
    }

    fun release() {
        runCatching { recorder?.release() }
        recorder = null
    }
}

/**
 * Real Android AudioFX 5-band Equalizer + BassBoost bound to ExoPlayer audioSessionId.
 */
class AudioEffectsController {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var boundSessionId: Int = 0

    fun bindToSession(sessionId: Int): EqualizerState {
        if (sessionId <= 0) {
            return EqualizerState(supported = false, statusNote = "Play audio to activate hardware/DSP AudioFX session.")
        }
        if (boundSessionId == sessionId && equalizer != null) {
            return snapshotState()
        }
        release()
        return runCatching {
            val eq = Equalizer(0, sessionId).apply { enabled = true }
            val bb = runCatching { BassBoost(0, sessionId).apply { enabled = true } }.getOrNull()
            equalizer = eq
            bassBoost = bb
            boundSessionId = sessionId
            snapshotState()
        }.getOrElse { err ->
            EqualizerState(supported = false, statusNote = "AudioFX unavailable on this device output: ${err.localizedMessage ?: "Unsupported"}")
        }
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int): EqualizerState {
        val eq = equalizer ?: return EqualizerState(supported = false, statusNote = "Start audio playback first.")
        runCatching {
            val bands = eq.numberOfBands.toInt()
            if (bandIndex in 0 until bands) {
                val range = eq.bandLevelRange
                val clamped = levelMb.coerceIn(range[0].toInt(), range[1].toInt()).toShort()
                eq.setBandLevel(bandIndex.toShort(), clamped)
            }
        }
        return snapshotState()
    }

    fun setBassStrength(strength: Int): EqualizerState {
        runCatching {
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    bb.setStrength(strength.coerceIn(0, 1000).toShort())
                }
            }
        }
        return snapshotState()
    }

    fun snapshotState(): EqualizerState {
        val eq = equalizer ?: return EqualizerState(supported = false)
        val range = runCatching { eq.bandLevelRange }.getOrDefault(shortArrayOf(-1500, 1500))
        val bandsCount = runCatching { eq.numberOfBands.toInt() }.getOrDefault(5).coerceAtMost(5)
        val levels = (0 until bandsCount).map { idx ->
            runCatching { eq.getBandLevel(idx.toShort()).toInt() }.getOrDefault(0)
        }
        val bass = runCatching { bassBoost?.roundedStrength?.toInt() ?: 0 }.getOrDefault(0)
        return EqualizerState(
            supported = true,
            bandLevelsMb = levels,
            minBandMb = range[0].toInt(),
            maxBandMb = range[1].toInt(),
            bassStrength = bass,
            statusNote = "5-Band Equalizer active (Session #$boundSessionId)"
        )
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        boundSessionId = 0
    }
}

/**
 * Pure PCM 16-bit WAV trimmer & synthesizer helper.
 */
object WavAudioTrimmer {
    fun trimWavFile(inputWav: File, outputWav: File, startMs: Long, endMs: Long): Result<File> = runCatching {
        require(inputWav.exists()) { "Source WAV file missing." }
        val bytes = inputWav.readBytes()
        require(bytes.size > 44) { "Invalid WAV file." }
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val channels = bb.getShort(22).toInt().coerceAtLeast(1)
        val sampleRate = bb.getInt(24).coerceAtLeast(8000)
        val bitsPerSample = bb.getShort(34).toInt().coerceAtLeast(8)
        val bytesPerSampleFrame = (channels * (bitsPerSample / 8)).coerceAtLeast(2)

        val pcmOffset = 44
        val pcmLength = (bytes.size - pcmOffset).coerceAtLeast(0)
        val bytesPerMs = (sampleRate * bytesPerSampleFrame) / 1000.0
        val startByte = ((startMs.coerceAtLeast(0L) * bytesPerMs).toInt() / bytesPerSampleFrame) * bytesPerSampleFrame
        val rawEndByte = ((endMs.coerceAtLeast(startMs + 250L) * bytesPerMs).toInt() / bytesPerSampleFrame) * bytesPerSampleFrame
        val clampedStart = startByte.coerceIn(0, pcmLength)
        val clampedEnd = rawEndByte.coerceIn(clampedStart, pcmLength)
        val slicedSize = (clampedEnd - clampedStart).coerceAtLeast(0)
        require(slicedSize > 0) { "Trim window has zero audio bytes." }

        val header = bytes.copyOfRange(0, 44)
        val hBuf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        hBuf.putInt(4, 36 + slicedSize)
        hBuf.putInt(40, slicedSize)

        outputWav.parentFile?.mkdirs()
        FileOutputStream(outputWav).use { fos ->
            fos.write(header)
            fos.write(bytes, pcmOffset + clampedStart, slicedSize)
        }
        outputWav
    }
}

object VideoMediaTools {
    suspend fun extractThumbnail(context: Context, uriString: String, timeUs: Long = 1_500_000L): Bitmap? =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                val uri = Uri.parse(uriString)
                if (uri.scheme == "file" || uriString.startsWith("/")) {
                    retriever.setDataSource(uri.path ?: uriString)
                } else {
                    retriever.setDataSource(context, uri)
                }
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    suspend fun trimMp4Video(
        context: Context,
        sourceUriString: String,
        outputFile: File,
        startMs: Long,
        endMs: Long
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(endMs > startMs) { "End time must be after start time." }
            outputFile.parentFile?.mkdirs()
            val extractor = MediaExtractor()
            val uri = Uri.parse(sourceUriString)
            if (uri.scheme == "file" || sourceUriString.startsWith("/")) {
                extractor.setDataSource(uri.path ?: sourceUriString)
            } else {
                extractor.setDataSource(context, uri, null)
            }
            val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val trackIndexMap = mutableMapOf<Int, Int>()
            var maxBuf = 256 * 1024
            try {
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                        extractor.selectTrack(i)
                        val dst = muxer.addTrack(fmt)
                        trackIndexMap[i] = dst
                        if (fmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                            maxBuf = maxOf(maxBuf, fmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                        }
                    }
                }
                require(trackIndexMap.isNotEmpty()) { "No playable audio or video track found in source." }
                muxer.start()
                val startUs = startMs * 1000L
                val endUs = endMs * 1000L
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                val buffer = ByteBuffer.allocate(maxBuf)
                val info = MediaCodec.BufferInfo()
                while (true) {
                    val trackIdx = extractor.sampleTrackIndex
                    if (trackIdx < 0) break
                    val sampleTime = extractor.sampleTime
                    if (sampleTime > endUs) break
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break
                    val dstIdx = trackIndexMap[trackIdx]
                    if (dstIdx != null && sampleTime >= startUs) {
                        info.offset = 0
                        info.size = size
                        info.presentationTimeUs = sampleTime - startUs
                        info.flags = extractor.sampleFlags
                        muxer.writeSampleData(dstIdx, buffer, info)
                    }
                    extractor.advance()
                }
            } finally {
                runCatching { muxer.stop() }
                runCatching { muxer.release() }
                runCatching { extractor.release() }
            }
            outputFile
        }
    }

    fun parseSrtOrVtt(rawText: String): List<SubtitleCue> {
        val cleaned = rawText.replace("\r\n", "\n").removePrefix("WEBVTT").trim()
        if (cleaned.isBlank()) return emptyList()
        val blocks = cleaned.split(Regex("\\n\\s*\\n"))
        val cues = mutableListOf<SubtitleCue>()
        var autoIdx = 1
        blocks.forEach { block ->
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val timeIdx = lines.indexOfFirst { "-->" in it }
            if (timeIdx >= 0) {
                val times = lines[timeIdx].split("-->")
                if (times.size >= 2) {
                    val startMs = parseTimestampMs(times[0].trim())
                    val endMs = parseTimestampMs(times[1].trim().substringBefore(" "))
                    val text = lines.drop(timeIdx + 1).joinToString("\n")
                    if (startMs != null && endMs != null && text.isNotBlank()) {
                        cues.add(SubtitleCue(index = autoIdx++, startMs = startMs, endMs = endMs, text = text))
                    }
                }
            }
        }
        return cues
    }

    fun activeSubtitleAt(cues: List<SubtitleCue>, positionMs: Long): String? {
        return cues.firstOrNull { positionMs in it.startMs..it.endMs }?.text
    }

    private fun parseTimestampMs(raw: String): Long? {
        val normalized = raw.trim().replace(',', '.')
        val parts = normalized.split(":")
        return when (parts.size) {
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val secParts = parts[2].split(".")
                val s = secParts[0].toLongOrNull() ?: return null
                val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLongOrNull() ?: 0L
                ((h * 3600 + m * 60 + s) * 1000L) + ms
            }
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val secParts = parts[1].split(".")
                val s = secParts[0].toLongOrNull() ?: return null
                val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLongOrNull() ?: 0L
                ((m * 60 + s) * 1000L) + ms
            }
            else -> null
        }
    }
}

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code Generator (Version 1..4, Byte Mode, EC Level L)
 * Supports up to 78 UTF-8 bytes with genuine GF(256) Reed-Solomon error correction,
 * finder/alignment/timing patterns, data masking, and BCH(15,5) format bits.
 */
object UltronQrEncoder {
    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val totalCodewords: Int,
        val ecCodewords: Int,
        val alignmentPos: Int?
    )

    private val SPECS = listOf(
        VersionSpec(1, 21, 26, 7, null),
        VersionSpec(2, 25, 44, 10, 18),
        VersionSpec(3, 29, 70, 15, 22),
        VersionSpec(4, 33, 100, 20, 26)
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    fun encodeToMatrix(text: String): Result<Array<BooleanArray>> = runCatching {
        val dataBytes = text.toByteArray(Charsets.UTF_8)
        require(dataBytes.isNotEmpty()) { "Cannot encode empty QR payload." }
        val spec = SPECS.firstOrNull { dataBytes.size + 2 <= (it.totalCodewords - it.ecCodewords) }
            ?: error("Payload too long (${dataBytes.size} bytes; max 78 bytes supported).")

        val dataCapacity = spec.totalCodewords - spec.ecCodewords
        val bits = mutableListOf<Int>()
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value shr i) and 1)
        }
        // Byte mode = 0100, 8-bit char count
        appendBits(0b0100, 4)
        appendBits(dataBytes.size, 8)
        dataBytes.forEach { b -> appendBits(b.toInt() and 0xFF, 8) }
        val totalDataBits = dataCapacity * 8
        appendBits(0, min(4, totalDataBits - bits.size))
        while (bits.size % 8 != 0) bits.add(0)
        var padIndex = 0
        while (bits.size < totalDataBits) {
            appendBits(if (padIndex % 2 == 0) 0xEC else 0x11, 8)
            padIndex++
        }

        val dataCodewords = IntArray(dataCapacity) { idx ->
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or bits[idx * 8 + b]
            v
        }
        val ecCodewords = computeReedSolomon(dataCodewords, spec.ecCodewords)
        val allCodewords = dataCodewords + ecCodewords

        val size = spec.size
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        fun setModule(r: Int, c: Int, dark: Boolean, fn: Boolean = true) {
            modules[r][c] = dark
            if (fn) isFunction[r][c] = true
        }

        fun placeFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r !in 0 until size || c !in 0 until size) continue
                    val dark = dr in 0..6 && dc in 0..6 &&
                        (dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4))
                    setModule(r, c, dark)
                }
            }
        }

        placeFinder(0, 0)
        placeFinder(0, size - 7)
        placeFinder(size - 7, 0)

        spec.alignmentPos?.let { pos ->
            for (dr in -2..2) {
                for (dc in -2..2) {
                    val dark = dr == -2 || dr == 2 || dc == -2 || dc == 2 || (dr == 0 && dc == 0)
                    setModule(pos + dr, pos + dc, dark)
                }
            }
        }

        for (i in 8 until size - 8) {
            val dark = i % 2 == 0
            if (!isFunction[6][i]) setModule(6, i, dark)
            if (!isFunction[i][6]) setModule(i, 6, dark)
        }
        setModule(size - 8, 8, true)

        // Reserve format areas
        for (i in 0..8) {
            if (i != 6) {
                isFunction[8][i] = true
                isFunction[i][8] = true
            }
        }
        for (i in 0..7) isFunction[8][size - 1 - i] = true
        for (i in 0..6) isFunction[size - 1 - i][8] = true

        // Place data bits (zigzag up/down)
        val bitstream = mutableListOf<Int>()
        allCodewords.forEach { cw ->
            for (b in 7 downTo 0) bitstream.add((cw shr b) and 1)
        }
        var bitIdx = 0
        var dirUp = true
        var col = size - 1
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until size) {
                val r = if (dirUp) size - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunction[r][c]) {
                        val bit = if (bitIdx < bitstream.size) bitstream[bitIdx++] else 0
                        val mask = ((r + c) % 2 == 0) // Mask pattern 0
                        modules[r][c] = (bit == 1) xor mask
                    }
                }
            }
            dirUp = !dirUp
            col -= 2
        }

        // Write Format Info for EC Level L (01) + Mask 0 (000) -> 15-bit BCH + XOR 0x5412 = 0b111011111000100
        val formatBits = 0b111011111000100
        for (i in 0..5) {
            val bit = ((formatBits shr (14 - i)) and 1) == 1
            modules[8][i] = bit
            modules[size - 1 - i][8] = bit
        }
        modules[8][7] = ((formatBits shr 8) and 1) == 1
        modules[8][8] = ((formatBits shr 7) and 1) == 1
        modules[7][8] = ((formatBits shr 6) and 1) == 1
        modules[size - 7][8] = ((formatBits shr 8) and 1) == 1
        for (i in 9..14) {
            val bit = ((formatBits shr (14 - i)) and 1) == 1
            modules[14 - i][8] = bit
            modules[8][size - 15 + i] = bit
        }
        modules[8][size - 8] = ((formatBits shr 7) and 1) == 1

        modules
    }

    fun renderBitmap(text: String, pixelSize: Int = 360): Result<Bitmap> = encodeToMatrix(text).map { matrix ->
        val n = matrix.size
        val quiet = 2
        val total = n + quiet * 2
        val scale = (pixelSize / total).coerceAtLeast(4)
        val dim = total * scale
        val bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        val pixels = IntArray(dim * dim) { Color.WHITE }
        for (r in 0 until n) {
            for (c in 0 until n) {
                if (matrix[r][c]) {
                    val y0 = (r + quiet) * scale
                    val x0 = (c + quiet) * scale
                    for (dy in 0 until scale) {
                        val rowStart = (y0 + dy) * dim + x0
                        for (dx in 0 until scale) {
                            pixels[rowStart + dx] = Color.BLACK
                        }
                    }
                }
            }
        }
        bmp.setPixels(pixels, 0, dim, 0, 0, dim, dim)
        bmp
    }

    private fun computeReedSolomon(data: IntArray, ecCount: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until ecCount) {
            val next = IntArray(gen.size + 1)
            val root = GF_EXP[i]
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], root)
            }
            gen = next
        }
        val rem = IntArray(data.size + ecCount)
        data.copyInto(rem)
        for (i in data.indices) {
            val factor = rem[i]
            if (factor != 0) {
                for (j in gen.indices) {
                    rem[i + j] = rem[i + j] xor gfMul(gen[j], factor)
                }
            }
        }
        return rem.copyOfRange(data.size, rem.size)
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }
}
