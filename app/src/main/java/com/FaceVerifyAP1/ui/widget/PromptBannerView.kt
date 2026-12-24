package com.FaceVerifyAP1.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.FaceVerifyAP1.R
import com.FaceVerifyAP1.ui.state.RecognitionPhase

class PromptBannerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {
    private val density = resources.displayMetrics.density
    private val colorAlign = context.getColor(R.color.hud_align)
    private val colorScan = context.getColor(R.color.hud_scan)
    private val colorSuccess = context.getColor(R.color.hud_success)
    private val bannerStart = context.getColor(R.color.hud_banner_start)
    private val bannerEnd = context.getColor(R.color.hud_banner_end)
    private val iconFill = context.getColor(R.color.hud_banner_icon)
    private val bodyPath = Path()
    private val bodyBounds = RectF()
    private val spinnerBounds = RectF()
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
        strokeJoin = Paint.Join.MITER
        strokeCap = Paint.Cap.BUTT
    }
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = iconFill
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val spinnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.3f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.white)
        textSize = 18f * resources.displayMetrics.scaledDensity
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.hud_subtitle)
        textSize = 12.5f * resources.displayMetrics.scaledDensity
    }
    private val checkPath = Path()
    private var iconCenterX = 0f
    private var iconRadius = 0f
    private var innerRadius = 0f
    private var bodyLeft = 0f
    private var leftChamfer = 0f
    private var phase = RecognitionPhase.OPENING
    private var title = ""
    private var subtitle = ""
    private var spinAngle = 0f
    private val spinAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 1_200L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { animator ->
            spinAngle = animator.animatedValue as Float
            if (showsSpinner()) invalidate()
        }
    }

    fun setPrompt(phase: RecognitionPhase, title: String, subtitle: String) {
        val changed = this.phase != phase || this.title != title || this.subtitle != subtitle
        this.phase = phase
        this.title = title
        this.subtitle = subtitle
        contentDescription = if (subtitle.isEmpty()) title else "$title，$subtitle"
        syncSpinner()
        if (changed) invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncSpinner()
    }

    override fun onDetachedFromWindow() {
        spinAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildBody(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        val accent = phaseColor()
        strokePaint.color = accent
        ringPaint.color = accent
        spinnerPaint.color = accent
        iconPaint.color = accent
        markPaint.color = accent
        canvas.drawPath(bodyPath, bodyPaint)
        canvas.drawPath(bodyPath, strokePaint)
        val cy = height / 2f
        canvas.drawCircle(iconCenterX, cy, iconRadius, iconFillPaint)
        canvas.drawCircle(iconCenterX, cy, iconRadius, ringPaint)
        canvas.drawCircle(iconCenterX, cy, innerRadius, ringPaint)
        if (showsSpinner()) {
            canvas.drawArc(spinnerBounds, spinAngle, 108f, false, spinnerPaint)
        }
        drawSymbol(canvas, iconCenterX, cy, iconRadius * 0.42f, accent)
        val textLeft = (iconCenterX + iconRadius + 10f * density)
            .coerceAtLeast(bodyLeft + leftChamfer + 8f * density)
        val textRight = bodyBounds.right - bodyBounds.height() * 0.42f
        val maxWidth = (textRight - textLeft).coerceAtLeast(0f)
        if (subtitle.isEmpty()) {
            val baseline = cy - (titlePaint.descent() + titlePaint.ascent()) / 2f
            drawFittedText(canvas, title, textLeft, baseline, titlePaint, maxWidth)
        } else {
            val gap = 4f * density
            val titleBaseline = cy - gap - titlePaint.descent()
            val subtitleBaseline = cy + gap - subtitlePaint.ascent()
            drawFittedText(canvas, title, textLeft, titleBaseline, titlePaint, maxWidth)
            drawFittedText(canvas, subtitle, textLeft, subtitleBaseline, subtitlePaint, maxWidth)
        }
    }

    private fun rebuildBody(w: Int, h: Int) {
        val stroke = strokePaint.strokeWidth
        iconRadius = h * 0.33f
        innerRadius = iconRadius * 0.72f
        iconCenterX = stroke + iconRadius
        val bodyInset = 2.5f * density
        val top = bodyInset
        val bottom = h - bodyInset
        val bodyHeight = bottom - top
        leftChamfer = bodyHeight * 0.28f
        val topStart = iconCenterX + iconRadius * 0.18f
        bodyLeft = (topStart - leftChamfer).coerceAtLeast(stroke)
        val right = w - stroke
        val rightChamfer = bodyHeight * 0.30f
        bodyBounds.set(bodyLeft, top, right, bottom)
        bodyPath.rewind()
        bodyPath.moveTo(bodyLeft + leftChamfer, top)
        bodyPath.lineTo(right - rightChamfer, top)
        bodyPath.lineTo(right, top + rightChamfer)
        bodyPath.lineTo(right, bottom - rightChamfer)
        bodyPath.lineTo(right - rightChamfer, bottom)
        bodyPath.lineTo(bodyLeft + leftChamfer, bottom)
        bodyPath.lineTo(bodyLeft, bottom - leftChamfer)
        bodyPath.lineTo(bodyLeft, top + leftChamfer)
        bodyPath.close()
        bodyPaint.shader = LinearGradient(
            bodyBounds.left,
            0f,
            right,
            0f,
            bannerStart,
            bannerEnd,
            Shader.TileMode.CLAMP,
        )
        spinnerBounds.set(
            iconCenterX - innerRadius,
            h / 2f - innerRadius,
            iconCenterX + innerRadius,
            h / 2f + innerRadius,
        )
    }

    private fun drawSymbol(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        when (phase) {
            RecognitionPhase.SUCCESS -> {
                checkPath.rewind()
                checkPath.moveTo(cx - radius * 0.55f, cy + radius * 0.02f)
                checkPath.lineTo(cx - radius * 0.12f, cy + radius * 0.42f)
                checkPath.lineTo(cx + radius * 0.62f, cy - radius * 0.42f)
                canvas.drawPath(checkPath, iconPaint)
            }
            RecognitionPhase.FAILED -> {
                markPaint.color = color
                markPaint.textSize = radius * 1.7f
                val y = cy - (markPaint.descent() + markPaint.ascent()) / 2f
                canvas.drawText("!", cx, y, markPaint)
            }
            else -> {
                iconPaint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, radius * 0.26f, iconPaint)
                iconPaint.style = Paint.Style.STROKE
            }
        }
    }

    private fun drawFittedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        paint: Paint,
        maxWidth: Float,
    ) {
        if (text.isEmpty() || maxWidth <= 0f) return
        val measured = paint.measureText(text)
        val original = paint.textSize
        if (measured > maxWidth) paint.textSize = original * maxWidth / measured
        canvas.drawText(text, x, y, paint)
        paint.textSize = original
    }

    private fun showsSpinner(): Boolean {
        return phase == RecognitionPhase.OPENING ||
            phase == RecognitionPhase.ALIGN ||
            phase == RecognitionPhase.SCANNING
    }

    private fun syncSpinner() {
        if (!isAttachedToWindow) return
        if (showsSpinner()) {
            if (!spinAnimator.isStarted) spinAnimator.start()
        } else if (spinAnimator.isStarted) {
            spinAnimator.cancel()
        }
    }

    private fun phaseColor(): Int {
        return when (phase) {
            RecognitionPhase.SCANNING, RecognitionPhase.FAILED -> colorScan
            RecognitionPhase.SUCCESS -> colorSuccess
            RecognitionPhase.OPENING, RecognitionPhase.ALIGN -> colorAlign
        }
    }
}
