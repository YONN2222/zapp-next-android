package com.yonn2222.zapp.ui.sync

import android.app.Application
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import com.yonn2222.zapp.data.sync.FakeCloud
import com.yonn2222.zapp.data.sync.SyncProblem
import com.yonn2222.zapp.data.sync.TestDevice
import com.yonn2222.zapp.data.sync.testAccount
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SyncViewModelTest {

	private val cloud = FakeCloud()
	private val phone = TestDevice("phone", cloud)
	private val television = TestDevice("television", cloud)

	@Before
	fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

	@After
	fun tearDown() {
		listOf(phone, television).forEach { it.close() }
		Dispatchers.resetMain()
	}

	@Test
	fun nothingHappensBeforeTheUserHasSeenTheProfiles() = runBlocking {
		phone.profiles.update(FIRST_PROFILE, "Lea", "king")
		phone.toggle("a")
		phone.connect().sync()
		val guest = television.createProfile("Gast", "red", "b")
		val writeCount = cloud.writeCount
		val viewModel = viewModel(television)

		viewModel.connectWebDav(testAccount.folderUrl, " lea ", "app-password")
		val panel = viewModel.awaitPanel() as SyncPanel.Profiles

		// the open one becomes the chosen one
		assertEquals(listOf("Gast"), panel.firstTime.localProfiles.map { it.name })
		assertEquals(panel.firstTime.file.profiles.keys.toList(), panel.firstTime.choices)
		assertEquals(writeCount, cloud.writeCount)
		assertNull(television.state.account.value.value)

		viewModel.confirm(panel, onlyHere = setOf(guest.id), chosenId = panel.firstTime.choices.single())
		withTimeout(60.seconds) { television.state.lastSyncAt.value.first { it > 0 } }
		assertNull(viewModel.panel.value)
		assertEquals(listOf("Lea", "Gast"), television.profiles.profiles.value.map { it.name })
		assertEquals(listOf("ard:a"), television.savedIds())
		assertTrue("Gast" !in cloud.text!!)
	}

	@Test
	fun signingInAgainKeepsPrivateProfilesPrivate() = runBlocking {
		val secret = phone.createProfile("Geheim", "black", "x")
		phone.connect(onlyHere = setOf(secret.id)).toggle("a")
		phone.sync()

		listOf({ }, { runBlocking { phone.sync.disconnect(deletesFile = false) } }).forEach { before ->
			before()
			val viewModel = viewModel(phone)
			viewModel.connectWebDav(testAccount.folderUrl, "lea", "app-password")
			val panel = viewModel.awaitPanel() as SyncPanel.Profiles
			assertEquals(setOf(secret.id), panel.firstTime.onlyHere)
		}
		assertTrue("Geheim" !in cloud.text!!)
	}

	@Test
	fun wrongAddressesAndPasswordsAreNamed() = runBlocking {
		val viewModel = viewModel(phone)

		viewModel.connectWebDav("http://cloud.example.org", "lea", "app-password")
		assertEquals(SyncProblem.Address, (viewModel.awaitPanel() as SyncPanel.Failure).problem)
		viewModel.connectWebDav(testAccount.folderUrl, "lea", "falsch")
		assertEquals(SyncProblem.SignIn, (viewModel.awaitPanel() as SyncPanel.Failure).problem)
		viewModel.connectNextcloud("nicht so")
		assertEquals(SyncProblem.Address, (viewModel.awaitPanel() as SyncPanel.Failure).problem)
		assertNull(phone.state.account.value.value)
	}

	@Test
	fun aFileThatCanNotBeDeletedKeepsTheConnection() = runBlocking {
		phone.connect().toggle("a")
		phone.sync()
		val viewModel = viewModel(phone)
		cloud.nextCodes += 503

		viewModel.disconnect(deletesFile = true)

		assertEquals(SyncProblem.Server, (viewModel.awaitPanel() as SyncPanel.Failure).problem)
		assertTrue(phone.state.account.value.value != null && cloud.text != null)
	}

	private fun viewModel(device: TestDevice) =
		SyncViewModel(device.sync, device.login, CoroutineScope(Dispatchers.Unconfined), device.state)

	private suspend fun SyncViewModel.awaitPanel() =
		withTimeout(60.seconds) { panel.first { it != null && it != SyncPanel.Connecting } }
}
