package com.mut2.app.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.mut2.core.ui.R

enum class Mut2Destination(
    val route: String,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
    @DrawableRes val selectedIconRes: Int? = null,
) {
    Home("home", R.string.tab_home, R.drawable.ic_mut2_home_outline, R.drawable.ic_mut2_home_filled),
    Reels("reels", R.string.tab_reels, R.drawable.ic_mut2_reels),
    Messages("messages", R.string.tab_messages, R.drawable.ic_mut2_direct),
    Search("search", R.string.tab_search, R.drawable.ic_mut2_search),
    Profile("profile", R.string.tab_profile, R.drawable.ic_profile),
    Create("create", R.string.tab_create, R.drawable.ic_mut2_plus);

    companion object {
        val tabs: List<Mut2Destination> = listOf(Home, Reels, Messages, Search, Profile)
    }
}
