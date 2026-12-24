package com.FaceVerifyAP1.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.View
import com.FaceVerifyAP1.R
import com.FaceVerifyAP1.ui.state.RecognitionPhase
import kotlin.math.max
import kotlin.math.min

class FaceOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {
    private val density = resources.displayMetrics.density
    private val colorAlign = context.getColor(R.color.hud_align)
    private val colorScan = context.getColor(R.color.hud_scan)
    private val colorSuccess = context.getColor(R.color.hud_success)
    private val cornerPath = Path()
    private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * density
        strokeCap = Paint.Cap.BUTT
        strokeJoin = Paint.Join.MITER
    }
    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
    }
    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.15f * density
    }
    private val pulseGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
    }
    private val pulseOval = RectF()
    private val trailMatrix = Matrix()
    private val trailShader = LinearGradient(
        0f,
        0f,
        0f,
        1f,
        Color.TRANSPARENT,
        withAlpha(colorScan, 70),
        Shader.TileMode.CLAMP,
    )
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = trailShader
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 2.4f * density
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val scanDirty = Rect()
    private var phase = RecognitionPhase.OPENING
    private var scanProgress = 0f
    private var frameInset = 0f
    private var pulseProgress = 0f
    private var scanDirtyTop = Int.MIN_VALUE
    private var scanDirtyBottom = Int.MIN_VALUE
    private val insetAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 320L
        interpolator = DecelerateInterpolator()
        addUpdateListener { animator ->
            frameInset = animator.animatedValue as Float
            invalidate()
        }
    }
    private val pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 900L
        interpolator = LinearInterpolator()
        addUpdateListener { animator ->
            pulseProgress = animator.animatedValue as Float
            if (phase == RecognitionPhase.SUCCESS) invalidate()
        }
    }
    private val scanAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1_800L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { animator ->
            scanProgress = animator.animatedValue as Float
            if (phase == RecognitionPhase.SCANNING) invalidateScan()
        }
    }

    fun setScene(phase: RecognitionPhase) {
        if (this.phase == phase) return
        this.phase = phase
        syncScan()
        syncInset()
        syncPulse()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncScan()
        syncInset()
        syncPulse()
    }

    override fun onDetachedFromWindow() {
        scanAnimator.cancel()
        insetAnimator.cancel()
        pulseAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        val frame = currentFrame()
        val color = phaseColor()
        cornerPaint.color = color
        when (phase) {
            RecognitionPhase.SCANNING -> {
                drawCorners(canvas, frame)
                drawScan(canvas, frame, color)
            }
            RecognitionPhase.SUCCESS -> {
                drawSuccessPulse(canvas, frame)
                drawCorners(canvas, frame)
            }
            RecognitionPhase.FAILED -> drawCorners(canvas, frame)
            RecognitionPhase.OPENING, RecognitionPhase.ALIGN -> {
                drawGuide(canvas, frame, color)
                drawCorners(canvas, frame)
            }
        }
    }

    private fun viewfinder(): RectF {
        val margin = width * 0.1875f
        val top = height * 0.119f
        val preferredBottom = height * 0.566f
        val aboveHud = height - 196f * density
        val bottom = min(preferredBottom, aboveHud)
        return RectF(margin, top, width - margin, max(top + 160f * density, bottom))
    }

    private fun currentFrame(): RectF {
        val base = viewfinder()
        val inset = width * 0.0225f * frameInset
        return RectF(base.left + inset, base.top + inset, base.right - inset, base.bottom - inset)
    }

    private fun drawGuide(canvas: Canvas, frame: RectF, color: Int) {
        guidePaint.color = withAlpha(color, 110)
        val size = min(frame.width() * 0.68f, frame.height() * 0.70f)
        val oval = RectF(
            frame.centerX() - size / 2f,
            frame.centerY() - size / 2f,
            frame.centerX() + size / 2f,
            frame.centerY() + size / 2f,
        )
        canvas.drawOval(oval, guidePaint)
    }

    private fun drawSuccessPulse(canvas: Canvas, frame: RectF) {
        if (pulseProgress >= 1f) return
        val saved = canvas.save()
        canvas.clipRect(frame)
        val maxWidth = frame.width() * 0.96f
        val maxHeight = frame.height() * 0.95f
        val rings = 3
        val stagger = 0.20f
        val span = 0.60f
        for (index in 0 until rings) {
            val local = (pulseProgress - index * stagger) / span
            if (local < 0f || local > 1f) continue
            val scale = 0.84f + 0.16f * local
            val alpha = ((1f - local) * 230f).toInt().coerceIn(0, 230)
            val halfW = maxWidth * scale / 2f
            val halfH = maxHeight * scale / 2f
            pulseOval.set(
                frame.centerX() - halfW,
                frame.centerY() - halfH,
                frame.centerX() + halfW,
                frame.centerY() + halfH,
            )
            pulseGlowPaint.color = withAlpha(colorSuccess, (alpha * 0.38f).toInt())
            canvas.drawOval(pulseOval, pulseGlowPaint)
            pulsePaint.color = withAlpha(colorSuccess, alpha)
            canvas.drawOval(pulseOval, pulsePaint)
        }
        canvas.restoreToCount(saved)
    }

    private fun drawCorners(canvas: Canvas, rect: RectF) {
        val arm = min(rect.width(), rect.height()) * 0.13f
        val cut = min(rect.width() * 0.030f, arm / 2f)
        if (cut <= 0f) return
        cornerPath.rewind()
        cornerPath.moveTo(rect.left, rect.top + arm)
        cornerPath.lineTo(rect.left, rect.top + cut)
        cornerPath.lineTo(rect.left + cut, rect.top)
        cornerPath.lineTo(rect.left + arm, rect.top)
        cornerPath.moveTo(rect.right - arm, rect.top)
        cornerPath.lineTo(rect.right - cut, rect.top)
        cornerPath.lineTo(rect.right, rect.top + cut)
        cornerPath.lineTo(rect.right, rect.top + arm)
        cornerPath.moveTo(rect.left, rect.bottom - arm)
        cornerPath.lineTo(rect.left, rect.bottom - cut)
        cornerPath.lineTo(rect.left + cut, rect.bottom)
        cornerPath.lineTo(rect.left + arm, rect.bottom)
        cornerPath.moveTo(rect.right - arm, rect.bottom)
        cornerPath.lineTo(rect.right - cut, rect.bottom)
        cornerPath.lineTo(rect.right, rect.bottom - cut)
        cornerPath.lineTo(rect.right, rect.bottom - arm)
        canvas.drawPath(cornerPath, cornerPaint)
    }

    private fun drawScan(canvas: Canvas, frame: RectF, color: Int) {
        val left = frame.left + frame.width() * 0.1f
        val right = frame.right - frame.width() * 0.1f
        val top = frame.top + frame.height() * 0.08f
        val bottom = frame.bottom - frame.height() * 0.08f
        val y = top + (bottom - top) * scanProgress
        val trail = frame.height() * 0.14f
        val lineY = y - linePaint.strokeWidth / 2f
        trailMatrix.setScale(1f, trail)
        trailMatrix.postTranslate(0f, lineY - trail)
        trailShader.setLocalMatrix(trailMatrix)
        canvas.drawRect(left, lineY - trail, right, lineY, trailPaint)
        if (linePaint.shader == null) {
            linePaint.shader = LinearGradient(
                left,
                0f,
                right,
                0f,
                intArrayOf(Color.TRANSPARENT, color, Color.WHITE, color, Color.TRANSPARENT),
                floatArrayOf(0f, 0.16f, 0.5f, 0.84f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawLine(left, y, right, y, linePaint)
        val radius = 3.4f * density
        dotPaint.color = color
        canvas.drawCircle(left, y, radius, dotPaint)
        canvas.drawCircle(right, y, radius, dotPaint)
        dotPaint.color = Color.WHITE
        canvas.drawCircle(left, y, radius * 0.42f, dotPaint)
        canvas.drawCircle(right, y, radius * 0.42f, dotPaint)
    }

    private fun invalidateScan() {
        if (width == 0 || height == 0) return
        val frame = currentFrame()
        val left = frame.left + frame.width() * 0.1f
        val right = frame.right - frame.width() * 0.1f
        val top = frame.top + frame.height() * 0.08f
        val bottom = frame.bottom - frame.height() * 0.08f
        val y = top + (bottom - top) * scanProgress
        val trail = frame.height() * 0.14f
        val pad = (8f * density).toInt()
        val bandTop = (y - trail).toInt() - pad
        val bandBottom = y.toInt() + pad
        val bandLeft = left.toInt() - pad
        val bandRight = right.toInt() + pad
        if (scanDirtyTop == Int.MIN_VALUE) {
            scanDirty.set(bandLeft, bandTop, bandRight, bandBottom)
        } else {
            scanDirty.set(
                bandLeft,
                min(scanDirtyTop, bandTop),
                bandRight,
                max(scanDirtyBottom, bandBottom),
            )
        }
        scanDirtyTop = bandTop
        scanDirtyBottom = bandBottom
        invalidate(scanDirty)
    }

    private fun phaseColor(): Int {
        return when (phase) {
            RecognitionPhase.SCANNING, RecognitionPhase.FAILED -> colorScan
            RecognitionPhase.SUCCESS -> colorSuccess
            RecognitionPhase.OPENING, RecognitionPhase.ALIGN -> colorAlign
        }
    }

    private fun syncScan() {
        if (!isAttachedToWindow) return
        if (phase == RecognitionPhase.SCANNING) {
            if (!scanAnimator.isStarted) scanAnimator.start()
        } else if (scanAnimator.isStarted) {
            scanAnimator.cancel()
            scanDirtyTop = Int.MIN_VALUE
            scanDirtyBottom = Int.MIN_VALUE
        }
    }

    private fun syncPulse() {
        if (!isAttachedToWindow) return
        if (phase == RecognitionPhase.SUCCESS) {
            if (!pulseAnimator.isStarted && pulseProgress < 1f) {
                pulseAnimator.start()
            }
        } else {
            if (pulseAnimator.isStarted) pulseAnimator.cancel()
            pulseProgress = 0f
        }
    }

    private fun syncInset() {
        val target = if (
            phase == RecognitionPhase.SCANNING ||
            phase == RecognitionPhase.SUCCESS ||
            phase == RecognitionPhase.FAILED
        ) {
            1f
        } else {
            0f
        }
        if (!isAttachedToWindow) {
            frameInset = target
            return
        }
        if (insetAnimator.isStarted) insetAnimator.cancel()
        if (frameInset == target) return
        insetAnimator.setFloatValues(frameInset, target)
        insetAnimator.start()
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }
}
