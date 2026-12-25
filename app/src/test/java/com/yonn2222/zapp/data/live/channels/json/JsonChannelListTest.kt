package com.yonn2222.zapp.data.live.channels.json

import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.AutoCloseKoinTest
import com.yonn2222.zapp.data.live.channels.IChannelList
import java.util.*
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** After adding a channel also run tools/check-streams.sh, which asks the real servers. */
@RunWith(RobolectricTestRunner::class)
class JsonChannelListTest : AutoCloseKoinTest() {

	private lateinit var channelList: IChannelList

	@Before
	fun setup() {
		channelList = JsonChannelList(ApplicationProvider.getApplicationContext())
	}

	@Test
	fun channelsValid() {
		Assert.assertTrue("channel list is not empty", channelList.size() > 0)
		val ids: MutableSet<String> = HashSet()

		for (channel in channelList) {
			Assert.assertNotNull("channel is not null", channel)

			val id = channel.id

			Assert.assertNotNull("$id id is not null", id)
			Assert.assertFalse("$id id is not taken", ids.contains(id))
			Assert.assertNotNull("$id name is not null", channel.name)
			Assert.assertTrue("$id stream is a playlist", channel.streamUrl.matches(Regex("https?://.+\\.m3u8")))
			Assert.assertNotEquals("$id has a color set", 0, channel.color)
			Assert.assertNotEquals("$id has a drawable id set", 0, channel.drawableId)

			ids.add(id)
		}
	}
}
