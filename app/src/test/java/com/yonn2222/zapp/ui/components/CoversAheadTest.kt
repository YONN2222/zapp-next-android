package com.yonn2222.zapp.ui.components

import android.app.Application
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.decode.DataSource
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CoversAheadTest {

	private val compose = createComposeRule()

	/** The page of the test is not part of the app. */
	private val page = object : ExternalResource() {
		override fun before() {
			val activity = ActivityInfo().apply {
				name = ComponentActivity::class.java.name
				packageName = context.packageName
			}
			shadowOf(context.packageManager).addOrUpdateActivity(activity)
		}
	}

	@get:Rule
	val rules: RuleChain = RuleChain.outerRule(page).around(compose)

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private val loader = ImageLoader(context)

	/** A poster of ARTE is narrower than its card. */
	private val poster = File(context.cacheDir, "poster.png").also { file ->
		file.outputStream().use { createBitmap(300, 450).compress(Bitmap.CompressFormat.PNG, 100, it) }
	}

	@Test
	fun aCardAndLoadingAheadShareThePictureInTheMemory() {
		assertEquals(DataSource.DISK, loadAhead())

		var cardSource: DataSource? = null
		compose.setContent {
			AsyncImage(
				poster, null, loader, Modifier.size(310.dp, 413.dp),
				onState = { (it as? AsyncImagePainter.State.Success)?.let { state -> cardSource = state.result.dataSource } },
				contentScale = ContentScale.Crop
			)
		}
		compose.waitUntil(60_000) { cardSource != null }

		assertEquals(DataSource.MEMORY_CACHE, cardSource)
		assertEquals(DataSource.MEMORY_CACHE, loadAhead())
	}

	private fun loadAhead(): DataSource = runBlocking {
		(loader.execute(ImageRequest.Builder(context).data(poster).sizeOfCard(310, 413).build()) as SuccessResult).dataSource
	}
}
