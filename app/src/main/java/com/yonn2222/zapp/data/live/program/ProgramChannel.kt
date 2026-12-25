package com.yonn2222.zapp.data.live.program

import com.yonn2222.zapp.data.catalog.zdf.ZDF_CHANNEL

/** Our channel id. */
internal const val ZDF = "zdf"

/**
 * Where one of our channels is found in the programme.
 *
 * @param channel id of the channel
 * @param region id of the entries of our regional variant
 * @param common id of the entries which all regions share
 */
internal class ProgramChannel(val channel: String, val region: String = channel, val common: String = channel) {

	/** @return the shows of our variant, sorted by start */
	fun selectShows(days: List<StoredDay>): List<StoredShow> {
		val shows = days.flatMap { it.channels?.get(channel).orEmpty() }
		val regional = shows.filter { it.channelId == region }
		val shared = shows.filter { show ->
			show.channelId == common && regional.none { it.start < show.end && show.start < it.end }
		}

		// a show on the border of two parts of a day is listed twice
		return (regional + shared).distinctBy { it.start }.sortedBy { it.start }
	}
}

/** By our channel id. The parliament channels have no programme. */
internal val PROGRAM_CHANNELS = mapOf(
	ZDF to ProgramChannel(ZDF_CHANNEL),
	"das_erste" to ProgramChannel("daserste"),
	"arte" to ProgramChannel("arte"),
	"dreisat" to ProgramChannel("3sat"),
	"kika" to ProgramChannel("kika"),
	"phoenix" to ProgramChannel("phoenix"),
	"tagesschau24" to ProgramChannel("tagesschau24"),
	"ard_alpha" to ProgramChannel("alpha"),
	"zdf_info" to ProgramChannel("info"),
	"zdf_neo" to ProgramChannel("neo"),
	"one" to ProgramChannel("one"),
	"br_nord" to ProgramChannel("br"),
	"br_sued" to ProgramChannel("br"),
	"hr" to ProgramChannel("hr"),
	"mdr_sachsen" to ProgramChannel("mdr", region = "mdrs"),
	"mdr_sachsen_anhalt" to ProgramChannel("mdr", region = "mdrsa"),
	"mdr_thueringen" to ProgramChannel("mdr", region = "mdrth"),
	"ndr_hh" to ProgramChannel("ndr", region = "ndrhh"),
	"ndr_mv" to ProgramChannel("ndr", region = "ndrmvp"),
	"ndr_nds" to ProgramChannel("ndr", region = "ndrnds"),
	"ndr_sh" to ProgramChannel("ndr", region = "ndrsh"),
	"rbb_berlin" to ProgramChannel("rbb", region = "rbbbe"),
	"rbb_brandenburg" to ProgramChannel("rbb", region = "rbbbr"),
	"rb" to ProgramChannel("radiobremen"),
	"sr" to ProgramChannel("sr"),
	// SWR has no own id for shared shows, they are listed as one of both regions
	"swr_bw" to ProgramChannel("swr", region = "swrbw", common = "swrrp"),
	"swr_rp" to ProgramChannel("swr", region = "swrrp", common = "swrbw"),
	// the one WDR stream shows the window of Köln
	"wdr" to ProgramChannel("wdr", region = "wdrkoel")
)
