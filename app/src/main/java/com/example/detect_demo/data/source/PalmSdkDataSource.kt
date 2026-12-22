package com.example.detect_demo.data.source

import android.content.Context
import com.cyanovai.libpva.PvaSdk
import com.cyanovai.libpva.model.HandPoseRes
import com.cyanovai.libpva.model.PvaStatus
import com.cyanovai.libpva.model.ResgisRes
import com.cyanovai.libpva.model.UserForC
import com.example.detect_demo.data.model.PalmEnrollUpdate
import com.example.detect_demo.data.model.PalmGrayImage
import com.example.detect_demo.data.model.PalmIdentifyUpdate
import com.example.detect_demo.data.model.PalmSdkStatus
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PalmSdkDataSource(
    context: Context,
) {
    private val app = context.applicationContext
    private val root = app.filesDir.absolutePath
    private val gate = Mutex()
    private val sdkDispatcher = Dispatchers.IO.limitedParallelism(1)
    private var sdk: PvaSdk? = null
    private var ready = false
    private var collecting = false
    private var capturedDone = false
    private val captured = mutableListOf<ByteArray>()
    private val feature = ByteArray(FEATURE_SIZE)

    suspend fun ensureReady(): PalmSdkStatus = initialize("")

    suspend fun initialize(code: String): PalmSdkStatus = withContext(sdkDispatcher) {
        gate.withLock { initializeLocked(code.trim()) }
    }

    suspend fun startEnrollment(): PalmEnrollUpdate = withContext(sdkDispatcher) {
        gate.withLock {
            val status = initializeLocked("")
            if (!status.ready) {
                return@withLock PalmEnrollUpdate(status.message, finished = true)
            }
            stopLocked()
            val pva = sdk ?: return@withLock PalmEnrollUpdate("掌静脉算法未初始化", finished = true)
            if (!pva.pvaClearRegisterBuffer()) {
                return@withLock PalmEnrollUpdate("清理注册缓存失败", finished = true)
            }
            collecting = true
            PalmEnrollUpdate("请将手掌放入画面，并小幅移动")
        }
    }

    suspend fun enroll(image: PalmGrayImage): PalmEnrollUpdate? = withContext(sdkDispatcher) {
        gate.withLock {
            if (!collecting) return@withLock null
            val pva = sdk ?: return@withLock null
            if (!ready) return@withLock null
            if (image.width < 1 || image.height < 1 || image.y.size != image.width * image.height) {
                return@withLock PalmEnrollUpdate("请检查红外图像尺寸")
            }
            val pose = HandPoseRes()
            if (!pva.pvaGetHandPose(image.y, image.width, image.height, pose) ||
                pose.status != PvaStatus.STATUS_OK
            ) {
                return@withLock PalmEnrollUpdate(hint(pose.status), status = pose.status)
            }
            val extracted = pva.pvaGetFeat(image.y, image.width, image.height, pose, feature)
            if (extracted != PvaStatus.STATUS_OK) {
                feature.fill(0)
                return@withLock PalmEnrollUpdate(hint(extracted), status = extracted)
            }
            captured.add(feature.copyOf())
            feature.fill(0)
            val count = captured.size
            val shown = count.coerceAtMost(REGIS_MAX)
            if (count >= CAPTURE_COUNT) {
                collecting = false
                val matched = findRegisteredLocked(pva)
                if (matched != null) {
                    clearCapturedLocked()
                    PalmEnrollUpdate(
                        message = "此手掌已注册，编号 ${matched.userid}",
                        progress = REGIS_MAX,
                        total = REGIS_MAX,
                        finished = true,
                    )
                } else {
                    capturedDone = true
                    PalmEnrollUpdate(
                        message = "掌静脉提取成功，请填写名字和编号后点击确认",
                        progress = REGIS_MAX,
                        total = REGIS_MAX,
                        finished = true,
                        success = true,
                    )
                }
            } else {
                PalmEnrollUpdate(
                    message = "注册进度 $shown / $REGIS_MAX，请小幅移动手掌",
                    progress = shown,
                    total = REGIS_MAX,
                )
            }
        }
    }

    suspend fun commitEnrollment(userId: Long): PalmEnrollUpdate = withContext(sdkDispatcher) {
        gate.withLock {
            val status = initializeLocked("")
            if (!status.ready) {
                return@withLock PalmEnrollUpdate(status.message, finished = true)
            }
            if (!capturedDone || captured.size < REGIS_MAX) {
                return@withLock PalmEnrollUpdate("请先点击录入完成掌静脉采集", finished = true)
            }
            val pva = sdk ?: return@withLock PalmEnrollUpdate("掌静脉算法未初始化", finished = true)
            val user = user(userId)
            if (pva.pvaDataBaseExistUser(user)) {
                return@withLock PalmEnrollUpdate("此编号的掌静脉已注册", finished = true)
            }
            if (!pva.pvaClearRegisterBuffer()) {
                return@withLock PalmEnrollUpdate("清理注册缓存失败", finished = true)
            }
            val progress = ResgisRes()
            try {
                for (sample in captured) {
                    if (!pva.pvaRegister(user, sample, true, progress)) {
                        clearCapturedLocked()
                        pva.pvaClearRegisterBuffer()
                        return@withLock PalmEnrollUpdate("注册调用失败，请重新录入", finished = true)
                    }
                    when (progress.status) {
                        PvaStatus.STATUS_IN_REGISING, PvaStatus.STATUS_IN_REGIS -> Unit
                        PvaStatus.STATUS_REGIS_SUCCESS -> {
                            clearCapturedLocked()
                            pva.pvaClearRegisterBuffer()
                            return@withLock PalmEnrollUpdate("注册成功", finished = true, success = true)
                        }
                        PvaStatus.STATUS_REGIS_FAILED_ALREADY_REGIS -> {
                            clearCapturedLocked()
                            pva.pvaClearRegisterBuffer()
                            return@withLock PalmEnrollUpdate("此手掌已注册", finished = true)
                        }
                        PvaStatus.STATUS_REGIS_FAILED_MULTIY_REGIS -> {
                            clearCapturedLocked()
                            pva.pvaClearRegisterBuffer()
                            return@withLock PalmEnrollUpdate("多帧不一致，请只用同一只手重新录入", finished = true)
                        }
                        else -> {
                            val message = "注册失败 · ${PvaStatus.toString(progress.status)}"
                            clearCapturedLocked()
                            pva.pvaClearRegisterBuffer()
                            return@withLock PalmEnrollUpdate(message, finished = true)
                        }
                    }
                }
                clearCapturedLocked()
                pva.pvaClearRegisterBuffer()
                PalmEnrollUpdate("采集样本不足，请重新录入", finished = true)
            } finally {
                feature.fill(0)
            }
        }
    }

    suspend fun stopEnrollment() = withContext(sdkDispatcher) {
        gate.withLock { stopLocked() }
    }

    suspend fun palmCount(): Int = withContext(sdkDispatcher) {
        gate.withLock {
            if (!ready) return@withLock 0
            sdk?.pvaDataBaseGetAllPalmCount() ?: 0
        }
    }

    suspend fun identify(image: PalmGrayImage): PalmIdentifyUpdate? = withContext(sdkDispatcher) {
        gate.withLock {
            if (!ready || collecting) return@withLock null
            val pva = sdk ?: return@withLock null
            if (image.width < 1 || image.height < 1 || image.y.size != image.width * image.height) {
                return@withLock PalmIdentifyUpdate("请检查红外图像尺寸")
            }
            val pose = HandPoseRes()
            if (!pva.pvaGetHandPose(image.y, image.width, image.height, pose) ||
                pose.status != PvaStatus.STATUS_OK
            ) {
                return@withLock PalmIdentifyUpdate(hint(pose.status), status = pose.status)
            }
            val extracted = pva.pvaGetFeat(image.y, image.width, image.height, pose, feature)
            if (extracted != PvaStatus.STATUS_OK) {
                feature.fill(0)
                return@withLock PalmIdentifyUpdate(hint(extracted), status = extracted)
            }
            try {
                val match = UserForC()
                if (!pva.pvaGetAuthRes(feature, match)) {
                    return@withLock PalmIdentifyUpdate("暂未匹配 · 请调整手掌位置")
                }
                PalmIdentifyUpdate(
                    message = "识别成功",
                    matched = true,
                    userId = match.userid,
                    palmIndex = match.palmindex,
                )
            } finally {
                feature.fill(0)
            }
        }
    }

    suspend fun deleteUser(userId: Long): Boolean = withContext(sdkDispatcher) {
        gate.withLock {
            val status = initializeLocked("")
            if (!status.ready) return@withLock false
            val pva = sdk ?: return@withLock false
            val user = user(userId)
            if (!pva.pvaDataBaseExistUser(user)) return@withLock true
            pva.pvaDataBaseDeleteUser(user) && !pva.pvaDataBaseExistUser(user)
        }
    }

    private fun initializeLocked(code: String): PalmSdkStatus {
        if (ready) return PalmSdkStatus(ready = true, message = "掌静脉算法已就绪")
        return try {
            val pva = sdk ?: PvaSdk().also { sdk = it }
            ready = pva.nativeInit(app, root)
            if (!ready) {
                val keyFile = File(root, "PVIS/deviceID.key").path
                if (pva.pvacheckAuthJni(keyFile)) {
                    return PalmSdkStatus(message = "授权有效，初始化失败。请检查模型、配置和 NPU 驱动")
                }
                if (code.isEmpty()) {
                    return PalmSdkStatus(
                        needsAuth = true,
                        message = "未通过授权。请检查网络和设备，或输入授权码后重试",
                    )
                }
                val rc = pva.deviceAuth(code, root)
                if (rc < 0) {
                    return PalmSdkStatus(
                        needsAuth = true,
                        message = "授权请求失败（$rc），请核对设备、网络和授权码",
                    )
                }
                ready = pva.nativeInit(app, root)
            }
            if (!ready) {
                PalmSdkStatus(message = "初始化失败，请检查授权、文件写入和 NPU 驱动")
            } else {
                PalmSdkStatus(ready = true, message = "掌静脉算法已就绪")
            }
        } catch (error: LinkageError) {
            PalmSdkStatus(message = "加载失败 · ${error.javaClass.simpleName} · 检查 arm64 和运行环境")
        } catch (error: RuntimeException) {
            PalmSdkStatus(message = "加载失败 · ${error.javaClass.simpleName} · 检查 arm64 和运行环境")
        }
    }

    private fun stopLocked() {
        if (ready) sdk?.pvaClearRegisterBuffer()
        collecting = false
        clearCapturedLocked()
        feature.fill(0)
    }

    private fun clearCapturedLocked() {
        capturedDone = false
        captured.forEach { it.fill(0) }
        captured.clear()
    }

    private fun findRegisteredLocked(pva: PvaSdk): UserForC? {
        if (pva.pvaDataBaseGetAllPalmCount() <= 0) return null
        for (sample in captured) {
            val match = UserForC()
            if (pva.pvaGetAuthRes(sample, match)) return match
        }
        return null
    }

    private fun user(id: Long): UserForC {
        return UserForC().apply {
            userid = id
            palmindex = 0
        }
    }

    private fun hint(status: Int): String {
        return when (status) {
            1 -> "手掌偏左，请向右移"
            2 -> "手掌偏右，请向左移"
            3 -> "手掌偏上，请向下移"
            4 -> "手掌偏下，请向上移"
            5 -> "请远离镜头"
            6 -> "请靠近镜头"
            7 -> "画面过亮"
            8 -> "画面过暗"
            9, 0 -> "请将一只手掌放在画面中央"
            17 -> "请均匀补光，避免手掌局部反光"
            18 -> "画面模糊，请稳住手掌"
            19 -> "请调整手掌角度"
            20 -> "请摘掉手套"
            21 -> "帧不一致，请检查图像缓存"
            else -> "等待有效帧 · ${PvaStatus.toString(status)}"
        }
    }

    private companion object {
        const val FEATURE_SIZE = 1546
        const val REGIS_MAX = 10
        const val CAPTURE_COUNT = 12
    }
}
