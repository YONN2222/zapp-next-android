package com.yonn2222.zapp.data.catalog

import androidx.annotation.Keep
import com.google.gson.Gson
import java.io.Reader

const val HOME_FILTER_FILE = "home-filter.json"

/** Topics belong to no group. Broadcasters have many of them, more would fill home. */
private const val MAX_TOPIC_ROWS = 2

/** Why a title is not on home, the names are those of the shared cases. */
@Keep
enum class HomeRemoval { live, preview, edition, promotion, kind, short, blocked, repeated }

/** What a row may contain. */
@Keep
data class RowKind(val kind: String? = null, val minimumMinutes: Int? = null)

/** The table both apps share. */
@Keep
data class HomeRules(
	val words: List<String>,
	val promotion: List<String>,
	val editionPattern: String,
	val minimumMinutes: Int,
	val minimumTitles: Int,
	val maximumTitles: Int,
	val maximumRows: Int,
	/** By the key of the row. */
	val kinds: Map<String, RowKind>,
	/** Their names promise a choice from everybody. */
	val needsTwoBroadcasters: Set<String>,
	val neverAlone: Set<String>,
	/** Their pictures are the weakest, so others open a row they share. */
	val neverFirst: Set<String>,
	/** Rows where series and films stand before single documentaries. */
	val filmsFirst: Set<String>,
	/** The groups that home shows by default, in their order, and those it offers as genres. */
	val rows: List<String>,
	val genres: List<String>
)

data class RemovedTitle(val row: String, val title: String, val reason: HomeRemoval)

data class CleanedRows(val rows: List<JoinedRow>, val removed: List<RemovedTitle>)

/** What home never shows: promotion, previews, clips, news of a certain day and the same show twice. */
class HomeFilter(json: Reader, private val groups: RowGroups) {

	val rules: HomeRules = json.use { Gson().fromJson(it, HomeRules::class.java) }

	/** "teaser" is not in "Brainteaser". */
	private val words = rules.words.map { Regex("(?<![\\p{L}\\p{N}])${Regex.escape(it)}(?![\\p{L}\\p{N}])") }
	private val edition = Regex(rules.editionPattern)

	/** The rows in the order of home. A show stays in the first one, but a row that is not shown takes nothing away. */
	fun clean(rows: List<JoinedRow>, country: String? = null): CleanedRows {
		var shown = ShownShows()
		val cleaned = mutableListOf<JoinedRow>()
		val removed = mutableListOf<RemovedTitle>()

		rows.forEach { row ->
			// what the user saved or started may appear in other rows too, and one show is enough
			if (row.group == EXPIRING_ROW) {
				cleaned += row
				return@forEach
			}
			if (row.group == null && cleaned.count { it.group == null } == MAX_TOPIC_ROWS) return@forEach

			val shows = shown.copy()
			val kept = row.items.filter { item ->
				val reason = reasonAgainst(item, row.group, country)
					?: HomeRemoval.repeated.takeUnless { shows.add(item) }
				if (reason != null) removed += RemovedTitle(row.key, item.title, reason)
				reason == null
			}

			finished(row, kept)?.let {
				cleaned += it
				shown = shows
			}
		}

		return CleanedRows(cleaned, removed)
	}

	/** @return why a title is junk or does not fit into a row, null if it is welcome */
	fun reasonAgainst(item: CatalogItem, row: String? = null, country: String? = null): HomeRemoval? {
		val title = item.title.lowercase()
		val kind = rules.kinds[row]
		val minimumSeconds = 60 * (kind?.minimumMinutes ?: rules.minimumMinutes)

		return when {
			item.kind == CatalogItemKind.Live -> HomeRemoval.live
			words.any { it.containsMatchIn(title) } -> HomeRemoval.preview
			" vom " in title && edition.containsMatchIn(title) -> HomeRemoval.edition
			rules.promotion.any { it in title } -> HomeRemoval.promotion
			kind?.kind != null && !item.kind.name.equals(kind.kind, ignoreCase = true) -> HomeRemoval.kind
			// a length nobody names is no reason to remove a show
			item.kind == CatalogItemKind.Video && (item.durationSeconds ?: Int.MAX_VALUE) < minimumSeconds -> HomeRemoval.short
			item.countryLimit?.blocks(country) == true -> HomeRemoval.blocked
			else -> null
		}
	}

	/** @return null if too little is left of the row */
	private fun finished(row: JoinedRow, items: List<CatalogItem>): JoinedRow? {
		if (items.size < rules.minimumTitles) return null

		// rows made for the profile are already in the best order
		val group = row.group?.takeIf { it in groups.keys } ?: return row.copy(items = items)

		val bySource = items.groupBy { it.source }
		var onlyFrom: Broadcaster? = null
		if (bySource.size == 1 && group in rules.needsTwoBroadcasters) {
			if (group in rules.neverAlone) return null
			onlyFrom = items.first().source
		}

		val sources = bySource.values.sortedBy { isWeak(it.first()) }
		var mixed = interleave(sources)
		if (group in rules.filmsFirst) {
			mixed = mixed.sortedByDescending { !isWeak(it) && isFilmOrSeries(it) }
		}

		return row.copy(items = mixed, onlyFrom = onlyFrom)
	}

	private fun isWeak(item: CatalogItem): Boolean = item.source.key in rules.neverFirst

	/** Broadcasters do not say what is a film, but hardly any documentary is that long. */
	private fun isFilmOrSeries(item: CatalogItem): Boolean {
		val minimumSeconds = 60 * (rules.kinds["top_films"]?.minimumMinutes ?: 0)

		return item.kind == CatalogItemKind.Series || (item.durationSeconds ?: 0) >= minimumSeconds
	}
}

/** The shows of the rows so far. */
private class ShownShows(
	private val items: ItemCollection = ItemCollection(),
	private val kinds: HashMap<String, CatalogItemKind> = HashMap()
) {

	fun copy() = ShownShows(items.copy(), HashMap(kinds))

	/** @return false if the show is already there, also as another episode or as its series */
	fun add(item: CatalogItem): Boolean {
		val name = name(item.title, item.source)
		val isEpisodeOfShown = item.kind == CatalogItemKind.Video &&
			item.subtitle?.let { kinds[name(it, item.source)] } == CatalogItemKind.Series
		if (name in kinds || isEpisodeOfShown || !items.add(item)) return false

		kinds[name] = item.kind
		return true
	}

	private fun name(title: String, source: Broadcaster) = source.key + ":" + showName(title)
}

private val EPISODE_IN_BRACKETS = Regex("\\s*\\((staffel|folge|teil)?\\s*\\d[^)]*\\)")
private val PART_AT_THE_END = Regex("\\s*\\|\\s*teil \\d+.*$")
private val ADDITIONS = listOf(" · ", " ‧ ", " – ", " | ", " - ")
private val BETWEEN_WORDS = Regex("[^\\p{L}\\p{N}]+")

/** "inside high society" for "Inside High Society (Staffel 1, Folge 2)" and "Inside High Society – Die Reichen". */
fun showName(title: String): String {
	val whole = title.lowercase()
	var name = whole
	// searching takes long, and this runs for every title of home
	if ('(' in name) name = name.replace(EPISODE_IN_BRACKETS, "")
	if ('|' in name) name = name.replace(PART_AT_THE_END, "")
	val end = ADDITIONS.map { name.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: name.length

	fun words(text: String) = text.split(BETWEEN_WORDS).filter { it.isNotEmpty() }
	return words(name.substring(0, end)).ifEmpty { words(whole) }.joinToString(" ")
}
