package com.yonn2222.zapp.data.catalog.united

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.Broadcaster.Ard
import com.yonn2222.zapp.data.catalog.Broadcaster.Arte
import com.yonn2222.zapp.data.catalog.Broadcaster.Zdf
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import org.joda.time.DateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Titles, numbers and lengths as ARD, ZDF and ARTE delivered them on 24 December 2026. */
class UniteSeriesTest {

	private val westendGirl = listOf(
		series(
			"Westend Girl", Ard,
			"Staffel 1" to listOf(
				episode("Happy Birthday (1/6)", null, 2581, Ard),
				episode("Shibuya Dreams (2/6)", null, 2789, Ard)
			)
		),
		series(
			"Westend Girl (OV)", Arte,
			"Westend Girl" to listOf(
				episode("Happy Birthday", 1, 2581, Arte),
				episode("Shibuya Dreams", 2, 2790, Arte),
				episode("Underwater", 3, 2611, Arte)
			)
		)
	)

	@Test
	fun episodesOfTwoBroadcastersAppearOnceAndTheMissingOneIsAdded() {
		val season = uniteSeries(westendGirl).single()

		assertTrue(isSameSeries(westendGirl[0], westendGirl[1]))
		assertEquals(listOf(1, 2, 3), season.episodes.map { it.number })
		assertEquals(listOf(listOf(Ard, Arte), listOf(Ard, Arte), listOf(Arte)), season.sources())
	}

	/** Two entries of the list would have the same name, and loading more would only find the first. */
	@Test
	fun seasonsWithTheSameTitleAreOne() {
		val extras = series(
			"Blood", Ard,
			"Extras" to listOf(episode("Trailer", null, 60, Ard)),
			"Extras" to listOf(episode("Making-of", null, 600, Ard))
		)

		assertEquals(listOf("Trailer", "Making-of"), uniteSeries(listOf(extras)).single().episodes.map { it.shown.item.title })
	}

	@Test
	fun seriesWithTheSameTitleAndOtherEpisodesStayApart() {
		val documentary = series(
			"Die Welt von morgen", Zdf,
			"Die Welt von morgen" to listOf(episode("Die Zukunft des Verkehrs – Nie wieder Stau?", 1, 2621, Zdf))
		)
		val drama = series(
			"Die Welt von morgen", Arte,
			"Die Welt von morgen" to listOf(episode("Die Geschichte von NTM und DJ Dee Nasty", 1, 2647, Arte))
		)

		assertFalse(isSameSeries(documentary, drama))
	}

	@Test
	fun episodesWithoutATitleOfTheirOwnNeedNumberAndLength() {
		fun northAndSouth(source: Broadcaster, seasonTitle: String, seconds: Int) = series(
			"North and South", source,
			seasonTitle to listOf(episode("North and South (1/4)", 1, seconds, source))
		)
		val ard = northAndSouth(Ard, "Staffel 1", 3096)

		assertTrue(isSameSeries(ard, northAndSouth(Arte, "North and South", 3096)))
		assertFalse(isSameSeries(ard, northAndSouth(Arte, "North and South", 2400)))
	}

	@Test
	fun titleOfTheEpisodeIsFoundBehindSeriesAndNumbers() {
		val titles = listOf("Blood - Staffel 1 (S01/E02): Der Fund", "Folge 2: Der Fund", "Der Fund (2/6)", "Der Fund")
		val identities = titles.map { EpisodeIdentity(episode(it, 2, 100, Ard), "1", "Blood") }

		assertTrue(identities.all { it.hasSameTitle(identities.last()) })
		// an own title that only starts like the series
		val bloodline = EpisodeIdentity(episode("Bloodline", 2, 100, Ard), "1", "Blood")
		assertFalse(bloodline.hasSameTitle(EpisodeIdentity(episode("line", 2, 100, Ard), "1", "Blood")))
	}

	@Test
	fun otherNumbersForTheSameEpisodesDoNotMixThemUp() {
		// the second broadcaster counts without the pilot, and all episodes have nearly the same length
		val first = series(
			"Krimi", Ard,
			"Staffel 1" to listOf(
				episode("Pilot", 1, 2700, Ard), episode("Der Fund", 2, 2710, Ard), episode("Die Spur", 3, 2705, Ard)
			)
		)
		val second = series(
			"Krimi", Zdf,
			"Staffel 1" to listOf(episode("Der Fund", 1, 2700, Zdf), episode("Die Spur", 2, 2700, Zdf))
		)

		val episodes = uniteSeries(listOf(first, second)).single().episodes

		assertEquals(
			listOf(listOf("Pilot"), listOf("Der Fund", "Der Fund"), listOf("Die Spur", "Die Spur")),
			episodes.map { episode -> episode.offers.map { it.item.title } }
		)
	}

	@Test
	fun partsWithTheSameTitleStaySeparate() {
		fun parts(source: Broadcaster) = series(
			"Mord im Mittsommer", source,
			"Mord im Mittsommer - Staffel 1" to listOf(
				episode("Fall 1: Tod im Fischernetz", 2, 2633, source, id = "2"),
				episode("Fall 1: Tod im Fischernetz", 3, 2661, source, id = "3")
			)
		)

		val episodes = uniteSeries(listOf(parts(Arte), parts(Ard))).single().episodes

		assertEquals(listOf(listOf("2", "2"), listOf("3", "3")), episodes.map { episode -> episode.offers.map { it.item.id } })
	}

	@Test
	fun sameNumberWithAnotherTitleAndLengthIsAnotherEpisode() {
		val first = series("Reihe", Ard, "Staffel 1" to listOf(episode("Berge", 1, 2600, Ard)))
		val second = series("Reihe", Zdf, "Staffel 1" to listOf(episode("Meere", 1, 1500, Zdf)))

		assertEquals(2, uniteSeries(listOf(first, second)).single().episodes.size)
	}

	@Test
	fun seasonOfOnlyOneBroadcasterIsInItsPlace() {
		val ard = series(
			"Hungry", Ard,
			"Staffel 1" to listOf(episode("Trigger", 2, 1075, Ard)),
			"Staffel 3" to listOf(episode("Ende", 1, 900, Ard))
		)
		val arte = series(
			"Hungry", Arte,
			"Hungry - Staffel 1" to listOf(episode("Trigger", 2, 1071, Arte)),
			"Hungry - Staffel 2" to listOf(episode("Hangry", 2, 1197, Arte))
		)

		val seasons = uniteSeries(listOf(ard, arte))

		assertEquals(listOf("Staffel 1", "Hungry - Staffel 2", "Staffel 3"), seasons.map { it.title })
		assertEquals(listOf(1, 1, 1), seasons.map { it.episodes.size })
	}

	@Test
	fun runningShowOfTwoBroadcastersHasTheNewestFirst() {
		fun edition(day: Int, source: Broadcaster) =
			episode("Ausgabe $day", null, 900, source).copy(publishedAt = DateTime(2026, 12, day, 20, 0))
		val ard = series("Magazin", Ard, "2026" to listOf(edition(20, Ard), edition(18, Ard)), isRunningShow = true)
		val zdf = series("Magazin", Zdf, "2026" to listOf(edition(19, Zdf)), isRunningShow = true)

		val season = uniteSeries(listOf(ard, zdf)).single()

		assertEquals(listOf("Ausgabe 20", "Ausgabe 19", "Ausgabe 18"), season.episodes.map { it.shown.item.title })
	}

	@Test
	fun seasonsKnowWhoHasMoreEpisodes() {
		val complete = series("S", Ard, "Staffel 1" to listOf(episode("a", 1, 100, Ard)))
		val open = SeriesOffer(seriesItem("S", Zdf), listOf(LoadedSeason(Season("Staffel 1", key = "0"))))

		assertEquals(listOf(Zdf), uniteSeries(listOf(complete, open)).single().openParts.map { it.series.source })
	}

	@Test
	fun episodeEndsAtTheLastBroadcaster() {
		val sooner = episode("a", 1, 100, Ard).copy(availableUntil = DateTime(2026, 12, 30, 0, 0))
		val later = episode("a", 1, 100, Zdf).copy(availableUntil = DateTime(2027, 1, 30, 0, 0))

		assertEquals(later.availableUntil, UnitedEpisode(listOf(later, sooner)).availableUntil)
		assertNull(UnitedEpisode(listOf(sooner, episode("a", 1, 100, Arte))).availableUntil)
	}

	@Test
	fun progressCountsAtEveryBroadcaster() {
		val seasons = uniteSeries(westendGirl)
		fun nextTitle(vararg shows: PersistedMediathekShow): String? {
			val next = findNextEpisode(seasons, shows.toList()) as UnitedNextEpisode.Found?
			return next?.episode?.shown?.item?.title
		}

		assertNull(nextTitle())
		assertEquals("Shibuya Dreams (2/6)", nextTitle(watched("arte:Shibuya Dreams", 0.4)))
		assertEquals(
			"Underwater",
			nextTitle(watched("ard:Shibuya Dreams (2/6)", 1.0), watched("arte:Happy Birthday", 0.3))
		)
		assertNull(nextTitle(watched("arte:Underwater", 1.0)))
	}

	@Test
	fun nextSeasonIsAskedForIfItIsNotLoaded() {
		val loaded = series("S", Zdf, "Staffel 1" to listOf(episode("Ende", 1, 900, Zdf)))
		val seasons = uniteSeries(listOf(loaded.copy(seasons = loaded.seasons + LoadedSeason(Season("Staffel 2", "1")))))

		assertEquals(
			UnitedNextEpisode.NotLoaded(seasons.last()),
			findNextEpisode(seasons, listOf(watched("zdf:Ende", 1.0)))
		)
	}

	@Test
	fun choiceThenLanguageThenMakerThenQualityThenOrderDecideWhoPlays() {
		val order = listOf(Zdf, Ard, Arte)
		fun first(chosen: Broadcaster?, vararg offers: VideoOffer) =
			bestOffersFirst(offers.toList(), chosen, order).first().broadcaster

		assertEquals(Zdf, first(null, offer(Ard), offer(Zdf)))
		assertEquals(Ard, first(null, offer(Ard), offer(Zdf, isHigh = false)))
		assertEquals(Arte, first(null, offer(Zdf, hasLanguage = false), offer(Arte, isHigh = false)))
		assertEquals(Ard, first(Ard, offer(Zdf), offer(Ard, hasLanguage = false, isHigh = false)))
		assertEquals(Ard, first(null, offer(Zdf, isOwn = false), offer(Ard, isHigh = false)))
		assertEquals(Zdf, first(Zdf, offer(Zdf, isOwn = false), offer(Ard)))
		assertEquals(Zdf, first(null, offer(Zdf, isOwn = false), offer(Ard, hasLanguage = false)))
		// the chosen one is blocked
		assertEquals(Zdf, first(Ard, offer(Arte), offer(Zdf)))
	}

	private fun offer(source: Broadcaster, hasLanguage: Boolean = true, isHigh: Boolean = true, isOwn: Boolean = true) =
		VideoOffer(source, hasLanguage, isOwn, isHigh)

	private fun UnitedSeason.sources() = episodes.map { episode -> episode.offers.map { it.item.source } }

	private fun seriesItem(title: String, source: Broadcaster) =
		CatalogItem(title, source, CatalogItemKind.Series, title)

	private fun series(
		title: String,
		source: Broadcaster,
		vararg seasons: Pair<String, List<Episode>>,
		isRunningShow: Boolean = false
	) = SeriesOffer(
		item = seriesItem(title, source),
		seasons = seasons.map { (seasonTitle, episodes) ->
			LoadedSeason(Season(seasonTitle, seasonTitle), listOf(EpisodePage(episodes, nextPage = null, isRunningShow)))
		}
	)

	private fun episode(title: String, number: Int?, seconds: Int, source: Broadcaster, id: String = title) = Episode(
		CatalogItem(id, source, CatalogItemKind.Video, title, durationSeconds = seconds),
		number,
		availableUntil = null
	)

	private fun watched(libraryId: String, share: Double) = PersistedMediathekShow(
		playbackPosition = (share * 1000).toLong(),
		videoDuration = 1000,

		mediathekShow = MediathekShow(libraryId, title = "", channel = "", videoUrl = "")
	)
}
