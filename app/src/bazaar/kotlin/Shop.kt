package com.flapjaw.game

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.util.Base64
import android.util.Log
import android.view.View
import com.flapjaw.game.stage.*
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.Poster
import com.flapjaw.game.ui.PuppetView
import com.flapjaw.game.ui.Screen
import com.flapjaw.game.ui.dp
import com.flapjaw.game.ui.tall
import org.json.JSONException
import org.json.JSONObject
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import kotlin.concurrent.thread

/**
 * Two rounds are free, then a monthly subscription through Bazaar. Only the phone that starts the rounds needs it.
 * There is no server, so Bazaar's signed list of running subscriptions decides. A month that was paid also counts without internet.
 */
object Shop {
    const val SELLS = true
    /** The app's RSA key from Bazaar's developer panel (in-app billing). Without it no payment can be checked, so nothing is sold. */
    const val KEY = ""
    const val PRODUCT = "monthly_full"
    const val TYPE = "subs"
    const val FREE = 2
    private const val DAY = 86_400_000L
    /** Tests have no key of the store's. */
    internal var key = KEY

    private fun kept(ctx: Context) = ctx.getSharedPreferences("shop", 0)

    /** Whether the month Bazaar last told us about is still running. Turning the clock back doesn't stretch it. */
    fun bought(ctx: Context, now: Long = System.currentTimeMillis()): Boolean = kept(ctx).run {
        val seen = getLong("seen", 0); val data = getString("data", "")!!
        now > seen - DAY && now < paidUntil(data, seen) && real(data, getString("signature", "")!!)
    }
    /** The end of the 30 days that were running when Bazaar said yes, and three days for a phone that is offline at the renewal. Bazaar gives no end date. */
    private fun paidUntil(data: String, seen: Long): Long {
        val from = try { JSONObject(data).optLong("purchaseTime") } catch (e: JSONException) { return 0 }
        return from + ((seen - from).coerceAtLeast(0) / (30 * DAY) + 1) * 30 * DAY + 3 * DAY
    }

    /** Rounds this phone may still start. shortcut: wiping the app's data gives the free ones back, count them elsewhere if people do that. */
    fun left(ctx: Context) = if (bought(ctx)) Int.MAX_VALUE else (FREE - kept(ctx).getInt("rounds", 0)).coerceAtLeast(0)
    fun played(ctx: Context) { kept(ctx).run { edit().putInt("rounds", getInt("rounds", 0) + 1).apply() } }
    fun open(act: MainActivity) = act.go(ShopScreen(act))

    /** True when Bazaar signed this purchase of our product, and it was not paid back. */
    internal fun real(data: String, signature: String): Boolean = data.isNotEmpty() && key.isNotEmpty() && try {
        val rsa = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.decode(key, Base64.DEFAULT)))
        val signed = Signature.getInstance("SHA1withRSA").run { initVerify(rsa); update(data.toByteArray()); verify(Base64.decode(signature, Base64.DEFAULT)) }
        signed && JSONObject(data).run { getString("packageName") == Edition.PACKAGE && getString("productId") == PRODUCT && optInt("purchaseState") == 0 }
    } catch (e: Exception) { Log.w("flapjaw", "purchase", e); false } // a damaged key, signature or text all mean the same: not bought

    internal fun keep(ctx: Context, data: String, signature: String, now: Long = System.currentTimeMillis()): Boolean {
        if (!real(data, signature)) return false
        kept(ctx).edit().putString("data", data).putString("signature", signature).putLong("seen", now).apply(); return true
    }

    /** At every start: did the subscription renew, or was it bought on another phone? A no changes nothing, the paid month just runs out. */
    fun recall(ctx: Context) { if (key.isNotEmpty()) Bazaar.ask(ctx, { it.restore(ctx) }) {} }
}

/** Bazaar's billing service. The calls are those of IInAppBillingService.aidl in github.com/cafebazaar/Poolakey (Apache 2.0), in its order. */
class Bazaar(private val service: IBinder) {
    companion object {
        private const val NAME = "com.android.vending.billing.IInAppBillingService"
        private const val STORE = "com.farsitel.bazaar"
        private const val API = 3
        private val main = Handler(Looper.getMainLooper())

        /** Runs [work] in the background with the service. [then] gets null when Bazaar is missing or didn't answer. */
        fun <R : Any> ask(ctx: Context, work: (Bazaar) -> R?, then: (R?) -> Unit) {
            val app = ctx.applicationContext; var over = false
            lateinit var line: ServiceConnection
            fun end(r: R?) { if (over) return; over = true; runCatching { app.unbindService(line) }; then(r) } // unbinding throws if binding never worked
            line = object : ServiceConnection {
                override fun onServiceConnected(n: ComponentName?, b: IBinder?) { if (b == null) return end(null); thread(name = "bazaar") {
                    val r = try { work(Bazaar(b)) } catch (e: Exception) { Log.w("flapjaw", "bazaar", e); null } // it's another app: anything can come back
                    main.post { end(r) }
                } }
                override fun onServiceDisconnected(n: ComponentName?) = end(null)
                fun onNullBinding(n: ComponentName?) = end(null) // Android 8 and up call it; the android.jar we build with is older, so no "override"
            }
            val there = try { app.bindService(Intent("ir.cafebazaar.pardakht.InAppBillingService.BIND").setPackage(STORE), line, Context.BIND_AUTO_CREATE) } catch (e: SecurityException) { false }
            if (there) main.postDelayed({ end(null) }, 20_000) else main.post { end(null) }
        }
    }

    private fun call(number: Int, write: Parcel.() -> Unit): Bundle? {
        val out = Parcel.obtain(); val back = Parcel.obtain()
        try {
            out.writeInterfaceToken(NAME); out.writeInt(API); out.write()
            if (!service.transact(Binder.FIRST_CALL_TRANSACTION + number, out, back, 0)) return null
            back.readException()
            return if (back.readInt() != 0) Bundle.CREATOR.createFromParcel(back).apply { classLoader = Bazaar::class.java.classLoader } else null
        } finally { out.recycle(); back.recycle() }
    }
    private fun Bundle.ok() = code(this) == 0

    /** The price as Bazaar writes it, or null. */
    fun price(): String? = call(1) {
        writeString(Edition.PACKAGE); writeString(Shop.TYPE)
        writeInt(1); Bundle().apply { putStringArrayList("ITEM_ID_LIST", arrayListOf(Shop.PRODUCT)) }.writeToParcel(this, 0)
    }?.takeIf { it.ok() }?.getStringArrayList("DETAILS_LIST")?.map { JSONObject(it) }?.firstOrNull { it.optString("productId") == Shop.PRODUCT }?.optString("price")?.ifEmpty { null }

    /** Whether a subscription is running: Bazaar leaves out those that ended. Null when it couldn't say, for example because nobody is signed in there. */
    fun restore(ctx: Context): Boolean? {
        var next: String? = null
        repeat(20) {
            val b = call(3) { writeString(Edition.PACKAGE); writeString(Shop.TYPE); writeString(next) }?.takeIf { it.ok() } ?: return null
            val data = b.getStringArrayList("INAPP_PURCHASE_DATA_LIST").orEmpty(); val signatures = b.getStringArrayList("INAPP_DATA_SIGNATURE_LIST").orEmpty()
            if (data.zip(signatures).any { (d, s) -> Shop.keep(ctx, d, s) }) return true
            next = b.getString("INAPP_CONTINUATION_TOKEN"); if (next.isNullOrEmpty()) return false
        }
        return false
    }

    /** Bazaar's own payment page. Null when this Bazaar is too old or doesn't know the product. */
    fun payment(): Intent? {
        val can = call(6) {} ?: return null
        val b = if (can.getBoolean("INTENT_V3_SUPPORT")) call(7) { writeString(Edition.PACKAGE); writeString(Shop.PRODUCT); writeString(""); writeInt(1); Bundle().writeToParcel(this, 0) }
        else if (can.getBoolean("INTENT_V2_SUPPORT")) call(5) { writeString(Edition.PACKAGE); writeString(Shop.PRODUCT); writeString(Shop.TYPE); writeString("") } else null
        @Suppress("DEPRECATION") return b?.takeIf { it.ok() }?.getParcelable("BUY_INTENT")
    }
}

/** Some versions of Bazaar send the code as a Long. Without one it isn't a yes. */
@Suppress("DEPRECATION") internal fun code(b: Bundle?): Int = (b?.get("RESPONSE_CODE") as? Number)?.toInt() ?: -1

class ShopScreen(act: MainActivity) : Screen(act) {
    override val color = C.LIME
    override val show get() = Show(Place.FOYER, color, listOf(Doll(C.TOMATO, 1, if (Shop.bought(act)) Mood.CHEER else Mood.WAVE)))
    private var price = ""
    private var said = ""
    private var busy = false

    override fun onShow() { Bazaar.ask(act, { Pair(it.restore(act) == true, it.price()) }) { r -> price = r?.second.orEmpty(); if (visible) refresh() } }

    override fun content(): View {
        val views = arrayListOf(onStage { PuppetView(act, C.TOMATO, 1, chatter = true, spot = true) }.apply { minimumHeight = act.dp(if (tall) 210 else 120) }.fill())
        if (Shop.bought(act)) { views += text(T("shop.thanks"), 19); views += text(T("shop.how"), 15); views += button(T("shop.play"), C.INK, 28) { act.back() } }
        else {
            val left = Shop.left(act)
            views += if (price.isEmpty()) text(T("shop.priceLater"), 18, bold = true) else Poster(act, T("shop.price", price), 30, C.MUSTARD, 2, center = true)
            views += text(if (left > 0) T("shop.left", left) else T("shop.over"), 17, bold = true)
            views += panel(*listOf("shop.rounds", "shop.host", "shop.renews").map { text("• " + T(it), 17) }.toTypedArray(), gap = 6)
            if (said.isNotEmpty()) views += text(T(said), 17, bold = true).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
            views += button(T("shop.buy"), C.INK, 26, !busy) { buy() }
            views += button(T("shop.restore"), sp = 19, enabled = !busy) { again() }
            views += text(T("shop.how"), 15)
        }
        return scroll(column(bar(T("shop.title")), *views.toTypedArray(), gap = 16))
    }

    private fun say(key: String, working: Boolean = false) { said = key; busy = working; if (visible) refresh() }

    private fun buy() {
        if (Shop.key.isEmpty()) return say("shop.noKey") // Bazaar would take the money and we couldn't tell
        say("shop.opening", true)
        Bazaar.ask(act, { it.payment() }) { page ->
            if (page == null) return@ask say("shop.noBazaar")
            if (!visible) return@ask say("")
            act.launch(page) { d ->
                val data = d?.getStringExtra("INAPP_PURCHASE_DATA"); val signature = d?.getStringExtra("INAPP_DATA_SIGNATURE")
                if (d == null) say("shop.stopped")
                else if (code(d.extras) == 0 && data != null && signature != null && Shop.keep(act, data, signature)) say("")
                else again() // paid perhaps, but the answer was no good: Bazaar's list decides
            }
        }
    }

    private fun again() { say("shop.asking", true); Bazaar.ask(act, { it.restore(act) }) { r -> say(if (r == true) "" else if (r == false) "shop.nothing" else "shop.noBazaar") } }
}
