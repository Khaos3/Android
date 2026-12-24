package com.FaceVerifyAP1.data.source

import android.content.Context
import com.FaceVerifyAP1.data.model.DetectedFace
import com.FaceVerifyAP1.data.model.FaceMatch
import com.FaceVerifyAP1.data.model.LiveResult
import com.FaceVerifyAP1.data.model.Person
import com.FaceVerifyAP1.data.model.PersonRoster
import com.FaceVerifyAP1.data.model.LiveVerdict
import com.FaceVerifyAP1.data.model.PhotoFeature
import com.FaceVerifyAP1.data.model.PhotoQualityIssue
import com.FaceVerifyAP1.data.model.YuvFrame
import com.rk3568.idfacesdk.FACE_DETECT_RESULT
import com.rk3568.idfacesdk.FACE_QUALITY_LEVEL
import com.rk3568.idfacesdk.IdFaceSdk

class FaceSdkDataSource(
    context: Context,
) {
    private val cacheDir = context.applicationContext.cacheDir.absolutePath
    private val gate = Any()
    private var openCount = 0
    private val colorScratch = FrameScratch()
    private val irScratch = FrameScratch()
    private var featureSize = 0
    private var featureBuffer = ByteArray(0)
    private var listHandle = 0
    private val enrolled = mutableListOf<Person>()
    private val listed = mutableListOf<Person>()
    private var enrolledGeneration = -1L
    private var warmed = false
    private var liveWarmed = false
    private val compareScores = ByteArray(MAX_ENROLLED)

    fun open(): Int = synchronized(gate) {
        if (openCount > 0) {
            openCount += 1
            return 0
        }
        val code = IdFaceSdk.Init(cacheDir)
        if (code == 0) {
            openCount = 1
            rebuildListLocked()
        }
        code
    }

    fun close() = synchronized(gate) {
        if (openCount == 0) return
        openCount -= 1
        if (openCount == 0) {
            if (listHandle != 0) {
                IdFaceSdk.ListClearAll(listHandle)
                IdFaceSdk.ListDestroy(listHandle)
                listHandle = 0
            }
            IdFaceSdk.Uninit()
            featureSize = 0
            featureBuffer = ByteArray(0)
            warmed = false
            liveWarmed = false
        }
    }

    fun warmup() = synchronized(gate) {
        if (openCount == 0 || warmed) return
        warmed = true
        cachedFeatureSize()
        warmupFeatureLocked()
        warmupCompareLocked()
    }

    fun warmupLiveDetect(): Boolean = synchronized(gate) {
        if (openCount == 0 || liveWarmed) return liveWarmed
        if (colorScratch.rgb.isEmpty() || irScratch.rgb.isEmpty()) return false
        if (colorScratch.width <= 0 || colorScratch.height <= 0) return false
        if (colorScratch.width != irScratch.width || colorScratch.height != irScratch.height) return false
        liveWarmed = true
        val scores = intArrayOf(0, 0)
        if (colorScratch.detected && irScratch.detected) {
            IdFaceSdk.LiveDetect(
                colorScratch.width,
                colorScratch.height,
                colorScratch.rgb,
                colorScratch.result,
                irScratch.rgb,
                irScratch.result,
                scores,
            )
        } else {
            IdFaceSdk.LiveDetectImg(
                colorScratch.width,
                colorScratch.height,
                colorScratch.rgb,
                irScratch.rgb,
                scores,
            )
        }
        true
    }

    fun detect(frame: YuvFrame, rotate: Int, mirror: Boolean, color: Boolean): DetectedFace? = synchronized(gate) {
        val scratch = if (color) colorScratch else irScratch
        scratch.detected = false
        if (openCount == 0) return null
        val pixelCount = frame.width * frame.height
        if (pixelCount <= 0) return null
        if (scratch.rgb.size < pixelCount * 3) scratch.rgb = ByteArray(pixelCount * 3)
        val converted = IdFaceSdk.YUV420P_TO_RGB24_RGB32(
            frame.data,
            frame.width,
            frame.height,
            frame.format,
            0,
            rotate,
            if (mirror) 1 else 0,
            scratch.rgb,
            null,
        )
        if (converted != 0) return null
        val uprightWidth = if (rotate == 90 || rotate == 270) frame.height else frame.width
        val uprightHeight = if (rotate == 90 || rotate == 270) frame.width else frame.height
        val found = IdFaceSdk.DetectFace(scratch.rgb, uprightWidth, uprightHeight, scratch.result)
        scratch.width = uprightWidth
        scratch.height = uprightHeight
        scratch.detected = found == 1
        if (!scratch.detected) return null
        return DetectedFace(
            left = scratch.result.nFaceLeft,
            top = scratch.result.nFaceTop,
            right = scratch.result.nFaceRight,
            bottom = scratch.result.nFaceBottom,
            frameWidth = uprightWidth,
            frameHeight = uprightHeight,
        )
    }

    fun clearIr() = synchronized(gate) {
        irScratch.detected = false
    }

    fun live(): LiveResult = synchronized(gate) {
        val colorReady = colorScratch.detected
        val irReady = irScratch.detected
        if (!colorReady && !irReady) return LiveResult(LiveVerdict.LOOK_AT_CAMERA)
        if (!colorReady || !irReady) return LiveResult(LiveVerdict.NOT_LIVE)
        if (colorScratch.width != irScratch.width || colorScratch.height != irScratch.height) {
            return LiveResult(LiveVerdict.FAILED)
        }
        val scores = intArrayOf(0, 0)
        val code = IdFaceSdk.LiveDetect(
            colorScratch.width,
            colorScratch.height,
            colorScratch.rgb,
            colorScratch.result,
            irScratch.rgb,
            irScratch.result,
            scores,
        )
        val passed = code >= 0 && scores[0] > LIVE_THRESHOLD && scores[1] > LIVE_THRESHOLD
        val verdict = when {
            code < 0 -> LiveVerdict.FAILED
            passed -> LiveVerdict.LIVE
            else -> LiveVerdict.UNSURE
        }
        LiveResult(verdict, scores[0], scores[1])
    }

    fun feature(): ByteArray? = synchronized(gate) {
        if (openCount == 0 || !colorScratch.detected) return null
        val size = cachedFeatureSize()
        if (size <= 0) return null
        if (featureBuffer.size != size) featureBuffer = ByteArray(size)
        val code = IdFaceSdk.FeatureGet(
            colorScratch.rgb,
            colorScratch.width,
            colorScratch.height,
            colorScratch.result,
            featureBuffer,
        )
        if (code != 0) return null
        featureBuffer.copyOf()
    }

    fun assessPhoto(path: String): PhotoFeature = synchronized(gate) {
        if (openCount == 0) return PhotoFeature.Invalid
        when (val prepared = preparePhoto(path)) {
            is PreparedPhoto.Rejected -> prepared.feature
            is PreparedPhoto.Face -> PhotoFeature.Accepted
        }
    }

    fun featureFromPhoto(path: String): PhotoFeature = synchronized(gate) {
        if (openCount == 0) return PhotoFeature.Invalid
        val prepared = preparePhoto(path)
        if (prepared is PreparedPhoto.Rejected) return prepared.feature
        val photo = prepared as PreparedPhoto.Face
        val size = cachedFeatureSize()
        if (size <= 0) return PhotoFeature.Invalid
        val buffer = ByteArray(size)
        if (IdFaceSdk.FeatureGet(photo.rgb, photo.width, photo.height, photo.face, buffer) != 0) {
            return PhotoFeature.Invalid
        }
        PhotoFeature.Ready(buffer)
    }

    private fun preparePhoto(path: String): PreparedPhoto {
        val width = IntArray(1)
        val height = IntArray(1)
        if (IdFaceSdk.ReadImageFile(path, null, 0, width, height, 24) != 0) {
            return PreparedPhoto.Rejected(PhotoFeature.Invalid)
        }
        if (width[0] <= 0 || height[0] <= 0) return PreparedPhoto.Rejected(PhotoFeature.Invalid)
        val rgb = ByteArray(width[0] * height[0] * 3)
        if (IdFaceSdk.ReadImageFile(path, rgb, rgb.size, width, height, 24) != 0) {
            return PreparedPhoto.Rejected(PhotoFeature.Invalid)
        }
        val face = FACE_DETECT_RESULT()
        val found = IdFaceSdk.DetectFace(rgb, width[0], height[0], face)
        if (found < 0) return PreparedPhoto.Rejected(PhotoFeature.Invalid)
        if (found != 1) return PreparedPhoto.Rejected(PhotoFeature.NoFace)
        val issue = photoQuality(rgb, width[0], height[0], face)
        if (issue != null) return PreparedPhoto.Rejected(PhotoFeature.PoorQuality(issue))
        if (IdFaceSdk.FaceMask(rgb, width[0], height[0], face) > 0) {
            return PreparedPhoto.Rejected(PhotoFeature.Masked)
        }
        return PreparedPhoto.Face(rgb, width[0], height[0], face)
    }

    private fun photoQuality(
        rgb: ByteArray,
        width: Int,
        height: Int,
        face: FACE_DETECT_RESULT,
    ): PhotoQualityIssue? {
        val quality = FACE_QUALITY_LEVEL()
        val code = IdFaceSdk.FaceQualityLevel(rgb, width, height, face, quality)
        if (code != 0) return PhotoQualityIssue.CHECK_FAILED
        return when {
            quality.facesize != 0 -> PhotoQualityIssue.SMALL_FACE
            quality.posture -> PhotoQualityIssue.POSTURE
            quality.half -> PhotoQualityIssue.HALF_FACE
            quality.blur -> PhotoQualityIssue.BLUR
            quality.bright != 0 -> PhotoQualityIssue.BRIGHT
            quality.light != 0 -> PhotoQualityIssue.LIGHT
            quality.lefteye < EYE_OPEN_MIN || quality.righteye < EYE_OPEN_MIN -> PhotoQualityIssue.EYES_CLOSED
            else -> null
        }
    }

    fun setEnrolled(roster: PersonRoster) = synchronized(gate) {
        if (roster.generation < enrolledGeneration) return
        enrolledGeneration = roster.generation
        enrolled.clear()
        enrolled.addAll(roster.people)
        if (openCount > 0) rebuildListLocked()
    }

    fun match(feature: ByteArray): FaceMatch? = synchronized(gate) {
        if (listHandle == 0 || listed.isEmpty()) return null
        val count = IdFaceSdk.ListCompare(listHandle, feature, 0, listed.size, compareScores)
        if (count <= 0) return null
        var best = -1
        var bestScore = 0
        val limit = minOf(count, listed.size)
        for (index in 0 until limit) {
            val score = compareScores[index].toInt() and 0xFF
            if (score > bestScore) {
                bestScore = score
                best = index
            }
        }
        if (best < 0 || bestScore < MATCH_THRESHOLD) return null
        val person = listed[best]
        FaceMatch(name = person.name, number = person.number, score = bestScore)
    }

    private fun rebuildListLocked() {
        if (openCount == 0) return
        if (listHandle == 0) listHandle = IdFaceSdk.ListCreate(MAX_ENROLLED)
        if (listHandle == 0) return
        IdFaceSdk.ListClearAll(listHandle)
        listed.clear()
        val size = cachedFeatureSize()
        val position = intArrayOf(-1)
        for (person in enrolled) {
            if (size > 0 && person.feature.size != size) continue
            position[0] = -1
            val total = IdFaceSdk.ListInsert(listHandle, position, person.feature, 1)
            if (total == listed.size + 1) listed.add(person)
        }
    }

    private fun cachedFeatureSize(): Int {
        if (featureSize > 0) return featureSize
        featureSize = IdFaceSdk.FeatureSize()
        return featureSize
    }

    private fun warmupFeatureLocked() {
        val path = enrolled.firstOrNull()?.photoPath.orEmpty()
        if (path.isBlank()) return
        val width = IntArray(1)
        val height = IntArray(1)
        if (IdFaceSdk.ReadImageFile(path, null, 0, width, height, 24) != 0) return
        if (width[0] <= 0 || height[0] <= 0) return
        val rgb = ByteArray(width[0] * height[0] * 3)
        if (IdFaceSdk.ReadImageFile(path, rgb, rgb.size, width, height, 24) != 0) return
        val face = FACE_DETECT_RESULT()
        if (IdFaceSdk.DetectFace(rgb, width[0], height[0], face) != 1) return
        val size = cachedFeatureSize()
        if (size <= 0) return
        if (featureBuffer.size != size) featureBuffer = ByteArray(size)
        IdFaceSdk.FeatureGet(rgb, width[0], height[0], face, featureBuffer)
    }

    private fun warmupCompareLocked() {
        if (listHandle == 0 || listed.isEmpty()) return
        IdFaceSdk.ListCompare(listHandle, listed[0].feature, 0, listed.size, compareScores)
    }

    private sealed class PreparedPhoto {
        class Face(
            val rgb: ByteArray,
            val width: Int,
            val height: Int,
            val face: FACE_DETECT_RESULT,
        ) : PreparedPhoto()

        class Rejected(val feature: PhotoFeature) : PreparedPhoto()
    }

    private class FrameScratch {
        var rgb = ByteArray(0)
        val result = FACE_DETECT_RESULT()
        var width = 0
        var height = 0
        var detected = false
    }

    private companion object {
        const val LIVE_THRESHOLD = 50
        const val MATCH_THRESHOLD = 60
        const val EYE_OPEN_MIN = 20
        const val MAX_ENROLLED = 1000
    }
}
