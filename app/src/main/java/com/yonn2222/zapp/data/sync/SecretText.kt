package com.yonn2222.zapp.data.sync

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEY_STORE = "AndroidKeyStore"
private const val KEY_NAME = "sync"
private const val TAG_BITS = 128
private const val IV_BYTES = 12

/** Encrypts a text with a key that never leaves the device. */
class SecretText(
	private val deleteKey: () -> Unit = ::deleteKeyOfDevice,
	private val loadKey: () -> SecretKey = ::loadKeyOfDevice
) {

	/** @throws SyncException if the key store of the device does not work */
	fun encrypt(text: String): String = try {
		encryptOnce(text)
	} catch (_: SyncException) {
		// a damaged key never works again, and what it has encrypted is replaced now anyway
		withKeyStore(deleteKey)
		encryptOnce(text)
	}

	private fun encryptOnce(text: String): String = withKey { key ->
		val cipher = Cipher.getInstance("AES/GCM/NoPadding")
		cipher.init(Cipher.ENCRYPT_MODE, key)
		Base64.encodeToString(cipher.iv + cipher.doFinal(text.toByteArray()), Base64.NO_WRAP)
	}

	/** @throws SyncException if the key is not the one the text was encrypted with */
	fun decrypt(encrypted: String): String = withKey { key ->
		val bytes = Base64.decode(encrypted, Base64.NO_WRAP)
		val cipher = Cipher.getInstance("AES/GCM/NoPadding")
		cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
		String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES))
	}

	private fun withKey(action: (SecretKey) -> String): String = withKeyStore { action(loadKey()) }

	private fun <T> withKeyStore(action: () -> T): T = try {
		action()
	} catch (e: GeneralSecurityException) {
		throw SyncException(SyncProblem.KeyStore, e)
	} catch (e: RuntimeException) {
		// the key stores of some devices throw something else
		throw SyncException(SyncProblem.KeyStore, e)
	}
}

private fun openKeyStore(): KeyStore = KeyStore.getInstance(KEY_STORE).apply { load(null) }

private fun deleteKeyOfDevice() = openKeyStore().deleteEntry(KEY_NAME)

private fun loadKeyOfDevice(): SecretKey {
	(openKeyStore().getKey(KEY_NAME, null) as? SecretKey)?.let { return it }

	val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
	val settings = KeyGenParameterSpec.Builder(KEY_NAME, purposes)
		.setBlockModes(KeyProperties.BLOCK_MODE_GCM)
		.setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
		.build()
	return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEY_STORE).apply { init(settings) }.generateKey()
}
