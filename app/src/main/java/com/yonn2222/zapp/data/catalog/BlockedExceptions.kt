package com.yonn2222.zapp.data.catalog

import org.joda.time.LocalTime
import java.io.IOException

class GeoBlockedException : IOException("Video is not available in this country.")

/** @param availableFrom time of day in Germany from which on the video can be played */
class AgeBlockedException(val availableFrom: LocalTime) :
	IOException("Video is only available from $availableFrom.")

/** Its server has refused requests and is left alone for a while, see [com.yonn2222.zapp.data.network.ServerRests]. */
class BroadcasterRestsException(val broadcaster: Broadcaster) : IOException("$broadcaster is not answering right now.")

/** @param age rating of the video, null if the source does not tell it */
fun availableFromForAge(age: Int?): LocalTime {
	return when {
		age == null -> LocalTime(22, 0)
		age >= 18 -> LocalTime(23, 0)
		age >= 16 -> LocalTime(22, 0)
		else -> LocalTime(20, 0)
	}
}
