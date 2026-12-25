package com.yonn2222.zapp.data.catalog.united

import com.yonn2222.zapp.data.catalog.Broadcaster

/** The same video at one broadcaster, as far as it matters for the choice between several. */
data class VideoOffer(
	val broadcaster: Broadcaster,
	val hasPreferredLanguage: Boolean,

	/** The video is from one of its own channels, others can only be allowed to show it. */
	val isFromOwnChannel: Boolean,

	/** Has a stream or a file in high quality. */
	val hasHighQuality: Boolean
)

/**
 * The first one is played, the others follow if it fails.
 *
 * @param offers without those that are blocked
 * @param chosen what the user has chosen for this series
 * @param order [com.yonn2222.zapp.data.catalog.ChannelFilter.broadcasters]
 */
fun bestOffersFirst(offers: List<VideoOffer>, chosen: Broadcaster?, order: List<Broadcaster>): List<VideoOffer> {
	return offers.sortedWith(
		// false comes before true
		compareBy(
			{ it.broadcaster != chosen },
			{ !it.hasPreferredLanguage },
			{ !it.isFromOwnChannel },
			{ !it.hasHighQuality },
			{ if (it.broadcaster in order) order.indexOf(it.broadcaster) else order.size }
		)
	)
}
