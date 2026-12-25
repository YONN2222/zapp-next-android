package com.yonn2222.zapp.data.live

import android.annotation.SuppressLint
import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.live.api.IZappBackendApiService
import com.yonn2222.zapp.data.live.api.model.ChannelInfo
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.live.channels.IChannelList
import com.yonn2222.zapp.data.live.channels.PreferenceChannelOrderHelper
import com.yonn2222.zapp.data.live.channels.SimpleChannelList
import com.yonn2222.zapp.data.live.channels.json.JsonChannelList
import com.yonn2222.zapp.util.IoUtils.readAllText
import com.yonn2222.zapp.util.IoUtils.writeAllText
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber

@SuppressLint("CheckResult")
class ChannelRepository(
	private val context: Context,
	scope: CoroutineScope,
	private val zappApi: IZappBackendApiService,
	private val channelFilter: () -> ChannelFilter
) {

	companion object {

		private const val CHANNEL_INFOS_FILE_NAME = "channelInfoList.json"

	}

	/** Every channel in the default order, also those the user has hidden. */
	val allChannels: List<ChannelModel> by lazy { JsonChannelList(context).list }

	private val gson = Gson()
	private val channelOrder = PreferenceChannelOrderHelper(context)
	private var channelInfoList: Map<String, ChannelInfo> = emptyMap()

	/** In the order of the user, without the channels that are hidden here or switched off everywhere. Reads files. */
	fun getChannelList(): IChannelList {
		val filter = channelFilter()
		val channels = channelOrder.sortChannelList(JsonChannelList(context).list)
			.filter { filter.showsLiveChannel(it.id) }

		channels.forEach { channel ->
			channelInfoList[channel.id]?.let { channel.streamUrl = it.streamUrl }
		}
		return SimpleChannelList(channels)
	}

	/** Also finds channels the user has hidden, they can still be a shortcut. Null if a child may not see it. */
	fun findChannel(id: String): ChannelModel? {
		if (!channelFilter().mayOpenLiveChannel(id)) {
			return null
		}
		return getChannelList()[id] ?: allChannels.find { it.id == id }
	}

	fun deleteCachedChannelInfos() = deleteChannelInfoListFromDisk()

	private fun onChannelInfoListSuccess(channelInfoList: Map<String, ChannelInfo>) {
		try {
			writeChannelInfoListToDisk(channelInfoList)
		} catch (e: IOException) {
			Timber.e(e)
		}

		this.channelInfoList = channelInfoList
	}

	private suspend fun getChannelInfoListFromApi(): Map<String, ChannelInfo> {
		return zappApi.getChannelInfoList()
	}

	@Throws(IOException::class)
	private fun getChannelInfoListFromDisk(): Map<String, ChannelInfo> {
		context.openFileInput(CHANNEL_INFOS_FILE_NAME).use { inputStream ->
			val json = inputStream.readAllText()
			val type = object : TypeToken<Map<String?, ChannelInfo?>?>() {}.type
			return gson.fromJson(json, type)
		}
	}

	@Throws(IOException::class)
	private fun writeChannelInfoListToDisk(channelInfoList: Map<String, ChannelInfo>) {
		context.openFileOutput(CHANNEL_INFOS_FILE_NAME, Context.MODE_PRIVATE)
			.use { fileOutputStream ->
				val json = gson.toJson(channelInfoList)
				fileOutputStream.writeAllText(json)
			}
	}

	private fun deleteChannelInfoListFromDisk() {
		context.deleteFile(CHANNEL_INFOS_FILE_NAME)
	}

	init {

		scope.launch(Dispatchers.IO) {

			try {
				// load fresh urls from api
				getChannelInfoListFromApi()
			} catch (e: Exception) {
				// if api does not work, load cached list
				try {
					getChannelInfoListFromDisk()
				} catch (e: Exception) {
					// refresh failed - use bundled channel list
					null
				}
			}?.let {
				onChannelInfoListSuccess(it)
			}
		}
	}
}
