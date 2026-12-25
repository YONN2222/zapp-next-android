package com.yonn2222.zapp.ui.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.sync.FirstTime
import com.yonn2222.zapp.data.sync.NextcloudLogin
import com.yonn2222.zapp.data.sync.SyncAccount

import com.yonn2222.zapp.data.sync.SyncProblem
import com.yonn2222.zapp.data.sync.SyncRepository
import com.yonn2222.zapp.data.sync.SyncState
import com.yonn2222.zapp.data.sync.parseAddress
import com.yonn2222.zapp.data.sync.problemOf
import com.yonn2222.zapp.data.sync.profileEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

sealed interface SyncPanel {

	data object NextcloudForm : SyncPanel

	data object WebDavForm : SyncPanel

	data object Connecting : SyncPanel

	/** Waits until the user has signed in on this page. */
	class SignIn(val loginUrl: String) : SyncPanel

	/** Nothing has been changed yet. */
	class Profiles(val account: SyncAccount, val firstTime: FirstTime) : SyncPanel

	data object Disconnect : SyncPanel

	class Failure(val problem: SyncProblem) : SyncPanel
}

class SyncViewModel(
	private val repository: SyncRepository,
	private val login: NextcloudLogin,
	/** Goes on after the page was closed. */
	private val applicationScope: CoroutineScope,
	val state: SyncState
) : ViewModel() {

	private val _panel = MutableStateFlow<SyncPanel?>(null)

	/** Null if none is open. */
	val panel: StateFlow<SyncPanel?> = _panel

	val isRunning: StateFlow<Boolean> = repository.isRunning

	private var connecting: Job? = null

	fun open(panel: SyncPanel) {
		_panel.value = panel
	}

	fun close() {
		connecting?.cancel()
		(_panel.value as? SyncPanel.Profiles)?.let { forgetPassword(it.account) }
		_panel.value = null
	}

	/** Nobody uses the new one, so the server should not know it any more either. */
	private fun forgetPassword(account: SyncAccount) = applicationScope.launch { login.signOut(account) }

	override fun onCleared() = close()

	fun connectNextcloud(address: String) = connect {
		val url = parseAddress(address)
		if (url == null) {
			_panel.value = SyncPanel.Failure(SyncProblem.Address)
			return@connect
		}

		val session = login.start(url)
		_panel.value = SyncPanel.SignIn(session.loginUrl)

		val account = login.waitForAccount(session)
		_panel.value = if (account == null) null else findProfiles(account)
	}

	fun connectWebDav(address: String, name: String, password: String) = connect {
		val url = parseAddress(address)
		_panel.value = if (url == null) {
			SyncPanel.Failure(SyncProblem.Address)
		} else {
			findProfiles(SyncAccount(url.toString(), name.trim(), password))
		}
	}

	/**
	 * @param onlyHere ids of profiles that stay on this device
	 * @param chosenId of a profile in the file, null if there was no choice
	 */
	fun confirm(panel: SyncPanel.Profiles, onlyHere: Set<String>, chosenId: String?) = attempt {
		_panel.value = SyncPanel.Connecting
		val chosen = panel.firstTime.file.profiles[chosenId]?.profileEntry?.let { chosenId!! to it }
		try {
			repository.connect(panel.account, onlyHere, chosen)
		} catch (e: Exception) {
			forgetPassword(panel.account)
			throw e
		}
		_panel.value = null
		syncNow()
	}

	fun syncNow() {
		applicationScope.launch { repository.sync(isAskedByUser = true) }
	}

	fun setSynced(profileId: String, isSynced: Boolean) {
		state.setSynced(profileId, isSynced)
		if (isSynced) syncNow()
	}

	fun disconnect(deletesFile: Boolean) = attempt {
		_panel.value = SyncPanel.Connecting
		repository.disconnect(deletesFile)
		_panel.value = null
	}

	private fun connect(action: suspend () -> Unit) {
		_panel.value = SyncPanel.Connecting
		connecting?.cancel()
		connecting = attempt(action)
	}

	private suspend fun findProfiles(account: SyncAccount): SyncPanel = try {
		SyncPanel.Profiles(account, repository.findProfiles(account))
	} catch (e: Exception) {
		forgetPassword(account)
		throw e
	}

	private fun attempt(action: suspend () -> Unit): Job = viewModelScope.launch {
		try {
			action()
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w("could not connect: %s", problemOf(e))
			_panel.value = SyncPanel.Failure(problemOf(e))
		}
	}
}
