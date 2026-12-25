package com.yonn2222.zapp.ui.main

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.CatalogSource
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.VideoPreparer
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.catalog.testUnitedCatalog
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.awaitCancellation
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PlaybackViewModelTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private val database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java).build()

	@After
	fun tearDown() = database.close()

	@Test
	fun anotherProfileCancelsAVideoThatIsStillLoading() {
		val fake = FakeCatalogSource(Broadcaster.Ard)
		val source = object : CatalogSource by fake {
			override suspend fun loadVideo(item: CatalogItem) = awaitCancellation()
		}
		val activeProfile = ActiveProfile(context)
		val catalog = CatalogRepository(
			listOf(source), testRowGroups, HomeRowsFile(context.cacheDir), { everyChannel },
			parsingContext = EmptyCoroutineContext
		)
		val library = MediathekRepository(database, activeProfile)
		val united = testUnitedCatalog(catalog, listOf(source), context.cacheDir)
		val viewModel = PlaybackViewModel(VideoPreparer(catalog, library, united), activeProfile)

		viewModel.play(fake.item("a"))
		assertTrue(viewModel.isLoading.value)
		activeProfile.change("other")

		assertFalse(viewModel.isLoading.value)
	}
}
