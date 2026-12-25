package com.yonn2222.zapp.data.live.program

import android.app.Application
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import com.yonn2222.zapp.data.live.ProgramInfoRepository
import com.yonn2222.zapp.data.live.api.IZappBackendApiService
import com.yonn2222.zapp.data.live.api.model.ChannelInfo
import com.yonn2222.zapp.data.live.api.model.Show
import com.yonn2222.zapp.data.live.api.model.ShowResponse
import com.yonn2222.zapp.data.network.TooManyRequestsException
import java.io.File
import java.io.IOException
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.joda.time.DateTime
import org.joda.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ProgramRepositoryTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private var now = berlinTime("2026-12-24T06:00")
	private var isOffline = false
	private var isHanging = false
	private var timeout = PROGRAM_TIMEOUT
	private var backendShow: Show? = null
	private var zdfImages = mapOf<String, String>()
	private var imageRequests = 0
	private var isZdfRefusing = false
	private var isZdfOn = true
	private var zdfShows = emptyList<StoredShow>()
	private val requestedZdfTimes = mutableListOf<Pair<DateTime, DateTime>>()
	private val requestedDays = mutableListOf<String>()
	private val requestedBackendChannels = mutableListOf<String>()

	private val httpClient = fakeHttpClient { request ->
		val day = request.url.queryParameter("day")!!
		requestedDays.add(day)
		if (isHanging) {
			Thread.sleep(2_000)
		}
		val fixture = javaClass.getResource("/live/day_$day.json")

		if (isOffline || fixture == null) {
			FakeAnswer(500)
		} else {
			FakeAnswer(200, fixture.readText())
		}
	}

	private val backend = object : IZappBackendApiService {
		override suspend fun getShows(channelName: String): ShowResponse {
			requestedBackendChannels.add(channelName)
			val show = backendShow ?: throw IOException("backend is down")

			return ShowResponse(listOf(show))
		}

		override suspend fun getChannelInfoList(): Map<String, ChannelInfo> = emptyMap()
	}

	@Test
	fun currentAndNextShowComeFromTheProgramme() = runBlocking {
		val program = program("das_erste")

		assertEquals("Der scheinheilige Nikolaus", program.current?.title)
		assertEquals(berlinTime("2026-12-24T05:55").millis, program.current?.start?.millis)
		assertEquals(berlinTime("2026-12-24T07:05").millis, program.current?.end?.millis)
		assertTrue(program.current?.imageUrl!!.endsWith("w=900"))
		assertEquals("Shaun, das Schaf - Es ist ein Schaf entsprungen", program.next.first().title)
		assertEquals(listOf("2026-12-24"), requestedDays)
	}

	@Test
	fun storedShowsAreReadWithoutLoading() = runBlocking {
		val repository = createRepository()
		assertTrue(repository.getStoredShows(listOf("das_erste")).getValue("das_erste").isEmpty())
		assertTrue(requestedDays.isEmpty())

		repository.getPrograms(listOf("das_erste"))
		isOffline = true
		now = now.plusHours(3)

		val stored = createRepository().getStoredShows(listOf("das_erste")).getValue("das_erste")

		assertEquals("Der scheinheilige Nikolaus", stored.first { it.title.startsWith("Der") }.title)
		assertEquals(listOf("2026-12-24"), requestedDays)
	}

	@Test
	fun beforeHalfPastFiveThePreviousDayIsUsed() = runBlocking {
		now = berlinTime("2026-12-24T05:10")

		val program = program("das_erste")

		assertEquals("Brisant", program.current?.title)
		assertEquals("Elora, Cleo, Charlotte und ihr Weihnachtsmärchen", program.next.first().title)
		assertEquals(listOf("2026-12-23", "2026-12-24"), requestedDays)
	}

	@Test
	fun timeZoneOfTheDeviceDoesNotChangeTheDay() = runBlocking {
		now = DateTime.parse("2026-12-24T04:10:00Z")

		assertEquals("Brisant", program("das_erste").current?.title)
	}

	@Test
	fun gapBetweenTwoShowsHasNoCurrentShowAndNoFallback() = runBlocking {
		now = berlinTime("2026-12-24T06:50")
		backendShow = Show("Vom Backend")

		val program = program("kika")

		assertNull(program.current)
		assertEquals("Die Sendung mit dem Elefanten", program.next.first().title)
		assertEquals(5, program.next.size)
		assertEquals(emptyList<String>(), requestedBackendChannels)
	}

	@Test
	fun regionalVariantsGetTheirOwnShows() = runBlocking {
		now = berlinTime("2026-12-23T19:40")
		val channels = listOf("ndr_hh", "ndr_sh", "swr_bw", "swr_rp")

		val programs = createRepository().getPrograms(channels)

		assertEquals(
			listOf("Hamburg Journal", "Schleswig-Holstein Magazin", "SWR Aktuell Baden-Württemberg", "SWR Aktuell Rheinland-Pfalz"),
			channels.map { programs[it]?.current?.title }
		)
		assertEquals(listOf("Tagesschau", "Die Kanzlei - Weites Land"), programs["ndr_hh"]?.next?.map { it.title })
	}

	@Test
	fun channelWithoutProgrammeGetsTheShowOfTheBackend() = runBlocking {
		backendShow = Show("Frontal", startTime = "2026-12-24T05:45:00+01:00", endTime = "2026-12-24T06:30:00+01:00")
		zdfImages = mapOf("zdf" to "https://example.org/zdf.jpg")

		val program = program("zdf")

		assertEquals("Frontal", program.current?.title)
		assertEquals(berlinTime("2026-12-24T06:30").millis, program.current?.end?.millis)
		assertEquals("https://example.org/zdf.jpg", program.current?.imageUrl)
		assertEquals(emptyList<ProgramShow>(), program.next)
	}

	@Test
	fun pictureWithoutHttpsIsDropped() = runBlocking {
		backendShow = Show("Frontal")
		zdfImages = mapOf("zdf" to "http://example.org/zdf.jpg")

		assertNull(program("zdf").current?.imageUrl)
	}

	@Test
	fun outdatedShowOfTheBackendIsNotShown() = runBlocking {
		backendShow = Show("Von gestern", startTime = "2026-12-23T20:00:00+01:00", endTime = "2026-12-23T21:00:00+01:00")

		assertNull(program("zdf").current)
	}

	@Test
	fun failingBackendLeavesTheChannelEmptyWithoutHarmingOthers() = runBlocking {
		val programs = createRepository().getPrograms(listOf("zdf", "das_erste"))

		assertEquals(ChannelProgram(null, emptyList()), programs["zdf"])
		assertEquals("Der scheinheilige Nikolaus", programs["das_erste"]?.current?.title)
	}

	@Test
	fun failingProgrammeFallsBackToTheBackend() = runBlocking {
		isOffline = true
		backendShow = Show("Vom Backend")

		assertEquals("Vom Backend", program("das_erste").current?.title)
	}

	@Test
	fun dayIsLoadedAgainAfterOneHourOnly() = runBlocking {
		val repository = createRepository()

		repository.getPrograms(listOf("das_erste"))
		now = now.plusMinutes(59)
		repository.getPrograms(listOf("das_erste"))
		assertEquals(1, requestedDays.size)

		now = now.plusMinutes(1)
		repository.getPrograms(listOf("das_erste"))
		assertEquals(2, requestedDays.size)
	}

	@Test
	fun parallelCallersShareOneRequest() = runBlocking {
		val repository = createRepository()

		List(5) { async { repository.getPrograms(listOf("das_erste")) } }.awaitAll()

		assertEquals(listOf("2026-12-24"), requestedDays)
	}

	@Test
	fun programmeOnDiskIsUsedWhenOffline() = runBlocking {
		program("das_erste")
		isOffline = true
		now = now.plusHours(2)

		assertEquals("Hänsel und Gretel", createRepository().getPrograms(listOf("das_erste"))["das_erste"]?.next?.first()?.title)
		assertEquals(2, requestedDays.size)
	}

	@Test
	fun filesOfOlderDaysAreDeleted() = runBlocking {
		now = berlinTime("2026-12-24T05:10")
		program("das_erste")
		assertEquals(2, savedFiles().size)

		now = berlinTime("2026-12-24T06:00")
		program("das_erste")

		assertEquals(1, savedFiles().size)
		assertTrue(savedFiles().single().startsWith("program_2026-12-24_"))
	}

	@Test
	fun nextDayIsLoadedInTheEveningOnly() = runBlocking {
		now = berlinTime("2026-12-24T19:59")
		program("das_erste")
		assertEquals(listOf("2026-12-24"), requestedDays)

		now = berlinTime("2026-12-24T21:00")
		program("das_erste")

		assertEquals(listOf("2026-12-24", "2026-12-24", "2026-12-25"), requestedDays)
	}

	@Test
	fun showsOfTheNextDayFollowInTheEvening() = runBlocking {
		now = berlinTime("2026-12-23T21:50")

		val next = program("ndr_hh").next

		assertEquals("DAS! Rote Sofa", next.first().title)
		assertEquals(4, next.size)
	}

	@Test
	fun swrShowListedForOneRegionRunsInBoth() = runBlocking {
		now = berlinTime("2026-12-25T04:40")

		val channels = listOf("swr_bw", "swr_rp")
		val programs = createRepository().getPrograms(channels)

		channels.forEach {
			assertEquals("Weihnachten mit \"Hannes und der Bürgermeister\"", programs[it]?.current?.title)
		}
	}

	@Test
	fun hangingServerDoesNotHoldBackTheStoredDay() = runBlocking {
		program("das_erste")
		now = now.plusHours(2)
		isHanging = true
		timeout = 100.milliseconds

		assertEquals("Hänsel und Gretel", program("das_erste").next.first().title)
	}

	@Test
	fun zdfHasItsOwnProgrammeAndThePictureOfTheStream() = runBlocking {
		zdfShows = listOf(zdfShow("Frontal", "05:45", "06:30"), zdfShow("Terra X", "06:30", "07:15"))
		zdfImages = mapOf("zdf" to "https://example.org/zdf.jpg")

		val program = program("zdf")

		assertEquals("Frontal", program.current?.title)
		assertEquals("https://example.org/zdf.jpg", program.current?.imageUrl)
		assertEquals(listOf("Terra X"), program.next.map { it.title })
		assertEquals(emptyList<String>(), requestedBackendChannels)

		val (from, to) = requestedZdfTimes.single()
		assertEquals(berlinTime("2026-12-24T05:30").millis, from.millis)
		assertEquals(berlinTime("2026-12-25T05:30").millis, to.millis)
	}

	@Test
	fun aRefusalOfZdfKeepsTheStoredProgrammeAndIsNotAnsweredWithMoreRequests() = runBlocking {
		zdfShows = listOf(zdfShow("Frontal", "05:45", "06:30"), zdfShow("Terra X", "06:30", "23:15"))
		val repository = createRepository()
		repository.getPrograms(listOf("zdf"))

		isZdfRefusing = true
		imageRequests = 0
		now = now.plusHours(1)
		val titles = (1..5).map {
			now = now.plusMinutes(1)
			repository.getPrograms(listOf("zdf")).getValue("zdf").current?.title
		}

		assertEquals(List(5) { "Terra X" }, titles)
		assertEquals("the hourly one for the day", 2, requestedZdfTimes.size)
		assertEquals(1, imageRequests)
	}

	@Test
	fun zdfIsAskedNothingWhileItIsSwitchedOff() = runBlocking {
		zdfShows = listOf(zdfShow("Frontal", "05:45", "06:30"))
		backendShow = Show("Vom Backend")
		isZdfOn = false
		val repository = createRepository()

		repository.getPrograms(listOf("zdf", "das_erste"))
		assertEquals(0, requestedZdfTimes.size)
		assertEquals(0, imageRequests)

		isZdfOn = true
		assertEquals("Frontal", repository.getPrograms(listOf("zdf")).getValue("zdf").current?.title)
		assertEquals(1, requestedZdfTimes.size)
	}

	@Test
	fun aWholeDayContainsOnlyChannelsWithProgramme() = runBlocking {
		now = berlinTime("2026-12-24T02:00")
		val repository = createRepository()

		// before half past five it is still the day before
		assertEquals(LocalDate(2026, 12, 23), repository.days().first())
		assertEquals(7, repository.days().size)

		val day = repository.getDay(listOf("das_erste", "zdf"), LocalDate(2026, 12, 24))

		assertEquals(setOf("das_erste"), day?.keys)
		assertTrue(day!!.getValue("das_erste").any { it.title == "Der scheinheilige Nikolaus" })
		assertNull(repository.getDay(listOf("das_erste"), LocalDate(2027, 1, 20)))
	}

	private fun zdfShow(title: String, start: String, end: String) = StoredShow(
		channelId = "ZDF",
		title = title,
		description = null,
		start = berlinTime("2026-12-24T$start").millis,
		end = berlinTime("2026-12-24T$end").millis,
		imageUrl = null
	)

	private suspend fun program(channelId: String): ChannelProgram {
		return createRepository().getPrograms(listOf(channelId)).getValue(channelId)
	}

	private fun createRepository(): ProgramRepository {
		return ProgramRepository(
			httpClient,
			temporaryFolder.root,
			ProgramInfoRepository(backend),
			{ isZdfOn },
			{ from, to ->
				requestedZdfTimes.add(from to to)
				if (isZdfRefusing) throw TooManyRequestsException() else zdfShows
			},
			{
				imageRequests++
				if (isZdfRefusing) throw TooManyRequestsException() else zdfImages
			},
			{ now },
			EmptyCoroutineContext,
			timeout
		)
	}

	private fun savedFiles(): List<String> {
		return temporaryFolder.root.listFiles().orEmpty().map(File::getName)
	}

	private fun berlinTime(time: String): DateTime {
		return DateTime.parse("$time:00+01:00")
	}
}
