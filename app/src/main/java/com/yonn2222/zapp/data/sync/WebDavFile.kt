package com.yonn2222.zapp.data.sync

import androidx.annotation.Keep
import com.yonn2222.zapp.data.network.ServerRests
import com.yonn2222.zapp.data.network.load
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import okhttp3.ConnectionSpec
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

private const val FOLDER = "Zapp Next"
private const val FILE = "zapp-next-sync.json"

/**
 * Has room for several years of history, but should still fit into the memory of a small television. The
 * same in the iOS app, otherwise one of them could not read what the other has written.
 */
const val MAX_BYTES = 10_000_000L

/** In bytes too. From here on the page asks the user to delete something. */
const val ALMOST_TOO_LARGE = MAX_BYTES * 8 / 10

/** Why the devices are not the same now. The names are stored, so they must never change. */
@Keep
enum class SyncProblem {
	Offline,
	Certificate,
	SignIn,
	Address,
	Broken,
	Newer,
	TooLarge,
	AlmostTooLarge,

	/** The server does not say which version of the file it has sent. */
	NoVersions,
	Busy,
	Full,
	TooManyProfiles,

	/** The password could not be stored safely. */
	KeyStore,
	Server
}

class SyncException(val problem: SyncProblem, cause: Throwable? = null) : IOException("Sync failed: $problem", cause)

/** Another device has written the file since it was read, or the profiles on this one have changed. */
class ChangedMeanwhileException : IOException("The file or the profiles have changed.")

/**
 * Where the file is. The password is only sent to the host of the address.
 *
 * @param folderUrl the folder on the server in which our own one is
 * @param nextcloudUrl null for any other server
 */
class SyncAccount(val folderUrl: String, val name: String, val password: String, val nextcloudUrl: String? = null) {

	val authorization: String
		get() = Credentials.basic(name, password, Charsets.UTF_8)

	/** The address can be written in several ways. On Nextcloud it contains the user, who can have several names. */
	fun isSamePlace(other: StoredAccount): Boolean {
		val isSameFolder = comparableUrl(folderUrl) == comparableUrl(other.folderUrl)
		return isSameFolder && (name == other.name || nextcloudUrl != null || other.nextcloudUrl != null)
	}
}

private fun comparableUrl(url: String): String = url.toHttpUrl().toString().trimEnd('/')

/**
 * Only talks to servers with a valid certificate and never follows to another address, which could
 * be one that must not know the password. The server belongs to the user, so it is asked again after a refusal too.
 */
fun syncClient(client: OkHttpClient): OkHttpClient = client.newBuilder()
	.apply { interceptors().removeAll { it is ServerRests } }
	.connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
	.followRedirects(false)
	.connectTimeout(15, TimeUnit.SECONDS)
	.readTimeout(30, TimeUnit.SECONDS)
	.writeTimeout(30, TimeUnit.SECONDS)
	.callTimeout(3, TimeUnit.MINUTES)
	.build()

/**
 * @param text null if the file is still the one with the known version
 * @param version ETag of the server, needed to write the next one
 */
class RemoteFile(val text: String?, val version: String)

/** The synced file on the server of the user. */
class WebDavFile(private val client: OkHttpClient, private val account: SyncAccount) {

	private val folderUrl = account.folderUrl.toHttpUrl().newBuilder().addPathSegment(FOLDER).build()
	private val fileUrl = folderUrl.newBuilder().addPathSegment(FILE).build()

	/**
	 * @param knownVersion is not sent again if nothing has changed, null always loads the file
	 * @return null if there is no file yet
	 */
	suspend fun read(knownVersion: String? = null): RemoteFile? {
		// compressed answers have another version in front of some servers, which they do not know when writing
		val request = request().url(fileUrl).header("Accept-Encoding", "identity")
		if (knownVersion != null) {
			request.header("If-None-Match", knownVersion)
		}

		return send(request.build()) { response ->
			when {
				response.code == 404 -> null
				response.code == 304 && knownVersion != null -> RemoteFile(text = null, knownVersion)
				else -> {
					response.throwProblem()
					RemoteFile(
						text = response.readLimited(),
						version = response.header("ETag") ?: throw SyncException(SyncProblem.NoVersions)
					)
				}
			}
		}
	}

	/**
	 * @param replacedVersion of the file that was read, null if there was none
	 * @return version of the new file, null if the server does not tell
	 * @throws ChangedMeanwhileException if there is another one now
	 */
	suspend fun write(text: String, replacedVersion: String?): String? {
		val bytes = text.toByteArray()
		if (bytes.size > MAX_BYTES) {
			throw SyncException(SyncProblem.TooLarge)
		}

		val request = request().url(fileUrl).put(bytes.toRequestBody("application/json".toMediaType()))
		if (replacedVersion == null) {
			request.header("If-None-Match", "*")
		} else {
			request.header("If-Match", replacedVersion)
		}

		put(request.build())?.let { return it.version }
		createFolder()
		return (put(request.build()) ?: throw SyncException(SyncProblem.Address)).version
	}

	private class WrittenFile(val version: String?)

	suspend fun delete() = send(request().url(fileUrl).delete().build()) { response ->
		if (response.code != 404) response.throwProblem()
	}

	/** @return null if there is no folder */
	private suspend fun put(request: Request): WrittenFile? = send(request) { response ->
		when (response.code) {
			412 -> throw ChangedMeanwhileException()
			404, 409 -> null
			else -> {
				response.throwProblem()
				WrittenFile(response.header("ETag"))
			}
		}
	}

	private suspend fun createFolder() = send(request().url(folderUrl).method("MKCOL", null).build()) { response ->
		// 405: another device was faster
		if (response.code != 405) response.throwProblem()
	}

	private fun request() = Request.Builder().header("Authorization", account.authorization)

	private suspend fun <T> send(request: Request, read: (Response) -> T): T = client.sendForSync(request, read)
}

/** Tells a broken certificate from a missing connection. */
suspend fun <T> OkHttpClient.sendForSync(request: Request, read: (Response) -> T): T = try {
	load(request, read)
} catch (e: SSLHandshakeException) {
	throw SyncException(SyncProblem.Certificate, e)
} catch (e: SSLPeerUnverifiedException) {
	throw SyncException(SyncProblem.Certificate, e)
}

/** @throws SyncException if the server has refused the request */
fun Response.throwProblem() {
	if (isSuccessful) {
		return
	}

	throw SyncException(
		when (code) {
			401 -> SyncProblem.SignIn
			in 300..399, 404, 405, 409 -> SyncProblem.Address
			413 -> SyncProblem.TooLarge
			423 -> SyncProblem.Busy
			507 -> SyncProblem.Full
			else -> SyncProblem.Server
		}
	)
}

fun Response.readLimited(): String {
	val source = body?.source() ?: throw SyncException(SyncProblem.Server)
	if (source.request(MAX_BYTES + 1)) {
		throw SyncException(SyncProblem.TooLarge)
	}
	return source.readUtf8()
}
