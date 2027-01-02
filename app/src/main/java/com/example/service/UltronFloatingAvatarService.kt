package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.R

/**
 * Optional floating ULTRON avatar bubble overlay (requires explicit SYSTEM_ALERT_WINDOW grant).
 * Supports drag repositioning, tap-to-expand mini panel, quick open, and clean dismissal.
 */
class UltronFloatingAvatarService : Service() {

    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var expandedPanel: LinearLayout? = null
    private var isExpanded = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        showOverlayBubble()
    }

    private fun showOverlayBubble() {
        val density = resources.displayMetrics.density
        val bubblePx = (56 * density).toInt()
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (24 * density).toInt()
            y = (180 * density).toInt()
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val bubble = ImageView(this).apply {
            setImageResource(R.drawable.ic_ultron_emblem)
            setPadding((6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#F00B1220"))
                setStroke((1 * density).toInt().coerceAtLeast(1), Color.parseColor("#808FE9FF"))
            }
            contentDescription = "ULTRON Floating Arc Reactor"
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setPadding((10 * density).toInt(), (6 * density).toInt(), (10 * density).toInt(), (6 * density).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 16 * density
                setColor(Color.parseColor("#F20B1220"))
                setStroke((1 * density).toInt().coerceAtLeast(1), Color.parseColor("#26E8F1FF"))
            }
        }
        expandedPanel = panel

        val openBtn = TextView(this).apply {
            text = "OPEN"
            setTextColor(Color.parseColor("#8FE9FF"))
            textSize = 11f
            setPadding((10 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (8 * density).toInt())
            setOnClickListener {
                val launch = Intent(this@UltronFloatingAvatarService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(launch)
                toggleExpanded()
            }
        }
        val closeBtn = TextView(this).apply {
            text = "HIDE"
            setTextColor(Color.parseColor("#FF5A5A"))
            textSize = 11f
            setPadding((10 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (8 * density).toInt())
            setOnClickListener { stopSelf() }
        }
        panel.addView(openBtn)
        panel.addView(closeBtn)

        container.addView(bubble, LinearLayout.LayoutParams(bubblePx, bubblePx))
        val panelLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { leftMargin = (6 * density).toInt() }
        container.addView(panel, panelLp)

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        bubble.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) moved = true
                    params.x = (startX + dx).coerceAtLeast(0)
                    params.y = (startY + dy).coerceAtLeast(48)
                    runCatching { windowManager?.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) toggleExpanded()
                    true
                }
                else -> false
            }
        }

        rootView = container
        runCatching { windowManager?.addView(container, params) }
    }

    private fun toggleExpanded() {
        isExpanded = !isExpanded
        expandedPanel?.visibility = if (isExpanded) View.VISIBLE else View.GONE
    }

    override fun onDestroy() {
        rootView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        rootView = null
        super.onDestroy()
    }

    companion object {
        fun canOverlay(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

        fun start(context: Context): Boolean {
            if (!canOverlay(context)) return false
            return runCatching {
                context.startService(Intent(context, UltronFloatingAvatarService::class.java))
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, UltronFloatingAvatarService::class.java))
            }
        }
    }
}
