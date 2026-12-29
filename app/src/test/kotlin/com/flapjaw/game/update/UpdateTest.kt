package com.flapjaw.game.update

import com.flapjaw.game.Shot
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class UpdateTest {
    private val sha = "ab".repeat(32)
    private fun json(apk: String = "flapjaw-0.2.0.apk", size: Long = 5, sha: String = this.sha) =
        """{"versionCode":200,"version":"0.2.0","notes":"New films","apk":"$apk","size":$size,"sha256":"$sha"}"""

    @Test fun readsRelease() { val r = Updater.parse(json()); assertEquals(200, r.code); assertEquals("New films", r.notes) }
    @Test fun refusesOddReleases() {
        for (bad in listOf(json(apk = "../x.apk"), json(apk = "http://x/y.apk"), json(size = 0), json(size = 1L shl 40), json(sha = "12"), "{}", "hi"))
            assertTrue(bad, runCatching { Updater.parse(bad) }.isFailure)
    }
    @Test fun about() {
        val app = Shot.app(); assertEquals(java.io.File("VERSION").readText().trim(), Updater.version(app))
        app.go(AboutScreen(app)); Shot.save(app.root, "about")
    }
}
