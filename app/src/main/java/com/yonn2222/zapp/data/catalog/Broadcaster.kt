package com.yonn2222.zapp.data.catalog

import androidx.annotation.Keep

/** Origin of catalog items. Their order on a page is [ChannelFilter.broadcasters]. */
@Keep
enum class Broadcaster {
	Ard,
	Zdf,
	Arte,
	Srf,
	Orf,
	Phoenix,
	Dw;

	/** Used for ids in the library and names of cache files, so it must never change. */
	val key = name.lowercase()

	/** As the broadcaster writes it. */
	val displayName: String
		get() = if (this == Phoenix) key else name.uppercase()
}
