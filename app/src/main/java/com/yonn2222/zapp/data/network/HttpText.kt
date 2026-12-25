package com.yonn2222.zapp.data.network

import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.io.IOException
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

open class HttpStatusException(val code: Int) : IOException("Server answered with status $code.")

private val gson = Gson()

/** @throws IOException also if the answer is something else, see [parseAnswer] */
suspend fun <T> OkHttpClient.loadJson(url: String, type: Class<T>): T {
	val text = loadText(Request.Builder().url(url).build())

	return parseAnswer { gson.fromJson(text, type) }
}

/**
 * Servers can answer with status 200 and a web page, for example during maintenance or in a Wi-Fi
 * with a login page. For everyone who loads something this is the same as no answer.
 *
 * @throws IOException if the answer is empty or not the expected JSON
 */
fun <T> parseAnswer(parse: () -> T?): T {
	return try {
		parse() ?: throw IOException("Answer is empty.")
	} catch (e: JsonParseException) {
		throw IOException("Answer is not the expected JSON.", e)
	}
}

/**
 * Loads the body of a response as text.
 *
 * @throws HttpStatusException if the server answers with an error
 */
suspend fun OkHttpClient.loadText(request: Request): String = load(request) { it.readText() }

/**
 * Cancelling the coroutine returns at once and closes the connection, even if the server does not answer.
 *
 * @param read gets every answer, also an error, and runs in the background
 */
suspend fun <T> OkHttpClient.load(request: Request, read: (Response) -> T): T {
	val call = newCall(request)

	return suspendCancellableCoroutine { continuation ->
		continuation.invokeOnCancellation { call.cancel() }

		call.enqueue(object : Callback {
			override fun onFailure(call: Call, e: IOException) {
				continuation.resumeWithException(e)
			}

			override fun onResponse(call: Call, response: Response) {
				continuation.resumeWith(runCatching { response.use(read) })
			}
		})
	}
}

private fun Response.readText(): String {
	if (!isSuccessful) {
		throw if (code == TOO_MANY_REQUESTS) TooManyRequestsException() else HttpStatusException(code)
	}

	return body?.string() ?: throw IOException("Response has no body.")
}
