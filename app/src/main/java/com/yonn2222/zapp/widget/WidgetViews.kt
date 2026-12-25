package com.yonn2222.zapp.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.main.MainActivity

/** A started video with its cover, null if there is none. */
class TileWithCover(val tile: StartedTile, val cover: Bitmap?)

fun startedViews(context: Context, tiles: List<TileWithCover>, isWide: Boolean): RemoteViews {
	val views = RemoteViews(context.packageName, R.layout.widget_continue)
	views.setOnClickPendingIntent(R.id.widget_root, openApp(context))
	views.setViewVisibility(R.id.widget_empty, if (tiles.isEmpty()) View.VISIBLE else View.GONE)
	// the launcher would read the texts of the layout in the language of the system
	views.setTextViewText(R.id.widget_heading, context.getString(R.string.continue_watching))
	views.setTextViewText(R.id.widget_hint, context.getString(R.string.widget_nothing_started))
	views.removeAllViews(R.id.widget_tiles)

	tiles.take(if (isWide) 2 else 1).forEach { views.addView(R.id.widget_tiles, tileViews(context, it)) }
	return views
}

fun liveViews(context: Context, lines: List<ChannelLine>, isWide: Boolean): RemoteViews {
	val views = RemoteViews(context.packageName, R.layout.widget_live)
	views.setOnClickPendingIntent(R.id.widget_root, openApp(context))
	views.setViewVisibility(R.id.widget_empty, if (lines.isEmpty()) View.VISIBLE else View.GONE)
	views.setTextViewText(R.id.widget_heading, context.getString(R.string.live_now))
	views.setTextViewText(R.id.widget_empty, context.getString(R.string.widget_no_channels))
	views.removeAllViews(R.id.widget_rows)

	if (isWide) {
		lines.forEach { views.addView(R.id.widget_rows, rowViews(context, it)) }
	} else {
		lines.firstOrNull()?.let { views.addView(R.id.widget_rows, singleViews(context, it)) }
	}
	return views
}

private fun tileViews(context: Context, content: TileWithCover): RemoteViews {
	val tile = content.tile
	val remaining = context.getString(R.string.remaining_minutes, tile.remainingMinutes)
	val views = RemoteViews(context.packageName, R.layout.widget_continue_tile)

	views.setTextViewText(R.id.widget_title, tile.title)
	views.setTextViewText(R.id.widget_detail, remaining)
	views.setProgressBar(R.id.widget_progress, 100, (tile.progress * 100).toInt(), false)
	content.cover?.let { views.setImageViewBitmap(R.id.widget_cover, it) }
	views.setContentDescription(R.id.widget_tile, "${tile.title}, $remaining")
	views.setOnClickPendingIntent(R.id.widget_tile, openLink(context, WidgetLink.Started(tile.id)))
	return views
}

private fun rowViews(context: Context, line: ChannelLine): RemoteViews {
	val time = line.end?.let { DateFormat.getTimeFormat(context).format(it.toDate()) }
	val views = RemoteViews(context.packageName, R.layout.widget_live_row)

	views.setTextViewText(R.id.widget_channel, line.name)
	views.setTextViewText(R.id.widget_title, line.title.orEmpty())
	views.setTextViewText(R.id.widget_detail, time.orEmpty())
	views.setContentDescription(R.id.widget_tile, description(context, line))
	views.setOnClickPendingIntent(R.id.widget_tile, openLink(context, WidgetLink.Channel(line.id)))
	return views
}

private fun singleViews(context: Context, line: ChannelLine): RemoteViews {
	val views = RemoteViews(context.packageName, R.layout.widget_live_single)

	views.setTextViewText(R.id.widget_channel, line.name)
	views.setViewVisibility(R.id.widget_channel, if (line.title == null) View.GONE else View.VISIBLE)
	views.setTextViewText(R.id.widget_title, line.title ?: line.name)
	views.setTextViewText(R.id.widget_detail, endText(context, line).orEmpty())
	views.setContentDescription(R.id.widget_tile, description(context, line))
	views.setOnClickPendingIntent(R.id.widget_tile, openLink(context, WidgetLink.Channel(line.id)))
	return views
}

private fun endText(context: Context, line: ChannelLine): String? {
	val end = line.end ?: return null
	return context.getString(R.string.until_time, DateFormat.getTimeFormat(context).format(end.toDate()))
}

private fun description(context: Context, line: ChannelLine): String {
	return listOfNotNull(line.name, line.title, endText(context, line)).joinToString(", ")
}

private fun openLink(context: Context, link: WidgetLink): PendingIntent {
	// the address keeps the intents of different taps apart
	return activity(context, Intent(Intent.ACTION_VIEW, link.uri, context, MainActivity::class.java))
}

private fun openApp(context: Context): PendingIntent {
	return activity(context, Intent(context, MainActivity::class.java))
}

private fun activity(context: Context, intent: Intent): PendingIntent {
	return PendingIntent.getActivity(
		context,
		0,
		intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
		PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
	)
}
