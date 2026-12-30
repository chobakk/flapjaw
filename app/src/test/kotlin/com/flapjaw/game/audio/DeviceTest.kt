// build.sh compiles tests as a stranger to main, so internals need this
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.flapjaw.game.audio

import android.Manifest
import android.media.AudioManager
import android.media.MediaFormat
import android.net.Uri
import com.flapjaw.game.Prefs
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.ClipKind
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAudioRecord
import org.robolectric.shadows.ShadowAudioTrack
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowMediaExtractor
import org.robolectric.shadows.util.DataSource
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

/** The device code against Robolectric's stand-ins: right calls in the right order, not real sound. */
@RunWith(RobolectricTestRunner::class)
class DeviceTest {
    private val ctx = RuntimeEnvironment.getApplication()
    private fun waitFor(what: () -> Boolean) { val end = System.nanoTime() + 5_000_000_000; while (!what()) { if (System.nanoTime() > end) fail("timed out"); Thread.sleep(5); ShadowLooper.idleMainLooper() } }
    private fun mic(read: (ShortArray, Int, Int) -> Int) = ShadowAudioRecord.setSource(object : ShadowAudioRecord.AudioRecordSource {
        override fun readInShortArray(b: ShortArray, off: Int, n: Int, blocking: Boolean) = read(b, off, n)
    })

    @Test fun recordsTheExactTakeFromShortReads() {
        shadowOf(ctx).grantPermissions(Manifest.permission.RECORD_AUDIO); Prefs(ctx).micDelayMs = 80
        var at = 0
        mic { b, off, n -> val k = minOf(n, 333); for (i in 0 until k) b[off + i] = (at++ % 30_000).toShort(); k }
        var take: ShortArray? = null; val r = Recorder(ctx)
        assertEquals(0, r.positionMs)
        r.start(500, { take = it }, { fail() })
        waitFor { take != null }
        assertArrayEquals(ShortArray(msToSamples(500)) { ((it + msToSamples(80)) % 30_000).toShort() }, take)
        assertEquals(0f, r.level, 0f)
    }

    /** Without the room a take is as long and as early as with it, and a call while that is worked on doesn't cost the take. */
    @Test fun cleansWhatItRecords() {
        shadowOf(ctx).grantPermissions(Manifest.permission.RECORD_AUDIO); Prefs(ctx).micDelayMs = 80; val said = speech(4000, noise = 0.02f); var at = 0; val r = Recorder(ctx); var take: ShortArray? = null; var cut: ShortArray? = null
        mic { b, off, n -> for (i in 0 until n) b[off + i] = said.getOrElse(at++ - msToSamples(80)) { 0 }; n }
        fun start() { at = 0; take = null; r.start(4000, { take = it }, { cut = it }, clean = true); val end = System.nanoTime() + 5_000_000_000; while (r.plain == null) { assertTrue(System.nanoTime() < end); Thread.sleep(2) } }
        start(); val end = System.nanoTime() + 60_000_000_000; while (take == null) { assertTrue(System.nanoTime() < end); Thread.sleep(5); ShadowLooper.idleMainLooper() }
        assertEquals(said.size, take!!.size); assertEquals(0, lagMs(said, take!!)); val gap = { x: ShortArray -> rms(x, msToSamples(3200), msToSamples(3240)) }; assertTrue("${gap(said)} to ${gap(take!!)}", gap(take!!) < gap(said) / 4)
        start(); shadowOf(ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager).lastAudioFocusRequest.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); assertArrayEquals(said, cut); assertNull(take); assertNull(r.plain)
    }

    /** What the player sees of their voice while recording stands where it will be in the take. */
    @Test fun theWaveStandsWhereTheTakeWillBe() {
        shadowOf(ctx).grantPermissions(Manifest.permission.RECORD_AUDIO); Prefs(ctx).micDelayMs = 80; var at = 0; val r = Recorder(ctx)
        mic { b, off, n -> if (at >= msToSamples(600)) { Thread.sleep(5); 0 } else { for (i in 0 until n) b[off + i] = if (at++ / 48 in 280 until 380) 9000 else 0; n } }
        r.start(1000, { fail() }, { fail() }); waitFor { at >= msToSamples(600) }; Thread.sleep(20)
        assertEquals((200 until 300 step 20).toList(), (0 until 1000 step 20).filter { r.levelAt(it) > 0.5f }); r.cancel(); assertEquals(0f, r.levelAt(200), 0f)
    }

    /** The picture's mouths, the mumbling and the wave tell the same moments. */
    @Test fun everyLineOfAFilmHasAWave() {
        for (s in com.flapjaw.game.scenes.SceneBook.scenes) { val w = Waves.of(ctx, s.clip); assertEquals(s.clip.roles.size, w.size)
            s.clip.roles.forEachIndexed { i, r -> for (q in r.cues) assertTrue("${s.clip.id} $i ${q.startMs}", (q.startMs / 20 until q.endMs / 20).count { w[i][it] > 0.2f } > (q.endMs - q.startMs) / 20 / 3)
                for (k in w[i].indices) if (r.cues.none { k * 20 in it.startMs - 20 until it.endMs + 200 }) assertEquals("${s.clip.id} $i ${k * 20}", 0f, w[i][k], 0f) } }
    }

    @Test fun microphoneFailures() {
        val r = Recorder(ctx); var failed = 0
        shadowOf(ctx).denyPermissions(Manifest.permission.RECORD_AUDIO)
        r.start(500, { fail() }, { failed++ }); waitFor { failed == 1 }
        shadowOf(ctx).grantPermissions(Manifest.permission.RECORD_AUDIO)
        mic { _, _, _ -> -6 }
        r.start(500, { fail() }, { failed++ }); waitFor { failed == 2 }
        mic { _, _, n -> Thread.sleep(5); n }
        r.start(5000, { fail() }, { fail() }); Thread.sleep(60); r.cancel(); Thread.sleep(60); ShadowLooper.idleMainLooper()
        assertEquals(0, r.positionMs); assertEquals(2, failed)
    }

    @Test fun playerEndsOnceAndNeverAfterStop() {
        val p = PcmPlayer(ctx); var ends = 0
        p.stop(); assertEquals(0, p.positionMs)
        p.play(speech(300)) { ends++ }; waitFor { ends == 1 }
        assertEquals(300, p.positionMs); p.stop(); p.stop()
        p.play(speech(2000)) { ends += 10 }; p.play(speech(200)) { ends++ }; waitFor { ends > 1 }
        assertEquals(2, ends)
        p.play(speech(300)) { ends += 10 }; p.stop(); Thread.sleep(500); ShadowLooper.idleMainLooper(); assertEquals(2, ends)
        p.play(ShortArray(0)) { ends++ }; waitFor { ends == 3 }
    }

    /** Music of other apps pauses while we play or record and comes back; a call ends either at once. */
    @Test fun audioFocus() {
        val am = shadowOf(ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager)
        shadowOf(ctx).grantPermissions(Manifest.permission.RECORD_AUDIO); mic { _, _, n -> Thread.sleep(5); n }
        val r = Recorder(ctx); val p = PcmPlayer(ctx); var ends = 0; var fails = 0
        r.start(60_000, { fail() }, { fails++ })
        val ask = am.lastAudioFocusRequest; assertEquals(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE, ask.durationHint)
        ask.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK); assertEquals(0, fails)
        ask.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); assertEquals(1, fails); assertEquals(0, r.positionMs)
        assertSame(ask.listener, am.lastAbandonedAudioFocusListener)

        org.robolectric.util.ReflectionHelpers.setField(am, "lastAbandonedAudioFocusListener", null)
        p.play(speech(60_000)) { ends++ }; assertEquals(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT, am.lastAudioFocusRequest.durationHint)
        p.stop(); ShadowLooper.idleMainLooper(1000, java.util.concurrent.TimeUnit.MILLISECONDS); assertNull("no blip of music between two sounds", am.lastAbandonedAudioFocusListener)
        p.play(speech(60_000)) { ends++ }; ShadowLooper.idleMainLooper(3000, java.util.concurrent.TimeUnit.MILLISECONDS); assertNull("held while playing", am.lastAbandonedAudioFocusListener)
        ask.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS); assertEquals(1, ends)
        p.play(speech(100)) { ends++ }; waitFor { ends == 2 }
        org.robolectric.util.ReflectionHelpers.setField(am, "lastAbandonedAudioFocusListener", null)
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS); assertNotNull("let go after the end", am.lastAbandonedAudioFocusListener)
        assertEquals(1, fails)
    }

    @Test fun longVoicesLeaveTheHeap() {
        for (n in listOf(0, 1000, 45 * RATE + 1, 60 * RATE + 7)) { val x = ShortArray(n) { (it * 31).toShort() }; val s = Shelf(x); assertArrayEquals(x, s.read()); assertArrayEquals(x, s.read()) }
        assertEquals("no files left behind", 0, File(System.getProperty("java.io.tmpdir")!!).listFiles { f -> f.name.startsWith("voice") && f.length() > 90 * RATE }!!.size)
    }

    @Test fun showGoesOnWithoutAudioOut() {
        ShadowAudioTrack.enableIllegalStateOnPlay(true)
        try {
            var ended = false; val p = PcmPlayer(ctx); val t = System.nanoTime(); var last = 0
            p.play(speech(300)) { ended = true }
            waitFor { val now = p.positionMs; assertTrue(now >= last); last = now; ended }
            assertTrue((System.nanoTime() - t) / 1_000_000 in 290..1500)
        } finally { ShadowAudioTrack.enableIllegalStateOnPlay(false) }
    }

    @org.junit.Before fun log() { org.robolectric.shadows.ShadowLog.stream = System.out }
    @Test fun codecFramingSurvivesTheTrip() {
        // The stand-in codec hands bytes through unchanged, so this checks framing, chirp and length but not AAC
        for (x in listOf(speech(1700), ShortArray(0), ShortArray(1) { 500 })) assertArrayEquals(x, Codec.decode(Codec.encode(x)))
    }

    @Test fun codecRefusesBrokenBytes() {
        val good = Codec.encode(speech(300)); assertNotNull(Codec.parse(good))
        val r = java.util.Random(4)
        for (bad in listOf(ByteArray(0), ByteArray(7), ByteArray(500) { it.toByte() }, good.copyOf(good.size - 1), good.copyOf(9),
            good.copyOf(8), good.copyOf().also { it[4] = 127 }, good.copyOf().also { it[4] = -1 }, good.copyOf().also { it[5] = 0x7f }))
            assertEquals(0, Codec.decode(bad).size)
        // Two million one-byte frames for a voice of no length: the decoder would be busy for minutes
        assertNull(Codec.parse(good.copyOf(8).also { it.fill(0, 4, 8) } + ByteArray(6_000_000) { if (it % 3 == 1) 1 else 0 }))
        repeat(300) { val b = good.copyOf(); repeat(3) { b[r.nextInt(b.size)] = r.nextInt().toByte() }; Codec.decode(b) }
    }

    @Test fun realAacKeepsTiming() {
        assumeTrue(File("/usr/local/bin/ffmpeg").exists())
        val d = Files.createTempDirectory("aac").toFile(); val x = speech(2500)
        fun raw(f: String, s: ShortArray) = File(d, f).writeBytes(ByteBuffer.allocate(2 * s.size).order(ByteOrder.LITTLE_ENDIAN).also { it.asShortBuffer().put(s) }.array())
        fun ff(vararg a: String) = assertEquals(0, ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", *a).directory(d).inheritIO().start().waitFor())
        raw("in.raw", Codec.wrap(x))
        ff("-f", "s16le", "-ar", "48000", "-ac", "1", "-i", "in.raw", "-c:a", "aac", "-b:a", "64k", "a.aac") // plain ADTS: nothing reports the delay
        ff("-i", "a.aac", "-f", "s16le", "-ar", "48000", "-ac", "1", "out.raw")
        val b = File(d, "out.raw").readBytes(); val s = ShortArray(b.size / 2); ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(s)
        for (extra in listOf(0, 777, 3000)) {
            val y = Codec.unwrap(ShortArray(extra) + s, x.size)
            fun match(l: Int): Double { var ab = 0.0; for (i in 4000 until x.size - 4000) ab += x[i].toDouble() * y[i + l]; return ab }
            assertEquals("sample exact", 0, (-200..200).maxByOrNull { match(it) }!!)
            assertEquals(x.size, y.size); assertEquals(1.0, rms(y) / rms(x), 0.1)
        }
        d.deleteRecursively()
    }

    @Test fun sinkMixesDownAndPlacesTheStart() {
        val f = MediaFormat.createAudioFormat("audio/raw", RATE, 2)
        fun bytes(vararg v: Int) = ByteBuffer.allocateDirect(2 * v.size).order(ByteOrder.nativeOrder()).also { b -> v.forEach { b.putShort(it.toShort()) }; b.flip() }
        val s = PcmSink(5); s.startAt(42); assertTrue(s.add(bytes(100, 300, -50, 50), f)); assertFalse(s.add(bytes(8, 8, 6, 6), f))
        assertArrayEquals(shortArrayOf(0, 0, 200, 0, 8), s.finish())
        val e = PcmSink(9); e.startAt(-21); e.add(bytes(1, 1, 2, 2, 3, 3), f); assertArrayEquals(shortArrayOf(2, 3), e.finish())
    }

    @Test fun bedIsExactAndUnreadableVideoIsSilent() {
        val dir = Files.createTempDirectory("clip").toFile(); File(dir, "bed.m4a").writeText("not sound")
        val clip = Clip("../x", "", "", 1234, emptyList(), ClipKind.VIDEO, dir)
        assertArrayEquals(ShortArray(msToSamples(1234)), Bed.of(ctx, clip))
        assertNull(MediaSound.load(ctx, Uri.fromFile(File(dir, "none.mp4")), 1000))
    }

    @Test fun videoBedIsDecodedFittedAndCached() {
        val dir = Files.createTempDirectory("clip").toFile(); val file = File(dir, "bed.m4a").apply { writeText("x") }
        val x = speech(400); val b = ByteBuffer.allocate(2 * x.size).order(ByteOrder.nativeOrder()); b.asShortBuffer().put(x)
        val src = DataSource.toDataSource(ctx, Uri.fromFile(file), null); val src2 = DataSource.toDataSource(file.path)
        val f = MediaFormat.createAudioFormat("audio/mp4a-latm", RATE, 1)
        for (d in listOf(src, src2)) { ShadowMediaExtractor.addTrack(d, MediaFormat.createVideoFormat("video/avc", 9, 9), ByteArray(9)); ShadowMediaExtractor.addTrack(d, f, b.array()) }
        assertArrayEquals(x, MediaSound.load(ctx, Uri.fromFile(file), 9000))
        assertArrayEquals(x.copyOf(msToSamples(100)), MediaSound.load(ctx, Uri.fromFile(file), 100))

        val clip = Clip("v", "", "", 700, emptyList(), ClipKind.VIDEO, dir)
        val bed = Bed.of(ctx, clip)
        assertArrayEquals(x.copyOf(msToSamples(700)), bed); assertSame(bed, Bed.of(ctx, clip))
        ShadowMediaExtractor.reset(); Bed.javaClass.getDeclaredField("last").apply { isAccessible = true }.set(null, null)
        val again = Bed.of(ctx, clip); assertNotSame(bed, again); assertArrayEquals("from the file cache", bed, again)
    }
}
