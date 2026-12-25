package com.yonn2222.zapp.data.live.program

import com.google.gson.Gson
import com.yonn2222.zapp.data.catalog.zdf.ZDF_CHANNEL
import com.yonn2222.zapp.data.network.loadText
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import org.joda.time.LocalDate
import org.joda.time.LocalTime
import timber.log.Timber
import java.io.File
import java.io.IOException

/** A broadcast day starts at about this time. */
internal val START_OF_DAY = LocalTime(5, 30)
internal val BROADCAST_TIME_ZONE = DateTimeZone.forID("Europe/Berlin")

private const val API_URL = "https://programm-api.ard.de/program/api/program?day="

private const val REFRESH_AFTER_MILLIS = 60 * 60 * 1000L
private const val RETRY_AFTER_MILLIS = 60 * 1000L

/** A server that does not answer must not hold back the page. */
internal val PROGRAM_TIMEOUT = 10.seconds

/**
 * Loads the programme of single days, from memory, disk or network.
 *
 * @param loadZdfProgram shows between two times, ZDF is not part of the ARD programme
 */
internal class ProgramDayStore(
	private val httpClient: OkHttpClient,
	directory: File,
	private val isZdfOn: () -> Boolean,
	private val loadZdfProgram: suspend (DateTime, DateTime) -> List<StoredShow>,
	private val timeout: Duration,
	private val currentTime: () -> DateTime
) {

	private val gson = Gson()
	private val file = ProgramDayFile(directory)

	// guards the maps and the files and lets parallel callers share one request
	private val mutex = Mutex()
	private val days = mutableMapOf<LocalDate, StoredDay>()
	private val failedAt = mutableMapOf<LocalDate, Long>()

	/**
	 * Parses in the context of the caller.
	 *
	 * @return the last loaded state if the server cannot be reached, null if there is none
	 */
	suspend fun load(date: LocalDate): StoredDay? = mutex.withLock {
		val cached = stored(date)

		val isZdfMissing = isZdfOn() && cached?.channels?.containsKey(ZDF_CHANNEL) == false
		val isFresh = isYoungerThan(cached?.loadedAt, REFRESH_AFTER_MILLIS) && !isZdfMissing

		if (isFresh || isYoungerThan(failedAt[date], RETRY_AFTER_MILLIS)) {
			return@withLock cached
		}

		try {
			val day = withTimeoutOrNull(timeout) { download(date, cached) } ?: throw IOException("No answer in time.")
			days[date] = day
			withContext(Dispatchers.IO) { file.write(date, day) }
			day
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e, "could not load the programme of %s", date)
			failedAt[date] = currentTime().millis
			cached
		}
	}

	/** @return what is in memory or on disk, however old it is */
	suspend fun loadStored(date: LocalDate): StoredDay? = mutex.withLock { stored(date) }

	private suspend fun stored(date: LocalDate): StoredDay? {
		return days[date] ?: withContext(Dispatchers.IO) { file.read(date) }?.also { days[date] = it }
	}

	suspend fun deleteDaysBefore(date: LocalDate) = mutex.withLock {
		days.keys.removeAll { it.isBefore(date) }
		withContext(Dispatchers.IO) { file.deleteDaysBefore(date) }
	}

	private suspend fun download(date: LocalDate, cached: StoredDay?): StoredDay = coroutineScope {
		val zdfShows = async { loadZdfShows(date) }
		val request = Request.Builder().url(API_URL + date).build()
		val json = httpClient.loadText(request)
		val day = gson.fromJson(json, ApiDay::class.java)?.toStoredDay(currentTime().millis)

		if (day?.channels.isNullOrEmpty()) {
			throw IOException("Answer contains no programme.")
		}

		val shows = zdfShows.await() ?: cached?.channels?.get(ZDF_CHANNEL)
		if (shows == null && !isZdfOn()) {
			// without an entry for ZDF the day is loaded again as soon as it is switched on
			return@coroutineScope day
		}

		day.copy(channels = day.channels.orEmpty() + (ZDF_CHANNEL to shows.orEmpty()))
	}

	/**
	 * A problem of ZDF must not cost the programme of all others, also not by waiting too long.
	 *
	 * @return null if ZDF can not be reached or is switched off
	 */
	private suspend fun loadZdfShows(date: LocalDate): List<StoredShow>? {
		if (!isZdfOn()) {
			return null
		}

		val start = date.toDateTime(START_OF_DAY, BROADCAST_TIME_ZONE)

		return try {
			withTimeoutOrNull(timeout / 2) { loadZdfProgram(start, start.plusDays(1)) }
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e, "could not load the programme of ZDF")
			null
		}
	}

	/** A time in the future, after the clock was changed, does not count. */
	private fun isYoungerThan(time: Long?, millis: Long): Boolean {
		return time != null && currentTime().millis - time in 0 until millis
	}
}
