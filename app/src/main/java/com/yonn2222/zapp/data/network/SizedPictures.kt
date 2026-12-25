package com.yonn2222.zapp.data.network

import android.content.Context
import coil3.Extras
import coil3.SingletonImageLoader
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.size.Dimension
import coil3.transition.CrossfadeTransition
import coil3.transition.Transition
import coil3.transition.TransitionTarget
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val FADE_MILLIS = 150

/** Set for the large picture of a page, which stays sharp also if the user saves data. */
val IS_MAIN_PICTURE = Extras.Key(default = false)

/** Set for a size that is already on the device, below the right one that is still loading. */
val IS_STORED_PICTURE = Extras.Key(default = false)

/** Asks for every picture in the size it is drawn in. */
class SizedPictures(private val meteredNetwork: MeteredNetwork) : Interceptor {

	override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
		val request = chain.request
		val url = request.data as? String
		val width = (chain.size.width as? Dimension.Pixels)?.px
		if (url == null || width == null) return chain.proceed()

		val isMainPicture = request.extras[IS_MAIN_PICTURE] == true
		val neededWidth = PictureSizes.neededWidth(width, (chain.size.height as? Dimension.Pixels)?.px, isMainPicture)
		val address = PictureSizes.address(url, neededWidth, !isMainPicture && meteredNetwork.isUsed)

		val chosen = if (request.extras[IS_STORED_PICTURE] == true) storedInstead(request.context, url, address) else address
		if (chosen == null) return ErrorResult(null, request, IOException("Not needed or not stored."))

		return chain.withRequest(request.newBuilder().data(chosen).build()).proceed()
	}

	/** @return null if the right size is stored itself, showing both would decode it twice */
	private suspend fun storedInstead(context: Context, url: String, address: String): String? = withContext(Dispatchers.IO) {
		val diskCache = SingletonImageLoader.get(context).diskCache
		fun isStored(address: String) = diskCache?.openSnapshot(address)?.use { true } == true

		if (isStored(address)) null else PictureSizes.largestFirst(url).find(::isStored)
	}
}

/** Only pictures that come from the server fade in, stored ones are just there. */
object FadeNewPictures : Transition.Factory {

	private val fade = CrossfadeTransition.Factory(FADE_MILLIS)

	override fun create(target: TransitionTarget, result: ImageResult): Transition {
		val isNew = result is SuccessResult && result.dataSource == DataSource.NETWORK
		return (if (isNew) fade else Transition.Factory.NONE).create(target, result)
	}
}
