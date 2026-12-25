package com.yonn2222.zapp.data.live

import com.yonn2222.zapp.data.live.api.IZappBackendApiService
import com.yonn2222.zapp.data.live.api.model.Channel
import com.yonn2222.zapp.data.live.api.model.Show
import com.yonn2222.zapp.data.live.api.model.ShowResponse
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import org.joda.time.DateTime
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.mockito.kotlin.*

@ExperimentalCoroutinesApi
@RunWith(JUnit4::class)
class ProgramInfoRepositoryTest {

	private lateinit var zappApi: IZappBackendApiService
	private lateinit var programInfoRepository: ProgramInfoRepository

	@Before
	fun setup() {
		zappApi = mock()
		programInfoRepository = ProgramInfoRepository(zappApi)
	}

	@Test(expected = RuntimeException::class)
	fun testGetShowThrowsWithEmptyApiResult() = runBlocking {
		// prepare
		val showResponse = ShowResponse()
		whenever(zappApi.getShows(any())).thenReturn(showResponse)

		// act
		programInfoRepository.getShow(Channel.ARTE.toString())

		Unit
	}

	@Test
	fun testApiIsCalledOnlyOnceForUpToDateShow() = runBlocking {
		// prepare
		val apiShow = getUpToDateShow()
		val showResponse = ShowResponse(listOf(apiShow))
		whenever(zappApi.getShows(Channel.ARTE.toString()))
			.thenReturn(showResponse)

		// act
		val show = programInfoRepository.getShow(Channel.ARTE.toString())
		programInfoRepository.getShow(Channel.ARTE.toString())

		// assert
		Assert.assertEquals(apiShow.title, show.title)
		Assert.assertEquals(apiShow.subtitle, show.subtitle)
		Assert.assertEquals(apiShow.description, show.description)
		Assert.assertEquals(apiShow.startTime, show.startTime.toString())
		Assert.assertEquals(apiShow.endTime, show.endTime.toString())
		verify(zappApi, times(1)).getShows(any())

		Unit
	}

	private fun getUpToDateShow(): Show {
		return Show(
			title = "title",
			subtitle = "subtitle",
			description = "description",
			startTime = DateTime.now().minusHours(1).toString(),
			endTime = DateTime.now().plusHours(1).toString(),
		)
	}
}
