package com.personal.jarvis.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import com.personal.jarvis.MainActivity
import com.personal.jarvis.core.ai.LiveSessionState
import kotlin.math.abs

/**
 * Draggable floating mini-orb overlay so Jarvis Live Mode stays visible and
 * controllable even when the user switches to other apps or home screen.
 */
class FloatingOrbOverlay(
    private val context: Context,
    private val onTapOrb: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var container: FrameLayout? = null
    private var orbView: View? = null
    private var params: WindowManager.LayoutParams? = null

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (!Settings.canDrawOverlays(context)) return
        if (container != null) return

        val density = context.resources.displayMetrics.density
        val sizePx = (58 * density).toInt()

        val orb = View(context).apply {
            background = createOrbDrawable(Color.parseColor("#38BDF8"))
            elevation = 12 * density
        }

        val frame = FrameLayout(context).apply {
            addView(orb, FrameLayout.LayoutParams(sizePx, sizePx))
        }

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (20 * density).toInt()
            y = (220 * density).toInt()
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false
        var downTime = 0L

        frame.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = lp.x
                    initialY = lp.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    downTime = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                        lp.x = initialX + dx
                        lp.y = initialY + dy
                        try {
                            windowManager.updateViewLayout(frame, lp)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        if (System.currentTimeMillis() - downTime > 550) {
                            val openIntent = Intent(context, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                            context.startActivity(openIntent)
                        } else {
                            onTapOrb()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager.addView(frame, lp)
            container = frame
            orbView = orb
            params = lp
        } catch (_: Exception) {
        }
    }

    fun updateVisual(mode: ServiceMode, liveState: LiveSessionState, amplitude: Float) {
        val view = orbView ?: return
        val color = when {
            mode == ServiceMode.STANDBY_WAKE_WORD -> Color.parseColor("#0EA5E9")
            liveState == LiveSessionState.SPEAKING -> Color.parseColor("#10B981")
            liveState == LiveSessionState.EXECUTING_SKILL -> Color.parseColor("#F59E0B")
            liveState == LiveSessionState.LISTENING -> Color.parseColor("#8B5CF6")
            liveState == LiveSessionState.CONNECTING -> Color.parseColor("#6366F1")
            else -> Color.parseColor("#EF4444")
        }
        view.post {
            view.background = createOrbDrawable(color)
            val scale = 1f + (amplitude * 0.22f)
            view.scaleX = scale
            view.scaleY = scale
        }
    }

    fun hide() {
        val frame = container ?: return
        try {
            windowManager.removeView(frame)
        } catch (_: Exception) {
        }
        container = null
        orbView = null
        params = null
    }

    private fun createOrbDrawable(centerColor: Int): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(centerColor, Color.parseColor("#1E1B4B"))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(4, Color.argb(190, 255, 255, 255))
        }
    }
}
