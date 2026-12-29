package com.flapjaw.game

import android.content.Context

/** Our own version is free, so there is nothing to sell. app/src/bazaar has the store's. */
object Shop {
    const val SELLS = false
    fun left(ctx: Context) = Int.MAX_VALUE
    fun played(ctx: Context) {}
    fun recall(ctx: Context) {}
    fun open(act: MainActivity) {}
}
