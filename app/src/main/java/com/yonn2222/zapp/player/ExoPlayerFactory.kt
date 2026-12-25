package com.yonn2222.zapp.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import okhttp3.OkHttpClient

fun createExoPlayer(
	context: Context,
	httpClient: OkHttpClient,
	streamCache: Cache,
	trackSelector: DefaultTrackSelector,
	isOnMobileData: () -> Boolean
): ExoPlayer {
	val audioAttributes = AudioAttributes.Builder()
		.setUsage(C.USAGE_MEDIA)
		.setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
		.build()
	val dataSourceFactory = CacheDataSource.Factory()
		.setCache(streamCache)
		.setUpstreamDataSourceFactory(DefaultDataSource.Factory(context, OkHttpDataSource.Factory(httpClient)))
		// only downloads are stored
		.setCacheWriteDataSinkFactory(null)
		.setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
	// try software decoders when the hardware decoder can not handle a video
	val renderersFactory = DefaultRenderersFactory(context).setEnableDecoderFallback(true)

	return ExoPlayer.Builder(context, renderersFactory)
		.setTrackSelector(trackSelector)
		.setLoadControl(PlayerBuffer(bufferSize(context), isOnMobileData))
		.setWakeMode(C.WAKE_MODE_NETWORK)
		.setAudioAttributes(audioAttributes, true)
		.setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
		.build()
}
