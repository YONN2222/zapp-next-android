package com.yonn2222.zapp.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlin.math.max
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.withTimeoutOrNull

private const val WIDTH = 480
private const val HEIGHT = 270
private const val CORNER = 28f
private const val RIM = 3f
private const val RIM_ALPHA = 46

/** @return the cover with rounded corners and a light rim, null if it is not there, for example without network */
suspend fun loadCover(context: Context, url: String?): Bitmap? {
	if (url == null) {
		return null
	}
	val request = ImageRequest.Builder(context).data(url).size(WIDTH, HEIGHT).allowHardware(false).build()
	val image = withTimeoutOrNull(5.seconds) { SingletonImageLoader.get(context).execute(request).image }

	return image?.let { rounded(it.toBitmap()) }
}

/** Widgets can not clip pictures below Android 12, so the corners are part of the picture. */
private fun rounded(source: Bitmap): Bitmap {
	val result = createBitmap(WIDTH, HEIGHT)
	val canvas = Canvas(result)

	// fills the whole frame and cuts off what is too much
	val scale = max(WIDTH.toFloat() / source.width, HEIGHT.toFloat() / source.height)
	val matrix = Matrix()
	matrix.setScale(scale, scale)
	matrix.postTranslate((WIDTH - source.width * scale) / 2, (HEIGHT - source.height * scale) / 2)

	val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
	paint.shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
	canvas.drawRoundRect(RectF(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat()), CORNER, CORNER, paint)

	val rim = Paint(Paint.ANTI_ALIAS_FLAG)
	rim.style = Paint.Style.STROKE
	rim.strokeWidth = RIM
	rim.color = Color.argb(RIM_ALPHA, 255, 255, 255)
	canvas.drawRoundRect(RectF(RIM / 2, RIM / 2, WIDTH - RIM / 2, HEIGHT - RIM / 2), CORNER, CORNER, rim)
	return result
}
