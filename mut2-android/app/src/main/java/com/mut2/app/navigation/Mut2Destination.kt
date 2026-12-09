package com.mut2.app.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.mut2.core.ui.R

enum class Mut2Destination(
    val route: String,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
) {
    Home("home", R.string.tab_home, R.drawable.ic_home),
    Explore("explore", R.string.tab_explore, R.drawable.ic_explore),
    Create("create", R.string.tab_create, R.drawable.ic_create),
    Messages("messages", R.string.tab_messages, R.drawable.ic_messages),
    Profile("profile", R.string.tab_profile, R.drawable.ic_profile);

    companion object {
        val tabs: List<Mut2Destination> = entries.toList()
    }
}
