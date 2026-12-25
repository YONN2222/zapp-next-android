package com.yonn2222.zapp.data.catalog

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

class FakeAnswer(
	val code: Int,
	val body: String = "",
	val contentRange: String = "",
	val contentType: String? = null,
	val retryAfter: String = ""
)

/** @param path below the folder for the catalog */
fun catalogFixture(path: String, extension: String = "json"): String {
	return checkNotNull(object {}.javaClass.getResource("/catalog/$path.$extension")).readText()
}

/** Client that finds its [answers] by the end of the address, everything else is not found. */
fun clientWithAnswers(vararg answers: Pair<String, String>): OkHttpClient {
	return fakeHttpClient { request ->
		val answer = answers.find { (address, _) -> request.url.toString().endsWith(address) }

		if (answer == null) FakeAnswer(404) else FakeAnswer(200, answer.second)
	}
}

/** Client that never uses the network. */
fun fakeHttpClient(answer: (Request) -> FakeAnswer): OkHttpClient {
	return OkHttpClient.Builder()
		.addInterceptor { chain ->
			val request = chain.request()
			val fakeAnswer = answer(request)

			Response.Builder()
				.request(request)
				.protocol(Protocol.HTTP_1_1)
				.code(fakeAnswer.code)
				.message("fake")
				.header("Content-Range", fakeAnswer.contentRange)
				.header("Retry-After", fakeAnswer.retryAfter)
				.body(fakeAnswer.body.toResponseBody(fakeAnswer.contentType?.toMediaType()))
				.build()
		}
		.build()
}
