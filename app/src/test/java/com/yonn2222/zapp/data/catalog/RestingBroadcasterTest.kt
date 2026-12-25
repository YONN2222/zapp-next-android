package com.yonn2222.zapp.data.catalog

import android.app.Application
import com.yonn2222.zapp.data.catalog.ard.ArdSource
import com.yonn2222.zapp.data.network.ServerRests
import com.yonn2222.zapp.data.network.TooManyRequestsException
import com.yonn2222.zapp.data.network.withRests
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val GATEWAY = "https://api.ardmediathek.de/page-gateway"

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class RestingBroadcasterTest {

	@get:Rule
	val folder = TemporaryFolder()

	private var now = 0L
	private var isRefusing = false
	private var title = "old"
	private val requests = CopyOnWriteArrayList<String>()

	private val client = fakeHttpClient { request ->
		val id = request.url.pathSegments.last()
		requests.add(id)
		val widgets = (1..4).map { """{"id":"w$it","title":"Row $it","type":"gridlist","links":{"self":{"href":"$GATEWAY/widgets/w$it"}}}""" }
		val teaser = """{"mediumTitle":"$title","duration":5400,"type":"ondemand","links":{"target":{"id":"$id","href":"$GATEWAY/pages/x"}}}"""

		when {
			"pages" in request.url.pathSegments -> FakeAnswer(200, """{"widgets":$widgets}""")
			// the page and one of its rows are answered, then it was too much
			isRefusing && id != "w1" -> FakeAnswer(429)
			else -> FakeAnswer(200, """{"teasers":[$teaser]}""")
		}
	}.withRests(ServerRests { now })

	private val ard = ArdSource(client, testRowGroups)
	private val zdf = FakeCatalogSource(Broadcaster.Zdf).apply { rows = listOf(row("1")) }
	private val repository by lazy {
		CatalogRepository(listOf(ard, zdf), testRowGroups, HomeRowsFile(folder.root), { everyChannel }, currentMillis = { now })
	}

	@Test
	fun storedRowsAndOtherBroadcastersAreShownAndNobodyAsksDuringTheRest() = runBlocking {
		assertEquals(List(4) { "old" } + "Title 1", titlesOfHome())

		now += 1.hours.inWholeMilliseconds
		isRefusing = true
		title = "new"
		// the row that was answered does not replace the four stored ones
		assertEquals(List(4) { "old" } + "Title 1", titlesOfHome())

		requests.clear()
		now += 15.seconds.inWholeMilliseconds - 1
		assertEquals(List(4) { "old" } + "Title 1", titlesOfHome())
		assertThrows(TooManyRequestsException::class.java) { runBlocking { ard.search("maus") } }
		assertEquals(emptyList<String>(), requests)

		now++
		isRefusing = false
		assertEquals(List(4) { "new" } + "Title 1", titlesOfHome())
	}

	@Test
	fun aVideoSaysWhoseServerRests() = runBlocking {
		zdf.videoError = TooManyRequestsException()

		val error = assertThrows(BroadcasterRestsException::class.java) { runBlocking { repository.loadVideo(zdf.item("a")) } }

		assertEquals(Broadcaster.Zdf, error.broadcaster)
	}

	private suspend fun titlesOfHome(): List<String> =
		repository.loadPage(CatalogPage.Home).last().flatMap { row -> row.items.map { it.title } }
}
