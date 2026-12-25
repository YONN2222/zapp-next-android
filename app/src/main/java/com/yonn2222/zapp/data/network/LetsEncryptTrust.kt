package com.yonn2222.zapp.data.network

import android.content.Context
import android.os.Build
import com.yonn2222.zapp.R
import okhttp3.OkHttpClient
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.decodeCertificatePem

/**
 * Android versions before 7.1.1 do not know the root certificate of Let's Encrypt, which is used
 * by both backends and some streams. There we trust it in addition to the system certificates.
 */
fun OkHttpClient.Builder.trustLetsEncryptOnOldAndroid(context: Context): OkHttpClient.Builder {
	if (Build.VERSION.SDK_INT > Build.VERSION_CODES.N_MR1) {
		return this
	}

	val rootCertificate = context.resources.openRawResource(R.raw.isrg_root_x1)
		.bufferedReader()
		.use { it.readText() }
		.decodeCertificatePem()

	val certificates = HandshakeCertificates.Builder()
		.addPlatformTrustedCertificates()
		.addTrustedCertificate(rootCertificate)
		.build()

	return sslSocketFactory(certificates.sslSocketFactory(), certificates.trustManager)
}
