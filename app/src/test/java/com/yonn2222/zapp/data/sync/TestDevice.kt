package com.yonn2222.zapp.data.sync

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.collections.CollectionRepository
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.library.SavedTitle
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.profiles.KidsPin
import com.yonn2222.zapp.data.profiles.Profile
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.data.search.CatalogSearch
import com.yonn2222.zapp.data.search.OwnRowRepository
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.File
import javax.crypto.KeyGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.joda.time.DateTime

/** The app of one user, several of them can live in the same test. */
class TestDevice(private val name: String, cloud: FakeCloud) {

	/** Of the sync itself, changes always use the one of the computer. */
	var currentMillis: () -> Long = System::currentTimeMillis

	/** Happens every time somebody opens settings, so also at many moments of a sync. */
	var beforeSettings: () -> Unit = {}

	/** Every device has settings of its own. */
	private val context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Application>()) {
		override fun getApplicationContext(): Context = this
		override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
			beforeSettings()
			return super.getSharedPreferences("${this@TestDevice.name}_$name", mode)
		}
	}
	private val key = KeyGenerator.getInstance("AES").generateKey()
	private val client = syncClient(cloud.client)
	private val deletions = mutableListOf<Job>()

	val database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java)
		.allowMainThreadQueries()
		.addCallback(SyncTriggers)
		.build()
	val activeProfile = ActiveProfile(context)
	val settings = AppSettings(context, activeProfile)
	val state = SyncState(context)
	val profiles = ProfileStore(activeProfile, settings, KidsPin(context)) { profileId ->
		state.noteDeletedProfile(profileId)
		deletions += CoroutineScope(Dispatchers.IO).launch { database.profileDao().deleteProfile(profileId) }
	}
	val saved = SavedItemRepository(database, activeProfile)
	val library = MediathekRepository(database, activeProfile)
	val ownRows = OwnRowRepository(
		setting = settings.ownRows,
		catalogSearch = CatalogSearch(listOf(FakeCatalogSource(Broadcaster.Zdf)), { everyChannel }),
		channelFilter = { everyChannel },
		cacheFile = File(context.cacheDir, "rows_$name.json")
	)
	val collections = CollectionRepository(database, activeProfile, ownRows)
	val login = NextcloudLogin(client)
	val sync = SyncRepository(
		database, profiles, settings, state, client, SecretText { key }, login, { currentMillis() }
	)

	fun close() {
		runBlocking { deletions.joinAll() }
		database.close()
	}

	val problem: SyncProblem?
		get() = state.problem.value.value

	fun connect(onlyHere: Set<String> = emptySet(), account: SyncAccount = testAccount) =
		apply { runBlocking { sync.connect(account, onlyHere) } }

	/** @param title so the profile is not empty */
	suspend fun createProfile(name: String, picture: String, title: String, isKids: Boolean = false): Profile {
		val profile = profiles.create(name, picture, isKids)!!
		database.savedTitleDao().add(listOf(SavedTitle(profile.id, "ard:$title", DateTime.now(), 1, series(title), show = null)))
		return profile
	}

	suspend fun sync(): SyncProblem? {
		// the changes of two devices are never made in the same millisecond
		Thread.sleep(3)
		sync.sync(isAskedByUser = true)
		return problem
	}

	suspend fun savedIds(): List<String> = saved.getSavedTitles().first().map { it.libraryId }

	suspend fun progress(): Map<String, Long> =
		library.getStartedShows().first().associate { it.mediathekShow.apiId to it.playbackPosition }

	suspend fun watch(id: String, positionMillis: Long) {
		Thread.sleep(3)
		val show = MediathekShow(apiId = id, title = id, channel = "ARD", videoUrl = "https://example.org/a.mp4")
		library.setPlaybackPosition(library.persistOrUpdateShow(show).first().id, positionMillis, 1_000_000)
	}

	suspend fun toggle(id: String) {
		Thread.sleep(3)
		saved.toggle(series(id))
	}

	/** Everything that is synced, without the ids that belong to this device. */
	suspend fun content(): Map<String, SyncProfile> {
		val reader = SyncReader(database, settings, state.deviceId)
		return profiles.profiles.value.associate { it.name to reader.read(it).lists }
	}
}

fun series(id: String) = CatalogItem(id, Broadcaster.Ard, CatalogItemKind.Series, id)
