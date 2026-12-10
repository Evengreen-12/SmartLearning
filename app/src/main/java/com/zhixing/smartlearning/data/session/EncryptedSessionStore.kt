package com.zhixing.smartlearning.data.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.gson.Gson
import com.zhixing.smartlearning.data.model.AuthSession
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 基于 Android Keystore 的加密会话存储：
 * 使用 AES-256/GCM 将整个会话（令牌 + 用户公开信息）加密后再写入 SharedPreferences，
 * 密钥保存在硬件 / 系统 Keystore 中，禁止明文持久化 Token。
 */
class EncryptedSessionStore(context: Context) : SessionStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val crypto = AesGcmCrypto(KEY_ALIAS)

    override fun save(session: AuthSession) {
        val json = gson.toJson(session)
        val encrypted = crypto.encrypt(json.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(PREF_KEY, encrypted).apply()
    }

    override fun load(): AuthSession? {
        val encrypted = prefs.getString(PREF_KEY, null) ?: return null
        return try {
            val json = String(crypto.decrypt(encrypted), Charsets.UTF_8)
            gson.fromJson(json, AuthSession::class.java)
        } catch (_: Exception) {
            // 解密 / 反序列化失败（密钥轮换、数据损坏等）视为无会话，避免崩溃
            null
        }
    }

    override fun clear() {
        prefs.edit().remove(PREF_KEY).apply()
    }

    private companion object {
        const val PREFS_NAME = "smartlearning_auth_session"
        const val PREF_KEY = "encrypted_session"
        const val KEY_ALIAS = "smartlearning_auth_key"
        const val GCM_IV_LENGTH = 12
    }

    /** AES-GCM 加解密工具：密钥由 Android Keystore 生成并保管，不导出。 */
    private class AesGcmCrypto(private val keyAlias: String) {

        fun encrypt(plaintext: ByteArray): String {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plaintext)
            val combined = iv + encrypted
            return Base64.encodeToString(combined, Base64.NO_WRAP)
        }

        fun decrypt(encoded: String): ByteArray {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val encrypted = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            return cipher.doFinal(encrypted)
        }

        private fun getOrCreateKey(): SecretKey {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            (keyStore.getKey(keyAlias, null) as? SecretKey)?.let { return it }

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            keyGenerator.init(
                KeyGenParameterSpec.Builder(
                    keyAlias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            return keyGenerator.generateKey()
        }

        private companion object {
            const val ANDROID_KEYSTORE = "AndroidKeyStore"
            const val TRANSFORMATION = "AES/GCM/NoPadding"
        }
    }
}
