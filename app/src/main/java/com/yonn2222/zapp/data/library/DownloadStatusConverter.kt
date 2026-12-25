package com.yonn2222.zapp.data.library

import androidx.room.TypeConverter

class DownloadStatusConverter {

	companion object {

		@TypeConverter
		@JvmStatic
		fun fromDownloadStatus(value: DownloadStatus): Int {
			return value.ordinal
		}

		@TypeConverter
		@JvmStatic
		fun toDownloadStatus(value: Int): DownloadStatus {
			return DownloadStatus.entries[value]
		}

	}
}
