package com.flapjaw.game

/** What differs between the two APKs. This one comes from GitHub and updates itself; app/src/bazaar has the store's. */
object Edition {
    const val PACKAGE = "com.flapjaw.game"
    const val UPDATES_ITSELF = true
    val MINI_GAMES = listOf("cards", "wheel", "dice", "feed", "pairs")
}
