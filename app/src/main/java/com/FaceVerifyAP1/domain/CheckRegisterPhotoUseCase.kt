package com.FaceVerifyAP1.domain

import com.FaceVerifyAP1.data.source.FaceSdkDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CheckRegisterPhotoUseCase(
    private val sdk: FaceSdkDataSource,
) {
    suspend operator fun invoke(photoPath: String): String? = withContext(Dispatchers.Default) {
        val code = sdk.open()
        if (code != 0) return@withContext if (code == -1) "算法许可无效" else "算法初始化失败"
        try {
            sdk.assessPhoto(photoPath).registrationMessage()
        } finally {
            sdk.close()
        }
    }
}
