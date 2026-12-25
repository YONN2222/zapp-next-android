package com.yonn2222.zapp.data.catalog.united

import com.google.gson.Gson
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.testChannelTable
import com.yonn2222.zapp.data.library.MediathekShow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

private const val FIRST_DAY = 1_792_793_100
private const val SECONDS_PER_DAY = 86_400

/** An entry of the list of MediathekViewWeb. */
fun listed(
	channel: String, topic: String, title: String, seconds: Int?, day: Int = 0,
	address: String = "https://a.test/$channel-$day.mp4", isHd: Boolean = true
) = MediathekShow(
	apiId = "$channel $title $day",
	topic = topic,
	title = title,
	channel = channel,
	timestamp = FIRST_DAY + day * SECONDS_PER_DAY,
	duration = seconds?.toString(),
	videoUrl = address,
	videoUrlHd = if (isHd) "https://a.test/$channel-$day-hd.mp4" else ""
)

val wilma = CatalogItem(
	"page-video-ard-wilma-will-mehr-102", Broadcaster.Zdf, CatalogItemKind.Video, "Wilma will mehr", channel = "ARD", durationSeconds = 5338
)

val listedWilmas = listOf(
	listed("MDR", "Wilma will mehr", "Wilma will mehr (Audiodeskription)", 5338),
	listed("MDR", "Wilma will mehr", "Wilma will mehr", 5338),
	listed("MDR", "Wilma will mehr", "Wilma will mehr (Englisch)", 5338)
)

/** The entries are shortened real ones of 25.12.2026. */
class ListMatchTest {

	private fun match(item: CatalogItem, series: String? = null) = ListMatch(listOf(item), series, testChannelTable)

	private fun film(title: String, seconds: Int) =
		CatalogItem("1", Broadcaster.Ard, CatalogItemKind.Video, title, channel = "ARD", durationSeconds = seconds)

	private fun episode(title: String, series: String, number: Int?, seconds: Int, season: String? = null, channel: String = "MDR") =
		CatalogItem(
			"1", Broadcaster.Ard, CatalogItemKind.Video, title, subtitle = series, channel = channel, durationSeconds = seconds,
			seriesId = "ard:s", seasonTitle = season, episodeNumber = number
		)

	@Test
	fun filmsNeedTitleLengthBroadcasterAndASecureFile() {
		assertEquals(listedWilmas[1], match(wilma).best(listedWilmas))

		listOf(
			listed("MDR", "Film", "Wilma will mehr", 5338 + 121),
			listed("MDR", "Film", "Wilma will mehr", null),
			listed("ARTE.DE", "Film", "Wilma will mehr", 5338),
			listed("Unbekannt", "Film", "Wilma will mehr", 5338),
			listed("MDR", "Film", "Wilma will mehr als das", 5338),
			listed("MDR", "Film in Gebärdensprache", "Wilma will mehr", 5338),
			listed("MDR", "Film", "Wilma will mehr", 5338, address = "http://a.test/1.mp4"),
			listed("MDR", "Film", "Wilma will mehr", 5338, address = "https://a.test/1.m3u8")
		).forEach { assertNull("$it", match(wilma).best(listOf(it))) }

		assertNull(match(wilma.copy(durationSeconds = null)).best(listedWilmas))
	}

	@Test
	fun ofARepeatedFilmTheOwnChannelThenTheBetterThenTheNewestFileCounts() {
		val shows = listOf(
			listed("HR", "Filme", "Liebe nach Rezept", 5276, day = 3),
			listed("ARD", "Filme", "Liebe nach Rezept", 5276, day = 2, isHd = false),
			listed("ARD", "Filme in der ARD", "Liebe nach Rezept", 5280, day = 0),
			listed("ARD", "Filme in der ARD", "Liebe nach Rezept", 5280, day = 1)
		)

		// the last two are repeats, more days would not be clear
		assertEquals(shows[2], match(film("Liebe nach Rezept", 5280)).best(shows.take(3)))
		assertEquals(shows[3], match(film("Liebe nach Rezept", 5280)).best(shows.drop(1)))
	}

	@Test
	fun showsWithTheSameTitleEveryDayOrWeekAreNotClear() {
		val news = "tagesschau in 100 Sekunden"
		assertNull(match(film(news, 125)).best(listOf(listed("ARD", news, news, 125))))

		val everyWeek = List(4) { listed("ARD", "Talk", "Der Talk", 3600, day = it * 7) }
		assertNull(match(film("Der Talk", 3600)).best(everyWeek))
		assertNotNull(match(film("Der Talk", 3600)).best(everyWeek.take(3)))
		assertNull(match(film("Der Talk", 3600), series = "Der Talk").best(everyWeek.take(1)))
	}

	@Test
	fun episodesNeedTheirNumberAndTheirSeries() {
		val list = listOf(
			listed("MDR", "Charité", "Folge 18: Herzflimmern (S03/E06) (Audiodeskription)", 2914),
			listed("MDR", "Charité", "Folge 18: Herzflimmern (S03/E06)", 2914)
		)
		fun best(title: String, number: Int?, season: String? = null) =
			match(episode(title, "Charité", number, 2914, season), "Charité").best(list)

		assertEquals(list[1], best("Folge 18: Herzflimmern (S03/E06)", number = 18))
		assertEquals(list[1], best("Folge 18: Herzflimmern", number = 6, season = "Staffel 3"))
		assertNull(best("Folge 18: Herzflimmern", number = 6, season = "Staffel 2"))
		assertNull(best("Folge 18: Herzflimmern", number = 5))
		assertNull(best("Folge 18: Herzflimmern", number = null))

		// "Folge 1" is in every series
		val otherSeries = listOf(listed("MDR", "Andere Serie", "Folge 1 (S01/E01)", 2914))
		assertNull(match(episode("Folge 1", "Charité", 1, 2914), "Charité").best(otherSeries))
		assertNull(match(episode("Folge 1", "", 1, 2914)).best(otherSeries))
	}

	@Test
	fun aDailySeriesIsFoundByItsNumberIfThereIsNoOtherOne() {
		val storm = "Sturm der Liebe"
		val listed = listed("ARD", storm, "Folge 4681", 2913)
		fun best(shows: List<MediathekShow>, title: String = "Folge 4681", number: Int? = null, season: String? = null) =
			match(episode(title, storm, number, 2913, season, channel = "ARD"), storm).best(shows)

		assertEquals(listed, best(listOf(listed, listed("ARD", storm, "Folge 4680", 2913, day = 1))))
		assertEquals(listed, best(listOf(listed), number = 12, season = "Staffel 21"))
		// the same broadcast at another channel
		assertEquals(listed, best(listOf(listed("MDR", storm, "Folge 4681", 2913), listed)))

		assertNull(best(listOf(listed("ARD", storm, "Folge 4681", 2913 + 121))))
		assertNull(best(listOf(listed("ARD", "Rote Rosen", "Folge 4681", 2913))))
		assertNull(best(listOf(listed("ARD", "$storm - Backstage", "Folge 4681", 2913))))
		assertNull(best(listOf(listed("ARD", storm, "Folge 4681 (S20/E12)", 2913))))
		// another season
		val twoSeasons = listOf(0, 300).map { listed("ARD", storm, "Folge 3", 2913, day = it) }
		assertNull(best(twoSeasons, title = "Folge 3"))
		assertNull(best(twoSeasons, title = "Folge 3", number = 3, season = "Staffel 2"))
		// also without a link to the series
		val single = episode("Folge 3", storm, null, 2913, channel = "ARD").copy(seriesId = null)
		assertNull(match(single, storm).best(listOf(listed("ARD", "Rote Rosen", "Folge 3", 2913))))
	}

	@Test
	fun aDateInTheTitleIsEnoughForAnEpisode() {
		val mouse = "Die Sendung mit der Maus"
		val list = listOf(
			listed("WDR", mouse, "$mouse vom 20.12.2026 (Gebärdensprache)", 1710),
			listed("WDR", mouse, "$mouse vom 20.12.2026", 1710),
			listed("WDR", mouse, "$mouse vom 13.12.2026", 1710)
		)
		fun best(date: String) = match(episode("$mouse vom $date", mouse, null, 1710, channel = "WDR"), mouse).best(list)

		assertEquals(list[1], best("20.12.2026"))
		assertNull(best("06.12.2026"))
	}

	@Test
	fun theListIsAskedForTheTitleTheLengthAndTheBroadcasters() {
		val request = Gson().toJsonTree(match(wilma).request()).asJsonObject
		val queries = request["queries"].asJsonArray.map { it.asJsonObject["query"].asString }

		assertEquals("Wilma will mehr", queries.first())
		// ZDF offers it, the channel belongs to ARD
		assertEquals(listOf(true, true, false), listOf("MDR", "ZDF", "ARTE.DE").map { it in queries })
		assertEquals(5218, request["duration_min"].asInt)
		assertEquals(5458, request["duration_max"].asInt)
		assertNull(match(wilma.copy(durationSeconds = null)).request())
	}

	@Test
	fun theSeriesIsSearchedIfTheTitleSaysNothing() {
		fun query(title: String): String {
			val request = Gson().toJsonTree(match(episode(title, "Charité", 3, 2914), "Charité").request()).asJsonObject
			return request["queries"].asJsonArray.first().asJsonObject["query"].asString
		}

		assertEquals("Folge 18: Herzflimmern", query("Folge 18: Herzflimmern (S03/E06)"))
		// the list only sends 100 of all the videos of a daily series
		assertEquals("Charité Folge 3", query("Folge 3"))
	}
}
