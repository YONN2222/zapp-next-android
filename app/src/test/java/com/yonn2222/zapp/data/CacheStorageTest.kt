package com.yonn2222.zapp.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CacheStorageTest {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private val imageLoader = ImageLoader.Builder(context)
		.diskCache { DiskCache.Builder().directory(context.cacheDir.resolve("images")).build() }
		.build()
	private val storage = CacheStorage(context.cacheDir) { imageLoader }

	@Test
	fun clearingKeepsDownloadsProgressAndSettings() = runTest {
		val rows = context.cacheDir.resolve("rows/ard.json").withBytes(2000)
		val download = context.filesDir.resolve("film.mp4").withBytes(10)
		val library = context.getDatabasePath("library").withBytes(10)
		AppSettings(context, ActiveProfile(context)).showsHero.set(false)
		assertEquals(2000, storage.size())

		storage.clear()

		assertFalse(rows.exists())
		assertTrue(download.exists())
		assertTrue(library.exists())
		assertEquals(false, AppSettings(context, ActiveProfile(context)).showsHero.value.value)
	}

	@Test
	fun picturesCanBeStoredAgainAfterClearing() = runTest {
		storePicture("a")
		storage.clear()

		assertEquals(null, imageLoader.diskCache!!.openSnapshot("a"))
		storePicture("b")
		assertTrue(imageLoader.diskCache!!.openSnapshot("b") != null)
	}

	private fun storePicture(key: String) {
		val editor = imageLoader.diskCache!!.openEditor(key)!!
		editor.data.toFile().writeBytes(ByteArray(10))
		editor.metadata.toFile().writeBytes(ByteArray(1))
		editor.commit()
	}

	private fun File.withBytes(count: Int): File {
		parentFile!!.mkdirs()
		writeBytes(ByteArray(count))
		return this
	}
}
