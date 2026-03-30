package com.example.vaultapp.utils

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys

/**
 * 假密码机制和安全管理类
 */
class SecurityManager(private val context: Context) {
    companion object {
        private const val PREFS_NAME = "secure_prefs"
        private const val PREFS_NAME_FALLBACK = "secure_prefs_fallback"
        private const val MAIN_PASSWORD_KEY = "main_password"
        private const val DURESS_PASSWORD_KEY = "duress_password"
        private const val HAS_SETUP_KEY = "has_setup"
    }

    private val prefs: SharedPreferences by lazy {
        try {
            // 尝试使用加密的 SharedPreferences
            val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
            EncryptedSharedPreferences.create(
                PREFS_NAME,
                masterKeyAlias,
                context,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            Log.e("SecurityManager", "EncryptedSharedPreferences failed, using fallback: ${e.message}")
            // 后备：使用普通的 SharedPreferences
            context.getSharedPreferences(PREFS_NAME_FALLBACK, Context.MODE_PRIVATE)
        }
    }
    
    /**
     * 设置主密码和应急密码
     */
    fun setPasswords(mainPassword: String, duressPassword: String): Boolean {
        return try {
            with(prefs.edit()) {
                putString(MAIN_PASSWORD_KEY, mainPassword)
                putString(DURESS_PASSWORD_KEY, duressPassword)
                putBoolean(HAS_SETUP_KEY, true)
                apply()
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
    
    /**
     * 验证密码
     */
    fun verifyPassword(inputPassword: String): PasswordType {
        val mainPassword = prefs.getString(MAIN_PASSWORD_KEY, "") ?: ""
        val duressPassword = prefs.getString(DURESS_PASSWORD_KEY, "") ?: ""
        
        return when {
            inputPassword == mainPassword -> PasswordType.Main
            inputPassword == duressPassword -> PasswordType.Duress
            else -> PasswordType.Invalid
        }
    }
    
    /**
     * 检查是否已经设置过密码
     */
    fun hasSetup(): Boolean {
        return prefs.getBoolean(HAS_SETUP_KEY, false)
    }

    /**
     * 获取主密码（用于加密/解密文件）
     */
    fun getMainPassword(): String {
        return prefs.getString(MAIN_PASSWORD_KEY, "") ?: ""
    }
    
    /**
     * 重置密码设置
     */
    fun resetSetup() {
        with(prefs.edit()) {
            remove(MAIN_PASSWORD_KEY)
            remove(DURESS_PASSWORD_KEY)
            remove(HAS_SETUP_KEY)
            apply()
        }
    }
    
    /**
     * 密码类型枚举
     */
    enum class PasswordType {
        Main,      // 主密码 - 进入真正的隐私空间
        Duress,    // 应急密码 - 进入假的隐私空间
        Invalid    // 无效密码
    }
}