package com.example.service

import android.Manifest
import android.animation.ValueAnimator
import android.app.assist.AssistStructure
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.service.voice.VoiceInteractionSession
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.local.JarvisPreferences
import com.example.engine.UltronAssistantRoleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Floating & expandable Android Digital Assistant session UI triggered by the system
 * assistant gesture (power-button hold, corner swipe, home long-press).
 *
 * Uses pure Android Views + Canvas Arc Reactor animation for maximum stability and
 * zero Compose-in-Window lifecycle crash risk across Android 10–15 and Realme UI.
 */
class UltronVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs by lazy { JarvisPreferences(context.applicationContext) }

    private var rootContainer: FrameLayout? = null
    private var panelCard: LinearLayout? = null
    private var reactorView: ArcReactorPulseView? = null
    private var statusText: TextView? = null
    private var transcriptText: TextView? = null
    private var screenContextBadge: TextView? = null
    private var commandInput: EditText? = null
    private var micButton: TextView? = null
    private var expandButton: TextView? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var isExpanded = false
    private var isMinimizedPill = false
    private var screenContextSummary = ""
    private var allowScreenContext = false
    private var accentColor = Color.parseColor("#00E5FF")
    private var activeLanguageTag = "auto"

    override fun onCreateContentView(): View {
        val ctx = context
        val density = ctx.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val root = FrameLayout(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#66050810"))
            setOnClickListener { hide() }
        }

        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = buildPanelDrawable(accentColor, radiusDp = 24, ctx = ctx)
            elevation = dp(18).toFloat()
        }

        // Top Header: Arc Reactor + Title + Window Controls (Minimize, Expand, Close)
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val reactor = ArcReactorPulseView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply {
                marginEnd = dp(12)
            }
            contentDescription = "ULTRON Arc Reactor assistant indicator"
            setAccent(accentColor)
            setOnClickListener { toggleVoiceListening() }
        }

        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleView = TextView(ctx).apply {
            text = "ULTRON ASSISTANT"
            setTextColor(Color.parseColor("#F1F7FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val status = TextView(ctx).apply {
            text = "Ready — tap mic or type a command"
            setTextColor(Color.parseColor("#9EB3CC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        titleCol.addView(titleView)
        titleCol.addView(status)

        val minBtn = buildHeaderButton(ctx, "—", "Minimize assistant") {
            isMinimizedPill = !isMinimizedPill
            updatePanelLayout()
        }
        val expBtn = buildHeaderButton(ctx, "⤢", "Expand assistant") {
            isMinimizedPill = false
            isExpanded = !isExpanded
            updatePanelLayout()
        }
        val closeBtn = buildHeaderButton(ctx, "✕", "Close assistant") {
            stopListening()
            hide()
        }

        header.addView(reactor)
        header.addView(titleCol)
        header.addView(minBtn)
        header.addView(expBtn)
        header.addView(closeBtn)

        // Optional screen context indicator (only shown when user opts in & text exists)
        val contextBadge = TextView(ctx).apply {
            visibility = View.GONE
            text = ""
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#182538"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.argb(110, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
        }

        // Live transcript readout
        val transcript = TextView(ctx).apply {
            text = "Say anything in English, Hindi, or Bengali…"
            setTextColor(Color.parseColor("#DCEBFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            minLines = 1
            maxLines = 4
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#101826"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor("#263A54"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }

        // Input row: Text command + Mic toggle + Send
        val inputRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }

        val input = EditText(ctx).apply {
            hint = "Ask ULTRON…"
            setHintTextColor(Color.parseColor("#6E85A3"))
            setTextColor(Color.parseColor("#F1F7FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#131D2D"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor("#2E4666"))
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginEnd = dp(8)
            }
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    dispatchPromptToMainApp(text?.toString().orEmpty())
                    true
                } else false
            }
        }

        val micBtn = TextView(ctx).apply {
            text = "MIC"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#04101A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            contentDescription = "Start or stop voice input"
            background = GradientDrawable().apply {
                setColor(accentColor)
                cornerRadius = dp(14).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(dp(58), dp(48)).apply {
                marginEnd = dp(8)
            }
            setOnClickListener { toggleVoiceListening() }
        }

        val sendBtn = TextView(ctx).apply {
            text = "SEND"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#F1F7FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            contentDescription = "Send command to ULTRON"
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1D3352"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), accentColor)
            }
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(48))
            setOnClickListener {
                dispatchPromptToMainApp(input.text?.toString().orEmpty())
            }
        }

        inputRow.addView(input)
        inputRow.addView(micBtn)
        inputRow.addView(sendBtn)

        // Quick action chips row
        val chipScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        val chipRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        chipRow.addView(buildChip(ctx, "Camera") { openCameraOrFallback() })
        chipRow.addView(buildChip(ctx, "Files") { dispatchPromptToMainApp("open file manager") })
        chipRow.addView(buildChip(ctx, "Briefing") { dispatchPromptToMainApp("give me my daily briefing") })
        chipRow.addView(buildChip(ctx, "Full ULTRON") { openMainApp(prompt = "", openSetup = false) })
        chipRow.addView(buildChip(ctx, "Setup") { openMainApp(prompt = "", openSetup = true) })
        chipScroll.addView(chipRow)

        card.addView(header)
        card.addView(contextBadge)
        card.addView(transcript)
        card.addView(inputRow)
        card.addView(chipScroll)

        root.addView(card)

        rootContainer = root
        panelCard = card
        reactorView = reactor
        statusText = status
        transcriptText = transcript
        screenContextBadge = contextBadge
        commandInput = input
        micButton = micBtn
        expandButton = expBtn

        updatePanelLayout()
        return root
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        isMinimizedPill = false
        screenContextSummary = ""
        screenContextBadge?.visibility = View.GONE
        reactorView?.startAnimation()

        sessionScope.launch {
            val s = runCatching { prefs.current() }.getOrNull()
            if (s != null) {
                allowScreenContext = s.assistantAllowScreenContext
                activeLanguageTag = s.aiLanguage
                accentColor = when (s.hudTheme.uppercase()) {
                    "CRIMSON", "ULTRON_PRIME" -> Color.parseColor("#FF2A4A")
                    "AMBER" -> Color.parseColor("#FFB300")
                    "EMERALD" -> Color.parseColor("#00E676")
                    else -> Color.parseColor("#00E5FF")
                }
                panelCard?.background = buildPanelDrawable(accentColor, radiusDp = 24, ctx = context)
                reactorView?.setAccent(accentColor)
                refreshMicButtonStyle()
            }
            val initialPrompt = args?.getString(UltronVoiceInteractionService.ARG_INITIAL_PROMPT).orEmpty()
            if (initialPrompt.isNotBlank()) {
                commandInput?.setText(initialPrompt)
                transcriptText?.text = initialPrompt
            } else {
                startListeningIfPermitted()
            }
        }
    }

    override fun onHandleAssist(state: AssistState) {
        super.onHandleAssist(state)
        sessionScope.launch {
            val allowed = runCatching { prefs.current().assistantAllowScreenContext }.getOrDefault(false)
            allowScreenContext = allowed
            if (!allowed) {
                screenContextSummary = ""
                screenContextBadge?.visibility = View.GONE
                return@launch
            }
            val structure = state.assistStructure ?: return@launch
            val summary = extractAssistTextSummary(structure)
            if (summary.isNotBlank()) {
                screenContextSummary = summary
                screenContextBadge?.apply {
                    text = "Screen context attached (opt-in): ${summary.take(72)}${if (summary.length > 72) "…" else ""}"
                    visibility = View.VISIBLE
                }
            }
        }
    }

    override fun onHide() {
        stopListening()
        reactorView?.stopAnimation()
        super.onHide()
    }

    override fun onDestroy() {
        stopListening()
        reactorView?.stopAnimation()
        sessionScope.cancel()
        super.onDestroy()
    }

    private fun updatePanelLayout() {
        val card = panelCard ?: return
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        val displayW = context.resources.displayMetrics.widthPixels
        val maxCardW = minOf((displayW * 0.94f).toInt(), dp(680))

        val lp = FrameLayout.LayoutParams(
            if (isMinimizedPill) dp(300) else maxCardW,
            if (isExpanded && !isMinimizedPill) ViewGroup.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply {
            val margin = dp(12)
            setMargins(margin, if (isExpanded) dp(24) else margin, margin, margin)
        }
        card.layoutParams = lp

        val showBody = if (isMinimizedPill) View.GONE else View.VISIBLE
        transcriptText?.visibility = showBody
        screenContextBadge?.visibility = if (!isMinimizedPill && screenContextSummary.isNotBlank() && allowScreenContext) View.VISIBLE else View.GONE
        (commandInput?.parent as? View)?.visibility = showBody
        // Keep quick chips hidden when minimized
        for (i in 0 until card.childCount) {
            val child = card.getChildAt(i)
            if (child is HorizontalScrollView) child.visibility = showBody
        }
        expandButton?.text = if (isExpanded) "⤡" else "⤢"
    }

    private fun toggleVoiceListening() {
        if (isListening) stopListening() else startListeningIfPermitted()
    }

    private fun startListeningIfPermitted() {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            statusText?.text = "Microphone permission needed — tap Setup"
            transcriptText?.text = "Open ULTRON Setup to enable microphone access."
            reactorView?.setActiveLevel(0f, listening = false)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            statusText?.text = "Voice engine unavailable — type command below"
            return
        }

        stopListening()
        JarvisAssistantService.pauseForInteractiveCommand(context)

        mainHandler.post {
            val sr = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
                ) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                } else {
                    SpeechRecognizer.createSpeechRecognizer(context)
                }
            }.getOrNull() ?: run {
                statusText?.text = "Could not start voice recognizer"
                return@post
            }

            speechRecognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    statusText?.text = "Listening… speak naturally"
                    reactorView?.setActiveLevel(0.25f, listening = true)
                    refreshMicButtonStyle()
                }

                override fun onBeginningOfSpeech() {
                    statusText?.text = "Capturing voice…"
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val norm = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1f)
                    reactorView?.setActiveLevel(norm, listening = true)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    statusText?.text = "Processing…"
                    reactorView?.setActiveLevel(0.35f, listening = false)
                }

                override fun onError(error: Int) {
                    isListening = false
                    reactorView?.setActiveLevel(0f, listening = false)
                    refreshMicButtonStyle()
                    statusText?.text = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap MIC to retry"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mic permission required"
                        SpeechRecognizer.ERROR_AUDIO -> "Audio input busy — tap MIC"
                        else -> "Tap MIC or type your command"
                    }
                    JarvisAssistantService.resumeAfterCommand(context)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) {
                        transcriptText?.text = text
                        commandInput?.setText(text)
                        commandInput?.setSelection(text.length)
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    reactorView?.setActiveLevel(0f, listening = false)
                    refreshMicButtonStyle()
                    val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty().trim()
                    if (best.isNotBlank()) {
                        transcriptText?.text = best
                        commandInput?.setText(best)
                        statusText?.text = "Sending to ULTRON…"
                        dispatchPromptToMainApp(best)
                    } else {
                        statusText?.text = "No speech detected — tap MIC"
                        JarvisAssistantService.resumeAfterCommand(context)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                val lang = if (activeLanguageTag != "auto") activeLanguageTag else Locale.getDefault().toLanguageTag()
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            }
            runCatching { sr.startListening(intent) }.onFailure {
                isListening = false
                statusText?.text = "Tap MIC to try again"
                JarvisAssistantService.resumeAfterCommand(context)
            }
        }
    }

    private fun stopListening() {
        val wasListening = isListening || speechRecognizer != null
        isListening = false
        reactorView?.setActiveLevel(0f, listening = false)
        refreshMicButtonStyle()
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        if (wasListening) {
            JarvisAssistantService.resumeAfterCommand(context)
        }
    }

    private fun refreshMicButtonStyle() {
        val btn = micButton ?: return
        val density = context.resources.displayMetrics.density
        btn.text = if (isListening) "STOP" else "MIC"
        btn.setTextColor(if (isListening) Color.WHITE else Color.parseColor("#04101A"))
        btn.background = GradientDrawable().apply {
            setColor(if (isListening) Color.parseColor("#E53935") else accentColor)
            cornerRadius = 14f * density
        }
    }

    private fun dispatchPromptToMainApp(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isBlank()) {
            statusText?.text = "Speak or type a command first"
            return
        }
        stopListening()
        openMainApp(prompt = prompt, openSetup = false)
    }

    private fun openCameraOrFallback() {
        stopListening()
        val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(camIntent); true }.getOrDefault(false)
        if (!launched) {
            openMainApp(prompt = "open camera", openSetup = false)
        } else {
            hide()
        }
    }

    private fun openMainApp(prompt: String, openSetup: Boolean) {
        val launch = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_ASSIST
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(UltronAssistantRoleHelper.EXTRA_ASSISTANT_LAUNCH, true)
            if (openSetup) {
                putExtra(UltronAssistantRoleHelper.EXTRA_OPEN_SETUP_WIZARD, true)
            }
            if (prompt.isNotBlank()) {
                putExtra(UltronAssistantRoleHelper.EXTRA_VOICE_PROMPT, prompt)
            }
            if (allowScreenContext && screenContextSummary.isNotBlank()) {
                putExtra(UltronAssistantRoleHelper.EXTRA_SCREEN_CONTEXT, screenContextSummary)
            }
        }
        runCatching { context.startActivity(launch) }
        hide()
    }

    private fun buildHeaderButton(
        ctx: Context,
        label: String,
        desc: String,
        onClick: () -> Unit
    ): TextView {
        val dp = ctx.resources.displayMetrics.density
        return TextView(ctx).apply {
            text = label
            gravity = Gravity.CENTER
            contentDescription = desc
            setTextColor(Color.parseColor("#DCEBFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#182436"))
                cornerRadius = 12f * dp
                setStroke((1 * dp).toInt(), Color.parseColor("#2F4766"))
            }
            layoutParams = LinearLayout.LayoutParams((48 * dp).toInt(), (48 * dp).toInt()).apply {
                marginStart = (6 * dp).toInt()
            }
            setOnClickListener { onClick() }
        }
    }

    private fun buildChip(ctx: Context, label: String, onClick: () -> Unit): TextView {
        val dp = ctx.resources.displayMetrics.density
        return TextView(ctx).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#DCEBFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding((14 * dp).toInt(), 0, (14 * dp).toInt(), 0)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#162336"))
                cornerRadius = 16f * dp
                setStroke((1 * dp).toInt(), Color.parseColor("#2F4C70"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                (48 * dp).toInt()
            ).apply {
                marginEnd = (8 * dp).toInt()
            }
            setOnClickListener { onClick() }
        }
    }

    private fun buildPanelDrawable(accent: Int, radiusDp: Int, ctx: Context): GradientDrawable {
        val dp = ctx.resources.displayMetrics.density
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#EE0B1220"), Color.parseColor("#F5070B14"))
        ).apply {
            cornerRadius = radiusDp * dp
            setStroke((1.5f * dp).toInt(), Color.argb(175, Color.red(accent), Color.green(accent), Color.blue(accent)))
        }
    }

    private fun extractAssistTextSummary(structure: AssistStructure): String {
        val parts = ArrayList<String>(40)
        fun walk(node: AssistStructure.ViewNode?, depth: Int) {
            if (node == null || depth > 14 || parts.size >= 40) return
            val txt = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val candidate = if (txt.isNotBlank()) txt else desc
            if (candidate.length in 2..120 && !parts.contains(candidate)) {
                parts.add(candidate)
            }
            for (i in 0 until node.childCount) {
                walk(node.getChildAt(i), depth + 1)
            }
        }
        for (i in 0 until structure.windowNodeCount) {
            walk(structure.getWindowNodeAt(i)?.rootViewNode, 0)
        }
        return parts.joinToString(" | ").take(600)
    }

    private class ArcReactorPulseView(context: Context) : View(context) {
        private var angle = 0f
        private var activeLevel = 0f
        private var listening = false
        private var accent = Color.parseColor("#00E5FF")
        private var animator: ValueAnimator? = null

        private val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val arcBounds = RectF()

        fun setAccent(color: Int) {
            accent = color
            invalidate()
        }

        fun setActiveLevel(level: Float, listening: Boolean) {
            this.activeLevel = level.coerceIn(0f, 1f)
            this.listening = listening
            invalidate()
        }

        fun startAnimation() {
            if (animator != null) return
            animator = ValueAnimator.ofFloat(0f, 360f).apply {
                duration = 4200L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    angle = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        fun stopAnimation() {
            animator?.cancel()
            animator = null
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val baseR = minOf(cx, cy) * 0.86f
            val pulse = if (listening) (baseR * 0.14f * activeLevel) else (baseR * 0.04f)

            outerPaint.color = accent
            outerPaint.strokeWidth = baseR * 0.13f
            arcBounds.set(cx - baseR, cy - baseR, cx + baseR, cy + baseR)
            for (i in 0 until 3) {
                canvas.drawArc(arcBounds, angle + i * 120f, 76f, false, outerPaint)
            }

            val innerR = baseR * 0.65f
            innerPaint.color = Color.argb(200, 230, 245, 255)
            innerPaint.strokeWidth = baseR * 0.09f
            arcBounds.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
            for (i in 0 until 4) {
                canvas.drawArc(arcBounds, -angle * 1.4f + i * 90f, 48f, false, innerPaint)
            }

            corePaint.color = Color.argb(if (listening) 240 else 190, Color.red(accent), Color.green(accent), Color.blue(accent))
            canvas.drawCircle(cx, cy, baseR * 0.30f + pulse, corePaint)

            corePaint.color = Color.parseColor("#F4FBFF")
            canvas.drawCircle(cx, cy, baseR * 0.15f + pulse * 0.4f, corePaint)
        }
    }
}
