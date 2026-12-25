package com.yonn2222.zapp.ui.profiles

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.profiles.Profile
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType

class ProfilePictureResources(@DrawableRes val image: Int, @StringRes val label: Int)

/** By their names in [com.yonn2222.zapp.data.profiles.PROFILE_PICTURES]. */
val profilePictures = mapOf(
	"blue" to ProfilePictureResources(R.drawable.avatar_blue, R.string.avatar_blue),
	"red" to ProfilePictureResources(R.drawable.avatar_red, R.string.avatar_red),
	"green" to ProfilePictureResources(R.drawable.avatar_green, R.string.avatar_green),
	"yellow" to ProfilePictureResources(R.drawable.avatar_yellow, R.string.avatar_yellow),
	"turquoise" to ProfilePictureResources(R.drawable.avatar_turquoise, R.string.avatar_turquoise),
	"orange" to ProfilePictureResources(R.drawable.avatar_orange, R.string.avatar_orange),
	"white" to ProfilePictureResources(R.drawable.avatar_white, R.string.avatar_white),
	"black" to ProfilePictureResources(R.drawable.avatar_black, R.string.avatar_black),
	"king" to ProfilePictureResources(R.drawable.avatar_king, R.string.avatar_king),
	"dj" to ProfilePictureResources(R.drawable.avatar_dj, R.string.avatar_dj),
	"detective" to ProfilePictureResources(R.drawable.avatar_detective, R.string.avatar_detective),
	"astronaut" to ProfilePictureResources(R.drawable.avatar_astronaut, R.string.avatar_astronaut),
	"monster" to ProfilePictureResources(R.drawable.avatar_monster, R.string.avatar_monster),
	"night_owl" to ProfilePictureResources(R.drawable.avatar_night_owl, R.string.avatar_night_owl),
	"popcorn" to ProfilePictureResources(R.drawable.avatar_popcorn, R.string.avatar_popcorn),
	"pirate" to ProfilePictureResources(R.drawable.avatar_pirate, R.string.avatar_pirate),
	"elf" to ProfilePictureResources(R.drawable.avatar_elf, R.string.avatar_elf),
	"gamer" to ProfilePictureResources(R.drawable.avatar_gamer, R.string.avatar_gamer),
	"summer" to ProfilePictureResources(R.drawable.avatar_summer, R.string.avatar_summer),
	"in_love" to ProfilePictureResources(R.drawable.avatar_in_love, R.string.avatar_in_love)
)

/** One of our round characters, the modifier gives the size. Another version of the app may know more of them. */
@Composable
fun ProfilePicture(name: String, modifier: Modifier, contentDescription: String? = null) {
	val picture = profilePictures[name] ?: profilePictures.getValue("blue")
	Image(painterResource(picture.image), contentDescription, modifier)
}

/** Picture with the name of the profile below. */
@Composable
fun ProfileCard(
	profile: Profile,
	width: Dp,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	nameModifier: Modifier = Modifier,
	isActive: Boolean = false,
	isEnabled: Boolean = true,
	picture: @Composable () -> Unit
) {
	Column(
		modifier = modifier
			.width(width)
			.kinoClickable(KinoShapes.Cover, isEnabled = isEnabled, onClick = onClick)
			.semantics { selected = isActive },
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(10.dp)
	) {
		picture()
		Text(profile.name, nameModifier, style = KinoType.Button, maxLines = 1, overflow = TextOverflow.Ellipsis)
	}
}
