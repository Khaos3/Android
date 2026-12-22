package com.example.detect_demo.ui.widget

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
import android.view.animation.LinearInterpolator
import android.view.View
import com.example.detect_demo.R
import com.example.detect_demo.ui.state.RecognitionPhase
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
    private var scanDirtyTop = Int.MIN_VALUE
    private var scanDirtyBottom = Int.MIN_VALUE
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
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncScan()
    }

    override fun onDetachedFromWindow() {
        scanAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        val frame = viewfinder()
        val color = phaseColor()
        cornerPaint.color = color
        when (phase) {
            RecognitionPhase.SCANNING -> {
                drawCorners(canvas, frame)
                drawScan(canvas, frame, color)
            }
            RecognitionPhase.SUCCESS, RecognitionPhase.FAILED -> drawCorners(canvas, frame)
            RecognitionPhase.OPENING, RecognitionPhase.ALIGN -> {
                drawGuide(canvas, frame, color)
                drawCorners(canvas, frame)
            }
        }
    }

    private fun viewfinder(): RectF {
        val margin = width * 0.13f
        val top = height * 0.07f
        val preferredBottom = height * 0.57f
        val aboveHud = height - 196f * density
        val bottom = min(preferredBottom, aboveHud)
        return RectF(margin, top, width - margin, max(top + 160f * density, bottom))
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

    private fun drawCorners(canvas: Canvas, rect: RectF) {
        val arm = min(min(rect.width(), rect.height()) * 0.16f, 46f * density)
        val cut = min(12f * density, arm / 2f)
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
        val frame = viewfinder()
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

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }
}
