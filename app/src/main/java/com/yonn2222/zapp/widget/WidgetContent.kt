package com.yonn2222.zapp.widget

import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.live.ChosenRegions
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.live.filterChannels
import com.yonn2222.zapp.data.live.program.ProgramShow
import com.yonn2222.zapp.data.settings.LiveFilter
import org.joda.time.DateTime
import org.joda.time.Duration

private const val MAX_STARTED = 2
private const val MAX_CHANNELS = 3

/** A widget does not change more often than this. */
private val SHORTEST_PAUSE = Duration.standardMinutes(15)

data class StartedTile(
	val id: String,
	val title: String,
	val remainingMinutes: Int,
	/** Between 0 and 1. */
	val progress: Float,
	val imageUrl: String?
)

/** @param title null if the programme is not known */
data class ChannelLine(val id: String, val name: String, val title: String?, val end: DateTime?)

/** @param shows started and not finished by the active profile, the last watched first */
fun startedTiles(shows: List<PersistedMediathekShow>): List<StartedTile> {
	return shows
		.take(MAX_STARTED)
		.map {
			val video = it.mediathekShow
			StartedTile(video.apiId, video.topic.trim().ifEmpty { video.title }, it.remainingMinutes, it.progress, video.imageUrl)
		}
}

/**
 * The first channels as the live page shows them under "Alle".
 *
 * @param channels those the active profile may see, in the order of the user
 */
fun widgetChannels(channels: List<ChannelModel>, regions: Set<String>): List<ChannelModel> {
	return filterChannels(channels, LiveFilter.All, emptySet(), ChosenRegions(regions))
		.take(MAX_CHANNELS)
}

/** @param shows stored programme by channel id */
fun channelLines(channels: List<ChannelModel>, shows: Map<String, List<ProgramShow>>, now: DateTime): List<ChannelLine> {
	return channels.map { channel ->
		val current = shows[channel.id].orEmpty().lastOrNull {
			it.start != null && it.end != null && !now.isBefore(it.start) && now.isBefore(it.end)
		}
		ChannelLine(channel.id, channel.name, current?.title, current?.end)
	}
}

/** @return when a show of these channels ends or starts, null if nothing is known */
fun nextChange(channels: List<ChannelModel>, shows: Map<String, List<ProgramShow>>, now: DateTime): DateTime? {
	val next = channels
		.flatMap { shows[it.id].orEmpty() }
		.flatMap { listOfNotNull(it.start, it.end) }
		.filter { it.isAfter(now) }
		.minByOrNull { it.millis }
		?: return null

	val earliest = now.plus(SHORTEST_PAUSE)
	return if (next.isBefore(earliest)) earliest else next
}
