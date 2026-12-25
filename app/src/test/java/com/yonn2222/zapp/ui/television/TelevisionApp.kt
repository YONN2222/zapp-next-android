package com.yonn2222.zapp.ui.television

import android.app.Application
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Looper
import android.view.KeyEvent
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.testing.WorkManagerTestInitHelper
import coil3.ColorImage
import coil3.Image
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogSource
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.HomeFilter
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.live.program.ChannelProgram
import com.yonn2222.zapp.data.live.program.ProgramRepository
import com.yonn2222.zapp.data.live.program.ProgramShow
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.EntryOrder
import com.yonn2222.zapp.data.settings.defaultHomeEntries
import com.yonn2222.zapp.data.usage.UsageNumbers
import com.yonn2222.zapp.di.KoinModules
import com.yonn2222.zapp.ui.main.MainScreen
import com.yonn2222.zapp.ui.theme.KinoTheme
import java.io.IOException
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import okhttp3.OkHttpClient
import org.joda.time.DateTime
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.qualifier.named
import org.koin.dsl.module
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

/** The whole app on a television, with broadcasters that answer from the memory. */
class TelevisionApp : TestRule {

	val compose = createAndroidComposeRule<ComponentActivity>()
	val context: Application = ApplicationProvider.getApplicationContext()
	val ard = FakeCatalogSource(Broadcaster.Ard)
	val zdf = FakeCatalogSource(Broadcaster.Zdf)

	/** Addresses in the order in which they were asked for. */
	val loadedPictures = CopyOnWriteArrayList<String>()

	/** Draws a picture for its address. */
	var picture: (String) -> Image = { ColorImage(Color.DKGRAY) }

	val koin: Koin
		get() = GlobalContext.get()

	private val setUp = object : ExternalResource() {
		override fun before() {
			// the activity only is in the manifest of instrumented tests
			val activity = ActivityInfo().apply {
				name = ComponentActivity::class.java.name
				packageName = context.packageName
				theme = androidx.appcompat.R.style.Theme_AppCompat_NoActionBar
			}
			shadowOf(context.packageManager).addOrUpdateActivity(activity)

			InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
			WorkManagerTestInitHelper.initializeTestWorkManager(context)
			SingletonImageLoader.setUnsafe(
				ImageLoader.Builder(context)
					.components { add(Interceptor(::answerWithPicture)) }
					.build()
			)
			startKoin {
				allowOverride(true)
				androidContext(context)
				modules(KoinModules.AppModule, fakes())
			}
		}

		override fun after() = stopKoin()
	}

	override fun apply(base: Statement, description: Description): Statement =
		RuleChain.outerRule(setUp).around(compose).apply(base, description)

	private fun fakes() = module {
		single { OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build() }
		single<List<CatalogSource>>(named("sources")) { listOf(ard, zdf) }
		// the question would take the focus in builds with a server
		single { UsageNumbers(get(), get(), get(), "smarttv", serverUrl = "", websiteId = "") }
		single {
			Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java).allowMainThreadQueries().build()
		}
		single {
			mock<ProgramRepository> {
				onBlocking { getPrograms(any()) } doAnswer { call ->
					call.getArgument<List<String>>(0).associateWith { ChannelProgram(programShow("Show of $it"), emptyList()) }
				}
			}
		}
	}

	private suspend fun answerWithPicture(chain: Interceptor.Chain): ImageResult {
		val url = chain.request.data.toString()
		loadedPictures += url
		return SuccessResult(picture(url), chain.request, DataSource.MEMORY)
	}

	/** Only these rows on home, whatever stands there by default. */
	fun showRows(vararg keys: String) {
		val defaults = defaultHomeEntries(koin.get(), koin.get<HomeFilter>().rules, emptyList())
		koin.get<AppSettings>().homeRows.set(EntryOrder(keys.toList(), defaults.toSet() - keys.toSet()))
	}

	fun start() = compose.setContent {
		KinoTheme {
			MainScreen(koin.get(), requestedRoute = null, onRouteOpened = {})
		}
	}

	/** Like a remote control, also for the back key. An open panel has a window of its own. */
	fun press(vararg keys: Int) = keys.forEach { key ->
		compose.runOnUiThread {
			val window: Window.Callback = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing } ?: compose.activity
			window.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
			window.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
		}
		compose.waitForIdle()
	}

	/** Pages load in the background, and time only passes for them when it is moved on. */
	fun waitFor(condition: () -> Boolean) = compose.waitUntil(60_000) {
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
		condition()
	}

	fun assertFocus(name: String) {
		val focused = isFocused() and (hasContentDescription(name) or hasText(name))
		try {
			waitFor { compose.onAllNodes(focused).fetchSemanticsNodes().isNotEmpty() }
		} catch (_: ComposeTimeoutException) {
			throw AssertionError("expected $name but the focus is on ${focusedNames()}")
		}
	}

	fun isShown(name: String): Boolean =
		compose.onAllNodes(hasContentDescription(name) or hasText(name)).fetchSemanticsNodes().isNotEmpty()

	fun focusedNames(): List<String> = compose.onAllNodes(isFocused()).fetchSemanticsNodes().map { node ->
		val texts = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
		(texts + node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).joinToString()
	}
}

fun programShow(title: String) = ProgramShow(
	title = title,
	description = "About $title",
	start = DateTime.now().minusMinutes(20),
	end = DateTime.now().plusMinutes(40),
	imageUrl = "live"
)

/** Items named "[name] 1", "[name] 2" and so on. */
fun FakeCatalogSource.series(name: String, count: Int) = List(count) { index ->
	val id = "$name ${index + 1}"
	CatalogItem(
		id, broadcaster, CatalogItemKind.Series, id,
		description = "About $id",
		channel = "Das Erste",
		landscapeImageUrl = "wide $id",
		portraitImageUrl = "tall $id"
	)
}

const val TELEVISION = "de-w960dp-h540dp-land-television-xhdpi"
