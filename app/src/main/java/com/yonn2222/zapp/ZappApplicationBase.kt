package com.yonn2222.zapp

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.transitionFactory
import com.yonn2222.zapp.data.collections.CollectionRepository
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.live.ChannelRepository
import com.yonn2222.zapp.data.network.FadeNewPictures
import com.yonn2222.zapp.data.network.PictureFetcher
import com.yonn2222.zapp.data.network.SizedPictures
import com.yonn2222.zapp.data.personal.ExpiryWorker
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.profiles.ProfileCleaner
import com.yonn2222.zapp.data.reminders.remindersOf
import com.yonn2222.zapp.data.sync.SyncRepository
import com.yonn2222.zapp.data.sync.SyncStarter
import com.yonn2222.zapp.di.KoinModules
import com.yonn2222.zapp.download.DownloadController
import com.yonn2222.zapp.util.NotificationHelper.createBackgroundPlaybackChannel
import com.yonn2222.zapp.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.core.logger.Level
import org.koin.core.qualifier.named

private const val MAX_IMAGE_BYTES = 250L * 1024 * 1024
private const val WIDGET_DELAY_MILLIS = 2_000L

abstract class ZappApplicationBase : Application(), SingletonImageLoader.Factory {

	val channelRepository: ChannelRepository
		get() = koin.get()

	private lateinit var koin: Koin

	/** Before Android 13 only activities use the language of the app, but widgets and notifications need it too. */
	override fun attachBaseContext(base: Context) {
		super.attachBaseContext(ContextCompat.getContextForLanguage(base))
	}

	override fun onCreate() {
		super.onCreate()

		setUpLogging()
		createBackgroundPlaybackChannel(this)

		koin = startKoin {
			androidLogger(Level.ERROR)
			androidContext(this@ZappApplicationBase)
			modules(KoinModules.AppModule)
		}.koin

		// unit tests start the app without it
		if (WorkManager.isInitialized()) {
			koin.get<DownloadController>().startUp()
			planExpiryNotifications()
			koin.get<ProfileCleaner>().finishDeletions()
		}
		restoreReminders()
		keepWidgetsUpToDate()
		koin.get<CoroutineScope>().launch { koin.get<SyncRepository>().forgetDeletionsIfNotConnected() }
	}

	/** Also of those who are not using the app now. */
	private fun restoreReminders() {
		koin.get<ActiveProfile>().profiles.value.forEach { remindersOf(it.id, koin.get(), koin.get()).restoreAlarms() }
	}

	/** When a page of the app is left and at once when the profile changes. Leaving is also the time to sync. */
	private fun keepWidgetsUpToDate() {
		val scope = koin.get<CoroutineScope>()
		var waiting: Job? = null

		registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
			override fun onActivityStopped(activity: Activity) {
				waiting?.cancel()
				waiting = scope.launch {
					// the player stores its position, and moving between two pages is not leaving
					delay(WIDGET_DELAY_MILLIS)
					koin.get<WidgetUpdater>().update()
					koin.get<SyncStarter>().onLeft()
				}
			}

			override fun onActivityStarted(activity: Activity) = koin.get<SyncStarter>().onOpened()

			override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
			override fun onActivityResumed(activity: Activity) = Unit
			override fun onActivityPaused(activity: Activity) = Unit
			override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
			override fun onActivityDestroyed(activity: Activity) = Unit
		})

		scope.launch {
			koin.get<ActiveProfile>().id.drop(1).collect { koin.get<WidgetUpdater>().update() }
		}
	}

	/** Once at the start and after every change of the list or the collections. */
	private fun planExpiryNotifications() {
		val saved = koin.get<SavedItemRepository>().getSavedTitles()
		val collections = koin.get<CollectionRepository>().getCollections()

		koin.get<CoroutineScope>().launch {
			combine(saved, collections) { _, _ -> }.collect { ExpiryWorker.schedule(this@ZappApplicationBase) }
		}
	}

	override fun newImageLoader(context: Context): ImageLoader {
		return ImageLoader.Builder(context)
			.components {
				val network = OkHttpNetworkFetcherFactory(callFactory = { koin.get<OkHttpClient>(named("images")) })
				add(SizedPictures(koin.get()))
				add(PictureFetcher.Factory(network, koin.get()))
			}
			.diskCache {
				DiskCache.Builder()
					.directory(context.cacheDir.resolve("images"))
					.maxSizeBytes(MAX_IMAGE_BYTES)
					.build()
			}
			.transitionFactory(FadeNewPictures)
			.build()
	}

	protected abstract fun setUpLogging()
}
