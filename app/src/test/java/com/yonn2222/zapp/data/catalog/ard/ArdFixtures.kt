package com.yonn2222.zapp.data.catalog.ard

import com.google.gson.Gson

fun fixtureText(name: String): String {
	val stream = ArdPage::class.java.classLoader!!.getResourceAsStream("catalog/ard/$name.json")
	return stream!!.reader().use { it.readText() }
}

fun <T> fixture(name: String, type: Class<T>): T {
	return Gson().fromJson(fixtureText(name), type)
}
