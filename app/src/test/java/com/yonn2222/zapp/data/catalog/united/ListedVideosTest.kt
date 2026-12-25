package com.yonn2222.zapp.data.catalog.united

import android.app.Application
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.BroadcasterRestsException
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.CountryLimit
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.ItemCache
import com.yonn2222.zapp.data.catalog.availableFromForAge
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testChannelTable
import com.yonn2222.zapp.data.catalog.testListedVideos
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.network.HttpStatusException
import com.yonn2222.zapp.data.network.TooManyRequestsException
import com.yonn2222.zapp.data.settings.Setting
import java.io.File
import java.io.IOException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val LISTED_URL = "https://a.test/MDR-0.mp4"

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ListedVideosTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private val ard = FakeCatalogSource(Broadcaster.Ard)
	private val zdf = FakeCatalogSource(Broadcaster.Zdf)
	private var requests = 0

	private fun united(
		filter: ChannelFilter = everyChannel,
		country: String? = "DE",
		list: () -> List<MediathekShow> = { listedWilmas }
	): UnitedCatalog {
		val sources = listOf(ard, zdf)
		val catalog = CatalogRepository(sources, testRowGroups, HomeRowsFile(temporaryFolder.root), { filter })
		val listedVideos = testListedVideos(catalog, filter, country) {
			requests++
			list()
		}
		return UnitedCatalog(
			catalog, sources, { filter }, ItemCache(File(temporaryFolder.root, "offers.json")), listedVideos, Setting(emptyMap(), ::emptyMap) {}
		)
	}

	private suspend fun UnitedCatalog.errorOf(item: CatalogItem) = runCatching { loadBest(listOf(item)) }.exceptionOrNull()

	@Test
	fun aVideoThatIsGonePlaysAndTheListIsAskedOnce() = runBlocking {
		zdf.videoError = HttpStatusException(404)
		val united = united()

		listOf(united.loadBest(listOf(wilma)), united.loadForDownload(wilma)).forEach { show ->
			assertEquals(LISTED_URL, show.videoUrl)
			assertEquals(listOf(wilma.libraryId, wilma.title, "ARD"), listOf(show.apiId, show.title, show.channel))
		}
		assertEquals(1, requests)
	}

	@Test
	fun aBroadcasterThatNeverAnswersIsReplaced() = runTest {
		zdf.beforeVideo = { awaitCancellation() }

		assertEquals(LISTED_URL, united().loadBest(listOf(wilma)).videoUrl)
	}

	@Test
	fun anAnswerWithoutAnythingToStoreIsReplacedIfThisBuildStores() = runBlocking {
		zdf.videoUrl = "https://example.com/only-to-watch.csmil"

		assertEquals(if (BuildConfig.DOWNLOADS_ENABLED) LISTED_URL else zdf.videoUrl, united().loadBest(listOf(wilma)).videoUrl)
	}

	@Test
	fun theListIsNotAskedWhileABroadcasterHasTheVideo() = runBlocking {
		zdf.videoError = IOException()
		val atArd = wilma.copy(id = "a", source = Broadcaster.Ard)

		assertEquals("ard:a", united().loadBest(listOf(wilma, atArd)).apiId)
		assertEquals(0, requests)
	}

	/** The original app has no such filter. */
	@Test
	fun anAdultProfileGetsWhatIsBlockedByTheTimeOfDay() = runBlocking {
		for (age in listOf(12, 16, 18)) {
			zdf.videoError = AgeBlockedException(availableFromForAge(age))
			val show = united().loadBest(listOf(wilma.copy(minimumAge = age)))

			assertEquals(LISTED_URL, show.videoUrl)
			assertEquals(age, show.minimumAge)
		}
	}

	@Test
	fun aKidsProfileNeverGetsThere() = runBlocking {
		val united = united(ChannelFilter(testChannelTable, isForKids = true))

		for (age in listOf(null, 6, 12, 16, 18)) {
			var isBroadcasterAsked = false
			zdf.beforeVideo = { isBroadcasterAsked = true }
			zdf.videoError = AgeBlockedException(availableFromForAge(age))

			assertTrue("$age", united.errorOf(wilma.copy(minimumAge = age)) is IOException)
			// the limit of the profile comes first
			assertEquals("$age", age == null || age < 12, isBroadcasterAsked)
		}
		assertEquals(0, requests)
	}

	@Test
	fun blockedCountriesAndServersThatRestAreLeftAlone() = runBlocking {
		val refusals = listOf(
			GeoBlockedException() to GeoBlockedException::class,
			TooManyRequestsException() to BroadcasterRestsException::class,
			HttpStatusException(451) to HttpStatusException::class
		)
		for ((refusal, expected) in refusals) {
			zdf.videoError = refusal
			assertEquals(expected, united().errorOf(wilma)!!::class)
		}

		// the list of the broadcaster names countries, the broadcaster itself has not answered
		zdf.videoError = IOException()
		val limited = wilma.copy(countryLimit = CountryLimit(allowed = setOf("DE")))
		assertTrue(united(country = "US").errorOf(limited) is IOException)
		assertTrue(united(country = null).errorOf(limited) is IOException)
		assertEquals(0, requests)
		assertEquals(LISTED_URL, united().loadBest(listOf(limited)).videoUrl)
	}

	@Test
	fun withoutAMatchTheMessageOfTheBroadcasterStays() = runBlocking {
		zdf.videoError = AgeBlockedException(availableFromForAge(16))
		assertTrue(united { emptyList() }.errorOf(wilma) is AgeBlockedException)

		// a list that does not answer is asked again
		val failing = united { throw IOException() }
		repeat(2) { assertTrue(failing.errorOf(wilma) is AgeBlockedException) }
		assertEquals(3, requests)
	}
}
