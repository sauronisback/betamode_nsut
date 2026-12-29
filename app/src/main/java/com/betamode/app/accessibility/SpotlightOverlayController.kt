package com.betamode.app.accessibility

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.toColorInt
import com.betamode.app.data.BetaModePrefs
import kotlin.math.abs

class SpotlightOverlayController(
    private val context: Context,
    private val prefs: BetaModePrefs,
    private val onGoBack: () -> Unit,
    private val onShowNextCandidate: () -> Unit,
    private val onReplayVoice: () -> Unit,
    private val onCloseGuide: () -> Unit,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var ringView: SpotlightRingView? = null
    private var bubbleView: View? = null
    private var scamShieldView: View? = null
    private var stopCardView: View? = null

    private var userDraggedY: Int? = null
    private var userDraggedX: Int? = null

    fun resetDragPosition() {
        userDraggedX = null
        userDraggedY = null
    }

    fun showSpotlight(
        targetRect: Rect?,
        primaryText: String,
        secondaryText: String,
        showAlternativeButton: Boolean,
        forceTopBanner: Boolean = false,
        isWrongTap: Boolean = false,
        isScrollCue: Boolean = false,
    ) {
        hideGuideOverlay()

        if (targetRect != null && !targetRect.isEmpty && !isWrongTap && !isScrollCue) {
            val rv = SpotlightRingView(context, targetRect)
            val ringParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
            }
            try {
                windowManager.addView(rv, ringParams)
                ringView = rv
            } catch (_: Exception) {
            }
        }

        val metrics = context.resources.displayMetrics
        val screenHeight = metrics.heightPixels
        val placeAtTop = when {
            forceTopBanner || isWrongTap -> true
            targetRect != null -> targetRect.centerY() > (screenHeight * 0.44f)
            else -> true
        }

        val bv = buildCompactBubble(
            primaryText = if (isScrollCue) "↑ $primaryText" else primaryText,
            showAlternativeButton = showAlternativeButton && !isWrongTap && !isScrollCue,
            isWrongTap = isWrongTap,
        )

        val defaultY = if (placeAtTop) dp(42) else dp(32)
        val bubbleParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            if (userDraggedX != null && userDraggedY != null) {
                gravity = Gravity.TOP or Gravity.START
                x = userDraggedX!!
                y = userDraggedY!!
            } else {
                gravity = (if (placeAtTop) Gravity.TOP else Gravity.BOTTOM) or Gravity.CENTER_HORIZONTAL
                x = 0
                y = defaultY
            }
        }

        attachDragListener(bv, bubbleParams)

        try {
            windowManager.addView(bv, bubbleParams)
            bubbleView = bv
        } catch (_: Exception) {
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(view: View, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    if (params.gravity != (Gravity.TOP or Gravity.START)) {
                        val loc = IntArray(2)
                        v.getLocationOnScreen(loc)
                        params.gravity = Gravity.TOP or Gravity.START
                        params.x = loc[0]
                        params.y = loc[1]
                    }
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        moved = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        userDraggedX = params.x
                        userDraggedY = params.y
                        try {
                            windowManager.updateViewLayout(v, params)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) onReplayVoice()
                    true
                }
                else -> false
            }
        }
    }

    fun hideGuideOverlay() {
        ringView?.let {
            it.stopPulse()
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        ringView = null

        bubbleView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        bubbleView = null
    }

    fun hideAll() {
        hideGuideOverlay()
        hideScamShield()
        hideStopCard()
    }

    fun isStopCardShowing(): Boolean = stopCardView != null

    fun hideStopCard() {
        stopCardView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        stopCardView = null
    }

    fun showGeneralHelperStopCard(
        titleText: String,
        callFamilyText: String,
        closeText: String,
        onCallFamily: () -> Unit,
        onClose: () -> Unit,
    ) {
        hideGuideOverlay()
        hideStopCard()

        val screenW = context.resources.displayMetrics.widthPixels
        val cardWidth = (screenW * 0.90f).toInt()

        val root = FrameLayout(context).apply {
            setBackgroundColor("#66141B24".toColorInt())
            isClickable = true
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(22), dp(22), dp(20))
            background = GradientDrawable().apply {
                setColor("#FFFDFB".toColorInt())
                setStroke(dp(2), "#1B3B55".toColorInt())
                cornerRadius = dp(24).toFloat()
            }
            elevation = dp(14).toFloat()
            layoutParams = FrameLayout.LayoutParams(
                cardWidth,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            )
        }

        val title = TextView(context).apply {
            text = titleText
            setTextColor("#1B3B55".toColorInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (prefs.largestText) 22f else 20f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        card.addView(title)

        val callBtn = TextView(context).apply {
            text = callFamilyText
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor("#1B6B3A".toColorInt())
                cornerRadius = dp(20).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(56),
            ).apply {
                topMargin = dp(18)
            }
            setOnClickListener { onCallFamily() }
        }
        card.addView(callBtn)

        val closeBtn = TextView(context).apply {
            text = closeText
            setTextColor("#42525E".toColorInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                setStroke(dp(1), "#9AA7B2".toColorInt())
                cornerRadius = dp(20).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48),
            ).apply {
                topMargin = dp(10)
            }
            setOnClickListener { onClose() }
        }
        card.addView(closeBtn)

        root.addView(card)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }

        try {
            windowManager.addView(root, params)
            stopCardView = root
        } catch (_: Exception) {
        }
    }

    fun isScamShieldShowing(): Boolean = scamShieldView != null

    fun hideScamShield() {
        scamShieldView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        scamShieldView = null
    }

    fun showScamShield(
        badgeText: String,
        titleText: String,
        bodyText: String,
        exitBtnText: String,
        dismissBtnText: String,
        onExitHome: () -> Unit,
        onAllowOnce: () -> Unit,
    ) {
        hideAll()

        val screenW = context.resources.displayMetrics.widthPixels
        val cardWidth = (screenW * 0.90f).toInt()

        val root = FrameLayout(context).apply {
            setBackgroundColor("#B3140404".toColorInt())
            isClickable = true
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(22), dp(22), dp(20))
            background = GradientDrawable().apply {
                setColor("#FFFDFB".toColorInt())
                setStroke(dp(3), "#C62828".toColorInt())
                cornerRadius = dp(24).toFloat()
            }
            elevation = dp(16).toFloat()
            layoutParams = FrameLayout.LayoutParams(
                cardWidth,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            )
        }

        val badge = TextView(context).apply {
            text = badgeText
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                setColor("#C62828".toColorInt())
                cornerRadius = dp(16).toFloat()
            }
        }
        card.addView(badge)

        val title = TextView(context).apply {
            text = titleText
            setTextColor("#8E0000".toColorInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (prefs.largestText) 23f else 21f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(14)
            }
        }
        card.addView(title)

        val body = TextView(context).apply {
            text = bodyText
            setTextColor("#1F2A30".toColorInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (prefs.largestText) 17.5f else 16f)
            setLineSpacing(dp(4).toFloat(), 1f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(10)
            }
        }
        card.addView(body)

        val exitBtn = TextView(context).apply {
            text = exitBtnText
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor("#C62828".toColorInt())
                cornerRadius = dp(20).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(56),
            ).apply {
                topMargin = dp(18)
            }
            setOnClickListener { onExitHome() }
        }
        card.addView(exitBtn)

        val dismissBtn = TextView(context).apply {
            text = dismissBtnText
            setTextColor("#42525E".toColorInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                setStroke(dp(1), "#9AA7B2".toColorInt())
                cornerRadius = dp(20).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48),
            ).apply {
                topMargin = dp(10)
            }
            setOnClickListener { onAllowOnce() }
        }
        card.addView(dismissBtn)

        root.addView(card)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }

        try {
            windowManager.addView(root, params)
            scamShieldView = root
        } catch (_: Exception) {
        }
    }

    private fun buildCompactBubble(
        primaryText: String,
        showAlternativeButton: Boolean,
        isWrongTap: Boolean,
    ): View {
        val bgColor = if (isWrongTap) "#FBEBBC".toColorInt() else "#1B3B55".toColorInt()
        val strokeColor = if (isWrongTap) "#EFC15A".toColorInt() else "#4DA3FF".toColorInt()
        val textColor = if (isWrongTap) "#453311".toColorInt() else Color.WHITE

        val maxPillWidth = (context.resources.displayMetrics.widthPixels * 0.92f).toInt()

        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                setColor(bgColor)
                setStroke(dp(1), strokeColor)
                cornerRadius = dp(28).toFloat()
            }
            elevation = dp(8).toFloat()
        }

        // Speaker / Voice replay circle
        val speakerBtn = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_lock_silent_mode_off)
            setColorFilter("#1F2A30".toColorInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (isWrongTap) "#EFC15A".toColorInt() else "#FBEBBC".toColorInt())
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            contentDescription = "Replay voice"
            setOnClickListener { onReplayVoice() }
        }
        pill.addView(speakerBtn)

        // Compact instruction text (never blocks keyboard)
        val label = TextView(context).apply {
            text = primaryText
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (prefs.largestText) 16f else 14.5f)
            setTypeface(null, Typeface.BOLD)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = maxPillWidth - dp(if (showAlternativeButton) 172 else 132)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginStart = dp(8)
                marginEnd = dp(8)
            }
        }
        pill.addView(label)

        // Compact Back button pill
        val backChip = TextView(context).apply {
            text = if (isWrongTap) "↩ पीछे" else "↩"
            setTextColor(if (isWrongTap) "#453311".toColorInt() else "#183E5C".toColorInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), 0, dp(10), 0)
            background = GradientDrawable().apply {
                setColor(if (isWrongTap) "#EFC15A".toColorInt() else "#FFFDF6".toColorInt())
                cornerRadius = dp(18).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(34),
            )
            contentDescription = "Go back"
            setOnClickListener { onGoBack() }
        }
        pill.addView(backChip)

        // Compact "Not this? Show next" chip when applicable
        if (showAlternativeButton) {
            val nextChip = TextView(context).apply {
                text = "अगला?"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(9), 0, dp(9), 0)
                background = GradientDrawable().apply {
                    setColor("#2C5476".toColorInt())
                    cornerRadius = dp(18).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(34),
                ).apply {
                    marginStart = dp(6)
                }
                contentDescription = "Show next option"
                setOnClickListener { onShowNextCandidate() }
            }
            pill.addView(nextChip)
        }

        // Compact Close button
        val closeChip = TextView(context).apply {
            text = "✕"
            setTextColor(if (isWrongTap) "#453311".toColorInt() else "#D5DFE6".toColorInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(34)).apply {
                marginStart = dp(4)
            }
            contentDescription = "Close helper"
            setOnClickListener { onCloseGuide() }
        }
        pill.addView(closeChip)

        return pill
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics,
        ).toInt()
}

private class SpotlightRingView(
    context: Context,
    private val targetRect: Rect,
) : View(context) {

    private val windowOffset = IntArray(2)
    private var pulseScale = 1f
    private val animator = ValueAnimator.ofFloat(1f, 1.07f).apply {
        duration = 850
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            pulseScale = it.animatedValue as Float
            invalidate()
        }
        start()
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.resources.displayMetrics.density * 4f
        color = "#1A84F0".toColorInt()
    }

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.resources.displayMetrics.density * 9f
        color = "#441A84F0".toColorInt()
    }

    fun stopPulse() {
        animator.cancel()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Align screen-space AccessibilityNodeInfo bounds directly into this overlay window's coordinate frame
        getLocationOnScreen(windowOffset)
        val dx = windowOffset[0].toFloat()
        val dy = windowOffset[1].toFloat()

        val pad = context.resources.displayMetrics.density * 5f * pulseScale
        val rf = RectF(
            targetRect.left - dx - pad,
            targetRect.top - dy - pad,
            targetRect.right - dx + pad,
            targetRect.bottom - dy + pad,
        )
        val isSquareIcon = abs(rf.width() - rf.height()) < context.resources.displayMetrics.density * 28f
        val radius = if (isSquareIcon) rf.width().coerceAtLeast(rf.height()) / 2f else context.resources.displayMetrics.density * 16f
        canvas.drawRoundRect(rf, radius, radius, haloPaint)
        canvas.drawRoundRect(rf, radius, radius, ringPaint)
    }
}
