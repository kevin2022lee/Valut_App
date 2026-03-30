package com.example.vaultapp.utils

import android.content.Context
import android.util.Log
import java.io.*
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.SecretKeyFactory
import java.security.SecureRandom
import android.util.Base64

/**
 * 加密工具类
 * 使用AES-256进行文件加密，并使用PBKDF2进行密钥派生
 */
class EncryptionUtil {
    companion object {
        private const val ALGORITHM = "AES"
        private const val TRANSFORMATION = "AES/CBC/PKCS5Padding"
        private const val KEY_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val IV_LENGTH = 16
        private const val SALT_LENGTH = 16
        private const val ITERATION_COUNT = 10000
        private const val KEY_LENGTH = 256
        
        /**
         * 从用户密码派生加密密钥
         */
        fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
            val spec = PBEKeySpec(password.toCharArray(), salt, ITERATION_COUNT, KEY_LENGTH)
            val factory = SecretKeyFactory.getInstance(KEY_ALGORITHM)
            val keyBytes = factory.generateSecret(spec).encoded
            return SecretKeySpec(keyBytes, ALGORITHM)
        }
        
        /**
         * 生成随机盐
         */
        fun generateSalt(): ByteArray {
            val salt = ByteArray(SALT_LENGTH)
            SecureRandom().nextBytes(salt)
            return salt
        }
        
        /**
         * 生成随机IV
         */
        fun generateIV(): ByteArray {
            val iv = ByteArray(IV_LENGTH)
            SecureRandom().nextBytes(iv)
            return iv
        }
        
        /**
         * 加密文件
         */
        fun encryptFile(inputFile: File, outputFile: File, password: String): Boolean {
            try {
                // 生成盐和IV
                val salt = generateSalt()
                val iv = generateIV()
                
                // 从密码派生密钥
                val secretKey = deriveKey(password, salt)
                
                // 创建加密器
                val cipher = Cipher.getInstance(TRANSFORMATION)
                val ivSpec = IvParameterSpec(iv)
                cipher.init(Cipher.ENCRYPT_MODE, secretKey, ivSpec)
                
                // 读取输入文件并加密
                val inputStream = FileInputStream(inputFile)
                val outputStream = FileOutputStream(outputFile)
                
                // 先写入盐和IV到输出文件
                outputStream.write(salt)
                outputStream.write(iv)
                
                // 加密并写入数据
                val buffer = ByteArray(8192)
                var bytesRead: Int
                
                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    val encryptedData = cipher.update(buffer, 0, bytesRead)
                    if (encryptedData != null) {
                        outputStream.write(encryptedData)
                    }
                }
                
                // 获取最终加密数据
                val finalData = cipher.doFinal()
                if (finalData.isNotEmpty()) {
                    outputStream.write(finalData)
                }
                
                inputStream.close()
                outputStream.flush()
                outputStream.close()
                
                return true
            } catch (e: Exception) {
                Log.e("EncryptionUtil", "Error encrypting file: ${e.message}", e)
                return false
            }
        }
        
        /**
         * 解密文件
         */
        fun decryptFile(inputFile: File, outputFile: File, password: String): Boolean {
            try {
                val inputStream = FileInputStream(inputFile)
                
                // 读取盐和IV
                val salt = ByteArray(SALT_LENGTH)
                val iv = ByteArray(IV_LENGTH)
                
                inputStream.read(salt)
                inputStream.read(iv)
                
                // 从密码派生密钥
                val secretKey = deriveKey(password, salt)
                
                // 创建解密器
                val cipher = Cipher.getInstance(TRANSFORMATION)
                val ivSpec = IvParameterSpec(iv)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, ivSpec)
                
                // 解密并写入输出文件
                val outputStream = FileOutputStream(outputFile)
                
                val buffer = ByteArray(8192)
                var bytesRead: Int
                
                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    val decryptedData = cipher.update(buffer, 0, bytesRead)
                    if (decryptedData != null) {
                        outputStream.write(decryptedData)
                    }
                }
                
                // 获取最终解密数据
                val finalData = cipher.doFinal()
                if (finalData.isNotEmpty()) {
                    outputStream.write(finalData)
                }
                
                inputStream.close()
                outputStream.flush()
                outputStream.close()
                
                return true
            } catch (e: Exception) {
                Log.e("EncryptionUtil", "Error decrypting file: ${e.message}", e)
                return false
            }
        }
        
        /**
         * 将字符串加密为Base64格式
         */
        fun encryptString(data: String, password: String): String? {
            try {
                val salt = generateSalt()
                val iv = generateIV()
                val secretKey = deriveKey(password, salt)
                
                val cipher = Cipher.getInstance(TRANSFORMATION)
                val ivSpec = IvParameterSpec(iv)
                cipher.init(Cipher.ENCRYPT_MODE, secretKey, ivSpec)
                
                val encryptedData = cipher.doFinal(data.toByteArray(Charsets.UTF_8))
                
                // 将盐、IV和加密数据合并
                val result = ByteArray(salt.size + iv.size + encryptedData.size)
                System.arraycopy(salt, 0, result, 0, salt.size)
                System.arraycopy(iv, 0, result, salt.size, iv.size)
                System.arraycopy(encryptedData, 0, result, salt.size + iv.size, encryptedData.size)
                
                return Base64.encodeToString(result, Base64.DEFAULT)
            } catch (e: Exception) {
                Log.e("EncryptionUtil", "Error encrypting string: ${e.message}", e)
                return null
            }
        }
        
        /**
         * 将Base64格式的加密字符串解密
         */
        fun decryptString(encryptedData: String, password: String): String? {
            try {
                val data = Base64.decode(encryptedData, Base64.DEFAULT)
                
                val salt = ByteArray(SALT_LENGTH)
                val iv = ByteArray(IV_LENGTH)
                
                System.arraycopy(data, 0, salt, 0, SALT_LENGTH)
                System.arraycopy(data, SALT_LENGTH, iv, 0, IV_LENGTH)
                
                val encryptedContent = ByteArray(data.size - SALT_LENGTH - IV_LENGTH)
                System.arraycopy(data, SALT_LENGTH + IV_LENGTH, encryptedContent, 0, encryptedContent.size)
                
                val secretKey = deriveKey(password, salt)
                
                val cipher = Cipher.getInstance(TRANSFORMATION)
                val ivSpec = IvParameterSpec(iv)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, ivSpec)
                
                val decryptedData = cipher.doFinal(encryptedContent)
                
                return String(decryptedData, Charsets.UTF_8)
            } catch (e: Exception) {
                Log.e("EncryptionUtil", "Error decrypting string: ${e.message}", e)
                return null
            }
        }
    }
}