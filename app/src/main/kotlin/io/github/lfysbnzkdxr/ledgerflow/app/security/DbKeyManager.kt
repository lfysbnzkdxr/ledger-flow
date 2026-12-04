/*
 * 决议 4：SQLCipher 数据库口令由 Android Keystore 中的 AES-GCM 密钥包装后存入
 * SharedPreferences，明文口令只在内存中短暂存在、绝不落盘。
 * 生物识别仅是 UI 层的解锁门禁（见 BiometricGate），不与 Keystore 密钥绑定：
 * 即使用户未通过生物识别，数据库本身始终以 SQLCipher 加密打开。
 */
package io.github.lfysbnzkdxr.ledgerflow.app.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 管理 SQLCipher 的 32 字节口令：
 * - 首次运行生成随机口令并用 Keystore 中的 [KEY_ALIAS] 密钥（AES/GCM/NoPadding）包装；
 * - 包装结果（12 字节 IV + 密文）Base64 后存入 SharedPreferences；
 * - 后续启动解包还原口令；若 Keystore 密钥丢失则重新生成口令并覆盖（不打印明文）。
 */
class DbKeyManager(context: Context) {

    companion object {
        private const val TAG = "DbKeyManager"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "ledgerflow.db.wrap"
        private const val PREFS_NAME = "ledgerflow_secure_prefs"
        private const val PREF_WRAPPED_PASSPHRASE = "db_passphrase_wrapped"

        private const val PASSPHRASE_LENGTH_BYTES = 32
        private const val IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    init {
        // 确保包装密钥存在；首次安装会在此生成，恢复场景若缺失也会在此补建。
        ensureWrappingKey()
    }

    /** 返回 Keystore 中的包装密钥；不存在则按决议参数生成。 */
    private fun ensureWrappingKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            // API 23 起 KeyGenParameterSpec.Builder 支持 GCM，必须显式 NoPadding。
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            // 关键：生物识别只是 UI 门禁，绝不与该密钥绑定。
            .setUserAuthenticationRequired(false)
            .setKeySize(256)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    setInvalidatedByBiometricEnrollment(false)
                }
            }
            .build()

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    /**
     * 用 Keystore 密钥包装明文口令，返回 "IV||密文" 的 Base64 字符串。
     * 关键：加密【不传自定义 IV】——Android Keystore2（如小米/MIUI）要求 GCM 密钥
     * 在 randomizedEncryptionRequired=true（默认）时由 Keystore 自己生成 NONCE，
     * 传入 GCMParameterSpec 会抛 "Caller-provided IV not permitted"。
     * 随机 IV 由 Keystore 生成后经 cipher.iv 取回，随密文一起存储，解密时再用。
     */
    private fun wrap(plaintext: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, ensureWrappingKey())
        val iv = cipher.iv // Keystore 生成的 12 字节随机 NONCE
        val ciphertext = cipher.doFinal(plaintext)

        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    /** 解包口令；IV 错误、密钥缺失或数据损坏时抛异常，由调用方兜底重新生成。 */
    private fun unwrap(wrapped: String): ByteArray {
        val combined = Base64.decode(wrapped, Base64.NO_WRAP)
        require(combined.size > IV_LENGTH_BYTES) { "Wrapped passphrase too short" }
        val iv = combined.copyOfRange(0, IV_LENGTH_BYTES)
        val ciphertext = combined.copyOfRange(IV_LENGTH_BYTES, combined.size)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, ensureWrappingKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    /** SharedPreferences 中是否已存在包装后的口令。 */
    fun hasWrappedPassphrase(): Boolean =
        !prefs.getString(PREF_WRAPPED_PASSPHRASE, null).isNullOrEmpty()

    /**
     * 获取口令：已有包装数据则解包；首次运行或 Keystore 密钥丢失（应用数据被恢复但密钥不在）
     * 时生成新口令并覆盖旧记录。任何异常路径都不会输出明文。
     */
    @Synchronized
    fun getOrCreatePassphrase(): ByteArray {
        val wrapped = prefs.getString(PREF_WRAPPED_PASSPHRASE, null)
        if (!wrapped.isNullOrEmpty()) {
            try {
                val passphrase = unwrap(wrapped)
                if (passphrase.size == PASSPHRASE_LENGTH_BYTES) return passphrase
                Log.w(TAG, "Unwrapped passphrase length mismatch; regenerating")
            } catch (e: Exception) {
                Log.w(TAG, "Cannot unwrap stored passphrase (keystore key lost or data damaged); regenerating", e)
            }
        }

        val fresh = ByteArray(PASSPHRASE_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        prefs.edit().putString(PREF_WRAPPED_PASSPHRASE, wrap(fresh)).apply()
        return fresh
    }
}
