package com.yonn2222.zapp.data.sync

import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavFileTest {

	private val cloud = FakeCloud()
	private val file = WebDavFile(syncClient(cloud.client), testAccount)

	@Test
	fun theFirstFileCreatesTheFolderAndNeverReplacesAnother() = runBlocking {
		assertNull(file.read())
		file.write("eins", replacedVersion = null)

		assertEquals(listOf("GET", "PUT", "MKCOL", "PUT"), cloud.requests.map { it.method })
		assertEquals(
			"https://cloud.example.org/remote.php/dav/files/lea/Zapp%20Next/zapp-next-sync.json",
			cloud.requests.last().url.toString()
		)
		assertTrue(runCatching { file.write("zwei", replacedVersion = null) }.exceptionOrNull() is ChangedMeanwhileException)
		assertEquals("eins", cloud.text)
	}

	@Test
	fun onlyTheVersionThatWasReadIsReplaced() = runBlocking {
		file.write("eins", replacedVersion = null)
		val read = file.read()!!
		assertNull(file.read(read.version)!!.text)
		assertEquals("\"2\"", file.write("zwei", read.version))
		assertEquals("zwei", file.read(read.version)!!.text)

		assertTrue(runCatching { file.write("drei", read.version) }.exceptionOrNull() is ChangedMeanwhileException)
		assertEquals("zwei", file.read()!!.text)
		// a compressed answer could have another version
		assertEquals("identity", cloud.requests.last().header("Accept-Encoding"))
	}

	@Test
	fun everyRefusalHasAName() = runBlocking {
		val problems = mapOf(
			401 to SyncProblem.SignIn, 301 to SyncProblem.Address, 423 to SyncProblem.Busy,
			507 to SyncProblem.Full, 413 to SyncProblem.TooLarge, 500 to SyncProblem.Server
		)

		problems.forEach { (code, problem) ->
			cloud.nextCodes += code
			assertEquals("$code", problem, problemOf { file.read() })
			cloud.nextCodes += code
			assertEquals("$code", problem, problemOf { file.write("a", "\"1\"") })
		}
		// the address is wrong if there is no place for a folder either
		cloud.nextCodes += listOf(404, 409)
		assertEquals(SyncProblem.Address, problemOf { file.write("a", null) })
	}

	@Test
	fun withoutAVersionNothingIsRead() = runBlocking {
		cloud.put("eins")
		cloud.sendsVersion = false

		assertEquals(SyncProblem.NoVersions, problemOf { file.read() })
	}

	@Test
	fun aVeryLargeFileIsNotLoadedIntoTheMemory() = runBlocking {
		cloud.put("x".repeat(MAX_BYTES.toInt() + 1))

		assertEquals(SyncProblem.TooLarge, problemOf { file.read() })
		assertEquals(SyncProblem.TooLarge, problemOf { file.write(cloud.text!!, "\"1\"") })
	}

	@Test
	fun thePasswordNeverFollowsToAnotherAddress() = runBlocking {
		val server = SafeServer { "HTTP/1.1 302 Found\r\nLocation: https://localhost:$it/other\r\nContent-Length: 0\r\n\r\n" }

		assertEquals(SyncProblem.Address, problemOf { server.file(server.trustingClient).read() })
		assertEquals(1, server.requests.size)
		assertTrue(server.requests.single().startsWith("GET /dav/Zapp%20Next/zapp-next-sync.json"))
	}

	@Test
	fun onlyAValidCertificateIsAccepted() = runBlocking {
		val server = SafeServer { "HTTP/1.1 200 OK\r\nETag: \"1\"\r\nContent-Length: 2\r\n\r\n{}" }

		assertEquals(SyncProblem.Certificate, problemOf { server.file(OkHttpClient()).read() })
		assertEquals("{}", server.file(server.trustingClient).read()!!.text)
		val unsafe = SyncAccount("http://localhost:${server.port}/dav/", "lea", "app-password")
		assertTrue(runCatching { WebDavFile(syncClient(OkHttpClient()), unsafe).read() }.isFailure)
		assertEquals(1, server.requests.size)
	}

	@Test
	fun aServerThatNeverAnswersIsOffline() = runBlocking {
		val server = SafeServer { null }
		val client = syncClient(server.trustingClient).newBuilder().readTimeout(300, TimeUnit.MILLISECONDS).build()

		assertEquals(SyncProblem.Offline, problemOf { WebDavFile(client, server.account).read() })
	}

	private suspend fun problemOf(action: suspend () -> Unit): SyncProblem? =
		(runCatching { action() }.exceptionOrNull() as? Exception)?.let(::problemOf)

	/** @param answer gets the port, null never answers */
	private class SafeServer(answer: (Int) -> String?) {

		private val certificate = HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
		private val certificates = HandshakeCertificates.Builder()
			.heldCertificate(certificate)
			.addTrustedCertificate(certificate.certificate)
			.build()
		private val socket = certificates.sslContext().serverSocketFactory
			.createServerSocket(0, 50, InetAddress.getByName("localhost"))

		val requests = CopyOnWriteArrayList<String>()
		val port = socket.localPort
		val account = SyncAccount("https://localhost:$port/dav/", "lea", "app-password")
		val trustingClient: OkHttpClient = OkHttpClient.Builder()
			.sslSocketFactory(certificates.sslSocketFactory(), certificates.trustManager)
			.build()

		init {
			thread(isDaemon = true) {
				while (true) {
					val connection = socket.accept()
					thread(isDaemon = true) { runCatching { serve(connection, answer(port)) } }
				}
			}
		}

		fun file(client: OkHttpClient) = WebDavFile(syncClient(client), account)

		private fun serve(connection: Socket, answer: String?) {
			val reader = connection.getInputStream().bufferedReader()
			requests += reader.readLine() ?: return
			while (reader.readLine().isNotEmpty()) Unit
			answer?.let {
				connection.getOutputStream().write(it.toByteArray())
				connection.close()
			}
		}
	}
}
