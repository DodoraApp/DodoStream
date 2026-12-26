package app.dodora.dodostream.core.data.log

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity
import kotlinx.coroutines.sync.Mutex
import okio.FileSystem
import okio.Path
import okio.buffer
import okio.use

private const val ADDRESS = "<address>"
private const val PERSON = "<person>"
private const val TOKEN = "<token>"

/**
 * What the app saw lately, for a bug report that the user can hand over. Everything is redacted before it is written:
 * no address of an add-on or a stream, no token and no name of a person. The address of an add-on carries the
 * credentials of its user, so every URL goes entirely. Lines are written as they happen, so the log still holds what
 * came before a crash.
 *
 * Costs little: one write per line, no checks on the disk beyond that, and only lines that can hold something
 * personal are searched.
 */
class BugLog(
    private val file: Path,
    private val nowMillis: () -> Long,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
    /** The newest half is kept once the log grows past this. */
    private val limitBytes: Long = 256 * 1024,
) {
    private val started = nowMillis()
    private val gate = Mutex()
    private var written = 0L
    private var prepared = false

    /** Everything the app logs, as one more line in the file. */
    fun writer(): LogWriter =
        object : LogWriter() {
            override fun log(
                severity: Severity,
                message: String,
                tag: String,
                throwable: Throwable?,
            ) {
                val text =
                    "${severity.name.first()} $tag: $message" +
                        if (throwable == null) "" else "\n${throwable.stackTraceToString()}"
                note(text)
            }
        }

    /** One more line, stamped with the time and redacted. */
    fun note(text: String) {
        val elapsed = nowMillis() - started
        append("[+${elapsed / 1000}.${(elapsed % 1000) / 100}s] " + redact(text))
    }

    /** What the user hands over: everything written so far. */
    fun report(): String =
        try {
            fileSystem.read(file) { readUtf8() }
        } catch (_: Exception) {
            ""
        }

    private fun append(text: String) {
        locked {
            if (!prepared) {
                file.parent?.let { fileSystem.createDirectories(it) }
                prepared = true
            }
            trim()
            val line = text + "\n"
            fileSystem.appendingSink(file).buffer().use { it.writeUtf8(line) }
            written += line.length
        }
    }

    /** Keeps the newest lines; the oldest are the first to go. */
    private fun trim() {
        if (written <= limitBytes) return
        written = 0
        val size = fileSystem.metadataOrNull(file)?.size ?: return
        if (size <= limitBytes) return
        val tail =
            fileSystem.read(file) {
                skip(size - limitBytes / 2)
                readUtf8()
            }
        fileSystem.write(file) { writeUtf8(tail.substringAfter('\n')) }
    }

    private inline fun <T> locked(block: () -> T): T {
        while (!gate.tryLock()) {
            // Waits for the one line another thread is writing; this never takes long.
        }
        return try {
            block()
        } finally {
            gate.unlock()
        }
    }
}

/** Takes out what must not leave the device: addresses, tokens and names. */
internal fun redact(text: String): String = text.lines().joinToString("\n", transform = ::redactLine)

private fun redactLine(line: String): String {
    var out = ADDRESS_PATTERN.replace(line, ADDRESS)
    out = PERSON_PATTERN.replace(out, PERSON)
    out = SECRET_PATTERN.replace(out, "$1$TOKEN")
    if (isStackTrace(line)) return out
    out = HOST_PATH_PATTERN.replace(out, ADDRESS)
    out = HOST_PATTERN.replace(out, ADDRESS)
    out = IP_PATTERN.replace(out, ADDRESS)
    return TOKEN_PATTERN.replace(out) { found -> if (found.value.count(Char::isDigit) >= 2) TOKEN else found.value }
}

/** Names of classes and methods must stay readable in a stack trace. */
private fun isStackTrace(line: String): Boolean {
    val trimmed = line.trimStart()
    return trimmed.startsWith("at ") ||
        trimmed.startsWith("Caused by:") ||
        trimmed.startsWith("Suppressed:") ||
        trimmed.startsWith("...")
}

private val ADDRESS_PATTERN = Regex("""[a-zA-Z][a-zA-Z0-9+.\-]*://\S+|magnet:\?\S+""")

private val PERSON_PATTERN = Regex("""[\w.+-]+@[\w-]+(?:\.[\w-]+)+""")

private val SECRET_PATTERN =
    Regex(
        """(?i)((?:^|[\s?&;,])(?:token|key|auth|password|passwd|pwd|secret|sig|signature|api[-_]?key|access[-_]?token)\s*[=:]\s*)("[^"]*"|'[^']*'|\S+)""",
    )

/** A host with everything behind it, because an add-on may carry its credentials in the path or the query. */
private val HOST_PATH_PATTERN =
    Regex("""(?<![\w@.\-])(?:[a-z0-9\-]+\.)+[a-z]{2,24}(?::\d{2,5})?/[^\s]*""")

private val HOST_PATTERN =
    Regex(
        """(?<![\w@.\-])(?:[a-z0-9\-]+\.)+(?:com|org|net|edu|gov|io|co|uk|de|fr|es|it|nl|ru|br|jp|kr|cn|au|ca|se|no|fi|pl|cz|sk|hu|ro|tr|gr|il|ar|mx|za|nz|ie|eu|tv|cc|xyz|online|site|stream|live|info|app|dev|shop|store|cloud|host|link|click|page|tech|pro|top|club|space|fun|one|life|world|today)(?![\w\-])""",
    )

private val IP_PATTERN = Regex("""(?<![\w.])\d{1,3}(?:\.\d{1,3}){3}(?![\w.])""")

private val TOKEN_PATTERN = Regex("""(?<![\w.+=/-])[A-Za-z0-9_\-+/=.]{24,}(?![\w.+=/-])""")
