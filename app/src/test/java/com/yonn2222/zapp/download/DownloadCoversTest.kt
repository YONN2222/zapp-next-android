package com.yonn2222.zapp.download

import android.app.Application
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import com.yonn2222.zapp.data.network.MeteredNetwork
import com.yonn2222.zapp.data.network.SizedPictures
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** With the picture loader of the app, which asks for other sizes than the catalog names. */
@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DownloadCoversTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private val covers = createDownloadCovers(context)

	@After
	fun tearDown() = SingletonImageLoader.reset()

	@Test
	fun coverIsKeptAlthoughItIsLoadedInAnotherSize() = runBlocking<Unit> {
		val asked = CopyOnWriteArrayList<String>()
		val client = fakeHttpClient { request ->
			asked += request.url.toString()
			FakeAnswer(200, "picture")
		}
		SingletonImageLoader.setUnsafe(
			ImageLoader.Builder(context)
				.components {
					add(SizedPictures(MeteredNetwork { false }))
					add(OkHttpNetworkFetcherFactory(callFactory = { client }))
					add(Decoder.Factory { _, _, _ -> Decoder { DecodeResult(ColorImage(Color.RED), isSampled = false) } })
				}
				.diskCache { DiskCache.Builder().directory(context.cacheDir.resolve("images")).build() }
				.build()
		)
		val address = "https://api.ardmediathek.de/image-service/images/urn:ard:image:1?ch=1&w=960"

		covers.keep(1, address)

		assertEquals(false, address in asked)
		assertEquals("picture", covers.find(1)?.readText())
	}
}
