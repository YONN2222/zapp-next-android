package com.yonn2222.zapp.download

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.catalog.testUnitedCatalog
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import okhttp3.Request
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowEnvironment

/** The work waits for its network until a test lets it run. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
abstract class DownloadTestCase {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	protected val context = ApplicationProvider.getApplicationContext<Context>()
	protected val source = FakeCatalogSource(Broadcaster.Ard)
	protected val activeProfile = ActiveProfile(context)
	protected val settings = AppSettings(context, activeProfile)
	protected val scope = CoroutineScope(Dispatchers.IO)
	protected val streamCache by lazy { createStreamCache(context) }
	protected var isOffline = false

	/** What the server says while a test lets the work run. */
	protected var answer: (Request) -> FakeAnswer = { FakeAnswer(200, "#EXTM3U\n#EXTINF:4,\npart.ts\n#EXT-X-ENDLIST") }
	protected val device = FakeDevice { library.getMissingBytesOfOthers(it) }
	protected lateinit var covers: DownloadCovers
	protected lateinit var catalog: CatalogRepository
	protected lateinit var database: ZappDatabase
	protected lateinit var library: MediathekRepository
	protected lateinit var controller: DownloadController
	protected lateinit var createController: () -> DownloadController

	@Before
	fun setUp() {
		assumeTrue(BuildConfig.DOWNLOADS_ENABLED)
		WorkManagerTestInitHelper.initializeTestWorkManager(context)
		ShadowEnvironment.addExternalDir(temporaryFolder.newFolder().path)
		database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java).build()
		library = MediathekRepository(database, activeProfile)

		catalog = CatalogRepository(listOf(source), testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel })
		val httpClient = fakeHttpClient { request ->
			if (isOffline) throw IOException("No internet.")
			answer(request)
		}
		val files = DownloadFiles(context, settings)
		val streams = DownloadStreams(httpClient, settings) { streamCache }
		val notifications = DownloadNotifications(context, activeProfile, library::getDownloadOwner)

		// the worker finds these on its own
		stopKoin()
		startKoin {
			modules(
				module {
					single { httpClient }
					single { files }
					single { streams }
					single { notifications }
					single { device.conditions }
				}
			)
		}

		// no network means no picture
		covers = DownloadCovers(temporaryFolder.newFolder()) { url, target -> if (!isOffline) target.writeText(url) }
		createController = {
			DownloadController(
				context, scope, library, testUnitedCatalog(catalog, listOf(source), temporaryFolder.root), settings, files, streams, notifications, device.conditions, covers
			)
		}
		controller = createController()
		controller.startUp()
	}

	@After
	fun tearDown() {
		scope.cancel()
		stopKoin()
		streamCache.release()
		if (::database.isInitialized) database.close()
	}

	protected suspend fun startDownload(id: String = "a"): PersistedMediathekShow {
		val show = source.loadVideo(source.item(id)).copy(apiId = "ard:$id", title = "tagesschau", imageUrl = "https://example.com/picture.jpg")
		val showId = library.persistOrUpdateShow(show).first().id
		controller.start(showId, Quality.Medium)
		return show(showId)
	}

	protected suspend fun show(id: Int) = library.getPersistedShow(id).first()

	protected fun stateOfWork(show: PersistedMediathekShow): WorkInfo.State = workOf(show).state

	protected fun networkOfWork(show: PersistedMediathekShow): NetworkType = workOf(show).constraints.requiredNetworkType

	protected fun workOf(show: PersistedMediathekShow): WorkInfo {
		return WorkManager.getInstance(context).getWorkInfosByTag(show.id.toString()).get().single()
	}

	protected fun letRun(show: PersistedMediathekShow) {
		WorkManagerTestInitHelper.getTestDriver(context)!!.setAllConstraintsMet(workOf(show).id)
	}

	protected suspend fun awaitStatus(id: Int, status: DownloadStatus): PersistedMediathekShow {
		return withTimeout(60.seconds) { library.getPersistedShow(id).first { it.downloadStatus == status } }
	}
}
