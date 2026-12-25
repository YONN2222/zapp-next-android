package com.yonn2222.zapp.player

import android.app.Application
import android.content.Intent
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.di.KoinModules
import com.yonn2222.zapp.ui.main.MainActivity
import java.io.IOException
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ProfileChangeTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()

	@After
	fun tearDown() = stopKoin()

	private fun startApp() = startKoin {
		androidContext(context)
		modules(
			KoinModules.AppModule,
			module { single { OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build() } }
		)
	}.koin

	@Test
	fun onlyTheEnlargedPlayerBringsTheAppBack() {
		WorkManagerTestInitHelper.initializeTestWorkManager(context)
		startApp()
		val player = Robolectric.buildActivity(PlayerActivity::class.java).create().get()

		// the profile changes while the small picture is there, then the app is already in front
		player.onPictureInPictureModeChanged(true, Configuration())
		player.finish()
		assertNull(shadowOf(player).nextStartedActivity)

		player.onPictureInPictureModeChanged(false, Configuration())
		player.finish()
		assertEquals(MainActivity::class.java.name, shadowOf(player).nextStartedActivity.component?.className)
	}

	@Test
	fun theVideoIsClosedWhileTheOldProfileIsStillActive() {
		WorkManagerTestInitHelper.initializeTestWorkManager(context)
		val koin = startApp()
		val store = koin.get<ProfileStore>()
		val other = store.create("Lea", "red")!!
		val service = Robolectric.buildService(BackgroundPlayerService::class.java).create()
		val player = (service.get().onBind(Intent()) as BackgroundPlayerService.Binder).player
		player.load(VideoInfo(title = "Live", url = "https://example.com/live.m3u8"))
		var videoWhenLeft: VideoInfo? = player.currentVideo.value
		koin.get<ActiveProfile>().addLeaveListener { videoWhenLeft = player.currentVideo.value }

		assertEquals("Live", videoWhenLeft?.title)
		store.activate(other.id)

		assertNull(videoWhenLeft)
		assertEquals(0, player.output.value.mediaItemCount)
		assertTrue(store.activeId.value == other.id)
		service.destroy()
	}
}
