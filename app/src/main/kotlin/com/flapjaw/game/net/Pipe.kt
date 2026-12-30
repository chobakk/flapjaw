package com.flapjaw.game.net

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.nio.ByteBuffer
import kotlin.concurrent.thread

private const val MAX_FRAME = 300_000
/** What a guest has to say is short; only the host sends whole rooms. */
const val MAX_GUEST_NEWS = 20_000
/** Largest .flap file that travels between phones. */
const val MAX_FLAP = 80L shl 20
private const val CHUNK = 32 * 1024
private const val PING_MS = 3_000L
/** Nothing heard for this long, not even a ping: the other side is gone. */
private const val SILENCE_MS = 10_000
/** How long a [Pipe.pass] may wait, and how many of them. */
private const val FRESH_NS = 800_000_000L
private const val PASSING = 16
private const val BYE_MS = 1_000L
private const val JSON: Byte = 1
private const val BLOB: Byte = 2

/** Something big on its way out: announced by [head], then cut into chunks so chat and room news can overtake it. */
class Blob(val head: JSONObject, val size: Long, val open: () -> InputStream) {
    constructor(head: JSONObject, bytes: ByteArray) : this(head, bytes.size.toLong(), { bytes.inputStream() })
}

/**
 * Two phones talking over a socket, on two threads. A frame is 4 bytes of length, a type byte and data; length 0 is a ping.
 * Callbacks come on the reader thread, and an exception in one ends the connection; onClosed comes once, last.
 */
class Pipe(private val socket: Socket, private val onJson: (JSONObject) -> Unit, private val onChunk: (Int, ByteArray) -> Unit, private val onClosed: () -> Unit, private val maxNews: Int = MAX_FRAME) : Closeable {
    private class Job(val id: Int, val blob: Blob) { var input: InputStream? = null; var left = blob.size }

    private val lock = Object()
    private val news = ArrayDeque<ByteArray>()
    /** The last snapshot of the room that was put in [news]. */
    private var snapshot: ByteArray? = null
    private val jobs = ArrayDeque<Job>()
    private class Passing(val frame: ByteArray, val at: Long)
    private val passing = ArrayDeque<Passing>()
    private var nextJob = 1
    @Volatile private var finishing = false
    @Volatile private var closed = false

    init { socket.tcpNoDelay = true; socket.soTimeout = SILENCE_MS }

    fun start() { thread(name = "flapjaw-read") { readLoop() }; thread(name = "flapjaw-write") { writeLoop() } }

    fun send(o: JSONObject) = synchronized(lock) {
        if (finishing) return
        val f = encode(o)
        // Each snapshot is complete, so an older one still waiting is of no use
        if (o.optString("t") == "state") { news.removeAll { it === snapshot }; snapshot = f }
        // Too far behind to ever catch up; it can reconnect and get a fresh snapshot.
        if (news.size > 500) { close(); return }
        news.add(f); lock.notify()
    }
    fun send(b: Blob) = synchronized(lock) { if (!finishing) { jobs.add(Job(nextJob++, b)); lock.notify() } }

    /** Something of the moment: goes after all news, and not at all when the line is behind. */
    fun pass(o: JSONObject) = synchronized(lock) { if (!finishing && passing.size < PASSING) { passing.add(Passing(encode(o), System.nanoTime())); lock.notify() } }

    /** Send the news that is waiting (not the blobs), then close. */
    fun finish() = synchronized(lock) { finishing = true; lock.notify() }

    override fun close() { closed = true; runCatching { socket.close() }; finish() }

    private fun readLoop() {
        try {
            val input = DataInputStream(socket.getInputStream().buffered(1 shl 16))
            while (!closed) {
                val f = readFrame(input)
                when {
                    f.isEmpty() || finishing -> {}
                    f[0] == JSON && f.size <= maxNews -> onJson(JSONObject(f.decodeToString(1)))
                    f[0] == BLOB && f.size > 5 -> onChunk(ByteBuffer.wrap(f, 1, 4).int, f)
                    else -> break
                }
            }
        } catch (_: Exception) { // a broken line or nonsense from the other side: either way this is over
        } catch (_: OutOfMemoryError) {
        } catch (_: StackOverflowError) { // JSON nested to blow the parser
        }
        close(); onClosed()
    }

    private fun writeLoop() {
        try {
            val out = socket.getOutputStream()
            while (!closed) {
                var frame: ByteArray? = null; var job: Job? = null; var last = false
                synchronized(lock) {
                    if (news.isEmpty() && passing.isEmpty() && jobs.isEmpty() && !finishing) lock.wait(PING_MS)
                    frame = news.removeFirstOrNull()
                    last = frame == null && finishing
                    while (frame == null && !last && passing.isNotEmpty()) passing.removeFirst().let { if (System.nanoTime() - it.at < FRESH_NS) frame = it.frame }
                    if (frame == null && !last) job = jobs.removeFirstOrNull()
                }
                val f = frame; val j = job
                when {
                    last -> { hangUp(); break }
                    f != null -> writeFrame(out, f)
                    j != null -> if (step(out, j)) synchronized(lock) { jobs.add(j) }
                    else -> writeFrame(out, ByteArray(0))
                }
            }
        } catch (_: Exception) {}
        close()
        synchronized(lock) { jobs.forEach { runCatching { it.input?.close() } }; jobs.clear() }
    }

    /** Closing while the other side still sends would throw away our last words before they are read there: first it has to hear that we are done, and gets [BYE_MS] to close. */
    private fun hangUp() { socket.shutdownOutput(); val end = System.nanoTime() + BYE_MS * 1_000_000; synchronized(lock) { while (!closed) { val left = (end - System.nanoTime()) / 1_000_000; if (left <= 0) break; lock.wait(left) } } }

    /** Sends the next piece. True while more is left; big things take turns. */
    private fun step(out: OutputStream, j: Job): Boolean {
        val input = j.input ?: try { j.blob.open() } catch (_: IOException) { return false }.also {
            j.input = it
            writeFrame(out, encode(JSONObject(j.blob.head.toString()).put("t", "blob").put("blob", j.id).put("size", j.blob.size)))
        }
        val frame = ByteArray(5 + minOf(CHUNK.toLong(), j.left).toInt())
        ByteBuffer.wrap(frame).put(BLOB).putInt(j.id)
        try { DataInputStream(input).readFully(frame, 5, frame.size - 5) } catch (e: IOException) { input.close(); throw e }
        writeFrame(out, frame)
        j.left -= frame.size - 5
        if (j.left <= 0) input.close()
        return j.left > 0
    }

    companion object {
        fun encode(o: JSONObject): ByteArray = byteArrayOf(JSON) + o.toString().toByteArray()
        fun writeFrame(out: OutputStream, data: ByteArray) = out.write(ByteBuffer.allocate(4 + data.size).putInt(data.size).put(data).array())
        fun readFrame(input: DataInputStream): ByteArray {
            val n = input.readInt()
            if (n < 0 || n > MAX_FRAME) throw IOException("frame of $n bytes")
            return ByteArray(n).also { input.readFully(it) }
        }
    }
}

/**
 * Puts blobs back together; one per pipe, used only on its reader thread. [open] looks at the head and gives a place to
 * put the bytes, or null to refuse. [done] gets the head and that same place.
 */
class Inbox(private val open: (JSONObject, Long) -> OutputStream?, private val done: (JSONObject, OutputStream) -> Unit) {
    private class Coming(val head: JSONObject, val out: OutputStream, var left: Long)
    private val coming = HashMap<Int, Coming>()

    fun head(o: JSONObject) {
        val size = o.getLong("size"); val id = o.getInt("blob")
        if (size <= 0 || coming.size >= 16 || id in coming) return
        open(o, size)?.let { coming[id] = Coming(o, it, size) }
    }

    /** frame: type byte, 4 bytes of id, then data. */
    fun chunk(id: Int, frame: ByteArray) {
        val c = coming[id] ?: return
        val n = frame.size - 5
        if (n > c.left) throw IOException("more than announced")
        c.out.write(frame, 5, n); c.left -= n
        if (c.left == 0L) { coming.remove(id); c.out.close(); done(c.head, c.out) }
    }

    /** The line broke. */
    fun drop() { coming.values.forEach { discard(it.out) }; coming.clear() }
}

class Download(val file: java.io.File) : java.io.FileOutputStream(file)
private fun discard(o: OutputStream) { runCatching { o.close() }; (o as? Download)?.file?.delete() }
typealias Bytes = ByteArrayOutputStream
