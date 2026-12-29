package com.example.ui.components

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.local.MediaTrackEntity
import com.example.engine.MusicGenerationRequest
import com.example.engine.UltronFloatingWindowType
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisVoid
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel

@Composable
fun AiMusicStudioWindowBody(viewModel: JarvisViewModel) {
    val busy by viewModel.musicGenBusy.collectAsStateWithLifecycle()
    val stage by viewModel.musicGenStage.collectAsStateWithLifecycle()
    val lastGen by viewModel.lastGeneratedMusic.collectAsStateWithLifecycle()
    val audioState by viewModel.audioPlaybackState.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("Auto") }
    var mood by remember { mutableStateOf("Auto") }
    var language by remember { mutableStateOf("auto") }
    var instrument by remember { mutableStateOf("Auto") }
    var vocalGender by remember { mutableStateOf("FEMALE") }
    var instrumentalOnly by remember { mutableStateOf(false) }
    var durationSec by remember { mutableIntStateOf(24) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "On-device polyphonic WAV synthesizer + Gemini AI lyrics & arrangement (+ TTS vocal mix when installed).",
            style = MaterialTheme.typography.labelSmall,
            color = JarvisTextMuted
        )

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            placeholder = { Text("e.g. Create an original romantic Bengali song...", color = JarvisTextMuted) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("music_prompt_input"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = JarvisCyan,
                unfocusedBorderColor = JarvisBorderSubtle,
                focusedTextColor = JarvisArcWhite,
                unfocusedTextColor = JarvisTextPrimary
            )
        )

        // Quick multilingual presets
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "Ekta romantic Bengali gaan banao",
                "Ekta sad Hindi song banao",
                "Make a Bengali DJ party song",
                "Calm devotional flute & pad",
                "Epic cinematic orchestral theme"
            ).forEach { preset ->
                SelectableStudioChip(
                    label = preset.take(22),
                    selected = prompt == preset,
                    onClick = { prompt = preset }
                )
            }
        }

        // Language & Vocal style row
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("auto" to "Auto Lang", "bn" to "Bengali", "hi" to "Hindi", "en" to "English").forEach { (code, label) ->
                SelectableStudioChip(label = label, selected = language == code) { language = code }
            }
            SelectableStudioChip(label = "Female", selected = !instrumentalOnly && vocalGender == "FEMALE") {
                instrumentalOnly = false; vocalGender = "FEMALE"
            }
            SelectableStudioChip(label = "Male", selected = !instrumentalOnly && vocalGender == "MALE") {
                instrumentalOnly = false; vocalGender = "MALE"
            }
            SelectableStudioChip(label = "Instrumental", selected = instrumentalOnly) {
                instrumentalOnly = !instrumentalOnly
            }
        }

        // Genre, Instrument & Duration
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Auto", "Romantic", "Sad", "DJ EDM", "Cinematic", "Classical", "Devotional", "Folk").forEach { g ->
                SelectableStudioChip(label = g, selected = genre == g) { genre = g }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Auto", "Piano", "Flute", "Guitar", "DJ Synth", "Pad").forEach { inst ->
                SelectableStudioChip(label = inst, selected = instrument == inst) { instrument = inst }
            }
            listOf(16, 24, 36).forEach { sec ->
                SelectableStudioChip(label = "${sec}s", selected = durationSec == sec) { durationSec = sec }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable(enabled = !busy && prompt.isNotBlank()) {
                        viewModel.generateAiMusic(
                            MusicGenerationRequest(
                                prompt = prompt,
                                genre = genre,
                                mood = mood,
                                language = language,
                                instrument = instrument,
                                durationSeconds = durationSec,
                                vocalGender = vocalGender,
                                instrumentalOnly = instrumentalOnly
                            ),
                            autoPlay = true
                        )
                    }
                    .testTag("generate_music_btn"),
                shape = RoundedCornerShape(10.dp),
                color = if (busy) JarvisGlass else JarvisCyan.copy(alpha = 0.24f),
                border = BorderStroke(1.dp, if (busy) JarvisBorderSubtle else JarvisBorderBright)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = JarvisCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("COMPOSING...", style = MaterialTheme.typography.labelLarge, color = JarvisIce)
                    } else {
                        Icon(Icons.Default.LibraryMusic, contentDescription = "Compose & Play", tint = JarvisArcWhite, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("COMPOSE & PLAY", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                    }
                }
            }
        }

        if (stage.isNotBlank()) {
            Text(stage, style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
        }

        lastGen?.let { gen ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = JarvisGlass,
                border = BorderStroke(1.dp, JarvisBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(gen.title, style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${gen.genre} • ${gen.bpm} BPM • ${gen.language.uppercase()}", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                        }
                        val playingThis = audioState.currentTrack?.id == gen.trackId && audioState.isPlaying
                        IconButton(onClick = {
                            if (audioState.currentTrack?.id == gen.trackId) {
                                viewModel.mediaManager.toggleAudioPlayPause()
                            } else {
                                viewModel.playTrack(
                                    MediaTrackEntity(
                                        id = gen.trackId,
                                        title = gen.title,
                                        artist = gen.artist,
                                        sourceType = "GENERATED",
                                        mediaKind = "AUDIO",
                                        uriString = gen.uriString,
                                        lyrics = gen.lyrics,
                                        genre = gen.genre,
                                        mood = gen.mood,
                                        bpm = gen.bpm,
                                        durationMs = gen.durationMs
                                    )
                                )
                            }
                        }) {
                            Icon(
                                if (playingThis) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play generated song",
                                tint = JarvisEmerald
                            )
                        }
                        IconButton(onClick = {
                            viewModel.shareGeneratedTrack(
                                MediaTrackEntity(
                                    id = gen.trackId,
                                    title = gen.title,
                                    artist = gen.artist,
                                    sourceType = "GENERATED",
                                    mediaKind = "AUDIO",
                                    uriString = gen.uriString
                                )
                            )
                        }) {
                            Icon(Icons.Default.Share, contentDescription = "Export track", tint = JarvisIce)
                        }
                    }
                    Text(gen.lyrics, style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                }
            }
        }
    }
}

@Composable
fun MediaPlayerWindowBody(viewModel: JarvisViewModel) {
    val audioState by viewModel.audioPlaybackState.collectAsStateWithLifecycle()
    val localTracks by viewModel.localMediaTracks.collectAsStateWithLifecycle()
    val onlineResults by viewModel.onlineMusicResults.collectAsStateWithLifecycle()
    val libraryTracks by viewModel.mediaLibraryTracks.collectAsStateWithLifecycle()
    val recentTracks by viewModel.recentlyPlayedTracks.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playlistItems by viewModel.playlistItems.collectAsStateWithLifecycle()
    val searchBusy by viewModel.mediaSearchBusy.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(0) } // 0: Play/Search, 1: Library, 2: Playlists, 3: Recent
    var musicQuery by remember { mutableStateOf("") }
    var newPlaylistName by remember { mutableStateOf("") }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importMediaUris(uris)
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Now Playing Card
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = JarvisGlass,
            border = BorderStroke(1.dp, JarvisBorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(JarvisCyan.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val art = audioState.currentTrack?.artworkUrl.orEmpty()
                        if (art.isNotBlank()) {
                            AsyncImage(
                                model = art,
                                contentDescription = "Track artwork",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(22.dp))
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = audioState.currentTrack?.title ?: "No Track Playing",
                            style = MaterialTheme.typography.titleSmall,
                            color = JarvisArcWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = audioState.currentTrack?.let { "${it.artist} • ${it.sourceType}" }
                                ?: "Search online, compose AI music, or pick local audio",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (audioState.currentTrack != null) {
                        IconButton(onClick = { viewModel.saveActiveTrackToLibrary() }) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save song", tint = JarvisEmerald, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Seek bar + Transport
                val dur = audioState.durationMs.coerceAtLeast(1L)
                val pos = audioState.positionMs.coerceIn(0L, dur)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(formatMediaMs(pos), style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                    Slider(
                        value = pos.toFloat(),
                        onValueChange = { viewModel.mediaManager.seekAudioTo(it.toLong()) },
                        valueRange = 0f..dur.toFloat(),
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                        colors = SliderDefaults.colors(thumbColor = JarvisCyan, activeTrackColor = JarvisCyan)
                    )
                    Text(formatMediaMs(dur), style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.mediaManager.previousAudioTrack() }) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous track", tint = JarvisArcWhite)
                        }
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.mediaManager.toggleAudioPlayPause() }
                                .testTag("media_play_pause_btn"),
                            shape = CircleShape,
                            color = JarvisCyan.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, JarvisBorderBright)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (audioState.isPlaying) "Pause" else "Play",
                                    tint = JarvisArcWhite
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.mediaManager.nextAudioTrack() }) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Next track", tint = JarvisArcWhite)
                        }
                    }

                    Row(
                        modifier = Modifier.weight(1f).padding(start = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volume", tint = JarvisIce, modifier = Modifier.size(16.dp))
                        Slider(
                            value = audioState.volume,
                            onValueChange = { viewModel.mediaManager.setAudioVolume(it) },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = JarvisIce, activeTrackColor = JarvisIce)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = { viewModel.mediaManager.seekAudioBy(-10_000L) }) {
                        Icon(Icons.Default.Replay10, contentDescription = "Rewind 10 seconds", tint = JarvisIce, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.mediaManager.seekAudioBy(10_000L) }) {
                        Icon(Icons.Default.Forward10, contentDescription = "Forward 10 seconds", tint = JarvisIce, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.mediaManager.toggleShuffle() }) {
                        Icon(
                            Icons.Default.Shuffle,
                            contentDescription = "Toggle shuffle",
                            tint = if (audioState.shuffleEnabled) JarvisEmerald else JarvisTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { viewModel.mediaManager.cycleRepeatMode() }) {
                        Icon(
                            if (audioState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                            contentDescription = "Repeat mode",
                            tint = if (audioState.repeatMode != Player.REPEAT_MODE_OFF) JarvisEmerald else JarvisTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    SelectableStudioChip(label = "${audioState.playbackSpeed}x", selected = audioState.playbackSpeed != 1f) {
                        viewModel.mediaManager.cycleAudioSpeed()
                    }
                    SelectableStudioChip(label = "EQ: ${audioState.eqPresetName}", selected = audioState.eqPresetName != "Normal") {
                        viewModel.mediaManager.cycleEqualizerPreset()
                    }
                    IconButton(onClick = { viewModel.mediaManager.stopAudio() }) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop audio", tint = UltronCrimson, modifier = Modifier.size(18.dp))
                    }
                }
                audioState.errorMessage?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = UltronCrimson)
                }
            }
        }

        // Sub-Tabs
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Search & Queue", "Library", "Playlists", "Recent").forEachIndexed { idx, label ->
                SelectableStudioChip(
                    label = label,
                    selected = activeTab == idx,
                    modifier = Modifier.weight(1f)
                ) { activeTab = idx }
            }
        }

        // Tab Content
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                0 -> Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = musicQuery,
                            onValueChange = { musicQuery = it },
                            placeholder = { Text("Search song, mood, singer...", color = JarvisTextMuted) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                if (musicQuery.isNotBlank()) viewModel.searchAndPlayMusic(musicQuery)
                            })
                        )
                        IconButton(onClick = { if (musicQuery.isNotBlank()) viewModel.searchAndPlayMusic(musicQuery) }) {
                            if (searchBusy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Search, contentDescription = "Search music", tint = JarvisCyan)
                        }
                    }
                    val list = (audioState.queue + onlineResults).distinctBy { it.uriString }
                    if (list.isEmpty()) {
                        Text("Search any song or genre above, or compose in AI Music Studio.", style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(list, key = { it.id + it.uriString }) { track ->
                                TrackRowCard(
                                    track = track,
                                    isActive = audioState.currentTrack?.id == track.id,
                                    playlists = playlists,
                                    onPlay = { viewModel.playTrack(track, list) },
                                    onAddToPlaylist = { pid -> viewModel.addTrackToPlaylist(pid, track) }
                                )
                            }
                        }
                    }
                }
                1 -> Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SelectableStudioChip(label = "+ Import Audio/Video", selected = true, modifier = Modifier.weight(1f)) {
                            mediaPicker.launch(arrayOf("audio/*", "video/*"))
                        }
                        SelectableStudioChip(label = "Rescan", selected = false) {
                            viewModel.scanDeviceAndVaultMedia()
                        }
                    }
                    val combinedLib = (libraryTracks + localTracks).distinctBy { it.uriString }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(combinedLib, key = { it.id + it.uriString }) { track ->
                            TrackRowCard(
                                track = track,
                                isActive = audioState.currentTrack?.id == track.id,
                                playlists = playlists,
                                onPlay = { viewModel.playTrack(track, combinedLib.filter { it.mediaKind == "AUDIO" }) },
                                onAddToPlaylist = { pid -> viewModel.addTrackToPlaylist(pid, track) }
                            )
                        }
                    }
                }
                2 -> Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            placeholder = { Text("New playlist name", color = JarvisTextMuted) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            if (newPlaylistName.isNotBlank()) {
                                viewModel.createPlaylist(newPlaylistName)
                                newPlaylistName = ""
                            }
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Create playlist", tint = JarvisEmerald)
                        }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(playlists, key = { it.id }) { pl ->
                            val count = playlistItems.count { it.playlistId == pl.id }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle),
                                modifier = Modifier.fillMaxWidth().height(48.dp).clickable { viewModel.playPlaylist(pl) }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PlaylistPlay, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("${pl.name} ($count tracks)", style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, modifier = Modifier.weight(1f))
                                    Text("PLAY", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                                }
                            }
                        }
                    }
                }
                3 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(recentTracks, key = { it.id }) { track ->
                        TrackRowCard(
                            track = track,
                            isActive = audioState.currentTrack?.id == track.id,
                            playlists = playlists,
                            onPlay = { viewModel.playTrack(track, recentTracks) },
                            onAddToPlaylist = { pid -> viewModel.addTrackToPlaylist(pid, track) }
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VideoTheaterWindowBody(
    viewModel: JarvisViewModel,
    onRequestPip: () -> Unit
) {
    val videoState by viewModel.videoPlaybackState.collectAsStateWithLifecycle()
    val results by viewModel.videoSearchResults.collectAsStateWithLifecycle()
    val busy by viewModel.mediaSearchBusy.collectAsStateWithLifecycle()
    var videoQuery by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Search Bar
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = videoQuery,
                onValueChange = { videoQuery = it },
                placeholder = { Text("Search YouTube or MP4 videos...", color = JarvisTextMuted) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("video_search_input"),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    if (videoQuery.isNotBlank()) viewModel.searchAndPlayVideo(videoQuery)
                })
            )
            IconButton(onClick = { if (videoQuery.isNotBlank()) viewModel.searchAndPlayVideo(videoQuery) }) {
                if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.Search, contentDescription = "Search videos", tint = JarvisCyan)
            }
        }

        // Video Viewport (Native ExoPlayer OR Official YouTube Web Embed inside ULTRON)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.1f)
                .clip(RoundedCornerShape(10.dp))
                .background(JarvisVoid),
            contentAlignment = Alignment.Center
        ) {
            if (videoState.currentVideo == null) {
                Text(
                    "Search a video or ask \"ULTRON, play Iron Man trailer\" to watch inside ULTRON Theater.",
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextSecondary,
                    modifier = Modifier.padding(14.dp)
                )
            } else if (videoState.useWebEmbed) {
                var activeWebView by remember { mutableStateOf<WebView?>(null) }
                DisposableEffect(Unit) {
                    onDispose {
                        activeWebView?.let { wv ->
                            runCatching {
                                wv.onPause()
                                wv.pauseTimers()
                                wv.stopLoading()
                                wv.loadUrl("about:blank")
                                wv.clearHistory()
                                wv.removeAllViews()
                                wv.destroy()
                            }
                        }
                        activeWebView = null
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    return false // keep navigation inside ULTRON video viewport
                                }
                            }
                            activeWebView = this
                        }
                    },
                    update = { webView ->
                        activeWebView = webView
                        val target = videoState.embedOrWatchUrl
                        if (target.isBlank()) {
                            if (webView.tag != "about:blank") {
                                webView.tag = "about:blank"
                                webView.onPause()
                                webView.stopLoading()
                                webView.loadUrl("about:blank")
                            }
                        } else if (webView.tag != target) {
                            webView.tag = target
                            webView.onResume()
                            webView.resumeTimers()
                            webView.loadUrl(target)
                        }
                    },
                    onRelease = { webView ->
                        runCatching {
                            webView.onPause()
                            webView.stopLoading()
                            webView.loadUrl("about:blank")
                            webView.destroy()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val player = remember { viewModel.mediaManager.getOrCreateVideoPlayer() }
                val resizeMode = when (videoState.aspectMode) {
                    "FILL" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    "ZOOM" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = true
                            this.resizeMode = resizeMode
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { pv ->
                        if (pv.player !== player) pv.player = player
                        if (pv.resizeMode != resizeMode) pv.resizeMode = resizeMode
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Video Controls Row
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.mediaManager.seekVideoBy(-10_000L) }) {
                Icon(Icons.Default.Replay10, contentDescription = "Rewind 10s", tint = JarvisIce)
            }
            IconButton(onClick = { viewModel.mediaManager.toggleVideoPlayPause() }) {
                Icon(
                    if (videoState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play or pause video",
                    tint = JarvisArcWhite
                )
            }
            IconButton(onClick = { viewModel.mediaManager.seekVideoBy(10_000L) }) {
                Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = JarvisIce)
            }
            IconButton(onClick = { viewModel.mediaManager.playNextVideo() }) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next video", tint = JarvisArcWhite)
            }
            SelectableStudioChip(label = "${videoState.playbackSpeed}x", selected = videoState.playbackSpeed != 1f) {
                viewModel.mediaManager.cycleVideoSpeed()
            }
            SelectableStudioChip(label = videoState.aspectMode, selected = videoState.aspectMode != "FIT") {
                viewModel.mediaManager.cycleVideoAspectMode()
            }
            IconButton(onClick = { viewModel.toggleMaximizeFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER) }) {
                Icon(Icons.Default.Fullscreen, contentDescription = "Fullscreen theater", tint = JarvisCyan)
            }
            IconButton(onClick = onRequestPip) {
                Icon(Icons.Default.PictureInPictureAlt, contentDescription = "Picture in picture", tint = JarvisIce)
            }
            IconButton(onClick = { viewModel.mediaManager.stopVideo() }) {
                Icon(Icons.Default.Stop, contentDescription = "Stop video", tint = UltronCrimson)
            }
            if (videoState.currentVideo?.isYouTube == true) {
                SelectableStudioChip(label = "Watch Fallback", selected = false) {
                    viewModel.mediaManager.switchVideoToWatchFallback()
                }
            }
        }

        // Related / Search Results Strip
        val queueList = videoState.videoQueue.ifEmpty { results }
        if (queueList.isNotEmpty()) {
            LazyColumn(modifier = Modifier.weight(0.65f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(queueList, key = { it.id }) { vid ->
                    val active = videoState.currentVideo?.id == vid.id
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) JarvisCyan.copy(alpha = 0.16f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { viewModel.mediaManager.playVideoResult(vid, queueList) }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(
                                model = vid.thumbnailUrl,
                                contentDescription = vid.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp))
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(vid.title, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${vid.channel} • ${vid.durationLabel}", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRowCard(
    track: MediaTrackEntity,
    isActive: Boolean,
    playlists: List<com.example.data.local.PlaylistEntity>,
    onPlay: () -> Unit,
    onAddToPlaylist: (Long) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isActive) JarvisCyan.copy(alpha = 0.18f) else JarvisGlass,
        border = BorderStroke(1.dp, if (isActive) JarvisBorderBright else JarvisBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clickable(onClick = onPlay)
    ) {
        Row(modifier = Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = if (isActive) JarvisEmerald else JarvisCyan, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${track.artist} • ${track.sourceType}", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted, maxLines = 1)
            }
            if (playlists.isNotEmpty()) {
                IconButton(onClick = { onAddToPlaylist(playlists.first().id) }) {
                    Icon(Icons.Default.PlaylistAdd, contentDescription = "Add to playlist", tint = JarvisAmber, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun SelectableStudioChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
        border = BorderStroke(1.dp, if (selected) JarvisBorderBright else JarvisBorderSubtle)
    ) {
        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) JarvisArcWhite else JarvisTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatMediaMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
