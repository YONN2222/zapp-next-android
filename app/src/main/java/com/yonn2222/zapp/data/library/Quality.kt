package com.yonn2222.zapp.data.library

import androidx.annotation.StringRes
import com.yonn2222.zapp.R

enum class Quality(@StringRes val labelResId: Int) {

	Low(R.string.fragment_mediathek_qualities_low),
	Medium(R.string.fragment_mediathek_qualities_medium),
	High(R.string.fragment_mediathek_qualities_high);

}
