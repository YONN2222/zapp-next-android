package com.yonn2222.zapp.data

import android.util.AtomicFile
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.lang.reflect.Type

/** Keeps one value as JSON on disk. Blocks and is not thread safe. */
class JsonFile<T : Any>(file: File, private val type: Type) {

	private val atomicFile = AtomicFile(file)

	/** @return null if there is no readable file */
	fun read(): T? {
		if (!atomicFile.baseFile.exists()) {
			return null
		}

		return try {
			sharedGson.fromJson<T>(atomicFile.readFully().decodeToString(), type)
		} catch (e: Exception) {
			Timber.w(e, "could not read %s", atomicFile.baseFile.name)
			null
		}
	}

	fun write(value: T) {
		val json = sharedGson.toJson(value, type).toByteArray()

		try {
			val stream = atomicFile.startWrite()

			try {
				stream.write(json)
				atomicFile.finishWrite(stream)
			} catch (e: IOException) {
				atomicFile.failWrite(stream)
				throw e
			}
		} catch (e: IOException) {
			Timber.w(e, "could not write %s", atomicFile.baseFile.name)
		}
	}
}
