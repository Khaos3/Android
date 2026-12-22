package com.example.detect_demo.domain

import com.example.detect_demo.data.model.Person
import com.example.detect_demo.data.model.PhotoFeature
import com.example.detect_demo.data.model.PhotoQualityIssue
import com.example.detect_demo.data.repository.PalmRegisterRepository
import com.example.detect_demo.data.repository.PersonRepository
import com.example.detect_demo.data.source.FaceSdkDataSource
import com.example.detect_demo.data.source.PalmSdkDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class RegisterFailure(
    val message: String,
    val palm: Boolean = false,
    val recapturePalm: Boolean = false,
)

class RegisterPersonUseCase(
    private val sdk: FaceSdkDataSource,
    private val people: PersonRepository,
    private val palm: PalmRegisterRepository,
    private val palmSdk: PalmSdkDataSource,
) {
    suspend operator fun invoke(
        name: String,
        number: String,
        photoPath: String,
        savePalm: Boolean,
        fingerprintIndex: Int,
        cardNumber: String,
    ): RegisterFailure? {
        val personName = name.trim()
        val personNumber = number.trim()
        val personCard = cardNumber.trim()
        if (personName.isEmpty()) return RegisterFailure("请输入名字")
        if (personNumber.isEmpty()) return RegisterFailure("请输入编号")
        if (photoPath.isEmpty()) return RegisterFailure("请先拍摄照片")
        val palmUserId = personNumber.toLongOrNull()
        if (savePalm && (palmUserId == null || palmUserId <= 0L)) {
            return RegisterFailure("编号须为正整数", palm = true)
        }
        if (people.exists(personNumber)) return RegisterFailure("编号已存在")
        if (personCard.isNotEmpty() && people.findByCard(personCard) != null) {
            return RegisterFailure("此卡已登记")
        }
        return withContext(Dispatchers.Default) {
            save(personName, personNumber, photoPath, savePalm, palmUserId, fingerprintIndex, personCard)
        }
    }

    private suspend fun save(
        name: String,
        number: String,
        photoPath: String,
        savePalm: Boolean,
        palmUserId: Long?,
        fingerprintIndex: Int,
        cardNumber: String,
    ): RegisterFailure? {
        val code = sdk.open()
        if (code != 0) {
            return RegisterFailure(if (code == -1) "算法许可无效" else "算法初始化失败")
        }
        try {
            val feature = when (val photo = sdk.featureFromPhoto(photoPath)) {
                is PhotoFeature.Ready -> photo.bytes
                else -> return RegisterFailure(photo.registrationMessage() ?: "照片无效")
            }
            if (savePalm) {
                val committed = palm.commitEnrollment(palmUserId!!)
                if (!committed.success) {
                    return RegisterFailure(
                        message = committed.message,
                        palm = true,
                        recapturePalm = needsRecapture(committed.message),
                    )
                }
            }
            return try {
                people.insert(
                    Person(
                        name = name,
                        number = number,
                        photoPath = photoPath,
                        feature = feature,
                        palmEnrolled = savePalm,
                        fingerprintIndex = fingerprintIndex.coerceAtLeast(0),
                        cardNumber = cardNumber,
                    ),
                )
                sdk.setEnrolled(people.roster())
                null
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) {
                    if (savePalm) palmSdk.deleteUser(palmUserId!!)
                    throw error
                }
                if (savePalm) palmSdk.deleteUser(palmUserId!!)
                RegisterFailure("保存失败", palm = savePalm, recapturePalm = savePalm)
            }
        } finally {
            sdk.close()
        }
    }

    private fun needsRecapture(message: String): Boolean {
        return message.contains("重新录入") ||
            message.contains("多帧不一致") ||
            message == "此手掌已注册" ||
            message.startsWith("注册失败") ||
            message == "注册调用失败，请重新录入" ||
            message == "采集样本不足，请重新录入" ||
            message == "请先点击录入完成掌静脉采集"
    }
}

fun PhotoFeature.registrationMessage(): String? {
    return when (this) {
        PhotoFeature.Accepted, is PhotoFeature.Ready -> null
        PhotoFeature.NoFace -> "照片未检测到人脸"
        PhotoFeature.Masked -> "请勿佩戴口罩"
        PhotoFeature.Invalid -> "照片无效"
        is PhotoFeature.PoorQuality -> issue.message()
    }
}

private fun PhotoQualityIssue.message(): String {
    return when (this) {
        PhotoQualityIssue.SMALL_FACE -> "人脸太小，请靠近一些"
        PhotoQualityIssue.POSTURE -> "请正对摄像头"
        PhotoQualityIssue.HALF_FACE -> "请保持完整人脸"
        PhotoQualityIssue.BLUR -> "照片模糊，请重新拍摄"
        PhotoQualityIssue.BRIGHT -> "光线过暗或过曝"
        PhotoQualityIssue.LIGHT -> "请调整光线方向"
        PhotoQualityIssue.EYES_CLOSED -> "请睁开眼睛"
        PhotoQualityIssue.CHECK_FAILED -> "质量检测失败"
    }
}
