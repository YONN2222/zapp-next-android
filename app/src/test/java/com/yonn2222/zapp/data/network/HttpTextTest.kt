package com.yonn2222.zapp.data.network

import com.google.gson.JsonObject
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue

class HttpTextTest {

	private val httpClient = OkHttpClient()

	@Test
	fun errorStatusIsThrown() = withServer({ it.answer("403 Forbidden", "") }) { request ->
		val error = assertThrows(HttpStatusException::class.java) {
			runBlocking { httpClient.loadText(request) }
		}

		assertEquals(403, error.code)
	}

	@Test
	fun webPageInsteadOfJsonIsAFailedRequest() = withServer({ it.answer("200 OK", "<html>Wartung</html>") }) { request ->
		val error = assertThrows(IOException::class.java) {
			runBlocking { httpClient.loadJson(request.url.toString(), JsonObject::class.java) }
		}

		assertEquals("Answer is not the expected JSON.", error.message)
	}

	@Test
	fun timeLimitHoldsIfTheServerNeverAnswers() = withServer({ }) { request ->
		val (text, duration) = measureTimedValue {
			runBlocking {
				withTimeoutOrNull(300.milliseconds) { httpClient.loadText(request) }
			}
		}

		assertNull(text)
		assertTrue("took $duration", duration < 8.seconds)
	}

	private fun Socket.answer(status: String, body: String) {
		getInputStream().bufferedReader().readLine()
		getOutputStream().write(
			"HTTP/1.1 $status\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body".toByteArray()
		)
	}

	/** @param onConnect what the server does with a connection, which stays open until the end */
	private fun withServer(onConnect: (Socket) -> Unit, test: (Request) -> Unit) {
		ServerSocket(0).use { server ->
			thread(isDaemon = true) { onConnect(server.accept()) }
			test(Request.Builder().url("http://localhost:${server.localPort}/").build())
		}
	}
}
