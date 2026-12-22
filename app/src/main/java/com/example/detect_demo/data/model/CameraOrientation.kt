package com.example.detect_demo.data.model

import android.hardware.camera2.CameraCharacteristics
import android.view.Surface

object CameraOrientation {
    fun degrees(displayRotation: Int, sensorOrientation: Int, lensFacing: Int): Int {
        return when (displayRotation) {
            Surface.ROTATION_0 -> sensorOrientation
            Surface.ROTATION_90 -> when {
                (lensFacing == CameraCharacteristics.LENS_FACING_FRONT && sensorOrientation == 270) ||
                    (lensFacing == CameraCharacteristics.LENS_FACING_BACK && sensorOrientation == 90) -> 0
                (lensFacing == CameraCharacteristics.LENS_FACING_FRONT && sensorOrientation == 90) ||
                    (lensFacing == CameraCharacteristics.LENS_FACING_BACK && sensorOrientation == 270) -> 180
                sensorOrientation == 0 -> 90
                else -> 270
            }
            Surface.ROTATION_180 -> when (sensorOrientation) {
                180 -> 0
                0 -> 180
                90 -> 270
                else -> 90
            }
            else -> when {
                (lensFacing == CameraCharacteristics.LENS_FACING_FRONT && sensorOrientation == 90) ||
                    (lensFacing == CameraCharacteristics.LENS_FACING_BACK && sensorOrientation == 270) -> 0
                (lensFacing == CameraCharacteristics.LENS_FACING_FRONT && sensorOrientation == 270) ||
                    (lensFacing == CameraCharacteristics.LENS_FACING_BACK && sensorOrientation == 90) -> 180
                sensorOrientation == 0 -> 270
                else -> 90
            }
        }
    }

    fun mirror(lensFacing: Int): Boolean {
        return lensFacing == CameraCharacteristics.LENS_FACING_FRONT
    }
}
