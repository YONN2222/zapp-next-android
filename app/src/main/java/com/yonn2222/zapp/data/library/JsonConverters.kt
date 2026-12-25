package com.yonn2222.zapp.data.library

import androidx.room.TypeConverter
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.sharedGson

/** Saved titles are stored as JSON, so a new field of the catalog does not change the tables. */
class JsonConverters {

	companion object {

		@TypeConverter
		@JvmStatic
		fun fromItem(item: CatalogItem?): String? = item?.let(sharedGson::toJson)

		@TypeConverter
		@JvmStatic
		fun toItem(json: String?): CatalogItem? = json?.let { sharedGson.fromJson(it, CatalogItem::class.java) }

		@TypeConverter
		@JvmStatic
		fun fromShow(show: MediathekShow?): String? = show?.let(sharedGson::toJson)

		@TypeConverter
		@JvmStatic
		fun toShow(json: String?): MediathekShow? = json?.let { sharedGson.fromJson(it, MediathekShow::class.java) }
	}
}
