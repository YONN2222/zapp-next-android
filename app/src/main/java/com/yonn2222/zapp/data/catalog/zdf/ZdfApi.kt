package com.yonn2222.zapp.data.catalog.zdf

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.yonn2222.zapp.data.network.loadText
import com.yonn2222.zapp.data.network.parseAnswer
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

private const val API_URL = "https://api.zdf.de"

private val gson = Gson()

/** GraphQL can answer with status 200 and only errors, so missing data is a failure. */
fun <T> parseGraphQlData(json: String, root: String, type: Class<T>): T {
	val response = parseAnswer { gson.fromJson(json, JsonObject::class.java) }
	val data = response.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
	val element = data?.get(root)?.takeIf { it.isJsonObject || it.isJsonArray }
		?: throw IOException("ZDF answered without $root.")

	return parseAnswer { gson.fromJson(element, type) }
}

fun parsePtmd(json: String): ZdfPtmd = parseAnswer { gson.fromJson(json, ZdfPtmd::class.java) }

class ZdfApi(private val httpClient: OkHttpClient) {

	private val sessions = ZdfSessionProvider(httpClient)

	/** @param variables gets the session, because some queries need values from it */
	suspend fun <T> query(
		query: String,
		root: String,
		type: Class<T>,
		variables: (ZdfSession) -> Map<String, Any?>
	): T {
		val json = sessions.withSession { session ->
			val body = gson.toJson(mapOf("query" to query, "variables" to variables(session)))
			val request = authorizedRequest("$API_URL/graphql", session.apiToken)
				.header("zdf-app-id", session.appId)
				.post(body.toRequestBody("application/json".toMediaType()))
				.build()

			httpClient.loadText(request)
		}

		return parseGraphQlData(json, root, type)
	}

	suspend fun ptmd(ptmdTemplate: String): ZdfPtmd {
		// anything else could send the token to another host
		if (!ptmdTemplate.startsWith("/")) {
			throw IOException("ZDF answered with an unexpected stream address.")
		}

		val json = sessions.withSession { session ->
			val path = ptmdTemplate.replace("{playerId}", session.playerId)

			httpClient.loadText(authorizedRequest(API_URL + path, session.videoToken).build())
		}

		return parsePtmd(json)
	}

	suspend fun homeCanonical(): String = sessions.withSession { it.homeCanonical }

	private fun authorizedRequest(url: String, token: String): Request.Builder {
		return Request.Builder()
			.url(url)
			.header("api-auth", "Bearer $token")
			.cacheControl(CacheControl.Builder().noStore().build())
	}
}
