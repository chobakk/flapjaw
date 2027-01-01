package com.flapjaw.game

import android.content.Context
import android.provider.Settings
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.Collections
import kotlin.concurrent.thread
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowLooper

/** A pretend manager database on this computer. */
class Desk : AutoCloseable {
    private val door = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val url = "http://127.0.0.1:${door.localPort}/"
    val got: MutableList<JSONObject> = Collections.synchronizedList(ArrayList())
    val heads: MutableList<String> = Collections.synchronizedList(ArrayList())
    @Volatile var status = "200 OK"
    @Volatile var answer = """{"ok":true,"blocked":false,"update":null,"announcements":[]}"""
    private fun line(i: InputStream) = buildString { while (true) { val c = i.read(); if (c < 0 || c == 10) break; if (c != 13) append(c.toChar()) } }
    init { thread(isDaemon = true) { while (true) { val s = try { door.accept() } catch (_: java.io.IOException) { break }; s.use {
        val i = it.getInputStream(); val head = generateSequence { line(i).ifEmpty { null } }.toList(); heads += head.joinToString("\n")
        val n = head.first { h -> h.startsWith("Content-Length", true) }.substringAfter(": ").toInt(); val b = ByteArray(n); var at = 0; while (at < n) at += i.read(b, at, n - at)
        got += JSONObject(b.decodeToString()); val a = answer.toByteArray()
        it.getOutputStream().run { write("HTTP/1.1 $status\r\nContent-Type: application/json\r\nContent-Length: ${a.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(a); flush() }
    } } } }
    override fun close() = door.close()
}

@RunWith(RobolectricTestRunner::class)
class ReportTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = app.getSharedPreferences("report", 0)
    private val desk = Desk()

    @Before fun up() {
        // The object outlives the phone of the test before
        Report::class.java.getDeclaredField("app").apply { isAccessible = true }.set(null, app)
        Report.start(app, "github") { "en" }; Report.opened = true; Report.url = desk.url; Report.changed = {}
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ANDROID_ID, "9774D56D682E549C")
    }
    @After fun down() { Report.front(this, false); calm(); Report.url = ""; Report.changed = {}; desk.close() }

    private fun calm() {
        val work = Report::class.java.getDeclaredField("work").apply { isAccessible = true }.get(Report) as java.util.concurrent.ExecutorService
        work.submit {}.get(); ShadowLooper.idleMainLooper()
    }
    private fun types() = desk.got.map { it.getString("type") }

    @Test fun saysNothingWithoutAnAddress() {
        Report.url = ""; Report.front(this, true); Report.crash("e", "s"); calm()
        assertTrue(desk.got.isEmpty()); assertFalse(Report.on); assertNull(prefs.getString("kept", null))
    }

    @Test fun testsNeverReachTheRealDatabase() { assertEquals("", Report.address()); assertTrue(Report.address("qcom").startsWith("https://")) }

    @Test fun opensThenBeatsWhileOnScreen() {
        Report.front(this, true); calm()
        val x = desk.got.single()
        assertEquals("ab3bab36fedf3e99585057a189e0421cc0725530d45b9f6a5128e2764453f1e5", x.getString("device"))
        assertEquals("51b9b45bad1766ecfda704a6d084377a580f02fc1daf128109fff6f26271592c", Report.hash("windows", "4c4c4544-0042-3510-8056-b4c04f4d3132"))
        assertEquals("open", x.getString("type")); assertEquals("android", x.getString("platform")); assertEquals("github", x.getString("edition")); assertEquals(1, x.getInt("v"))
        assertEquals(setOf("v", "app", "key", "type", "device", "name", "platform", "os", "version", "edition", "lang"), x.keys().asSequence().toSet())
        assertFalse(desk.heads.single().contains("Authorization", true)); assertTrue(desk.heads.single().startsWith("POST "))
        ShadowLooper.idleMainLooper(121, java.util.concurrent.TimeUnit.SECONDS); calm(); assertEquals(listOf("open", "beat"), types())
        Report.front(this, false); ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.SECONDS); calm(); assertEquals(2, desk.got.size)
        Report.front(this, true); calm(); assertEquals(listOf("open", "beat", "beat"), types())
        Report.front("an older window", false); ShadowLooper.idleMainLooper(121, java.util.concurrent.TimeUnit.SECONDS); calm(); assertEquals(4, desk.got.size)
    }

    @Test fun aBlockStaysUntilItIsTakenBack() {
        desk.answer = """{"ok":true,"blocked":true}"""; Report.front(this, true); calm(); assertTrue(Report.blocked)
        for (bad in listOf("""{"ok":false,"blocked":false,"error":"busy"}""", "rubbish")) { desk.answer = bad; Report.front(this, true); calm(); assertTrue(bad, Report.blocked) }
        desk.answer = """{"ok":true,"blocked":false}"""; Report.front(this, true); calm(); assertFalse(Report.blocked)
    }

    @Test fun tellsWhatTheDeveloperSays() {
        var told = 0; Report.changed = { told++ }
        desk.answer = """{"ok":true,"blocked":false,"new":1,"update":{"latest":"1.3.0","required":true,"message":{"fa":"سلام","en":null}},"announcements":[{"id":12,"title":{"en":"Closed","fa":"بسته"},"body":{"en":"Friday"}}]}"""
        Report.front(this, true); calm()
        assertEquals(1, told); assertEquals("1.3.0", Report.latest); assertTrue(Report.required); assertEquals("the other language", "سلام", Report.message)
        assertEquals("Closed Friday", Report.news.single().run { "$title $body" })
        Report.seen("12"); Report.front(this, true); calm(); assertTrue("once only", Report.news.isEmpty())
        desk.answer = """{"ok":true,"blocked":false,"update":null,"announcements":[]}"""; Report.front(this, true); calm(); assertFalse(Report.required); assertNull(Report.message)
    }

    @Test fun keepsWhatDidNotArrive() {
        desk.answer = """{"ok":false,"error":"busy"}"""; var sent: Boolean? = null
        repeat(25) { Report.feedback("n$it", "") { s -> sent = s } }; repeat(7) { Report.crash("e$it", "s") }; calm(); assertEquals(false, sent)
        desk.answer = """{"ok":true}"""; desk.got.clear(); Report.front(this, true); calm()
        assertEquals(List(20) { "n${it + 5}" }, desk.got.filter { it.getString("type") == "feedback" }.map { it.getJSONObject("data").getString("text") })
        assertEquals(List(5) { "e${it + 2}" }, desk.got.filter { it.getString("type") == "crash" }.map { it.getJSONObject("data").getString("error") })
        assertEquals("each has its own id", 25, desk.got.filter { it.has("id") }.map { it.getString("id") }.toSet().size)
        desk.got.clear(); Report.feedback("good", "me") { s -> sent = s }; calm(); assertEquals(true, sent); assertEquals("me", desk.got.single().getJSONObject("data").getString("contact"))
        desk.answer = """{"ok":false,"error":"bad_request"}"""; Report.feedback("x", "") { s -> sent = s }; calm(); assertEquals(false, sent); assertEquals("[]", prefs.getString("kept", ""))
        // Half an emoji and a zero would be refused; 400 means never again, 500 means later
        desk.got.clear(); desk.answer = "{}"; desk.status = "400 Bad"; Report.feedback("\u0000" + "a".repeat(3999) + "\uD83D\uDE00", "") {}; calm(); assertEquals("[]", prefs.getString("kept", ""))
        assertEquals("a".repeat(3999), desk.got.single().getJSONObject("data").getString("text"))
        desk.status = "500 Down"; Report.crash("e", "s"); Report.front(this, true); Report.feedback("x", "") {}; calm(); assertEquals(2, org.json.JSONArray(prefs.getString("kept", "")).length())
    }

    @Test fun aCrashTellsNothingPersonal() {
        assertEquals("java.io.IOException: *: open failed, mail * id * name *", Report.clean("java.io.IOException: /data/user/0/a/Mira's film.mp4: open failed, mail a.b@c.com id 123456 name \"Mira\""))
        assertEquals("\tat com.a.B.run(B.kt:1234)\n#1 x (package:autopost/phone.dart:12:3)", Report.clean("\tat com.a.B.run(B.kt:1234)\n#1 x (package:autopost/phone.dart:12:3)"))
    }
}
