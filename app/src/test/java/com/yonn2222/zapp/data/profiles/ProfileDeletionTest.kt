package com.yonn2222.zapp.data.profiles

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.core.content.getSystemService
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.yonn2222.zapp.data.collections.CollectionRepository
import com.yonn2222.zapp.data.history.HistoryRecorder
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.reminders.Reminder
import com.yonn2222.zapp.data.reminders.ReminderReceiver
import com.yonn2222.zapp.data.reminders.ReminderRepository
import com.yonn2222.zapp.data.search.SearchRepository
import com.yonn2222.zapp.data.sync.SyncTriggers
import com.yonn2222.zapp.di.KoinModules
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.joda.time.DateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ProfileDeletionTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private val database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java)
		.allowMainThreadQueries()
		.addCallback(SyncTriggers)
		.build()
	private val koin = run {
		WorkManagerTestInitHelper.initializeTestWorkManager(context)
		startKoin {
			androidContext(context)
			modules(
				KoinModules.AppModule,
				module {
					single { database }
					single { OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build() }
				}
			)
		}.koin
	}
	private val store: ProfileStore = koin.get()
	private val library: MediathekRepository = koin.get()
	private val inAnHour = System.currentTimeMillis() + 3_600_000

	@After
	fun tearDown() {
		stopKoin()
		database.close()
	}

	@Test
	fun nothingOfADeletedProfileStays() = runBlocking {
		val other = store.create("Lea", "red")!!
		listOf(FIRST_PROFILE, other.id).forEach { profileId ->
			store.activate(profileId)
			fill(profileId)
		}

		store.activate(FIRST_PROFILE)
		store.delete(other.id)
		waitUntil { context.getSharedPreferences("profile_${other.id}", 0).all.isEmpty() }

		tables().forEach { table ->
			assertEquals(table, 0, count(table, "WHERE profileId = '${other.id}'"))
			assertTrue(table, count(table, "WHERE profileId = '$FIRST_PROFILE'") > 0)
		}
		// the show only the other one has watched is gone too
		assertEquals(1, count("PersistedMediathekShow", ""))
		assertEquals(listOf(FIRST_PROFILE), profilesWithReminders())
	}

	@Test
	fun reminderOfAnotherProfileNamesItAndOpensIt() {
		val other = store.create("Lea", "red")!!
		store.activate(other.id)
		koin.get<ReminderRepository>().toggle(reminder())
		store.activate(FIRST_PROFILE)

		ReminderReceiver().onReceive(
			context,
			Intent().putExtra("reminder_id", reminder().id).putExtra("profile_id", other.id)
		)

		val notification = shadowOf(context.getSystemService<NotificationManager>()).allNotifications.single()
		assertEquals("Lea", notification.extras.getString("android.subText"))
		val intent = shadowOf(notification.contentIntent).savedIntent
		assertEquals(other.id, intent.getStringExtra("profile_id"))
		assertEquals("arte", intent.getStringExtra("channel_id"))
	}

	private suspend fun fill(profileId: String) {
		val show = MediathekShow(apiId = "of $profileId", title = "Title", channel = "ARD", videoUrl = "https://a.de/a.mp4")
		val id = library.persistOrUpdateShow(show).first().id
		library.setPlaybackPosition(id, positionMillis = 500, durationMillis = 1000)
		koin.get<SavedItemRepository>().toggle(show)
		koin.get<SearchRepository>().saveQuery("krimi")
		koin.get<ReminderRepository>().toggle(reminder())

		val collections = koin.get<CollectionRepository>()
		collections.toggle(KeptTitle.of(show), collections.create("Urlaub")!!)

		val recorder = koin.get<HistoryRecorder>()
		val start = DateTime(2026, 12, 24, 20, 0)
		repeat(40) { recorder.playing(show, profileId, 500, 1000, start.plusSeconds(it)) }
		recorder.save()
	}

	private fun reminder() = Reminder("arte", "ARTE", "Film", start = inAnHour, end = inAnHour + 1)

	private fun tables(): List<String> = buildList {
		database.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'table'").use {
			while (it.moveToNext()) add(it.getString(0))
		}
	}.filter { table ->
		database.openHelper.readableDatabase.query("SELECT * FROM $table").use { "profileId" in it.columnNames }
	}

	private fun count(table: String, where: String): Int {
		return database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table $where").use {
			it.moveToFirst()
			it.getInt(0)
		}
	}

	private fun profilesWithReminders(): List<String> {
		return shadowOf(context.getSystemService<AlarmManager>()).scheduledAlarms
			.mapNotNull { it.operation }
			.mapNotNull { shadowOf(it).savedIntent.getStringExtra("profile_id") }
	}

	private fun waitUntil(condition: () -> Boolean) {
		val end = System.currentTimeMillis() + 60_000
		while (!condition() && System.currentTimeMillis() < end) {
			shadowOf(context.mainLooper).idle()
			Thread.sleep(20)
		}
		assertTrue(condition())
	}
}
