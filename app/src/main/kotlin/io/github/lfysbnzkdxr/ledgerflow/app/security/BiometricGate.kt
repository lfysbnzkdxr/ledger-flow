/*
 * 决议 4：生物识别仅作为 UI 层的解锁门禁，绝不用于绑定/保护 SQLCipher 的 Keystore 密钥。
 * 数据库由 DbKeyManager 提供的 Keystore 包装口令加密，无论生物识别状态如何都保持加密。
 * AppLockState 只在内存中记录解锁时间，进程结束后即失效，不做持久化。
 */
package io.github.lfysbnzkdxr.ledgerflow.app.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity

/**
 * 基于 Jetpack Biometric 的 UI 门禁帮助类。
 *
 * 注意：成功回调仅表示用户通过了生物识别验证（UI 解锁），并不参与数据库口令的
 * 生成或解封——数据库始终以 SQLCipher 加密方式打开。
 */
class BiometricGate(private val activity: FragmentActivity) {

    fun authenticate(
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG
        when (BiometricManager.from(activity).canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> Unit
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                onError("未录入生物特征，请先在系统设置中录入指纹或人脸")
                return
            }
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> {
                onError("本机不支持生物识别")
                return
            }
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED,
            -> {
                onError("生物识别当前不可用，请稍后重试")
                return
            }
            else -> {
                onError("生物识别不可用")
                return
            }
        }

        val prompt = BiometricPrompt(
            activity,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errString.toString())
                }

                override fun onAuthenticationFailed() {
                    // 单次识别失败不结束流程，用户可继续尝试；取消由 onAuthenticationError 处理。
                }
            },
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("解锁记账本")
            .setSubtitle("验证生物特征以继续使用")
            .setNegativeButtonText("取消")
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(promptInfo)
    }
}

/** 进程内的解锁状态追踪：30 秒无操作后重新视为锁定。 */
object AppLockState {
    private var lastUnlockedAt = 0L
    private const val LOCK_TIMEOUT_MS = 30_000L

    fun markUnlocked() {
        lastUnlockedAt = System.currentTimeMillis()
    }

    fun isLockedNow(): Boolean = System.currentTimeMillis() - lastUnlockedAt > LOCK_TIMEOUT_MS

    fun reset() {
        lastUnlockedAt = 0L
    }
}
