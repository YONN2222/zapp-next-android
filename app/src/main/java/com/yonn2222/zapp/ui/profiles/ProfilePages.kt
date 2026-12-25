package com.yonn2222.zapp.ui.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/** Keeps the view models of all pages, but only until another profile is active. */
class ProfilePages : ViewModel() {

	private class Owner(val profileId: String) : ViewModelStoreOwner {
		override val viewModelStore = ViewModelStore()
	}

	private var owner: Owner? = null

	/** Ends everything the pages of another profile still do. */
	fun ownerOf(profileId: String): ViewModelStoreOwner {
		owner?.let { if (it.profileId == profileId) return it }

		owner?.viewModelStore?.clear()
		return Owner(profileId).also { owner = it }
	}

	override fun onCleared() {
		owner?.viewModelStore?.clear()
	}
}
