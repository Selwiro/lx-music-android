package com.selwiro.lxmusic.core.script

import android.util.Base64
import android.util.Log
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

internal object ScriptCrypto {
    private const val TAG = "LxScriptCrypto"

    fun encodeUtf8ToBase64(value: String): String =
        Base64.encodeToString(value.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)

    fun decodeBase64ToJsonByteArray(value: String): String {
        val bytes = Base64.decode(value, Base64.DEFAULT)
        return bytes.joinToString(separator = ",", prefix = "[", postfix = "]")
    }

    fun md5(value: String): String {
        val decoded = URLDecoder.decode(value, "UTF-8")
        val digest = MessageDigest.getInstance("MD5").digest(decoded.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    fun aesEncrypt(
        dataBase64: String,
        keyBase64: String,
        ivBase64: String,
        transformation: String,
    ): String {
        return runCatching {
            val data = Base64.decode(dataBase64, Base64.DEFAULT)
            val key = Base64.decode(keyBase64, Base64.DEFAULT)
            val cipher = Cipher.getInstance(transformation)
            val keySpec = SecretKeySpec(key, "AES")
            if (ivBase64.isEmpty()) {
                cipher.init(Cipher.ENCRYPT_MODE, keySpec)
            } else {
                val iv = Base64.decode(ivBase64, Base64.DEFAULT)
                val paddedIv = ByteArray(16)
                iv.copyInto(paddedIv, endIndex = minOf(iv.size, paddedIv.size))
                cipher.init(Cipher.ENCRYPT_MODE, keySpec, IvParameterSpec(paddedIv))
            }
            Base64.encodeToString(cipher.doFinal(data), Base64.NO_WRAP)
        }.onFailure { error ->
            Log.e(TAG, "AES encryption failed", error)
        }.getOrDefault("")
    }

    fun rsaEncrypt(
        dataBase64: String,
        publicKeyBase64: String,
        padding: String,
    ): String {
        return runCatching {
            val keyBytes = Base64.decode(publicKeyBase64.trim(), Base64.DEFAULT)
            val publicKey = KeyFactory.getInstance("RSA")
                .generatePublic(X509EncodedKeySpec(keyBytes))
            val cipher = Cipher.getInstance(padding)
            cipher.init(Cipher.ENCRYPT_MODE, publicKey)
            val data = Base64.decode(dataBase64, Base64.DEFAULT)
            Base64.encodeToString(cipher.doFinal(data), Base64.NO_WRAP)
        }.onFailure { error ->
            Log.e(TAG, "RSA encryption failed", error)
        }.getOrDefault("")
    }
}
