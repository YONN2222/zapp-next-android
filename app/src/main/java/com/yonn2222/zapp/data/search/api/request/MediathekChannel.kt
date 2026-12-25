package com.yonn2222.zapp.data.search.api.request

/** @param title how the app writes it, the servers use other spellings */
enum class MediathekChannel(val apiId: String, val title: String = apiId) {

	Ard("ARD"),
	ArdAlpha("ARD-alpha"),
	Zdf("ZDF"),
	ZdfNeo("ZDFneo"),
	ZdfInfo("ZDFinfo"),
	Swr("SWR"),
	Ndr("NDR"),
	Br("BR"),
	Arte("ARTE.DE", "ARTE"),
	Dw("DW"),
	DreiSat("3Sat", "3sat"),
	Sr("SR"),
	Srf("SRF"),
	Mdr("MDR"),
	KiKa("KiKA"),
	Hr("HR"),
	Rbb("RBB"),
	Orf("ORF"),
	Wdr("WDR"),
	Phoenix("PHOENIX", "phoenix"),
	Funk("Funk.net", "funk"),
	RbTv("rbtv"),
	ZdfTivi("ZDF-tivi"),
	One("ONE"),
	Tagesschau24("tagesschau24");

	companion object {

		/** @return the given name if it is not in the list */
		fun titleOf(name: String): String = entries.find { it.apiId.equals(name, ignoreCase = true) }?.title ?: name
	}
}
