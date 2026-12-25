package com.yonn2222.zapp.data.sync

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** Pages of Nextcloud, somebody can have copied the address of one of them. */
private val pageOfNextcloud = Regex("/(index\\.php|apps|login|s)(/.*)?$")

/**
 * @param loginUrl page on which the user signs in
 * @param token only known to this app and the server
 */
class LoginSession(val loginUrl: String, val address: HttpUrl, val pollUrl: HttpUrl, val token: String)

/** @return null if it is no address or not a safe one, "cloud.example.org" is enough */
fun parseAddress(text: String): HttpUrl? {
	val address = text.trim()
	val url = if ("://" in address) address else "https://$address"

	return url.toHttpUrlOrNull()
		?.takeIf { it.isHttps }
		?.newBuilder()?.username("")?.password("")?.query(null)?.fragment(null)?.build()
}

/**
 * Login Flow v2 of Nextcloud: the user signs in on a page of the server, and the app only gets a password
 * of its own. See https://docs.nextcloud.com/server/latest/developer_manual/client_apis/LoginFlow
 */
class NextcloudLogin(
	private val client: OkHttpClient,
	private val timeBetweenQuestions: Duration = 2.seconds,
	/** The server forgets the sign-in after this time. */
	private val longestWait: Duration = 20.minutes
) {

	suspend fun start(address: HttpUrl): LoginSession {
		val server = address.newBuilder().encodedPath(address.encodedPath.replace(pageOfNextcloud, "/")).build()
		val request = Request.Builder().url(server.below("index.php/login/v2")).post(FormBody.Builder().build()).build()
		val answer = loadJson(request) ?: throw SyncException(SyncProblem.Address)
		val poll = answer["poll"] as? JsonObject
		val token = poll?.text("token")

		val pollUrl = poll?.text("endpoint")?.let { sameHost(it, server) }
		// the page can belong to another service for signing in, but it has to be a safe one
		val loginUrl = answer.text("login")?.toHttpUrlOrNull()?.takeIf { it.isHttps }
		if (token == null || pollUrl == null || loginUrl == null) {
			throw SyncException(SyncProblem.Address)
		}
		return LoginSession(loginUrl.toString(), server, pollUrl, token)
	}

	/** @return null if the user has not signed in for a long time */
	suspend fun waitForAccount(session: LoginSession): SyncAccount? = withTimeoutOrNull(longestWait) {
		val request = Request.Builder().url(session.pollUrl)
			.post(FormBody.Builder().add("token", session.token).build())
			.build()
		var answer: JsonObject? = null

		while (answer == null) {
			delay(timeBetweenQuestions)
			answer = try {
				loadJson(request)
			} catch (e: IOException) {
				// the device can be offline for a moment while the browser is open, and the server busy
				if (problemOf(e) in listOf(SyncProblem.Offline, SyncProblem.Server)) null else throw e
			}
		}
		toAccount(answer, session.address)
	}

	/** Makes the password useless. It does not matter if that fails, the user can do it in the cloud too. */
	suspend fun signOut(account: SyncAccount) {
		val server = account.nextcloudUrl?.toHttpUrlOrNull() ?: return

		try {
			client.sendForSync(ocsRequest(server, "ocs/v2.php/core/apppassword", account).delete().build()) {}
		} catch (_: IOException) {
		}
	}

	private suspend fun toAccount(answer: JsonObject, address: HttpUrl): SyncAccount {
		val server = answer.text("server")?.let { sameHost(it, address) }
		val name = answer.text("loginName")
		val password = answer.text("appPassword")
		if (server == null || name == null || password == null) {
			throw SyncException(SyncProblem.Address)
		}

		// the folder has the id of the user, who can also sign in with a mail address
		val account = SyncAccount(server.toString(), name, password, server.toString())
		val userId = try {
			loadUserId(server, account)
		} catch (e: IOException) {
			signOut(account)
			throw e
		}
		val folder = server.below("remote.php/dav/files").newBuilder().addPathSegment(userId).build()
		return SyncAccount(folder.toString(), name, password, server.toString())
	}

	private suspend fun loadUserId(server: HttpUrl, account: SyncAccount): String {
		val answer = loadJson(ocsRequest(server, "ocs/v2.php/cloud/user?format=json", account).build())
		val data = (answer?.get("ocs") as? JsonObject)?.get("data") as? JsonObject

		return data?.text("id") ?: throw SyncException(SyncProblem.Address)
	}

	private fun ocsRequest(server: HttpUrl, path: String, account: SyncAccount) = Request.Builder()
		.url(server.below(path))
		.header("Authorization", account.authorization)
		.header("OCS-APIRequest", "true")

	/** @return null if there is nothing (yet) */
	private suspend fun loadJson(request: Request): JsonObject? = client.sendForSync(request) { response ->
		if (response.code == 404) {
			null
		} else {
			response.throwProblem()
			try {
				JsonParser.parseString(response.readLimited()).asJsonObject
			} catch (e: RuntimeException) {
				// for example the web page of something else
				throw SyncException(SyncProblem.Address, e)
			}
		}
	}

	/** Whoever answers for the server must not be able to send the password or the token somewhere else. */
	private fun sameHost(url: String, server: HttpUrl): HttpUrl? {
		return url.toHttpUrlOrNull()?.takeIf { it.isHttps && it.host == server.host && it.port == server.port }
	}

	private fun HttpUrl.below(path: String): HttpUrl {
		// without a slash at the end the last folder would be replaced
		val folder = if (encodedPath.endsWith("/")) this else newBuilder().addPathSegment("").build()
		return folder.resolve(path)!!
	}
}
