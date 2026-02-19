package com.iamconanpeter.bakeryblitz

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View

class BakeryBlitzView(context: Context) : View(context) {
    private val engine = BakeryBlitzEngine()
    private val progress = BakeryBlitzProgressManager(
        context.getSharedPreferences("bakery_blitz_progress", Context.MODE_PRIVATE)
    )

    private val density = resources.displayMetrics.density

    private fun dp(value: Float): Float = value * density

    private val backgroundPaint = Paint()
    private val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFF7E8")
    }
    private val panelStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
        color = Color.parseColor("#E0CDA8")
    }
    private val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#332514")
        textSize = dp(23f)
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5A4324")
        textSize = dp(13f)
    }
    private val emphasisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2F6D3D")
        textSize = dp(14f)
    }
    private val buttonTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(14f)
        textAlign = Paint.Align.CENTER
    }

    private val prepRect = RectF()
    private val serveRect = RectF()
    private val retryRect = RectF()
    private val nextRect = RectF()
    private val queueRect = RectF()

    private var feedbackText = "Tap Prep then Serve to clear bakery orders."
    private var feedbackColor = Color.parseColor("#5A4324")
    private var lastRecordedSignature: String? = null

    private var tickerRunning = false
    private val tickRunnable = object : Runnable {
        override fun run() {
            onTick()
            postDelayed(this, TICK_MS)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!tickerRunning) {
            tickerRunning = true
            post(tickRunnable)
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tickRunnable)
        tickerRunning = false
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        backgroundPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h.toFloat(),
            Color.parseColor("#FFF2D7"),
            Color.parseColor("#F6D8A8"),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)

        val snapshot = engine.snapshot()
        drawHud(canvas, snapshot)
        drawQueue(canvas, snapshot)
        drawStations(canvas, snapshot)
        drawControls(canvas, snapshot)
        drawFeedback(canvas, snapshot)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return super.onTouchEvent(event)

        val x = event.x
        val y = event.y

        when {
            prepRect.contains(x, y) -> {
                handlePrepTap()
                return true
            }

            serveRect.contains(x, y) -> {
                handleServeTap()
                return true
            }

            retryRect.contains(x, y) -> {
                handleRetryTap()
                return true
            }

            nextRect.contains(x, y) -> {
                handleNextTap()
                return true
            }
        }

        return super.onTouchEvent(event)
    }

    private fun onTick() {
        val before = engine.snapshot()
        if (before.phase == BakeryBlitzEngine.Phase.RUNNING) {
            when (engine.tick()) {
                BakeryBlitzEngine.TickResult.BURN_SAVED -> {
                    feedbackText = "Order burned. Save tray used, stay sharp."
                    feedbackColor = Color.parseColor("#A66D00")
                }

                BakeryBlitzEngine.TickResult.FAILED -> {
                    feedbackText = "Kitchen failed after burn. Tap Retry."
                    feedbackColor = Color.parseColor("#B33939")
                }

                BakeryBlitzEngine.TickResult.MENU_COMPLETE -> {
                    val run = engine.snapshot()
                    val signature = "${run.menuIndex}:${run.score}:${run.starsEarned}:${run.servedOrders}"
                    if (signature != lastRecordedSignature) {
                        val result = progress.recordMenuResult(
                            menuId = engine.currentMenu().id,
                            score = run.score,
                            stars = run.starsEarned
                        )
                        lastRecordedSignature = signature
                        feedbackText = "Menu clear: ${run.starsEarned} stars. Streak ${result.streakDays}."
                    } else {
                        feedbackText = "Menu clear: ${run.starsEarned} stars."
                    }
                    feedbackColor = Color.parseColor("#1C6E3D")
                }

                BakeryBlitzEngine.TickResult.TICKED,
                BakeryBlitzEngine.TickResult.LOCKED,
                BakeryBlitzEngine.TickResult.DAY_COMPLETE -> Unit
            }
        }
        invalidate()
    }

    private fun handlePrepTap() {
        when (engine.tapPrepStation()) {
            BakeryBlitzEngine.StationResult.PREPPED -> {
                feedbackText = "Prep station loaded. Serve it now."
                feedbackColor = Color.parseColor("#2D5A96")
            }

            BakeryBlitzEngine.StationResult.INVALID_NO_ORDER -> {
                feedbackText = "No order ready to prep."
                feedbackColor = Color.parseColor("#9A5F00")
            }

            BakeryBlitzEngine.StationResult.INVALID_NOT_PREPPED,
            BakeryBlitzEngine.StationResult.LOCKED,
            BakeryBlitzEngine.StationResult.SERVED -> {
                feedbackText = "Prep station locked right now."
                feedbackColor = Color.parseColor("#8C5050")
            }
        }
        invalidate()
    }

    private fun handleServeTap() {
        when (engine.tapServeStation()) {
            BakeryBlitzEngine.StationResult.SERVED -> {
                feedbackText = "Order served. Keep the combo alive."
                feedbackColor = Color.parseColor("#1C6E3D")
            }

            BakeryBlitzEngine.StationResult.INVALID_NOT_PREPPED -> {
                feedbackText = "Prep first, then serve."
                feedbackColor = Color.parseColor("#9A5F00")
            }

            BakeryBlitzEngine.StationResult.INVALID_NO_ORDER -> {
                feedbackText = "No active order to serve."
                feedbackColor = Color.parseColor("#9A5F00")
            }

            BakeryBlitzEngine.StationResult.LOCKED,
            BakeryBlitzEngine.StationResult.PREPPED -> {
                feedbackText = "Serve station locked right now."
                feedbackColor = Color.parseColor("#8C5050")
            }
        }
        invalidate()
    }

    private fun handleRetryTap() {
        engine.retryMenu()
        lastRecordedSignature = null
        feedbackText = "Menu restarted."
        feedbackColor = Color.parseColor("#2D5A96")
        invalidate()
    }

    private fun handleNextTap() {
        val advanced = engine.advanceMenu()
        val snapshot = engine.snapshot()
        if (advanced) {
            lastRecordedSignature = null
            feedbackText = "Next daily menu loaded."
            feedbackColor = Color.parseColor("#2D5A96")
        } else {
            feedbackText = when {
                snapshot.dayComplete || snapshot.phase == BakeryBlitzEngine.Phase.DAY_COMPLETE ->
                    "All 3 menus complete. Tap Retry to replay current menu."

                snapshot.menuComplete ->
                    "Final menu complete."

                else ->
                    "Finish the current menu before advancing."
            }
            feedbackColor = Color.parseColor("#9A5F00")
        }
        invalidate()
    }

    private fun drawHud(canvas: Canvas, snapshot: BakeryBlitzEngine.Snapshot) {
        val left = dp(16f)
        val menuId = engine.currentMenu().id

        canvas.drawText("90-Second Bakery Blitz", left, dp(32f), headlinePaint)
        canvas.drawText(
            "${snapshot.menuTitle}  M${snapshot.menuIndex + 1}/3  Time ${snapshot.timeRemainingSeconds}s",
            left,
            dp(54f),
            bodyPaint
        )
        canvas.drawText(
            "Score ${snapshot.score}  Combo ${snapshot.combo}  Best Combo ${snapshot.bestCombo}",
            left,
            dp(74f),
            bodyPaint
        )
        canvas.drawText(
            "Served ${snapshot.servedOrders}  Burned ${snapshot.burnedOrders}  Save Tray ${if (snapshot.saveTrayAvailable) 1 else 0}",
            left,
            dp(94f),
            bodyPaint
        )
        canvas.drawText(
            "Best Score ${progress.bestScore()}  Best Stars ${progress.bestStars(menuId)}  Streak ${progress.streakDays()}",
            left,
            dp(114f),
            bodyPaint
        )
    }

    private fun drawQueue(canvas: Canvas, snapshot: BakeryBlitzEngine.Snapshot) {
        queueRect.set(dp(16f), dp(128f), width - dp(16f), height * 0.57f)

        canvas.drawRoundRect(queueRect, dp(14f), dp(14f), panelPaint)
        canvas.drawRoundRect(queueRect, dp(14f), dp(14f), panelStrokePaint)

        canvas.drawText("Order Queue", queueRect.left + dp(12f), queueRect.top + dp(24f), headlinePaint)
        canvas.drawText(
            "Active ${snapshot.activeOrders.size}  Upcoming ${snapshot.upcomingOrders}",
            queueRect.left + dp(12f),
            queueRect.top + dp(44f),
            bodyPaint
        )

        var y = queueRect.top + dp(66f)
        val rowHeight = dp(22f)

        if (snapshot.activeOrders.isEmpty()) {
            emphasisPaint.color = Color.parseColor("#6D5B40")
            canvas.drawText("No active tickets yet. Hold pace.", queueRect.left + dp(12f), y, emphasisPaint)
            emphasisPaint.color = Color.parseColor("#2F6D3D")
            return
        }

        snapshot.activeOrders.forEachIndexed { index, order ->
            if (y > queueRect.bottom - dp(12f)) return@forEachIndexed

            val status = if (order.prepped) "READY" else "PREP"
            val itemLabel = order.item.name.lowercase().replaceFirstChar { it.uppercase() }
            val row = "${index + 1}. $itemLabel  ${order.secondsLeft}s  $status"

            bodyPaint.color = if (order.secondsLeft <= 3) Color.parseColor("#B33939") else Color.parseColor("#5A4324")
            canvas.drawText(row, queueRect.left + dp(12f), y, bodyPaint)
            y += rowHeight
        }

        bodyPaint.color = Color.parseColor("#5A4324")
    }

    private fun drawStations(canvas: Canvas, snapshot: BakeryBlitzEngine.Snapshot) {
        val top = height * 0.61f
        val heightPx = dp(48f)
        val gap = dp(12f)
        val widthPx = (width - dp(24f) * 2f - gap) / 2f

        prepRect.set(dp(24f), top, dp(24f) + widthPx, top + heightPx)
        serveRect.set(prepRect.right + gap, top, prepRect.right + gap + widthPx, top + heightPx)

        drawButton(canvas, prepRect, "Prep Station", snapshot.canPrep, "#C57B39")
        drawButton(canvas, serveRect, "Serve Station", snapshot.canServe, "#2C8A4A")

        bodyPaint.color = Color.parseColor("#6A5335")
        canvas.drawText(
            "Loop: tap Prep on waiting ticket, then tap Serve on first ready ticket.",
            dp(24f),
            prepRect.top - dp(8f),
            bodyPaint
        )
        bodyPaint.color = Color.parseColor("#5A4324")
    }

    private fun drawControls(canvas: Canvas, snapshot: BakeryBlitzEngine.Snapshot) {
        val top = height - dp(132f)
        val heightPx = dp(42f)
        val gap = dp(12f)
        val widthPx = (width - dp(24f) * 2f - gap) / 2f

        retryRect.set(dp(24f), top, dp(24f) + widthPx, top + heightPx)
        nextRect.set(retryRect.right + gap, top, retryRect.right + gap + widthPx, top + heightPx)

        drawButton(canvas, retryRect, "Retry Menu", true, "#865B39")
        drawButton(canvas, nextRect, "Next Menu", snapshot.menuComplete, "#2D5A96")
    }

    private fun drawButton(canvas: Canvas, rect: RectF, label: String, enabled: Boolean, enabledColor: String) {
        val fill = if (enabled) Color.parseColor(enabledColor) else Color.parseColor("#B7AA95")

        panelPaint.color = fill
        canvas.drawRoundRect(rect, dp(12f), dp(12f), panelPaint)
        canvas.drawRoundRect(rect, dp(12f), dp(12f), panelStrokePaint)

        buttonTextPaint.color = if (enabled) Color.WHITE else Color.parseColor("#ECE2D3")
        canvas.drawText(label, rect.centerX(), rect.centerY() + dp(5f), buttonTextPaint)

        panelPaint.color = Color.parseColor("#FFF7E8")
    }

    private fun drawFeedback(canvas: Canvas, snapshot: BakeryBlitzEngine.Snapshot) {
        val panel = RectF(dp(16f), height - dp(82f), width - dp(16f), height - dp(16f))
        panelPaint.color = Color.parseColor("#FFF7E8")
        canvas.drawRoundRect(panel, dp(14f), dp(14f), panelPaint)
        canvas.drawRoundRect(panel, dp(14f), dp(14f), panelStrokePaint)

        bodyPaint.color = feedbackColor
        canvas.drawText(feedbackText, panel.left + dp(12f), panel.top + dp(24f), bodyPaint)

        val phaseLabel = when (snapshot.phase) {
            BakeryBlitzEngine.Phase.RUNNING -> "Running"
            BakeryBlitzEngine.Phase.MENU_COMPLETE -> "Menu Complete"
            BakeryBlitzEngine.Phase.FAILED -> "Failed"
            BakeryBlitzEngine.Phase.DAY_COMPLETE -> "Day Complete"
        }

        bodyPaint.color = Color.parseColor("#6A5335")
        canvas.drawText(
            "Phase $phaseLabel  Stars ${snapshot.starsEarned}  Total Stars ${snapshot.totalStars}",
            panel.left + dp(12f),
            panel.top + dp(46f),
            bodyPaint
        )
        bodyPaint.color = Color.parseColor("#5A4324")
    }

    companion object {
        private const val TICK_MS = 1000L
    }
}
