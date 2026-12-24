package com.FaceVerifyAP1.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import kotlin.math.min

class IdPhotoFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxWidth = MeasureSpec.getSize(widthMeasureSpec)
        val maxHeight = MeasureSpec.getSize(heightMeasureSpec)
        val widthFromHeight = (maxHeight * RATIO_WIDTH / RATIO_HEIGHT).toInt()
        val heightFromWidth = (maxWidth * RATIO_HEIGHT / RATIO_WIDTH).toInt()
        val width: Int
        val height: Int
        if (widthFromHeight <= maxWidth) {
            width = widthFromHeight
            height = maxHeight
        } else {
            width = maxWidth
            height = min(maxHeight, heightFromWidth)
        }
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        setMeasuredDimension(width, height)
    }

    private companion object {
        const val RATIO_WIDTH = 5f
        const val RATIO_HEIGHT = 7f
    }
}
