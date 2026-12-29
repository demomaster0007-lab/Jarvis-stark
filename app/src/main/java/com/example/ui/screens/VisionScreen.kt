package com.example.ui.screens

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.HudGlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisVoid
import com.example.viewmodel.JarvisViewModel

import android.graphics.pdf.PdfRenderer
import androidx.compose.runtime.LaunchedEffect
import com.example.engine.JarvisTools

@Composable
fun VisionScreen(viewModel: JarvisViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val visionState by viewModel.visionState.collectAsStateWithLifecycle()
    val a11yConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val screenSnapshot by viewModel.screenSnapshot.collectAsStateWithLifecycle()
    val incomingBitmap by viewModel.sharedIncomingBitmap.collectAsStateWithLifecycle()

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var compareBitmapB by remember { mutableStateOf<Bitmap?>(null) }
    var compareMode by remember { mutableStateOf(false) }
    var prompt by remember { mutableStateOf("Identify key objects, read any visible text, and summarize clearly.") }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    LaunchedEffect(incomingBitmap) {
        val shared = incomingBitmap
        if (shared != null) {
            selectedBitmap = shared
            viewModel.analyzeBitmap(shared, prompt)
            viewModel.clearSharedIncomingBitmap()
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshTelemetry() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, _, _ ->
                        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                selectedBitmap = bmp
                viewModel.analyzeBitmap(bmp, prompt)
            }.onFailure {
                viewModel.showBanner("Unable to load selected image.")
            }
        }
    }

    val previewView = remember { PreviewView(context) }

    DisposableEffect(telemetry.hasCameraPermission, selectedBitmap) {
        var provider: ProcessCameraProvider? = null
        if (telemetry.hasCameraPermission && selectedBitmap == null) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                runCatching {
                    provider = future.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    imageCapture = capture
                    provider?.unbindAll()
                    provider?.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        capture
                    )
                }
            }, ContextCompat.getMainExecutor(context))
        }
        onDispose {
            runCatching { provider?.unbindAll() }
        }
    }

    val onScanOrCamera: () -> Unit = {
        if (selectedBitmap != null) {
            selectedBitmap = null
            viewModel.clearVisionResult()
        } else if (telemetry.hasCameraPermission) {
            imageCapture?.takePicture(
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val bmp = imageProxyToBitmap(image)
                        image.close()
                        if (bmp != null) {
                            selectedBitmap = bmp
                            viewModel.analyzeBitmap(bmp, prompt)
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        viewModel.showBanner("Capture error: ${exception.localizedMessage}")
                    }
                }
            )
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val photoPickerBLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.let { bmp ->
                compareBitmapB = bmp
                val bmpA = selectedBitmap
                if (bmpA != null) {
                    viewModel.compareBitmaps(bmpA, bmp, prompt)
                }
            }
        }
    }

    val pdfScanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount > 0) {
                            renderer.openPage(0).use { page ->
                                val bmp = Bitmap.createBitmap(
                                    (page.width * 2).coerceIn(480, 1400),
                                    (page.height * 2).coerceIn(480, 1800),
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                selectedBitmap = bmp
                                viewModel.analyzeBitmap(bmp, "Read and summarize page 1 of this PDF document clearly.")
                            }
                        }
                    }
                }
            }.onFailure {
                viewModel.showBanner("Unable to render PDF page: ${it.localizedMessage}")
            }
        }
    }

    val onPickPhoto: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val presets = listOf(
        "OCR Text" to "Extract all visible text verbatim from this image.",
        "Error Fix" to "Diagnose this error, stacktrace, or broken UI screenshot and explain the exact root cause and fix steps.",
        "Identify" to "Identify objects, devices, or scenes in this image clearly.",
        "Document" to "Summarize this document or screenshot and list key action items.",
        "QR / URL" to "Read any QR codes, URLs, labels, barcodes, or technical identifiers verbatim."
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val landscapeSplit = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = if (landscapeSplit) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (landscapeSplit) 8.dp else 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "AI VISION",
                        style = if (landscapeSplit) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                        color = JarvisArcWhite
                    )
                    Text("CameraX & Gemini Visual Intelligence", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                }
                StatusPill(
                    label = if (visionState.isAnalyzing) "SCANNING" else "READY",
                    color = if (visionState.isAnalyzing) JarvisEmerald else JarvisCyan
                )
            }

            if (landscapeSplit) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VisionViewfinderBox(
                            height = 178.dp,
                            selectedBitmap = selectedBitmap,
                            hasCameraPermission = telemetry.hasCameraPermission,
                            previewView = previewView,
                            onRequestCamera = { cameraPermLauncher.launch(Manifest.permission.CAMERA) }
                        )
                        VisionCaptureActionsRow(
                            hasSelectedBitmap = selectedBitmap != null,
                            onScanOrCamera = onScanOrCamera,
                            onPickPhoto = onPickPhoto
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { pdfScanLauncher.launch(arrayOf("application/pdf")) }
                                    .testTag("vision_pdf_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("PDF PAGE 1", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable {
                                        compareMode = true
                                        photoPickerBLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                    .testTag("vision_compare_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (compareMode && compareBitmapB != null) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                                border = BorderStroke(1.dp, if (compareMode) JarvisBorderBright else JarvisBorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(if (compareBitmapB == null) "COMPARE A vs B" else "RE-COMPARE B", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                }
                            }
                        }
                        VisionPresetRow(presets = presets) { presetPrompt ->
                            prompt = presetPrompt
                            selectedBitmap?.let { viewModel.analyzeBitmap(it, presetPrompt) }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VisionScreenReaderCard(
                            a11yConnected = a11yConnected,
                            activePackage = screenSnapshot.activePackage,
                            onClick = {
                                if (a11yConnected) viewModel.analyzeActiveScreenWithAi()
                                else viewModel.appLauncher.openAccessibilitySettings()
                            }
                        )
                        VisionPromptField(
                            prompt = prompt,
                            hasBitmap = selectedBitmap != null,
                            onPromptChange = { prompt = it },
                            onAnalyze = {
                                val bmpA = selectedBitmap
                                val bmpB = compareBitmapB
                                if (bmpA != null && compareMode && bmpB != null) {
                                    viewModel.compareBitmaps(bmpA, bmpB, prompt)
                                } else if (bmpA != null) {
                                    viewModel.analyzeBitmap(bmpA, prompt)
                                }
                            }
                        )
                        VisionAnalysisCard(
                            visionState = visionState,
                            onSaveAsNote = { viewModel.saveVisionTextAsNote("Vision Capture") },
                            onOpenDetectedUrl = { url -> viewModel.openInInternalBrowser(url) }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VisionViewfinderBox(
                        height = 270.dp,
                        selectedBitmap = selectedBitmap,
                        hasCameraPermission = telemetry.hasCameraPermission,
                        previewView = previewView,
                        onRequestCamera = { cameraPermLauncher.launch(Manifest.permission.CAMERA) }
                    )
                    VisionCaptureActionsRow(
                        hasSelectedBitmap = selectedBitmap != null,
                        onScanOrCamera = onScanOrCamera,
                        onPickPhoto = onPickPhoto
                    )
                    VisionScreenReaderCard(
                        a11yConnected = a11yConnected,
                        activePackage = screenSnapshot.activePackage,
                        onClick = {
                            if (a11yConnected) viewModel.analyzeActiveScreenWithAi()
                            else viewModel.appLauncher.openAccessibilitySettings()
                        }
                    )
                    VisionPresetRow(presets = presets) { presetPrompt ->
                        prompt = presetPrompt
                        selectedBitmap?.let { viewModel.analyzeBitmap(it, presetPrompt) }
                    }
                    VisionPromptField(
                        prompt = prompt,
                        hasBitmap = selectedBitmap != null,
                        onPromptChange = { prompt = it },
                        onAnalyze = { selectedBitmap?.let { viewModel.analyzeBitmap(it, prompt) } }
                    )
                    VisionAnalysisCard(
                        visionState = visionState,
                        onSaveAsNote = { viewModel.saveVisionTextAsNote("Vision Capture") },
                        onOpenDetectedUrl = { url -> viewModel.openInInternalBrowser(url) }
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }
}

@Composable
private fun VisionViewfinderBox(
    height: Dp,
    selectedBitmap: Bitmap?,
    hasCameraPermission: Boolean,
    previewView: PreviewView,
    onRequestCamera: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(JarvisGlass)
    ) {
        when {
            selectedBitmap != null -> {
                Image(
                    bitmap = selectedBitmap.asImageBitmap(),
                    contentDescription = "Selected visual target",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            hasCameraPermission -> {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.CameraAlt, null, tint = JarvisCyan, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("Camera permission needed for live optical scan.", color = JarvisTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(onClick = onRequestCamera)
                            .testTag("grant_camera_btn"),
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisCyan.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, JarvisBorderBright)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                            Text("ENABLE CAMERA", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                        }
                    }
                }
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 16.dp.toPx()
            val arm = 22.dp.toPx()
            val stroke = 2.5.dp.toPx()
            val c = JarvisCyan.copy(alpha = 0.8f)
            drawLine(c, Offset(pad, pad), Offset(pad + arm, pad), stroke)
            drawLine(c, Offset(pad, pad), Offset(pad, pad + arm), stroke)
            drawLine(c, Offset(size.width - pad, pad), Offset(size.width - pad - arm, pad), stroke)
            drawLine(c, Offset(size.width - pad, pad), Offset(size.width - pad, pad + arm), stroke)
            drawLine(c, Offset(pad, size.height - pad), Offset(pad + arm, size.height - pad), stroke)
            drawLine(c, Offset(pad, size.height - pad), Offset(pad, size.height - pad - arm), stroke)
            drawLine(c, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - arm, size.height - pad), stroke)
            drawLine(c, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - arm), stroke)
            drawCircle(
                color = JarvisCyan.copy(alpha = 0.32f),
                radius = 24.dp.toPx(),
                center = Offset(size.width / 2f, size.height / 2f),
                style = Stroke(1.5.dp.toPx())
            )
        }
    }
}

@Composable
private fun VisionCaptureActionsRow(
    hasSelectedBitmap: Boolean,
    onScanOrCamera: () -> Unit,
    onPickPhoto: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clickable(onClick = onScanOrCamera)
                .testTag("vision_capture_btn"),
            shape = RoundedCornerShape(10.dp),
            color = JarvisCyan.copy(alpha = 0.2f),
            border = BorderStroke(1.dp, JarvisBorderBright)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(Icons.Default.CameraAlt, null, tint = JarvisArcWhite, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (hasSelectedBitmap) "LIVE CAMERA" else "SCAN FRAME", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
            }
        }
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clickable(onClick = onPickPhoto)
                .testTag("vision_picker_btn"),
            shape = RoundedCornerShape(10.dp),
            color = JarvisGlassStrong,
            border = BorderStroke(1.dp, JarvisBorderSubtle)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(Icons.Default.PhotoLibrary, null, tint = JarvisIce, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("PICK IMAGE", style = MaterialTheme.typography.labelLarge, color = JarvisIce)
            }
        }
    }
}

@Composable
private fun VisionScreenReaderCard(
    a11yConnected: Boolean,
    activePackage: String,
    onClick: () -> Unit
) {
    HudGlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (a11yConnected) JarvisEmerald.copy(alpha = 0.55f) else JarvisBorderSubtle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("UI SCREEN READER (ACCESSIBILITY)", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                Text(
                    if (a11yConnected) "Active • Last app: ${activePackage.ifBlank { "Ready" }}"
                    else "Disabled by default • Enable in Android Accessibility Settings to analyze active screen UI.",
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisTextSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClick = onClick)
                    .testTag("vision_screen_reader_btn"),
                shape = RoundedCornerShape(10.dp),
                color = if (a11yConnected) JarvisEmerald.copy(alpha = 0.18f) else JarvisCyan.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, if (a11yConnected) JarvisEmerald else JarvisBorderBright)
            ) {
                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text(if (a11yConnected) "ANALYZE UI" else "ENABLE", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                }
            }
        }
    }
}

@Composable
private fun VisionPresetRow(
    presets: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { (label, presetPrompt) ->
            Surface(
                shape = RoundedCornerShape(50),
                color = JarvisGlass,
                border = BorderStroke(1.dp, JarvisBorderSubtle),
                modifier = Modifier
                    .height(48.dp)
                    .clickable { onSelect(presetPrompt) }
            ) {
                Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = JarvisIce)
                }
            }
        }
    }
}

@Composable
private fun VisionPromptField(
    prompt: String,
    hasBitmap: Boolean,
    onPromptChange: (String) -> Unit,
    onAnalyze: () -> Unit
) {
    OutlinedTextField(
        value = prompt,
        onValueChange = onPromptChange,
        label = { Text("Vision Query", color = JarvisTextSecondary) },
        modifier = Modifier.fillMaxWidth().testTag("vision_prompt_input"),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = JarvisCyan,
            unfocusedBorderColor = JarvisBorderSubtle,
            focusedTextColor = JarvisArcWhite,
            unfocusedTextColor = JarvisTextPrimary,
            focusedContainerColor = JarvisGlassStrong,
            unfocusedContainerColor = JarvisGlass
        ),
        trailingIcon = {
            if (hasBitmap) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .padding(end = 6.dp)
                        .height(40.dp)
                        .clickable(onClick = onAnalyze),
                    shape = RoundedCornerShape(8.dp),
                    color = JarvisCyan
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text("ASK", style = MaterialTheme.typography.labelSmall, color = JarvisVoid)
                    }
                }
            }
        }
    )
}

@Composable
private fun VisionAnalysisCard(
    visionState: com.example.viewmodel.VisionUiState,
    onSaveAsNote: () -> Unit = {},
    onOpenDetectedUrl: (String) -> Unit = {}
) {
    val detectedUrl = remember(visionState.analysisText) {
        JarvisTools.extractFirstUrl(visionState.analysisText)
    }
    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("VISUAL ANALYSIS", style = MaterialTheme.typography.labelLarge, color = JarvisCyan)
            if (visionState.isAnalyzing) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = JarvisCyan, strokeWidth = 2.dp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                visionState.errorMessage != null -> "Error: ${visionState.errorMessage}"
                visionState.analysisText.isNotBlank() -> visionState.analysisText
                visionState.isAnalyzing -> "Scanning visual data via Gemini Vision..."
                else -> "Capture a camera frame or choose a photo/screenshot to analyze objects, documents, and OCR text."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (visionState.errorMessage != null) JarvisCoral else JarvisTextPrimary
        )
        if (visionState.analysisText.isNotBlank() && !visionState.isAnalyzing) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable(onClick = onSaveAsNote)
                        .testTag("vision_save_note_btn"),
                    shape = RoundedCornerShape(8.dp),
                    color = JarvisEmerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, JarvisEmerald)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("SAVE AS NOTE", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                    }
                }
                if (detectedUrl != null) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { onOpenDetectedUrl(detectedUrl) }
                            .testTag("vision_open_url_btn"),
                        shape = RoundedCornerShape(8.dp),
                        color = JarvisCyan.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, JarvisBorderBright)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("OPEN DETECTED URL", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                        }
                    }
                }
            }
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    return runCatching {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}
