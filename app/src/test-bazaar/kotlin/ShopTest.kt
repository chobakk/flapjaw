package com.flapjaw.game

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.*
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.flapjaw.game.model.Phase
import com.flapjaw.game.model.Rules
import com.flapjaw.game.play.Sessions
import com.flapjaw.game.ui.*
import com.flapjaw.game.update.AboutScreen
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.concurrent.TimeUnit

/** The two free rounds and the subscription, against a pretend Bazaar that speaks the billing service's wire format. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class ShopTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val day = 86_400_000L
    private lateinit var act: MainActivity

    private fun sign(s: String) = Base64.encodeToString(Signature.getInstance("SHA1withRSA").run { initSign(pair.private); update(s.toByteArray()); sign() }, Base64.NO_WRAP)
    private fun receipt(at: Long = System.currentTimeMillis(), product: String = "monthly_full", pkg: String = "com.chobakk.ververoo", state: Int = 0) =
        JSONObject().put("orderId", "o").put("packageName", pkg).put("productId", product).put("purchaseTime", at).put("purchaseState", state).put("purchaseToken", "t").toString()

    /** Only what the game asks for, checked the way the real service would read it. */
    private class Store(var owned: List<Pair<String, String>>? = emptyList(), var v3: Boolean = true) : Binder() {
        val asked = ArrayList<Int>()
        override fun onTransact(code: Int, d: Parcel, r: Parcel?, flags: Int): Boolean {
            d.enforceInterface("com.android.vending.billing.IInAppBillingService"); val n = code - IBinder.FIRST_CALL_TRANSACTION; synchronized(asked) { asked += n }
            assertEquals(3, d.readInt()); val b = Bundle().apply { putInt("RESPONSE_CODE", 0) }
            if (n != 6) assertEquals("com.chobakk.ververoo", d.readString())
            when (n) {
                1 -> { assertEquals("subs", d.readString()); assertEquals(1, d.readInt()); assertEquals(listOf("monthly_full"), Bundle.CREATOR.createFromParcel(d).getStringArrayList("ITEM_ID_LIST"))
                    b.putStringArrayList("DETAILS_LIST", arrayListOf("""{"productId":"monthly_full","price":"1,000,000 ریال"}""")) }
                3 -> { assertEquals("subs", d.readString()); val own = owned; if (own == null) b.putInt("RESPONSE_CODE", 6) else { b.putStringArrayList("INAPP_PURCHASE_DATA_LIST", ArrayList(own.map { it.first })); b.putStringArrayList("INAPP_DATA_SIGNATURE_LIST", ArrayList(own.map { it.second })) } }
                5 -> { assertEquals("monthly_full", d.readString()); assertEquals("subs", d.readString()); b.putParcelable("BUY_INTENT", Intent("pay")) }
                6 -> b.putBoolean(if (v3) "INTENT_V3_SUPPORT" else "INTENT_V2_SUPPORT", true)
                7 -> { assertEquals("monthly_full", d.readString()); b.putParcelable("BUY_INTENT", Intent("pay")) }
                else -> return false
            }
            r!!.writeNoException(); r.writeInt(1); b.writeToParcel(r, 0); return true
        }
    }
    private fun install(s: Store) = s.also { shadowOf(app).setComponentNameAndServiceForBindServiceForIntent(Intent("ir.cafebazaar.pardakht.InAppBillingService.BIND").setPackage("com.farsitel.bazaar"), ComponentName("com.farsitel.bazaar", "S"), it) }

    @Before fun up() { Shop.key = Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP); shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO); install(Store(owned = null)) }
    @After fun down() { Shop.key = "" }
    private fun settle() = repeat(8) { Thread.sleep(25); ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun has(s: String) = all().any { (it as? TextView)?.text?.toString()?.contains(s) == true }
    private fun tap(s: String) { val v = all().lastOrNull { (it as? TextView)?.text?.toString() == s } ?: throw AssertionError("no '$s' among " + all().mapNotNull { (it as? TextView)?.text }); assertTrue(v.isEnabled); v.performClick(); settle() }

    @Test fun onlyRealReceiptsCount() {
        val good = receipt(); assertTrue(Shop.real(good, sign(good)))
        assertFalse("changed text", Shop.real(good.replace("\"o\"", "\"p\""), sign(good))); assertFalse(Shop.real(good, "rubbish")); assertFalse(Shop.real("", ""))
        for (bad in listOf(receipt(product = "x"), receipt(pkg = "com.other"), receipt(state = 1))) assertFalse(bad, Shop.real(bad, sign(bad)))
        Shop.key = ""; assertFalse("no key, no sale", Shop.real(good, sign(good)))
    }

    @Test fun aPaidMonthLastsWithoutInternet() {
        val from = 1_700_000_000_000L; val r = receipt(at = from)
        fun on(seen: Double, now: Double): Boolean { assertTrue(Shop.keep(app, r, sign(r), from + (seen * day).toLong())); return Shop.bought(app, from + (now * day).toLong()) }
        assertTrue(on(0.0, 29.0)); assertTrue("a phone that is offline at the renewal", on(0.0, 32.9)); assertFalse(on(0.0, 33.1))
        assertTrue("renewed twice", on(61.0, 89.0)); assertFalse(on(61.0, 93.1)); assertFalse("clock turned back", on(61.0, 59.0))
        assertTrue("phone's clock a little behind Bazaar's", on(-0.1, 0.0))
    }

    @Test fun twoFreeRoundsThenTheShop() {
        act = Shot.app(); tap(T("home.play")); act.session!!.run { addPlayer("Mira"); setRules(Rules(rounds = 5)) }; settle()
        assertTrue(has(T("shop.left", 2))); Shot.save(act.root, "shop-lobby"); tap(T("lobby.start"))
        assertEquals("a free game ends with a winner after two rounds", 2, act.session!!.state.rules.rounds)
        act.home(); assertEquals("a round counts when its film is shown", 2, Shop.left(app))
        Shop.played(app); Shop.played(app); tap(T("home.play")); if (act.session!!.state.players.isEmpty()) act.session!!.addPlayer("Mira"); settle()
        tap(T("lobby.start")); assertTrue(act.top is ShopScreen); assertTrue(has(T("shop.over")))
    }

    @Test fun aFilmShownIsARoundUsed() {
        act = Shot.app(); val s = Sessions.local(act); s.addPlayer("Mira"); s.setRules(Rules(rounds = 1)); Game(act, s, true).open()
        tap(T("lobby.start")); tap(T("cast.go")); (act.top as RecordScreen).took(ShortArray(48_000) { 5000 }); settle(); tap(T("review.send")); settle()
        assertEquals(Phase.PREMIERE, s.state.phase); assertEquals(1, Shop.left(app))
    }

    @Test fun subscribing() {
        for (v3 in listOf(true, false)) {
            app.getSharedPreferences("shop", 0).edit().clear().putInt("rounds", 9).commit(); val store = install(Store(v3 = v3)); act = Shot.app(); Shop.open(act); settle()
            assertTrue(all().any { it.contentDescription == T("shop.price", "1,000,000 ریال") }); for (k in listOf("shop.rounds", "shop.renews")) assertTrue(k, has(T(k)))
            Shot.save(act.root, "shop"); tap(T("shop.buy")); val page = shadowOf(act).nextStartedActivityForResult; assertEquals("pay", page.intent.action)
            val r = receipt(); shadowOf(act).receiveResult(page.intent, Activity.RESULT_OK, Intent().putExtra("RESPONSE_CODE", 0).putExtra("INAPP_PURCHASE_DATA", r).putExtra("INAPP_DATA_SIGNATURE", sign(r))); settle()
            assertTrue(Shop.bought(app)); assertTrue(has(T("shop.thanks"))); assertEquals(Int.MAX_VALUE, Shop.left(app)); assertTrue(store.asked.contains(if (v3) 7 else 5)); Shot.save(act.root, "shop-thanks")
        }
    }

    @Test fun aNewPhoneFindsTheSubscription() {
        val r = receipt(); install(Store(listOf(r to sign(r)))); act = Shot.app(); settle(); assertTrue("asked at the start", Shop.bought(app))
    }

    @Test fun noDoesNotEndAPaidMonth() {
        val r = receipt(); Shop.keep(app, r, sign(r)); install(Store()); act = Shot.app(); settle(); assertTrue(Shop.bought(app))
    }

    @Test fun aPhoneWithoutBazaar() {
        shadowOf(app).declareActionUnbindable("ir.cafebazaar.pardakht.InAppBillingService.BIND"); act = Shot.app(); Shop.open(act); settle(); assertTrue(has(T("shop.priceLater")))
        for (b in listOf("shop.restore", "shop.buy")) { tap(T(b)); assertTrue(b, has(T("shop.noBazaar"))) }
    }

    @Test fun whatCanGoWrong() {
        val store = install(Store(owned = null)); act = Shot.app(); Shop.open(act); settle(); tap(T("shop.restore")); assertTrue("signed out of Bazaar", has(T("shop.noBazaar")))
        store.owned = emptyList(); tap(T("shop.restore")); assertTrue(has(T("shop.nothing")))
        val fake = receipt(); store.owned = listOf(fake to "AAAA"); tap(T("shop.restore")); assertTrue(has(T("shop.nothing"))); assertFalse(Shop.bought(app))
        store.owned = emptyList(); tap(T("shop.buy")); shadowOf(act).receiveResult(shadowOf(act).nextStartedActivityForResult.intent, Activity.RESULT_CANCELED, null); settle(); assertTrue(has(T("shop.stopped")))
        Shop.key = ""; tap(T("shop.buy")); assertTrue("never take money we can't check", has(T("shop.noKey"))); assertNull(shadowOf(act).nextStartedActivityForResult)
    }

    @Test fun nothingLeadsToAnotherSource() {
        act = Shot.app(); act.go(AboutScreen(act)); settle(); assertTrue(has(T("shop.title"))); assertFalse(has("GitHub")); assertFalse(has("گیت")); Shot.save(act.root, "shop-about")
    }
}
