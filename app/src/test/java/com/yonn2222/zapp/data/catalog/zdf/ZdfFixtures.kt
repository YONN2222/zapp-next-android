package com.yonn2222.zapp.data.catalog.zdf

fun fixture(name: String): String {
	return checkNotNull(object {}.javaClass.getResource("/catalog/zdf/$name.json")).readText()
}

fun <T> graphQlFixture(name: String, root: String, type: Class<T>): T {
	return parseGraphQlData(fixture(name), root, type)
}

/** Home page like the real one, where the values are part of a script with escaped quotes. */
fun homeHtml(token: String = "made-up-api-token", expiresAt: String = "2999-01-01T10:00:00Z"): String {
	val values = """{"videoToken":{"apiToken":"made-up-video-token","expiresAt":"2999-01-02T10:00:00Z"},""" +
		""""appToken":{"apiToken":"$token","expiresAt":"$expiresAt"},""" +
		""""contentAggregator":{"appId":"ffw-mt-web-00000000"},"other":{"appId":"zdf-web-00000000"},""" +
		""""ptmdPlayerId":"ngplayer_2_5","collection":{"canonical":"made-up-startseite"}}"""

	return "<script>self.__next_f.push([1,\"" + values.replace("\"", "\\\"") + "\"])</script>"
}
