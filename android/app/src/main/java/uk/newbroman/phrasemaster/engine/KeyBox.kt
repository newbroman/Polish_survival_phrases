package uk.newbroman.phrasemaster.engine

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Keeps the person's OpenAI key, encrypted with a key that never leaves the phone's own key store. Not in backups. */
class KeyBox(context: Context) {
    private val prefs = context.getSharedPreferences("key", Context.MODE_PRIVATE)

    private fun lock(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(NAME, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(NAME, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    fun read(): String = runCatching {
        val all = Base64.decode(prefs.getString("openai", null) ?: return "", Base64.NO_WRAP)
        val c = Cipher.getInstance(WAY).apply { init(Cipher.DECRYPT_MODE, lock(), GCMParameterSpec(128, all, 0, 12)) }
        String(c.doFinal(all, 12, all.size - 12))
    }.getOrDefault("")

    /** false when this phone could not encrypt it, and so nothing was kept */
    fun write(key: String): Boolean {
        if (key.isEmpty()) { prefs.edit().clear().apply(); return true }
        return runCatching {
            val c = Cipher.getInstance(WAY).apply { init(Cipher.ENCRYPT_MODE, lock()) }
            prefs.edit().putString("openai", Base64.encodeToString(c.iv + c.doFinal(key.toByteArray()), Base64.NO_WRAP)).apply()
        }.isSuccess
    }
    private companion object { const val NAME = "openai-key"; const val WAY = "AES/GCM/NoPadding" }
}
