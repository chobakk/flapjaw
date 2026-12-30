package com.flapjaw.game.editor

import android.content.Context
import com.flapjaw.game.audio.Waves
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.model.*
import com.flapjaw.game.ui.C
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.util.zip.*

@RunWith(RobolectricTestRunner::class)
class ClipStoreTest {
    private val ctx: Context get() = RuntimeEnvironment.getApplication()
    private val d = Draft("Soup", "A premise", listOf(Role("Ann", "cook", C.PLAYERS[0], listOf(Cue(500, 1500, "loud")))), 5000, offsetMs = 340, author = "Me")
    @Before fun fake() { ClipStore.canShow = { it.readText().startsWith("video") } }

    private fun made(id: String = newClipId()): Clip {
        val dir = File(ClipStore.root(ctx), id).apply { mkdirs() }; File(dir, "video.mp4").writeText("video ".repeat(5000)); File(dir, "mix.pcm").writeText("private")
        ClipStore.keepDraft(ctx, id, d); return ClipStore.save(ctx, id, d, File(dir, "bed.part").apply { writeText("bed one") })
    }
    private fun zip(vararg e: Pair<String, ByteArray>): File = File.createTempFile("test", ".flap").also { f -> ZipOutputStream(f.outputStream()).use { z -> e.forEach { (n, b) -> z.putNextEntry(ZipEntry(n)); z.write(b) } } }
    private fun json(id: String, x: Draft = d) = "clip.json" to ClipJson.write(x, id).toByteArray()
    private val video = "video.mp4" to "video x".toByteArray(); private val bed = "bed.m4a" to "b".toByteArray()

    @Test fun roundTrip() {
        val c = made(); assertEquals(listOf(c.id), ClipStore.videos(ctx).map { it.id })
        val p = ClipStore.pack(ctx, c); assertEquals(listOf("clip.json", "video.mp4", "bed.m4a"), ZipFile(p).use { z -> z.entries().toList().map { it.name } })
        val copy = File.createTempFile("copy", ".flap"); p.copyTo(copy, true); ClipStore.delete(ctx, c.id); assertNull(ClipStore.get(ctx, c.id)); assertFalse(p.exists())
        val back = ClipStore.install(ctx, copy)!!; assertEquals(c.id, back.id); assertEquals(c.roles, back.roles); assertEquals("Soup", back.title); assertEquals(ClipKind.VIDEO, back.kind)
        assertEquals(340, ClipStore.offsetMs(ctx, back.dir!!)); assertEquals("video ".repeat(5000), File(back.dir, "video.mp4").readText())
        assertTrue(ClipStore.root(ctx).list()!!.none { it.startsWith(".") })
    }
    /** The wave of the voices in a video is worked out on the phone that made the film and travels with it. */
    @Test fun theVoicesWaveTravelsAlong() {
        val two = d.copy(roles = d.roles + Role("Bob", "", C.PLAYERS[1], listOf(Cue(2000, 3000)))); val c = made(); val dir = c.dir!!
        assertEquals(emptyList<FloatArray>(), Waves.of(ctx, c)) // no voices kept: no wave, and no crash
        File(dir, "clip.json").writeText(ClipJson.write(two, c.id)); val loud = mapOf(500..1500 to 9000, 2000..3000 to 3500)
        Pcm.write(File(dir, "voice.pcm"), ShortArray(msToSamples(5000)) { i -> val v = loud.entries.firstOrNull { i / 48 in it.key }?.value ?: 0; (v * Math.sin(i / 20.0)).toInt().toShort() })
        val pack = File.createTempFile("copy", ".flap"); ClipStore.pack(ctx, c).copyTo(pack, true); ClipStore.delete(ctx, c.id); val back = ClipStore.install(ctx, pack)!!; assertFalse(File(back.dir, "voice.pcm").exists())
        val (a, b) = Waves.of(ctx, back); assertTrue(a[50] > .9f && a[125] == 0f && a[10] == 0f); assertTrue("a soft voice is as tall", b[125] > .9f && b[50] == 0f)
        assertEquals("nothing but digits counts", listOf(0f, 1f, 0f), Waves.read("xf\u0660").toList()); assertEquals(251, ClipJson.read(ClipJson.write(d.copy(voice = "f".repeat(9999)), "x")).second.voice.length)
    }
    /** The original sound travels behind the zip, where the versions that refuse a fourth file don't look. */
    @Test fun theOriginalSoundTravelsAlong() {
        val c = made(); val dir = c.dir!!; val tone = ShortArray(msToSamples(5000)) { i -> if (i / 48 in 500..1500) (9000 * Math.sin(i / 20.0)).toInt().toShort() else 0 }; Pcm.write(File(dir, "voice.pcm"), tone); Pcm.write(File(dir, "mix.pcm"), tone)
        var sent: ShortArray? = null; ClipStore.sound = { x, f, _ -> sent = x; f.writeText("original") }
        val pack = File.createTempFile("copy", ".flap"); try { ClipStore.pack(ctx, c).copyTo(pack, true) } finally { ClipStore.sound = MediaKit::writeSound }; assertArrayEquals(tone, sent)
        val names = ArrayList<String>(); ZipInputStream(pack.inputStream().buffered()).use { z -> while (true) names += (z.nextEntry ?: break).name }; assertEquals("what older versions see", listOf("clip.json", "video.mp4", "bed.m4a"), names)
        ClipStore.delete(ctx, c.id); val back = ClipStore.install(ctx, pack)!!; assertEquals("original", File(back.dir, "talk.m4a").readText()); assertFalse(File(back.dir, "mix.pcm").exists())
        val again = File.createTempFile("copy", ".flap"); ClipStore.pack(ctx, back).copyTo(again, true); assertArrayEquals("and on to the next phone", pack.readBytes().takeLast(16).toByteArray(), again.readBytes().takeLast(16).toByteArray())
        assertEquals("also after an edit", "original", File(ClipStore.save(ctx, back.id, d.copy(title = "Stew"), null).dir, "talk.m4a").readText())
        // A length that can't be true is no sound, and the film is still one
        ClipStore.delete(ctx, ClipStore.videos(ctx).single().id); for (n in listOf(-1, 0, Int.MAX_VALUE)) { val f = zip(json("odd$n".replace("-", "x")), video, bed); f.appendBytes(java.nio.ByteBuffer.allocate(8).putInt(n).putInt(0x464A5441).array()); assertFalse(File(ClipStore.install(ctx, f)!!.dir, "talk.m4a").exists()) }
    }
    @Test fun strangersCannotReplaceMyClip() {
        val c = made(); val got = ClipStore.install(ctx, zip(json(c.id, d.copy(title = "Evil")), video, bed)); assertEquals("Soup", got!!.title); assertEquals("bed one", File(got.dir, "bed.m4a").readText())
    }
    @Test fun refusesBadPacks() {
        val ok = json("good"); assertNotNull(ClipStore.install(ctx, zip(json("fine"), video, bed)))
        val before = ctx.filesDir.walk().count()
        val bad = mapOf(
            "path" to zip(ok, video, bed, "../../evil.txt" to byteArrayOf(1)), "nested path" to zip(ok, "x/video.mp4" to video.second, bed), "folder" to zip("a/" to byteArrayOf(), ok, video, bed), "extra" to zip(ok, video, bed, "more.txt" to byteArrayOf(1)),
            "no bed" to zip(ok, video), "empty bed" to zip(ok, video, "bed.m4a" to byteArrayOf()), "not a video" to zip(ok, "video.mp4" to "text".toByteArray(), bed), "bad id" to zip(json("../x"), video, bed), "empty id" to zip(json(""), video, bed), "dot id" to zip(json(".."), video, bed),
            "no roles" to zip(json("a", d.copy(roles = emptyList())), video, bed), "no lines" to zip(json("a", d.copy(roles = listOf(Role("A", "", 0, emptyList())))), video, bed), "no title" to zip(json("a", d.copy(title = " \u202E ")), video, bed),
            "bomb" to zip("clip.json" to ByteArray(9_000_000) { 32 }, video, bed), "big bed" to zip(ok, video, "bed.m4a" to ByteArray(17 shl 20)), "deep" to zip("clip.json" to "[".repeat(250_000).toByteArray(), video, bed), "deep2" to zip("clip.json" to "{\"a\":".repeat(50_000).toByteArray(), video, bed),
            "not zip" to File.createTempFile("none", ".flap").apply { writeText("hello") }, "empty" to File.createTempFile("none", ".flap"), "missing" to File("/nope"),
            "cut" to File.createTempFile("none", ".flap").apply { val z = zip(ok, video, bed).readBytes(); writeBytes(z.copyOf(z.size / 2)) })
        for ((n, f) in bad) assertNull(n, ClipStore.install(ctx, f))
        assertEquals(before, ctx.filesDir.walk().count())
    }
    @Test fun savingGivesANewIdAndDropsTheDraft() {
        val c = made(); ClipStore.pack(ctx, c); ClipStore.keepDraft(ctx, c.id, d.copy(title = "Stew")); assertEquals("Stew", ClipStore.draft(ctx, c.id)!!.title); assertEquals("Soup", ClipStore.get(ctx, c.id)!!.title)
        val n = ClipStore.save(ctx, c.id, d.copy(title = "Stew"), null); assertNotEquals(c.id, n.id); assertNull(ClipStore.get(ctx, c.id)); assertEquals("Stew", ClipStore.get(ctx, n.id)!!.title); assertFalse(File(n.dir, "draft.json").exists()); assertEquals("bed one", File(n.dir, "bed.m4a").readText())
        assertTrue(File(n.dir, "mix.pcm").exists())
    }
    @Test fun interruptedSaveIsAllOrNothing() {
        val c = made(); val dir = c.dir!!
        File(dir, "bed.m4a.new").writeText("bed two"); File(dir, "clip.json.new.part").writeText("{\"tit"); assertEquals("Soup", ClipStore.get(ctx, c.id)!!.title); assertEquals("bed one", File(dir, "bed.m4a").readText())
        File(dir, "clip.json.new").writeText(ClipJson.write(d.copy(title = "Stew"), c.id)); assertEquals("Stew", ClipStore.get(ctx, c.id)!!.title); assertEquals("bed two", File(dir, "bed.m4a").readText())
    }
    @Test fun unfinishedAndBrokenFoldersAreNotClips() {
        val dir = File(ClipStore.root(ctx), "half").apply { mkdirs() }; ClipStore.keepDraft(ctx, "half", d); assertEquals(listOf("half"), ClipStore.unfinished(ctx)); assertTrue(ClipStore.videos(ctx).isEmpty())
        File(dir, "clip.json").writeText("{oops"); assertTrue(ClipStore.videos(ctx).isEmpty()); assertNull(ClipStore.get(ctx, "../half")); ClipStore.delete(ctx, "../clips"); assertTrue(dir.exists())
    }
    @Test fun manyThreads() {
        val f = zip(json("same"), video, bed); val got = java.util.Collections.synchronizedList(ArrayList<Clip?>())
        (1..8).map { Thread { repeat(10) { got += ClipStore.install(ctx, f); ClipStore.all(ctx) } }.apply { start() } }.forEach { it.join() }
        assertEquals(80, got.count { it?.id == "same" }); assertEquals(listOf("same"), ClipStore.root(ctx).list()!!.toList())
    }
}
