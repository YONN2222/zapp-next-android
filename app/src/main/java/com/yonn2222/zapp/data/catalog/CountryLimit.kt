package com.yonn2222.zapp.data.catalog

import androidx.annotation.Keep

/**
 * Where a video can not be played, as far as the lists of a broadcaster tell. Codes like "DE".
 *
 * @param allowed null if the broadcaster only names a region whose countries are not known
 */
@Keep
data class CountryLimit(val allowed: Set<String>? = null, val excluded: Set<String> = emptySet()) {

	/** An unknown country is never blocked, playing still finds out. */
	fun blocks(country: String?): Boolean {
		return country != null && (country in excluded || allowed?.contains(country) == false)
	}
}
