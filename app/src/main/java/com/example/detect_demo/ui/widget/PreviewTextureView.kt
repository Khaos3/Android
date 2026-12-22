package com.example.detect_demo.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.Surface
import android.view.TextureView
import android.view.ViewTreeObserver
import com.example.detect_demo.ui.utils.PreviewTransform

class PreviewTextureView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : TextureView(context, attrs, defStyleAttr) {
    private var previewWidth = 0
    private var previewHeight = 0
    private var sensorOrientation = 0
    private var lensFacing = 0
    private var bufferNeedsRestore = false
    private var drawListener: ViewTreeObserver.OnDrawListener? = null
    private var drawObserver: ViewTreeObserver? = null

    fun setPreview(previewWidth: Int, previewHeight: Int, sensorOrientation: Int, lensFacing: Int) {
        if (previewWidth <= 0 || previewHeight <= 0) return
        val changed = this.previewWidth != previewWidth ||
            this.previewHeight != previewHeight ||
            this.sensorOrientation != sensorOrientation ||
            this.lensFacing != lensFacing
        this.previewWidth = previewWidth
        this.previewHeight = previewHeight
        this.sensorOrientation = sensorOrientation
        this.lensFacing = lensFacing
        if (!changed && !bufferNeedsRestore) return
        if (changed) applyTransform()
        restoreBufferSize()
        if (bufferNeedsRestore) scheduleRestoreAfterDraw()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyTransform()
        restoreBufferSize()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (!isVisible) return
        markBufferForRestore()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) markBufferForRestore()
    }

    override fun onDetachedFromWindow() {
        clearDrawListener()
        super.onDetachedFromWindow()
    }

    private fun markBufferForRestore() {
        bufferNeedsRestore = true
        restoreBufferSize()
        scheduleRestoreAfterDraw()
    }

    private fun scheduleRestoreAfterDraw() {
        if (!bufferNeedsRestore || drawListener != null || !isAttachedToWindow) return
        val observer = viewTreeObserver
        if (!observer.isAlive) return
        val listener = ViewTreeObserver.OnDrawListener { post { completeRestore() } }
        drawListener = listener
        drawObserver = observer
        observer.addOnDrawListener(listener)
    }

    private fun completeRestore() {
        clearDrawListener()
        if (previewWidth <= 0 || previewHeight <= 0) return
        bufferNeedsRestore = false
        restoreBufferSize()
        applyTransform()
    }

    private fun clearDrawListener() {
        val listener = drawListener ?: return
        val observer = drawObserver
        if (observer != null && observer.isAlive) observer.removeOnDrawListener(listener)
        drawListener = null
        drawObserver = null
    }

    private fun restoreBufferSize() {
        if (previewWidth <= 0 || previewHeight <= 0) return
        surfaceTexture?.setDefaultBufferSize(previewWidth, previewHeight)
    }

    private fun applyTransform() {
        val viewWidth = width
        val viewHeight = height
        if (viewWidth <= 0 || viewHeight <= 0 || previewWidth <= 0 || previewHeight <= 0) return
        setTransform(
            PreviewTransform.matrix(
                viewWidth = viewWidth,
                viewHeight = viewHeight,
                previewWidth = previewWidth,
                previewHeight = previewHeight,
                displayRotation = display?.rotation ?: Surface.ROTATION_0,
                sensorOrientation = sensorOrientation,
                lensFacing = lensFacing,
            ),
        )
    }
}
