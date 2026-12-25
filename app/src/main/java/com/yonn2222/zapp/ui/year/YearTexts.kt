package com.yonn2222.zapp.ui.year

import android.content.Context
import android.text.format.DateUtils
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.history.ViewerType
import com.yonn2222.zapp.data.history.YearInReview
import com.yonn2222.zapp.data.history.YearPage
import com.yonn2222.zapp.data.history.summaryPages
import com.yonn2222.zapp.ui.components.rowTitles
import com.yonn2222.zapp.ui.history.watchedTime
import java.util.Locale
import org.joda.time.LocalDate

/** The texts of "Dein Zapp-Jahr", for the pages and for the shared picture. */
class YearTexts(private val context: Context, private val review: YearInReview) {

	/** The small heading of a page. */
	fun heading(page: YearPage): String = when (page) {
		YearPage.Hours -> context.getString(R.string.year_hours)
		YearPage.Series -> context.getString(R.string.year_series)
		YearPage.Shows -> context.getString(R.string.year_shows)
		YearPage.Channel -> context.getString(R.string.year_channel)
		YearPage.Genre -> context.getString(R.string.year_genre)
		YearPage.Month -> context.getString(R.string.year_month)
		YearPage.Evening -> context.getString(R.string.year_evening)
		YearPage.Viewer -> context.getString(R.string.year_viewer)
		YearPage.Summary -> context.getString(R.string.year_of, review.year)
	}

	/** The large text of a page. The top shows and the summary have lists instead. */
	fun value(page: YearPage): String = when (page) {
		YearPage.Hours -> (review.seconds / 3600).toString()
		YearPage.Series -> review.topSeries?.title.orEmpty()
		YearPage.Channel -> review.topChannel?.title.orEmpty()
		YearPage.Genre -> review.topGenre?.title?.let { genre -> rowTitles[genre]?.let(context::getString) ?: genre }.orEmpty()
		YearPage.Month -> review.topMonth?.let { LocalDate(review.year, it.number, 1).toString("MMMM", Locale.getDefault()) }
			.orEmpty()

		YearPage.Evening -> review.longestEvening?.let { watchedTime(context, it.seconds) }.orEmpty()
		YearPage.Viewer -> context.getString(review.viewer.title)
		YearPage.Shows, YearPage.Summary -> ""
	}

	/** The line below the large text. */
	fun detail(page: YearPage): String = when (page) {
		YearPage.Hours -> context.getString(R.string.year_hours_detail, review.year)
		YearPage.Series -> review.topSeries?.let { watchedTime(context, it.seconds) }.orEmpty()
		YearPage.Channel -> review.topChannel?.let { watchedTime(context, it.seconds) }.orEmpty()
		YearPage.Genre -> review.topGenre?.let { watchedTime(context, it.seconds) }.orEmpty()
		YearPage.Month -> review.topMonth?.let { watchedTime(context, it.seconds) }.orEmpty()
		YearPage.Evening -> review.longestEvening?.let {
			val format = DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR
			DateUtils.formatDateTime(context, it.start.millis, format)
		}.orEmpty()

		YearPage.Viewer -> context.getString(review.viewer.explanation)
		YearPage.Shows, YearPage.Summary -> ""
	}

	/** What the last page and the shared picture list, as heading and value. */
	fun summaryLines(showsTitles: Boolean): List<Pair<String, String>> {
		return review.summaryPages(showsTitles).map { page ->
			val value = when (page) {
				YearPage.Hours -> watchedTime(context, review.seconds)
				YearPage.Shows -> review.topShows.joinToString(", ") { it.title }
				else -> value(page)
			}
			heading(page) to value
		}
	}

	/** A whole page as one sentence for the screen reader. */
	fun sentence(page: YearPage): String {
		val texts = when (page) {
			YearPage.Shows -> review.topShows.mapIndexed { place, show ->
				"${place + 1}. ${show.title}, ${watchedTime(context, show.seconds)}"
			}

			YearPage.Summary -> summaryLines(showsTitles = true).map { (heading, value) -> "$heading: $value" }
			else -> listOf(value(page), detail(page))
		}

		return (listOf(heading(page)) + texts).joinToString(", ")
	}
}

private val ViewerType.title: Int
	get() = when (this) {
		ViewerType.NightOwl -> R.string.viewer_night_owl
		ViewerType.Crime -> R.string.viewer_crime
		ViewerType.Documentaries -> R.string.viewer_docs
		ViewerType.Comedy -> R.string.viewer_comedy
		ViewerType.Films -> R.string.viewer_films
		ViewerType.Marathon -> R.string.viewer_marathon
		ViewerType.Explorer -> R.string.viewer_explorer
	}

private val ViewerType.explanation: Int
	get() = when (this) {
		ViewerType.NightOwl -> R.string.viewer_night_owl_text
		ViewerType.Crime -> R.string.viewer_crime_text
		ViewerType.Documentaries -> R.string.viewer_docs_text
		ViewerType.Comedy -> R.string.viewer_comedy_text
		ViewerType.Films -> R.string.viewer_films_text
		ViewerType.Marathon -> R.string.viewer_marathon_text
		ViewerType.Explorer -> R.string.viewer_explorer_text
	}
