package com.selwiro.lxmusic.ui.navigation

import androidx.annotation.StringRes
import com.selwiro.lxmusic.R

enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
) {
    Search(route = "search", labelRes = R.string.nav_search),
    Songlist(route = "songlist", labelRes = R.string.nav_songlist),
    Leaderboard(route = "leaderboard", labelRes = R.string.nav_leaderboard),
    Mine(route = "mine", labelRes = R.string.nav_mine),
}
