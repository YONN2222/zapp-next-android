package com.yonn2222.zapp.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlin.time.Duration.Companion.minutes
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val WORK = "sync"
private val PAUSE_AT_THE_START = 15.minutes

/** Syncs once as soon as there is a connection. Never plans itself again. */
class SyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters), KoinComponent {

	companion object {

		fun start(context: Context) {
			val work = OneTimeWorkRequestBuilder<SyncWorker>()
				.setConstraints(Constraints(requiredNetworkType = NetworkType.NOT_ROAMING))
				.build()
			WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.KEEP, work)
		}
	}

	private val repository: SyncRepository by inject()

	override suspend fun doWork(): Result {
		repository.sync(isAskedByUser = false)
		return Result.success()
	}
}

/** Decides when the sync starts by itself. */
class SyncStarter(private val context: Context, private val state: SyncState, private val repository: SyncRepository) {

	/** Call this when a page of the app opens. */
	fun onOpened() {
		val age = System.currentTimeMillis() - state.lastSyncAt.value.value
		// below 0 the clock was wrong before
		val isOld = age < 0 || age > PAUSE_AT_THE_START.inWholeMilliseconds

		if (state.account.value.value != null && isOld) {
			SyncWorker.start(context)
		}
	}

	/** Call this after the player or the app was left and has stored everything. */
	suspend fun onLeft() {
		if (repository.hasNewChanges()) {
			SyncWorker.start(context)
		}
	}
}
