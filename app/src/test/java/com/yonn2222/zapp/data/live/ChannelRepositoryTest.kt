package com.yonn2222.zapp.data.live

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.testChannelTable
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.EntryOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ChannelRepositoryTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private var channelsOff = emptySet<String>()

	@Test
	fun channelsFollowTheOrderOfTheUserWithoutHiddenAndSwitchedOffOnes() {
		val repository = ChannelRepository(context, CoroutineScope(Dispatchers.Unconfined), mock()) {
			ChannelFilter(testChannelTable, channelsOff = channelsOff)
		}
		val all = repository.allChannels.map { it.id }
		assertEquals(all, repository.getChannelList().list.map { it.id })

		AppSettings(context, ActiveProfile(context)).channels
			.set(EntryOrder(keys = listOf("arte") + (all - "arte"), hiddenKeys = setOf("kika")))
		channelsOff = setOf("dreisat")

		assertEquals(
			listOf("arte") + (all - setOf("arte", "kika", "dreisat")),
			repository.getChannelList().list.map { it.id }
		)
	}
}
