package com.yonn2222.zapp.data.live.program

import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.JsonFile
import java.io.File
import org.joda.time.LocalDate

private const val NAME_PREFIX = "program_"

/** The version is part of the name because the format can change with every release. */
private const val NAME_SUFFIX = "_${BuildConfig.VERSION_CODE}.json"

/**
 * Keeps the loaded programme days on disk. Blocks and is not thread safe,
 * [ProgramDayStore] takes care of both.
 */
internal class ProgramDayFile(private val directory: File) {

	/** @return null if there is no readable file */
	fun read(date: LocalDate): StoredDay? = file(date).read()

	fun write(date: LocalDate, day: StoredDay) = file(date).write(day)

	/** Also deletes the files of other app versions. */
	fun deleteDaysBefore(date: LocalDate) {
		// names start with the date, so they sort like the dates
		val oldestName = NAME_PREFIX + date

		directory.listFiles().orEmpty()
			.filter { it.name.startsWith(NAME_PREFIX) }
			.filter { it.name < oldestName || NAME_SUFFIX !in it.name }
			.forEach { it.delete() }
	}

	private fun file(date: LocalDate): JsonFile<StoredDay> {
		return JsonFile(File(directory, NAME_PREFIX + date + NAME_SUFFIX), StoredDay::class.java)
	}
}
