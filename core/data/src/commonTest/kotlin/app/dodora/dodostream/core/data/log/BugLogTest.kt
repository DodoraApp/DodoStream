package app.dodora.dodostream.core.data.log

import co.touchlab.kermit.Logger
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BugLogTest {
    private val files = FakeFileSystem()
    private val file = "/logs/bug.log".toPath()
    private var now = 0L
    private val bugLog = BugLog(file, { now }, files)

    @Test
    fun `writes what it is told and reports it back`() {
        bugLog.note("first")
        now = 1234
        bugLog.note("second")
        val report = bugLog.report()
        assertTrue(report.contains("first"), report)
        assertTrue(report.contains("second"), report)
        assertTrue(report.contains("[+1.2s] second"), report)
    }

    @Test
    fun `takes the log of the app in`() {
        val previous = Logger.config.logWriterList
        Logger.setLogWriters(bugLog.writer())
        try {
            Logger.withTag("Subtitles").w { "A subtitle file failed" }
        } finally {
            Logger.setLogWriters(previous)
        }
        assertTrue(bugLog.report().contains("W Subtitles: A subtitle file failed"), bugLog.report())
    }

    @Test
    fun `keeps the credentials of an add-on out`() {
        bugLog.note("manifest https://addons.example.com/abcdef/manifest.json?token=s3cret opened")
        bugLog.note("stream https://user:pass@cloud.example.com/playlist.m3u8?auth=s3cret ready")
        bugLog.note("bare addons.example.com:8080/st/SECRETKEY/playlist.m3u8 ready")
        val report = bugLog.report()
        assertFalse(report.contains("s3cret"), report)
        assertFalse(report.contains("SECRETKEY"), report)
        assertFalse(report.contains("user:pass"), report)
        assertFalse(report.contains("example.com"), report)
        assertTrue(report.contains("opened"), report)
        assertTrue(report.contains("ready"), report)
    }

    @Test
    fun `keeps out magnets, addresses and names`() {
        bugLog.note("watched magnet:?xt=urn:btih:1234 and 203.0.113.7")
        bugLog.note("ada ada@example.com was here")
        val report = bugLog.report()
        assertFalse(report.contains("btih"), report)
        assertFalse(report.contains("203.0.113.7"), report)
        assertFalse(report.contains("ada@example.com"), report)
    }

    @Test
    fun `keeps out tokens`() {
        bugLog.note("key=eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9")
        bugLog.note("V3SP4EV3R stays, but a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6 goes")
        val report = bugLog.report()
        assertFalse(report.contains("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"), report)
        assertFalse(report.contains("a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6"), report)
        assertTrue(report.contains("V3SP4EV3R"), report)
    }

    @Test
    fun `keeps class names in a stack trace`() {
        bugLog.note(
            "java.lang.IllegalStateException: no\n" +
                "\tat app.dodora.dodostream.shared.feature.player.PlaybackSession.begin(PlaybackSession.kt:311)\n" +
                "\tat kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:33)",
        )
        val report = bugLog.report()
        assertTrue(report.contains("PlaybackSession.begin(PlaybackSession.kt:311)"), report)
        assertTrue(report.contains("BaseContinuationImpl.resumeWith"), report)
    }

    @Test
    fun `keeps only the newest lines`() {
        val small = BugLog(file, { now }, files, limitBytes = 500)
        repeat(40) { small.note("line $it with some padding to grow the file quickly") }
        val report = small.report()
        assertTrue(report.contains("line 39"), report)
        assertFalse(report.contains("line 0 "), report)
        assertTrue(report.length < 700, "report is ${report.length} characters")
    }

    @Test
    fun `redaction is a line of its own`() {
        assertEquals("<address>", redact("https://example.com/manifest.json"))
        assertEquals("ada <person>", redact("ada ada@example.com"))
        assertEquals("token=<token>", redact("token=e4f5a6b7c8d9e0f1a2b3c4d5e6f7a8b9"))
        assertEquals("see <address>", redact("see my.addon.example.com/manifest.json"))
    }
}
