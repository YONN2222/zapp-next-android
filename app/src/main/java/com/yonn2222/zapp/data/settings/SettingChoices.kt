package com.yonn2222.zapp.data.settings

// The names are stored on the device, so they must never change.

enum class StartPage { Home, Live, Search, MyList, LastOpened }

enum class CardSize(val scale: Float) { Small(0.85f), Normal(1f), Large(1.2f) }

enum class GlassLook { Clear, Normal, Solid }

enum class LiveView { Cards, List }

enum class LiveFilter { All, Favorites, Regional, Kids }

enum class AudioChoice { German, Original }

/** [Automatic] shows them if the video has no German audio or if they are switched on in the system. */
enum class SubtitleChoice { Automatic, Always, Never }

val SKIP_LENGTHS = listOf(5, 10, 15, 30)
