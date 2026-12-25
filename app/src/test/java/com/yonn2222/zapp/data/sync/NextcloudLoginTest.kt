package com.yonn2222.zapp.data.sync

import android.app.Application
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import java.io.IOException
import java.security.UnrecoverableKeyException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Instead of a status. */
private const val OFFLINE = 0

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NextcloudLoginTest {

	private val requests = mutableListOf<Request>()
	private val answers = mutableMapOf<String, MutableList<FakeAnswer>>()
	private val login = NextcloudLogin(
		syncClient(
			fakeHttpClient { request ->
				requests += request
				val known = answers[request.url.encodedPath] ?: throw IOException("offline")
				val answer = if (known.size > 1) known.removeAt(0) else known.first()
				if (answer.code == OFFLINE) throw IOException("offline") else answer
			}
		),
		timeBetweenQuestions = 1.milliseconds,
		longestWait = 2.seconds
	)

	@Test
	fun addressesAreCompletedAndUnsafeOnesRefused() {
		assertEquals("https://cloud.example.org/", parseAddress(" cloud.example.org ").toString())
		assertEquals("https://example.org:8443/nc", parseAddress("https://lea:pw@example.org:8443/nc?a=1#b").toString())
		assertNull(parseAddress("http://cloud.example.org"))
		assertNull(parseAddress("ftp://cloud.example.org"))
		assertNull(parseAddress("nicht so"))
		assertNull(parseAddress(""))
	}

	@Test
	fun thePasswordOfTheAppAndTheFolderOfTheUserAreFound() = runBlocking {
		start("https://example.org/nc")
		answer("/nc/login/v2/poll", 404 to "[]", 404 to "[]", 200 to credentials("https://example.org/nc"))
		answer("/nc/ocs/v2.php/cloud/user", 200 to """{"ocs":{"data":{"id":"lea müller"}}}""")

		// copied from the browser
		val session = login.start("https://example.org/nc/apps/dashboard/".toHttpUrl())
		assertEquals("https://example.org/nc/login/v2/flow/abc", session.loginUrl)
		val account = login.waitForAccount(session)!!

		assertEquals("https://example.org/nc/remote.php/dav/files/lea%20m%C3%BCller", account.folderUrl)
		assertEquals(listOf("lea@example.org", "geheim"), listOf(account.name, account.password))
		assertEquals("https://example.org/nc/index.php/login/v2", requests.first().url.toString())
		assertEquals("token=t0ken", Buffer().also { requests[1].body!!.writeTo(it) }.readUtf8())
		assertEquals("true", requests.last().header("OCS-APIRequest"))
	}

	@Test
	fun aMomentWithoutAConnectionDoesNotStopIt() = runBlocking {
		start("https://example.org")
		answer("/login/v2/poll", 404 to "[]", OFFLINE to "", 502 to "", 429 to "", 200 to credentials("https://example.org"))
		answer("/ocs/v2.php/cloud/user", 200 to """{"ocs":{"data":{"id":"lea"}}}""")

		val account = login.waitForAccount(login.start("https://example.org".toHttpUrl()))

		assertEquals("https://example.org/remote.php/dav/files/lea", account?.folderUrl)
	}

	@Test
	fun nobodyWaitsForEver() = runBlocking {
		start("https://example.org")
		answer("/login/v2/poll", 404 to "[]")

		assertNull(login.waitForAccount(login.start("https://example.org".toHttpUrl())))
	}

	/** Neither the token nor the password may go to another server. */
	@Test
	fun addressesOfOtherHostsAreRefused() = runBlocking {
		val address = "https://example.org".toHttpUrl()
		listOf(
			startAnswer("http://example.org", "https://example.org"),
			startAnswer("https://evil.org", "https://example.org"),
			startAnswer("https://example.org:444", "https://example.org"),
			startAnswer("https://example.org", "http://example.org"),
			"<html>Willkommen</html>",
			"{}"
		).forEach { text ->
			answers.clear()
			answer("/index.php/login/v2", 200 to text)
			assertEquals(text, SyncProblem.Address, problemOf { login.start(address) })
		}
		answers.clear()
		answer("/index.php/login/v2", 404 to "")
		assertEquals(SyncProblem.Address, problemOf { login.start(address) })

		start("https://example.org")
		answer("/login/v2/poll", 200 to credentials("https://evil.org"))
		requests.clear()
		assertEquals(SyncProblem.Address, problemOf { login.waitForAccount(login.start(address)) })
		assertEquals(setOf("example.org"), requests.map { it.url.host }.toSet())
	}

	@Test
	fun signingOutTellsTheServerButOnlyForNextcloud() = runBlocking {
		answer("/ocs/v2.php/core/apppassword", 200 to "{}")

		login.signOut(SyncAccount("https://example.org/dav", "lea", "geheim", "https://example.org/"))
		login.signOut(testAccount)
		// offline
		answers.clear()
		login.signOut(SyncAccount("https://example.org/dav", "lea", "geheim", "https://example.org/"))

		assertEquals(listOf("DELETE", "DELETE"), requests.map { it.method })
	}

	@Test
	fun theStoredPasswordCanOnlyBeReadWithTheKey() {
		val keys = List(2) { KeyGenerator.getInstance("AES").generateKey() }
		val secretText = SecretText { keys[0] }
		val encrypted = secretText.encrypt("gehéim")

		assertEquals("gehéim", secretText.decrypt(encrypted))
		assertNotEquals(encrypted, secretText.encrypt("gehéim"))
		listOf(encrypted.dropLast(8), "", "kein Text").forEach {
			assertEquals(it, SyncProblem.KeyStore, runBlocking { problemOf { secretText.decrypt(it) } })
		}
		assertEquals(SyncProblem.KeyStore, runBlocking { problemOf { SecretText { keys[1] }.decrypt(encrypted) } })
	}

	@Test
	fun aDamagedKeyIsReplaced() {
		var key: SecretKey? = null
		val secretText = SecretText(deleteKey = { key = KeyGenerator.getInstance("AES").generateKey() }) {
			key ?: throw UnrecoverableKeyException()
		}

		assertEquals("geheim", secretText.decrypt(secretText.encrypt("geheim")))
	}

	@Test
	fun aPasswordNobodyCanUseIsGivenBack() = runBlocking {
		start("https://example.org")
		answer("/login/v2/poll", 200 to credentials("https://example.org"))
		answer("/ocs/v2.php/cloud/user", 503 to "")
		answer("/ocs/v2.php/core/apppassword", 200 to "{}")

		assertEquals(SyncProblem.Server, problemOf { login.waitForAccount(login.start("https://example.org".toHttpUrl())) })

		assertEquals("DELETE", requests.last().method)
	}

	private fun start(server: String) =
		answer("${server.toHttpUrl().encodedPath.trimEnd('/')}/index.php/login/v2", 200 to startAnswer(server, server))

	private fun startAnswer(pollServer: String, loginServer: String) =
		"""{"poll":{"token":"t0ken","endpoint":"$pollServer/login/v2/poll"},"login":"$loginServer/login/v2/flow/abc"}"""

	private fun credentials(server: String) =
		"""{"server":"$server","loginName":"lea@example.org","appPassword":"geheim"}"""

	private fun answer(path: String, vararg codes: Pair<Int, String>) {
		answers[path] = codes.map { (code, text) -> FakeAnswer(code, text) }.toMutableList()
	}

	private suspend fun problemOf(action: suspend () -> Unit): SyncProblem? =
		(runCatching { action() }.exceptionOrNull() as? Exception)?.let(::problemOf)
}
