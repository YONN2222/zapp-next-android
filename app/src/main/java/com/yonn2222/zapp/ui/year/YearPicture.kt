package com.yonn2222.zapp.ui.year

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.history.YearInReview
import com.yonn2222.zapp.data.history.YearPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val WIDTH = 1080
private const val HEIGHT = 1920
private const val MARGIN = 96
private const val LOGO_SIZE = 72
private const val LINE_GAP = 24

/** Opens the share dialog of the system with the picture. */
suspend fun shareYearPicture(context: Context, review: YearInReview, showsTitles: Boolean) {
	val file = withContext(Dispatchers.IO) {
		File(context.cacheDir, "shared/zapp_year.png").apply {
			parentFile!!.mkdirs()
			outputStream().use { yearPicture(context, review, showsTitles).compress(Bitmap.CompressFormat.PNG, 100, it) }
		}
	}
	val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)

	val intent = Intent(Intent.ACTION_SEND)
		.setType("image/png")
		.putExtra(Intent.EXTRA_STREAM, uri)
		.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
	// the share dialog needs it to show the picture
	intent.clipData = ClipData.newRawUri(null, uri)

	context.startActivity(Intent.createChooser(intent, null))
}

/** 1080 x 1920 pixels. No covers on it, they belong to the broadcasters. */
fun yearPicture(context: Context, review: YearInReview, showsTitles: Boolean): Bitmap {
	val texts = YearTexts(context, review)
	val bitmap = createBitmap(WIDTH, HEIGHT)
	val canvas = Canvas(bitmap)
	canvas.drawColor(Color.BLACK)

	val title = paint(context, R.font.barlow_condensed_semibold, size = 96f)
	val heading = paint(context, R.font.barlow_regular, size = 39f, color = Color.LTGRAY)
	val value = paint(context, R.font.barlow_semibold, size = 51f)

	val titleLayout = centered(texts.heading(YearPage.Summary), title)
	canvas.draw(titleLayout, MARGIN)

	val lines = texts.summaryLines(showsTitles).flatMap { (lineHeading, lineValue) ->
		listOf(centered(lineHeading, heading) to LINE_GAP, centered(lineValue, value) to 0)
	}
	val linesHeight = lines.sumOf { (layout, gap) -> layout.height + gap }
	// in the middle of what the title and the mark leave
	val top = MARGIN + titleLayout.height
	val bottom = HEIGHT - MARGIN - LOGO_SIZE
	var y = top + (bottom - top - linesHeight).coerceAtLeast(0) / 2

	lines.forEach { (layout, gap) ->
		y += gap
		canvas.draw(layout, y)
		y += layout.height
	}

	drawMark(context, canvas, value)
	return bitmap
}

private fun paint(context: Context, font: Int, size: Float, color: Int = Color.WHITE): TextPaint {
	return TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
		typeface = ResourcesCompat.getFont(context, font)
		textSize = size
		this.color = color
	}
}

private fun centered(text: String, paint: TextPaint): StaticLayout {
	return StaticLayout.Builder.obtain(text, 0, text.length, paint, WIDTH - 2 * MARGIN)
		.setAlignment(Layout.Alignment.ALIGN_CENTER)
		.setMaxLines(2)
		.setEllipsize(TextUtils.TruncateAt.END)
		.build()
}

private fun Canvas.draw(layout: StaticLayout, y: Int) {
	withTranslation(MARGIN.toFloat(), y.toFloat()) { layout.draw(this) }
}

private fun drawMark(context: Context, canvas: Canvas, paint: TextPaint) {
	val name = "Zapp Next"
	val gap = 24
	val left = (WIDTH - LOGO_SIZE - gap - paint.measureText(name).toInt()) / 2
	val top = HEIGHT - MARGIN - LOGO_SIZE

	ContextCompat.getDrawable(context, R.drawable.ic_zapp_tv)?.run {
		setBounds(left, top, left + LOGO_SIZE, top + LOGO_SIZE)
		draw(canvas)
	}
	canvas.drawText(name, (left + LOGO_SIZE + gap).toFloat(), top + LOGO_SIZE * 0.75f, paint)
}
