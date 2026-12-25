package com.yonn2222.zapp.data.sync

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer

val testAccount = SyncAccount("https://cloud.example.org/remote.php/dav/files/lea/", "lea", "app-password")

/** WebDAV as in Nextcloud, but only in the memory. Keeps the folder and the file of the app. */
class FakeCloud : Interceptor {

	val client: OkHttpClient = OkHttpClient.Builder().addInterceptor(this).build()
	val requests = mutableListOf<Request>()
	var text: String? = null
		private set
	var hasFolder = false
	var user = testAccount.name
	var sendsVersion = true

	/** Status of the next answers, null for the normal one. */
	val nextCodes = ArrayDeque<Int?>()

	/** Happens after the file was read and before it is written. */
	var beforeWrite: () -> Unit = {}
	private var version = 0

	val writeCount: Int
		get() = version

	fun put(newText: String) {
		text = newText
		hasFolder = true
		version++
	}

	fun delete() {
		text = null
	}

	override fun intercept(chain: Interceptor.Chain): Response {
		val request = chain.request()
		requests += request
		if (request.method == "PUT") beforeWrite()

		val code = nextCodes.removeFirstOrNull() ?: answer(request)
		return Response.Builder()
			.request(request)
			.protocol(Protocol.HTTP_1_1)
			.code(code)
			.message("fake")
			.apply { if (code in listOf(200, 204) && sendsVersion) header("ETag", "\"$version\"") }
			.body((if (request.method == "GET" && code == 200) text.orEmpty() else "").toResponseBody("application/json".toMediaType()))
			.build()
	}

	private fun answer(request: Request): Int {
		if (request.header("Authorization") != SyncAccount("", user, testAccount.password).authorization) return 401

		return when (request.method) {
			"GET" -> when {
				text == null -> 404
				request.header("If-None-Match") == "\"$version\"" -> 304
				else -> 200
			}

			"PUT" -> write(request)
			"MKCOL" -> if (hasFolder) 405 else 201.also { hasFolder = true }
			"DELETE" -> if (text == null) 404 else 204.also { text = null }
			else -> 501
		}
	}

	private fun write(request: Request): Int {
		val expected = request.header("If-Match")
		val isAllowed = if (text == null) expected == null else expected == "\"$version\""

		return when {
			!hasFolder -> 409
			!isAllowed || (text != null && request.header("If-None-Match") == "*") -> 412
			else -> 204.also { put(Buffer().also { request.body!!.writeTo(it) }.readUtf8()) }
		}
	}
}
