package com.yonn2222.zapp.data.catalog

private const val MAX_ITEMS = 5
private const val MAX_ITEMS_PER_BROADCASTER = 3

/** No clips and short pieces. */
private const val MIN_SECONDS = 60 * 60

private const val PLACES_IN_FRONT = 2

/** Fewer pixels look soft over the whole width of a phone. */
private const val SHARP_WIDTH = 500

/** So many titles are there on phones, even if some of them are not sharp. */
private const val MIN_ITEMS = 3

/**
 * Titles for the large images at the top of home: series and films, the broadcasters take turns.
 * Nothing that stands in the first row below, and nothing the user has finished.
 *
 * @param rows as the broadcasters deliver them, those of their stages come first
 * @param isPhone the image is as wide as the screen and higher than wide, so only sharp ones are used
 * @param firstItem stays first if it is still one of them, because the user already sees it
 */
fun heroItems(
	rows: List<CatalogRow>,
	filter: HomeFilter,
	rowGroups: RowGroups,
	firstRow: JoinedRow? = null,
	finishedIds: Set<String> = emptySet(),
	country: String? = null,
	firstItem: CatalogItem? = null,
	isPhone: Boolean = false
): List<CatalogItem> {
	val (stages, others) = rows.partition { it.isStage }
	val joined = joinRows(others, defaultRowOrder(rowGroups)).filter { it.key != firstRow?.key }
	val known = firstRow?.items.orEmpty().map { it.libraryId }.toSet() + finishedIds

	val items = (stages.flatMap { it.items } + joined.flatMap { it.items })
		.filter { it.kind == CatalogItemKind.Series || it.kind == CatalogItemKind.Video && (it.durationSeconds ?: 0) >= MIN_SECONDS }
		.filter { filter.reasonAgainst(it, country = country) == null && it.libraryId !in known }

	val (sharp, soft) = withoutCopies(items).partition { !isPhone || widthOnPhones(it) >= SHARP_WIDTH }

	// posters fill the large image of phones without being cut off
	val choices = sharp.groupBy { it.source }.values.map { ofBroadcaster ->
		ofBroadcaster.sortedByDescending { it.portraitImageUrl != null }.take(MAX_ITEMS_PER_BROADCASTER)
	}
	val hero = interleave(choices).take(MAX_ITEMS)
	val replacements = soft.sortedByDescending(::widthOnPhones).take((MIN_ITEMS - hero.size).coerceAtLeast(0))

	return (hero + replacements).sortedByDescending { it.libraryId == firstItem?.libraryId }
}

/** Pixels in width of the largest poster, or what is left of the landscape picture when it is cut to 3:4. */
private fun widthOnPhones(item: CatalogItem): Int {
	val hasPoster = item.portraitImageUrl != null

	return when (item.source) {
		Broadcaster.Ard, Broadcaster.Srf -> if (hasPoster) 960 else 405
		Broadcaster.Orf -> if (hasPoster) 640 else 270
		Broadcaster.Arte -> 300
		else -> 540
	}
}

/** The large images already show these titles, so they do not open a row as well. */
fun withoutHeroInFront(rows: List<JoinedRow>, hero: List<CatalogItem>): List<JoinedRow> {
	val names = hero.map { showName(it.title) }.toSet()

	return rows.map { row ->
		val others = row.items.filter { showName(it.title) !in names }
		if (others.size < PLACES_IN_FRONT || others.size == row.items.size) return@map row

		val front = others.take(PLACES_IN_FRONT)
		row.copy(items = front + (row.items - front.toSet()))
	}
}

/** Posters have the title in the picture, only those of 3sat in the ARD Mediathek do not. */
fun hasTitleInPoster(item: CatalogItem, table: ChannelTable): Boolean {
	val isFrom3sat = item.source == Broadcaster.Ard && table.findByName(item.channel.orEmpty())?.channel == "dreisat"

	return item.portraitImageUrl != null && !isFrom3sat
}

/** Of the landscape pictures only those of series of ARD have it for sure. */
fun hasTitleInCover(item: CatalogItem, table: ChannelTable): Boolean {
	return item.source == Broadcaster.Ard && item.kind == CatalogItemKind.Series && !isFromPartner(item, table)
}

private fun isFromPartner(item: CatalogItem, table: ChannelTable): Boolean {
	val mediathek = table.findByName(item.channel.orEmpty())?.mediathek
	return item.source == Broadcaster.Ard && mediathek != null && mediathek != Broadcaster.Ard.key
}
