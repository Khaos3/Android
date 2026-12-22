package com.example.detect_demo.data.source

import com.TimyDoorAccess.DoorAccess
import com.example.detect_demo.data.model.FingerprintMatch
import com.example.detect_demo.data.model.FingerprintProgress
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

class FingerprintDeviceDataSource(
    private val local: FingerprintLocalDataSource,
) {
    private val deviceDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val used = HashSet<Int>()
    private val enrolling = AtomicBoolean(false)
    private var opened = false

    fun enroll(): Flow<FingerprintProgress> = flow {
        enrolling.set(true)
        if (opened) DoorAccess.FP_StopSearch()
        try {
            emitAll(enrollOnce())
        } finally {
            enrolling.set(false)
        }
    }.flowOn(deviceDispatcher)

    fun identify(): Flow<FingerprintMatch> = flow {
        if (!open()) {
            emit(FingerprintMatch())
            awaitCancellation()
        }
        var searching = false
        try {
            while (currentCoroutineContext().isActive) {
                if (enrolling.get()) {
                    if (searching) {
                        DoorAccess.FP_StopSearch()
                        searching = false
                    }
                    delay(POLL_MS)
                    continue
                }
                if (!searching) {
                    if (DoorAccess.FP_StartSearch() != 0) {
                        delay(HOLD_MS)
                        continue
                    }
                    searching = true
                }
                val index = DoorAccess.FP_Read()
                if (index >= 0) {
                    emit(FingerprintMatch(index = index))
                    delay(HOLD_MS)
                    emit(FingerprintMatch())
                }
                delay(POLL_MS)
            }
        } finally {
            if (searching && !enrolling.get()) DoorAccess.FP_StopSearch()
        }
    }.flowOn(deviceDispatcher)

    suspend fun remove(index: Int) = withContext(deviceDispatcher) {
        removeLocked(index)
    }

    private fun enrollOnce(): Flow<FingerprintProgress> = flow {
        val ready = open()
        if (!ready) {
            emit(FingerprintProgress("指纹设备未就绪", finished = true))
            return@flow
        }
        val total = DoorAccess.nFingerPrintEnrollTimes.coerceAtLeast(1)
        val index = nextIndex()
        if (index == 0) {
            emit(FingerprintProgress("指纹数量已达上限", finished = true))
            return@flow
        }
        var step = 0
        var captured = 0
        emit(FingerprintProgress("请松开手指", total = total))
        while (currentCoroutineContext().isActive) {
            if (step == total * 2) {
                val stored = register(index)
                if (stored) {
                    used.add(index)
                    local.remember(index)
                    emit(
                        FingerprintProgress(
                            message = "指纹录入成功，请确认或取消",
                            step = total,
                            total = total,
                            index = index,
                            finished = true,
                            success = true,
                        ),
                    )
                } else {
                    emit(FingerprintProgress("指纹录入失败，请重试", step = captured, total = total, finished = true))
                }
                return@flow
            }
            if (step % 2 == 0) {
                if (!waitFinger(release = true)) {
                    emit(FingerprintProgress("未检测到松开手指", step = captured, total = total, finished = true))
                    return@flow
                }
                step++
                emit(
                    FingerprintProgress(
                        message = "${captured + 1}/$total：请按压指纹",
                        step = captured,
                        total = total,
                    ),
                )
            } else {
                if (!waitFinger(release = false, sample = captured + 1)) {
                    emit(FingerprintProgress("指纹采集失败，请重试", step = captured, total = total, finished = true))
                    return@flow
                }
                captured++
                step++
                if (captured < total) {
                    emit(
                        FingerprintProgress(
                            message = "$captured/$total：请松开手指",
                            step = captured,
                            total = total,
                        ),
                    )
                }
            }
        }
    }

    private fun removeLocked(index: Int) {
        if (!open() || index <= 0) return
        val slot = index - 1
        val param = byteArrayOf(
            (slot shr 8).toByte(),
            slot.toByte(),
            0,
            1,
        )
        DoorAccess.FP_SendCommand(CMD_DELETE, param, param.size)
        used.remove(index)
        local.forget(index)
    }

    private fun open(): Boolean {
        if (opened) return DoorAccess.nFingerPrintMaxUser > 0
        val code = runCatching { DoorAccess.Init(115200, 9600) }.getOrDefault(-1)
        opened = code == 0 && DoorAccess.nFingerPrintMaxUser > 0
        if (opened) used.addAll(local.indexes())
        return opened
    }

    private fun nextIndex(): Int {
        val max = DoorAccess.nFingerPrintMaxUser
        if (used.size >= max) return 0
        for (slot in 0 until max) {
            val index = slot + 1
            if (index !in used) return index
        }
        return 0
    }

    private suspend fun waitFinger(release: Boolean, sample: Int = 0): Boolean {
        repeat(WAIT_TIMES) {
            if (!currentCoroutineContext().isActive) return false
            val image = DoorAccess.FP_SendCommand(CMD_ENROLL_IMAGE)
            if (release) {
                if (image == ERR_NO_FINGER) return true
            } else if (image == ERR_OK) {
                val param = byteArrayOf(sample.toByte())
                var generated = DoorAccess.FP_SendCommand(CMD_GEN_CHAR, param, 1)
                if (generated == ERR_MATCH || generated == ERR_RELATED) generated = ERR_OK
                if (generated == ERR_OK) return true
            }
            delay(POLL_MS)
        }
        return false
    }

    private fun register(index: Int): Boolean {
        if (DoorAccess.FP_SendCommand(CMD_REG_MODEL) != ERR_OK) return false
        val slot = index - 1
        val param = byteArrayOf(1, (slot shr 8).toByte(), slot.toByte())
        return DoorAccess.FP_SendCommand(CMD_STORE, param, param.size) == ERR_OK
    }

    private companion object {
        const val CMD_GEN_CHAR = 0x02
        const val CMD_REG_MODEL = 0x05
        const val CMD_STORE = 0x06
        const val CMD_DELETE = 0x0C
        const val CMD_ENROLL_IMAGE = 0x29
        const val ERR_OK = 0x00
        const val ERR_NO_FINGER = 0x02
        const val ERR_MATCH = 0x08
        const val ERR_RELATED = 0x28
        const val WAIT_TIMES = 100
        const val POLL_MS = 100L
        const val HOLD_MS = 2_000L
    }
}
