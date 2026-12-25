package com.yonn2222.zapp.di

import android.net.ConnectivityManager
import androidx.core.content.getSystemService
import coil3.SingletonImageLoader
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.CacheStorage
import com.yonn2222.zapp.data.backup.BackupRepository
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CHANNEL_TABLE_FILE
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.CatalogSource
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.catalog.CurrentCountry
import com.yonn2222.zapp.data.catalog.HOME_FILTER_FILE
import com.yonn2222.zapp.data.catalog.HomeFilter
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.ItemCache
import com.yonn2222.zapp.data.catalog.ROW_GROUPS_FILE
import com.yonn2222.zapp.data.catalog.RowGroups
import com.yonn2222.zapp.data.catalog.VideoPreparer
import com.yonn2222.zapp.data.catalog.ard.ArdSource
import com.yonn2222.zapp.data.catalog.arte.ArteSource
import com.yonn2222.zapp.data.catalog.dw.DwSource
import com.yonn2222.zapp.data.catalog.orf.OrfSource
import com.yonn2222.zapp.data.catalog.phoenix.PhoenixSource
import com.yonn2222.zapp.data.catalog.srf.SrfSource
import com.yonn2222.zapp.data.catalog.united.ListedVideos
import com.yonn2222.zapp.data.catalog.united.UnitedCatalog
import com.yonn2222.zapp.data.catalog.zdf.ZdfSource
import com.yonn2222.zapp.data.collections.CollectionRepository
import com.yonn2222.zapp.data.follow.FollowRepository
import com.yonn2222.zapp.data.follow.OF_PROFILE
import com.yonn2222.zapp.data.history.HistoryRecorder
import com.yonn2222.zapp.data.history.HistoryRepository
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.live.ChannelRepository
import com.yonn2222.zapp.data.live.ProgramInfoRepository
import com.yonn2222.zapp.data.live.api.IZappBackendApiService
import com.yonn2222.zapp.data.live.api.ZappBackendApiServiceFactory
import com.yonn2222.zapp.data.live.program.ProgramRepository
import com.yonn2222.zapp.data.network.NetworkReturns
import com.yonn2222.zapp.data.network.createMeteredNetwork
import com.yonn2222.zapp.data.network.PictureQueue
import com.yonn2222.zapp.data.network.ServerRests
import com.yonn2222.zapp.data.network.UserAgentInterceptor
import com.yonn2222.zapp.data.network.trustLetsEncryptOnOldAndroid
import com.yonn2222.zapp.data.personal.PersonalRows
import com.yonn2222.zapp.data.personal.SimilarShows
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.profiles.KidsPin
import com.yonn2222.zapp.data.profiles.ProfileCleaner
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.data.reminders.ReminderAlarms
import com.yonn2222.zapp.data.reminders.ReminderRepository
import com.yonn2222.zapp.data.search.CatalogSearch
import com.yonn2222.zapp.data.search.MediathekSearch
import com.yonn2222.zapp.data.search.OwnRowRepository
import com.yonn2222.zapp.data.search.SearchRepository
import com.yonn2222.zapp.data.search.ShowImages
import com.yonn2222.zapp.data.search.api.IMediathekApiService
import com.yonn2222.zapp.data.search.api.MediathekApiServiceFactory
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.arrangedHome
import com.yonn2222.zapp.data.settings.channelFilter
import com.yonn2222.zapp.data.settings.isInSeason
import com.yonn2222.zapp.data.settings.moreHomeEntries
import com.yonn2222.zapp.data.sync.NextcloudLogin
import com.yonn2222.zapp.data.sync.SecretText
import com.yonn2222.zapp.data.sync.SyncRepository
import com.yonn2222.zapp.data.sync.SyncStarter
import com.yonn2222.zapp.data.sync.SyncState
import com.yonn2222.zapp.data.sync.syncClient
import com.yonn2222.zapp.data.usage.UsageNumbers
import com.yonn2222.zapp.data.usage.kindOfDevice
import com.yonn2222.zapp.download.DownloadController
import com.yonn2222.zapp.download.DownloadFiles
import com.yonn2222.zapp.download.DownloadNotifications
import com.yonn2222.zapp.download.DownloadStreams
import com.yonn2222.zapp.download.createDownloadConditions
import com.yonn2222.zapp.download.createDownloadCovers
import com.yonn2222.zapp.download.createStreamCache
import com.yonn2222.zapp.player.ChosenLanguages
import com.yonn2222.zapp.player.Player
import com.yonn2222.zapp.player.createCasting
import com.yonn2222.zapp.player.versions.VideoVersionRepository
import com.yonn2222.zapp.player.versions.api.createBroadcasterApi
import com.yonn2222.zapp.ui.backup.BackupViewModel
import com.yonn2222.zapp.ui.classic.ClassicDetailsViewModel
import com.yonn2222.zapp.ui.classic.ClassicViewModel
import com.yonn2222.zapp.ui.collections.CollectionViewModel
import com.yonn2222.zapp.ui.details.DetailsViewModel
import com.yonn2222.zapp.ui.download.DownloadViewModel
import com.yonn2222.zapp.ui.grid.GridViewModel
import com.yonn2222.zapp.ui.history.HistoryViewModel
import com.yonn2222.zapp.ui.home.HomeViewModel
import com.yonn2222.zapp.ui.home.PageViewModel
import com.yonn2222.zapp.ui.library.LibraryViewModel
import com.yonn2222.zapp.ui.live.LiveViewModel
import com.yonn2222.zapp.ui.main.PlaybackViewModel
import com.yonn2222.zapp.ui.program.ProgramViewModel
import com.yonn2222.zapp.ui.search.SearchViewModel
import com.yonn2222.zapp.ui.sync.SyncViewModel
import com.yonn2222.zapp.widget.WidgetUpdater
import io.noties.markwon.Markwon
import java.io.File
import kotlinx.coroutines.MainScope
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

class KoinModules {

	companion object {

		val AppModule = module {
			single { ServerRests() }
			single {
				OkHttpClient.Builder()
					.addInterceptor(get<ServerRests>())
					.addInterceptor(UserAgentInterceptor())
					.trustLetsEncryptOnOldAndroid(androidContext())
					.build()
			}

			// images must not wait for the requests of the catalog, which are limited per server
			single(named("images")) { get<OkHttpClient>().newBuilder().dispatcher(Dispatcher()).build() }
			single { PictureQueue(get()) }

			single { MainScope() }

			single { ActiveProfile(androidContext()) }
			single { AppSettings(androidContext(), get()) }
			single { ProfileCleaner(androidContext(), get(), get(), get(), get(), get(), get(), get()) }
			single { BackupRepository(androidContext(), get(), get(), get()) }
			single { SyncState(androidContext()) }
			single(named("sync")) { syncClient(get()) }
			single { NextcloudLogin(get(named("sync"))) }
			single { SyncRepository(get(), get(), get(), get(), get(named("sync")), SecretText(), get()) }
			single { SyncStarter(androidContext(), get(), get()) }
			single { KidsPin(androidContext()) }
			single { ProfileStore(get(), get(), get()) { profileId -> get<ProfileCleaner>().delete(profileId) } }
			single {
				CacheStorage(androidContext().cacheDir) { SingletonImageLoader.get(androidContext()) }
			}
			single { RowGroups(androidContext().assets.open(ROW_GROUPS_FILE).reader()) }
			single { HomeFilter(androidContext().assets.open(HOME_FILTER_FILE).reader(), get()) }
			single { ZdfSource(get(), get()) }
			single {
				val connectivity = androidContext().getSystemService<ConnectivityManager>()!!
				CurrentCountry(get(), get<AppSettings>().knownCountry, network = { connectivity.activeNetwork?.toString().orEmpty() })
			}
			single { ChannelTable(androidContext().assets.open(CHANNEL_TABLE_FILE).reader()) }
			// not a single one, because the user can change the settings
			factory { get<AppSettings>().channelFilter(get()) }
			single<List<CatalogSource>>(named("sources")) {
				listOf(
					ArdSource(get(), get()),
					get<ZdfSource>(),
					ArteSource(get(), get()),
					SrfSource(get()),
					OrfSource(get(), get(), get<CurrentCountry>()::find),
					PhoenixSource(get()),
					DwSource(get())
				)
			}
			single {
				CatalogRepository(
					sources = get(named("sources")),
					rowGroups = get(),
					homeRowsFile = HomeRowsFile(androidContext().cacheDir),
					currentCountry = get<CurrentCountry>()::find,
					channelFilter = { get() },
					homeGroups = {
						val rowGroups = get<RowGroups>()
						val rules = get<HomeFilter>().rules
						val hidden = arrangedHome(get<AppSettings>().homeRows.value.value, rowGroups, rules).hiddenKeys

						((rules.rows + moreHomeEntries(rowGroups, rules)) - hidden).filter { isInSeason(it) }.toSet()
					}
				)
			}
			single { CatalogSearch(get(named("sources")), channelFilter = { get() }) }
			single {
				OwnRowRepository(
					setting = get<AppSettings>().ownRows,
					catalogSearch = get(),
					channelFilter = { get() },
					cacheFile = File(androidContext().cacheDir, "own_rows_${BuildConfig.VERSION_CODE}.json")
				)
			}
			single { MediathekSearch(get(), channelFilter = { get() }) }
			single { ShowImages(get()) }
			single { SavedItemRepository(get(), get()) }
			single { CollectionRepository(get(), get(), get()) }
			single {
				ListedVideos(
					api = get(),
					catalogRepository = get(),
					channelTable = get(),
					channelFilter = { get() },
					currentCountry = get<CurrentCountry>()::find
				)
			}
			single {
				UnitedCatalog(
					catalogRepository = get(),
					sources = get(named("sources")),
					channelFilter = { get() },
					cache = ItemCache(File(androidContext().cacheDir, "same_videos_${BuildConfig.VERSION_CODE}.json")),
					listedVideos = get(),
					choices = get<AppSettings>().sourceChoices
				)
			}
			single {
				SimilarShows(
					catalogRepository = get(),
					sources = get(named("sources")),
					rowGroups = get(),
					channelFilter = { get() },
					cache = ItemCache(File(androidContext().cacheDir, "recommended_${BuildConfig.VERSION_CODE}.json"))
				)
			}
			single { VideoPreparer(get(), get(), get()) }
			single { UsageNumbers(get(), get(), get(), kindOfDevice(androidContext())) }

			single { Markwon.create(androidContext()) }

			single { ChannelRepository(androidContext(), get(), get(), channelFilter = { get() }) }
			single { ZappDatabase.create(androidContext()) }
			single { MediathekRepository(get(), get()) }
			single { WidgetUpdater(androidContext(), get(), get(), get(), get()) }
			single { SearchRepository(get(), get(), get()) }
			single { ReminderAlarms(androidContext()) }
			single {
				val alarms = get<ReminderAlarms>()
				val activeId = get<ActiveProfile>().id
				ReminderRepository(
					setting = get<AppSettings>().reminders,
					scheduleAlarm = { alarms.schedule(it, activeId.value) },
					cancelAlarm = { alarms.cancel(it, activeId.value) }
				)
			}
			single { FollowRepository(get<AppSettings>().followedSeries, get()) }
			factory(named(OF_PROFILE)) { (profileId: String) ->
				val settings = get<AppSettings>().boundTo(profileId)
				// with what this profile may see, not the active one
				val catalog = CatalogRepository(
					sources = get(named("sources")),
					rowGroups = get(),
					homeRowsFile = HomeRowsFile(androidContext().cacheDir),
					currentCountry = get<CurrentCountry>()::find,
					channelFilter = { settings.channelFilter(get()) }
				)
				FollowRepository(settings.followedSeries, catalog)
			}
			single { DownloadFiles(androidContext(), get()) }
			single { createStreamCache(androidContext()) }
			single { DownloadStreams(get(), get()) { get() } }
			single {
				DownloadNotifications(androidContext(), get()) { showId -> get<MediathekRepository>().getDownloadOwner(showId) }
			}
			single {
				createDownloadConditions(androidContext()) { showId -> get<MediathekRepository>().getMissingBytesOfOthers(showId) }
			}
			single { NetworkReturns(androidContext()) }
			single { createMeteredNetwork(androidContext()) }
			single { createDownloadCovers(androidContext()) }
			single { DownloadController(androidContext(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
			single {
				ZappBackendApiServiceFactory(androidContext(), get()).create()
			} bind IZappBackendApiService::class
			single {
				MediathekApiServiceFactory(androidContext(), get()).create()
			} bind IMediathekApiService::class
			single { createBroadcasterApi(get()) }
			single { VideoVersionRepository(androidContext(), get(), get()) }
			single { ProgramInfoRepository(get()) }
			single {
				ProgramRepository(
					httpClient = get(),
					directory = androidContext().cacheDir,
					programInfoRepository = get(),
					isZdfOn = { get<CatalogRepository>().isSwitchedOn(Broadcaster.Zdf) },
					loadZdfProgram = { from, to -> get<ZdfSource>().loadProgram(from, to) },
					loadZdfLiveImages = { get<ZdfSource>().loadLiveImages() }
				)
			}

			single { HistoryRepository(get(), get(), get()) }
			single { PersonalRows(get(), get(), get(), get(), get(), get(), get(), get()) }
			single { ChosenLanguages() }
			factory { HistoryRecorder(get<ZappDatabase>().historyDao()) }
			factory { Player(androidContext(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), createCasting(androidContext(), get())) }

			viewModel { PlaybackViewModel(get(), get(), get<DownloadController>()::checkFiles) }
			viewModel { HomeViewModel(get(), get(), get(), get(), get(), get()) }
			viewModel { (page: CatalogPage) -> PageViewModel(page, get(), get(), get(), get(), get(), get()) }
			viewModel { (pages: List<CatalogPage>, rowKey: String) -> GridViewModel(pages, rowKey, get(), get(), get()) }
			viewModel { (item: CatalogItem) -> DetailsViewModel(item, get(), get(), get(), get(), get()) }
			viewModel { DownloadViewModel(get(), get(), get(), get()) }
			viewModel { SearchViewModel(get(), get(), get()) }
			viewModel { ClassicViewModel(get(), get(), get(), get(), get()) }
			viewModel { (show: MediathekShow) -> ClassicDetailsViewModel(show, get(), get()) }
			viewModel { LibraryViewModel(get(), get()) }
			viewModel { CollectionViewModel(get(), get()) }
			viewModel { BackupViewModel(get(), androidContext().contentResolver) }
			viewModel { SyncViewModel(get(), get(), get(), get()) }
			viewModel { HistoryViewModel(get(), get()) }
			viewModel { LiveViewModel(get(), get(), get()) }
			viewModel { ProgramViewModel(get(), get(), get()) }
		}
	}
}
