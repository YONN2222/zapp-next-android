package com.yonn2222.zapp.ui.library

import androidx.annotation.StringRes
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow

/** Parts of the page in their order. */
enum class LibrarySection(@StringRes val title: Int, @StringRes val emptyText: Int) {
	ContinueWatching(R.string.continue_watching, R.string.continue_watching_empty),
	Saved(R.string.saved, R.string.my_list_empty),
	Downloads(R.string.downloads, R.string.downloads_empty)
}

/** One card of a [LibrarySection]. */
sealed interface LibraryEntry {
	val id: String
	val title: String

	data class Started(val show: PersistedMediathekShow) : LibraryEntry {
		override val id = show.mediathekShow.apiId
		override val title = show.mediathekShow.title
	}

	data class Saved(val item: CatalogItem) : LibraryEntry {
		override val id = item.libraryId
		override val title = item.title
	}

	/** Remembered in the classic search, which does not know the items of the catalog. */
	data class SavedVideo(val show: MediathekShow) : LibraryEntry {
		override val id = show.apiId
		override val title = show.title
	}

	data class Download(val show: PersistedMediathekShow) : LibraryEntry {
		override val id = show.mediathekShow.apiId
		override val title = show.mediathekShow.title
	}
}
