package com.example.detect_demo.ui.viewmodel

import com.example.detect_demo.data.model.LiveVerdict
import com.example.detect_demo.ui.state.RecognitionPhase

class RecognitionFlow {
    private var phase = RecognitionPhase.ALIGN
    private var changedAt = 0L
    private var pendingName: String? = null
    private var acceptedName: String? = null

    fun acceptedName(): String? = if (phase == RecognitionPhase.SUCCESS) acceptedName else null

    fun onFrame(
        hasFace: Boolean,
        verdict: LiveVerdict?,
        featureReady: Boolean,
        matchName: String?,
        now: Long = System.currentTimeMillis(),
    ): RecognitionPhase {
        val elapsed = now - changedAt
        when (phase) {
            RecognitionPhase.ALIGN -> {
                if (hasFace && verdict != null && verdict != LiveVerdict.LOOK_AT_CAMERA) {
                    enter(RecognitionPhase.SCANNING, now)
                }
            }
            RecognitionPhase.SCANNING -> {
                if (matchName != null) pendingName = matchName
                when {
                    !hasFace && elapsed >= LOST_FACE_MS -> enter(RecognitionPhase.ALIGN, now)
                    hasFace && elapsed >= MIN_SCAN_MS && verdict == LiveVerdict.LIVE &&
                        featureReady && pendingName != null ->
                        enter(RecognitionPhase.SUCCESS, now)
                    hasFace && elapsed >= MIN_SCAN_MS && verdict == LiveVerdict.LIVE &&
                        featureReady && pendingName == null ->
                        enter(RecognitionPhase.FAILED, now)
                    hasFace && elapsed >= MIN_SCAN_MS &&
                        (verdict == LiveVerdict.NOT_LIVE || verdict == LiveVerdict.FAILED) ->
                        enter(RecognitionPhase.FAILED, now)
                }
            }
            RecognitionPhase.SUCCESS, RecognitionPhase.FAILED -> {
                if (elapsed >= HOLD_MS) {
                    val next = if (hasFace && verdict != null && verdict != LiveVerdict.LOOK_AT_CAMERA) {
                        RecognitionPhase.SCANNING
                    } else {
                        RecognitionPhase.ALIGN
                    }
                    enter(next, now)
                }
            }
            RecognitionPhase.OPENING -> Unit
        }
        return phase
    }

    private fun enter(next: RecognitionPhase, now: Long) {
        if (next == RecognitionPhase.SUCCESS) acceptedName = pendingName
        if (next == RecognitionPhase.SCANNING || next == RecognitionPhase.ALIGN) pendingName = null
        phase = next
        changedAt = now
    }

    private companion object {
        const val MIN_SCAN_MS = 1_800L
        const val HOLD_MS = 2_000L
        const val LOST_FACE_MS = 400L
    }
}
