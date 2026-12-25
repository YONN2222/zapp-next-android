package com.yonn2222.zapp.data.sync

import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.Profile
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import timber.log.Timber

private const val MAX_TRIES = 3

/** After this many it waits for the user, otherwise the server could lock the account. */
private const val MAX_REFUSED_SIGN_INS = 3

/**
 * What the user sees before the first sync.
 *
 * @param links profiles on this device that are already in the file, see [linkProfiles]
 * @param choices ids in the file, see [profilesToChoose]
 * @param onlyHere ids of profiles that already stay on this device
 */
class FirstTime(
	val file: SyncFile,
	val localProfiles: List<LocalProfile>,
	val links: Map<String, String>,
	val choices: List<String>,
	val onlyHere: Set<String>
)

/** Keeps the profiles of all devices of the user the same, with one file on a server of the user. */
class SyncRepository(
	private val database: ZappDatabase,
	private val profiles: ProfileStore,
	private val settings: AppSettings,
	private val state: SyncState,
	private val client: OkHttpClient,
	private val secretText: SecretText,
	private val login: NextcloudLogin,
	private val currentMillis: () -> Long = System::currentTimeMillis
) {

	private val reader = SyncReader(database, settings, state.deviceId)
	private val writer = SyncWriter(database, settings)
	private val syncedProfiles = SyncedProfiles(profiles, state, writer)
	private val run = SyncRun(profiles, state, reader, writer, syncedProfiles)
	private val mutex = Mutex()

	private val _isRunning = MutableStateFlow(false)
	val isRunning: StateFlow<Boolean> = _isRunning

	/** @throws IOException */
	suspend fun findProfiles(account: SyncAccount): FirstTime = withContext(Dispatchers.Main.immediate) {
		val isConnected = isConnectedTo(account)
		val known = if (isConnected) state.links.value.value else emptyMap()
		val deletedHere = if (isConnected) state.deletedProfiles.value.value.keys else emptySet()
		val completeFile = readFile(WebDavFile(client, account).read()) ?: SyncFile()
		val file = completeFile.copy(profiles = completeFile.profiles - deletedHere)

		val localProfiles = profiles.profiles.value.map { reader.describe(it, reader.read(it)) }
		// new ones do not need an id yet
		val links = linkProfiles(localProfiles, known, localProfiles.map { it.id }.toSet(), deletedHere, file, createId = { "" })
			.filterValues { it in file.profiles }
		val onlyHere = state.onlyHere.value.value
		val openProfile = localProfiles.first { it.id == profiles.activeId.value }
		val choices = if (openProfile.id in onlyHere) emptyList() else profilesToChoose(openProfile, links, file)
		// the open one becomes the chosen one, and an unused one disappears
		val shownProfiles = localProfiles.filter { if (it == openProfile) choices.isEmpty() else !it.isUnused }

		FirstTime(file, shownProfiles, links, choices, onlyHere)
	}

	private fun isConnectedTo(account: SyncAccount) = state.account.value.value?.let(account::isSamePlace) == true

	/**
	 * Signing in again to the same folder goes on where it stopped. Waits for a run that has already started,
	 * so nothing of an old account gets into the new one.
	 *
	 * @param onlyHere ids of profiles that stay on this device
	 * @param chosen id and entry of the profile in the file that the open one becomes, see [profilesToChoose]
	 * @throws SyncException if the password can not be stored safely
	 */
	suspend fun connect(
		account: SyncAccount,
		onlyHere: Set<String>,
		chosen: Pair<String, SyncEntry>? = null
	) = mutex.withLock {
		val encryptedPassword = secretText.encrypt(account.password)

		if (!isConnectedTo(account)) {
			state.forgetAccount()
			forgetDeletions()
		}
		state.setOnlyHere(onlyHere)
		state.forgetFailures()
		if (chosen != null) {
			val (fileId, entry) = chosen
			val openProfile = profiles.profiles.value.first { it.id == profiles.activeId.value }
			state.links.set(state.links.value.value + (openProfile.id to fileId))
			syncedProfiles.takeOver(openProfile, entry)
		}
		state.account.set(StoredAccount(account.folderUrl, account.name, encryptedPassword, account.nextcloudUrl))
	}

	/** @throws IOException if the file could not be deleted, then nothing has changed */
	suspend fun disconnect(deletesFile: Boolean) = mutex.withLock {
		val account = state.account.value.value ?: return@withLock

		try {
			val openAccount = open(account)
			if (deletesFile) {
				WebDavFile(client, openAccount).delete()
			}
			login.signOut(openAccount)
		} catch (e: SyncException) {
			// a password that can not be read any more must not stop anybody from disconnecting
			if (deletesFile) throw e
		}
		state.forgetAccount()
		forgetDeletions()
	}

	/** Without a connection nobody needs to know what was deleted. */
	suspend fun forgetDeletionsIfNotConnected() {
		if (state.account.value.value == null) {
			forgetDeletions()
		}
	}

	private suspend fun forgetDeletions() = profiles.profiles.value.forEach { writer.forgetDeletions(it.id) }

	/** @return true if this device has something that is not in the file yet */
	suspend fun hasNewChanges(): Boolean {
		if (state.account.value.value == null) {
			return false
		}

		val (known, unknown) = profilesToSync().partition { it.id in state.links.value.value }
		return state.deletedProfiles.value.value.values.any { it.changedBy == null } ||
			state.comingBack.value.value.isNotEmpty() ||
			known.any(::hasNewSettings) ||
			database.syncDao().hasNewChanges(known.map { it.id }) ||
			unknown.any { !reader.read(it).lists.isEmpty }
	}

	private fun hasNewSettings(profile: Profile): Boolean {
		val settings = settings.of(profile.id)
		val changes = settings.followedSeriesChanges.value.value.values + settings.ownRowsChanges.value.value.values +
			listOfNotNull(profile.change)
		return changes.any { it.changedBy == null }
	}

	private fun profilesToSync() = profiles.profiles.value.filter { it.id !in state.onlyHere.value.value }

	/**
	 * Never fails, [SyncState.problem] tells how it went. Waits for a run that has already started.
	 *
	 * @param isAskedByUser false waits longer after every failure and gives up after several refused sign-ins
	 */
	suspend fun sync(isAskedByUser: Boolean) = withContext(Dispatchers.Main.immediate) {
		mutex.withLock {
			val account = state.account.value.value
			val mayTry = isAskedByUser ||
				(state.refusedSignIns.value.value < MAX_REFUSED_SIGN_INS && !state.isWaiting(currentMillis()))
			if (account == null || !mayTry) {
				return@withLock
			}

			_isRunning.value = true
			try {
				val problem = syncUntilWritten(WebDavFile(client, open(account)))
				state.problem.set(problem)
				state.forgetFailures()
				state.lastSyncAt.set(currentMillis())
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				// without the exception, its text can contain the address
				Timber.w("could not sync: %s", problemOf(e))
				state.problem.set(problemOf(e))
				state.noteFailure(currentMillis())
				if (problemOf(e) == SyncProblem.SignIn) {
					state.refusedSignIns.set(state.refusedSignIns.value.value + 1)
				}
			} finally {
				_isRunning.value = false
			}
		}
	}

	/** @return a problem that did not stop it */
	private suspend fun syncUntilWritten(remoteFile: WebDavFile): SyncProblem? {
		repeat(MAX_TRIES) {
			try {
				return run.syncOnce(remoteFile, hasNewChanges())
			} catch (e: ChangedMeanwhileException) {
				Timber.d("another device was faster")
			}
		}
		throw SyncException(SyncProblem.Busy)
	}

	private fun open(account: StoredAccount) =
		SyncAccount(account.folderUrl, account.name, secretText.decrypt(account.encryptedPassword), account.nextcloudUrl)
}

fun problemOf(e: Exception): SyncProblem = when (e) {
	is SyncException -> e.problem
	is NewerSyncFileException -> SyncProblem.Newer
	is BrokenSyncFileException -> SyncProblem.Broken
	is IOException -> SyncProblem.Offline
	else -> SyncProblem.Server
}
