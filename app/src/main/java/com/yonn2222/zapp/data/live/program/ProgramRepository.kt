package com.yonn2222.zapp.data.live.program

import com.yonn2222.zapp.data.live.ProgramInfoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import org.joda.time.DateTime
import org.joda.time.LocalDate
import timber.log.Timber
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration

private const val MAX_NEXT_SHOWS = 5
private const val MIN_NEXT_SHOWS = 3
private const val EVENING_HOUR = 20

/** The broadcasters publish one week. */
private const val PROGRAM_DAYS = 7

/**
 * What is on now, next and on the following days. Channels without a programme get title and time
 * of the running show from the zapp backend.
 *
 * @param directory cache directory
 * @param isZdfOn false if the user has switched off ZDF, it is asked nothing then
 * @param loadZdfProgram shows of ZDF between two times, may throw
 * @param loadZdfLiveImages pictures by our channel id, may throw
 */
class ProgramRepository(
	httpClient: OkHttpClient,
	directory: File,
	private val programInfoRepository: ProgramInfoRepository,
	private val isZdfOn: () -> Boolean,
	loadZdfProgram: suspend (DateTime, DateTime) -> List<StoredShow>,
	private val loadZdfLiveImages: suspend () -> Map<String, String>,
	private val currentTime: () -> DateTime = DateTime::now,
	private val parsingContext: CoroutineContext = Dispatchers.Default,
	private val timeout: Duration = PROGRAM_TIMEOUT
) {

	private val store = ProgramDayStore(httpClient, directory, isZdfOn, loadZdfProgram, timeout, currentTime)

	/** The running show of ZDF and its picture, null if there is none. Pages ask every minute, ZDF only gets one request for a show. */
	@Volatile
	private var zdfImage: Pair<ProgramShow, String?>? = null

	/**
	 * Never throws because of a source. Channels without any data have
	 * `ChannelProgram(null, emptyList())`.
	 */
	suspend fun getPrograms(channelIds: List<String>): Map<String, ChannelProgram> = withContext(parsingContext) {
		val now = currentTime()
		val shows = loadShows(channelIds, now)
		val programs = channelIds.associateWith { toProgram(shows[it].orEmpty(), now.millis) }

		val missing = channelIds.filter { programs[it]?.current == null && !isGap(shows[it].orEmpty(), now.millis) }
		val fallbacks = loadFallbackShows(missing, now)

		programs.mapValues { (channelId, program) ->
			val current = program.current ?: fallbacks[channelId]
			program.copy(current = if (channelId == ZDF) withLiveImage(current) else current)
		}
	}

	/** @return the shows which are already stored, never loads anything */
	suspend fun getStoredShows(channelIds: List<String>): Map<String, List<ProgramShow>> = withContext(parsingContext) {
		// after midnight the next day already has the first shows of the coming morning
		val today = broadcastDay(currentTime())
		val days = listOf(today, today.plusDays(1)).mapNotNull { store.loadStored(it) }

		selectShows(channelIds, days).mapValues { (_, shows) -> shows.mapNotNull { it.toProgramShow() } }
	}

	/** Days with a programme, beginning with the current one. It lasts until the next morning. */
	fun days(): List<LocalDate> {
		val today = broadcastDay(currentTime())
		return (0 until PROGRAM_DAYS).map(today::plusDays)
	}

	/**
	 * @return all shows of the day by channel, those without a programme are missing.
	 * Null if the day can not be loaded.
	 */
	suspend fun getDay(channelIds: List<String>, date: LocalDate): Map<String, List<ProgramShow>>? {
		return withContext(parsingContext) {
			store.load(date)?.let { day ->
				selectShows(channelIds, listOf(day))
					.mapValues { (_, shows) -> shows.mapNotNull { it.toProgramShow() } }
					.filterValues { it.isNotEmpty() }
			}
		}
	}

	private fun broadcastDay(time: DateTime): LocalDate {
		return time.withZone(BROADCAST_TIME_ZONE).toLocalDateTime()
			.minusMillis(START_OF_DAY.millisOfDay)
			.toLocalDate()
	}

	private suspend fun loadShows(channelIds: List<String>, now: DateTime): Map<String, List<StoredShow>> {
		val localTime = now.withZone(BROADCAST_TIME_ZONE).toLocalDateTime()
		val broadcastDay = broadcastDay(now)
		store.deleteDaysBefore(broadcastDay)

		val days = mutableListOf(broadcastDay)

		// after midnight the calendar day already has the first shows of the coming morning
		if (localTime.toLocalDate() != broadcastDay) {
			days.add(localTime.toLocalDate())
		}

		val loadedDays = days.mapNotNull { store.load(it) }.toMutableList()
		var shows = selectShows(channelIds, loadedDays)

		val isRunningOut = shows.values.any { channelShows ->
			channelShows.isNotEmpty() && channelShows.count { it.start > now.millis } < MIN_NEXT_SHOWS
		}

		if (localTime.hourOfDay >= EVENING_HOUR && isRunningOut) {
			store.load(broadcastDay.plusDays(1))?.let { loadedDays.add(it) }
			shows = selectShows(channelIds, loadedDays)
		}

		return shows
	}

	private fun selectShows(channelIds: List<String>, days: List<StoredDay>): Map<String, List<StoredShow>> {
		return channelIds.associateWith { PROGRAM_CHANNELS[it]?.selectShows(days).orEmpty() }
	}

	private fun toProgram(shows: List<StoredShow>, now: Long): ChannelProgram {
		val current = shows.lastOrNull { it.start <= now && now < it.end }
		val next = shows.filter { it.start > now }.take(MAX_NEXT_SHOWS)

		return ChannelProgram(current?.toProgramShow(), next.mapNotNull { it.toProgramShow() })
	}

	private fun isGap(shows: List<StoredShow>, now: Long): Boolean {
		return shows.any { it.end <= now } && shows.any { it.start > now }
	}

	private fun StoredShow.toProgramShow(): ProgramShow? {
		val name = title ?: return null

		return ProgramShow(name, description, DateTime(start), DateTime(end), imageUrl)
	}

	private suspend fun loadFallbackShows(channelIds: List<String>, now: DateTime): Map<String, ProgramShow?> = coroutineScope {
		if (channelIds.isEmpty()) {
			return@coroutineScope emptyMap()
		}

		channelIds.zip(channelIds.map { async { loadBackendShow(it, now) } }.awaitAll()).toMap()
	}

	/** Not every show of ZDF has a picture in the programme, but the stream itself has one. */
	private suspend fun withLiveImage(show: ProgramShow?): ProgramShow? {
		if (show == null || show.imageUrl != null || !isZdfOn()) {
			return show
		}

		val known = zdfImage?.takeIf { it.first == show }
			?: Pair(show, httpsOrNull(loadImages()[ZDF])).also { zdfImage = it }

		return show.copy(imageUrl = known.second)
	}

	/** @return null if the backend knows no show which is still running */
	private suspend fun loadBackendShow(channelId: String, now: DateTime): ProgramShow? {
		return try {
			val show = withTimeoutOrNull(timeout) { programInfoRepository.getShow(channelId) }

			if (show == null || show.endTime?.isBefore(now) == true) {
				null
			} else {
				ProgramShow(show.title, null, show.startTime, show.endTime, null)
			}
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e, "could not load the current show of %s", channelId)
			null
		}
	}

	private suspend fun loadImages(): Map<String, String> {
		return try {
			withTimeoutOrNull(timeout) { loadZdfLiveImages() }.orEmpty()
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e, "could not load the pictures of the live streams")
			emptyMap()
		}
	}
}
