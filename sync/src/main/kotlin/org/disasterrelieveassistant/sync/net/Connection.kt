package org.disasterrelieveassistant.sync.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

/** Berichtgeoriënteerde, betrouwbare verbinding met één peer. */
interface Connection {
    /** Omschrijving voor logging/UI, bijv. "LAN 192.168.1.20". */
    val description: String
    suspend fun send(frame: ByteArray)
    suspend fun receive(): ByteArray
    fun close()
}

class ConnectionClosed(msg: String = "verbinding gesloten") : Exception(msg)

const val MAX_FRAME = 1024 * 1024

/** Framing over een bytestream (TCP, Bluetooth L2CAP): 4 bytes lengte + inhoud. */
class StreamConnection(
    override val description: String,
    input: InputStream,
    output: OutputStream,
    private val onClose: () -> Unit,
) : Connection {
    private val inp = DataInputStream(input.buffered())
    private val out = DataOutputStream(output.buffered())
    @Volatile private var closed = false

    override suspend fun send(frame: ByteArray) = withContext(Dispatchers.IO) {
        if (closed) throw ConnectionClosed()
        try {
            synchronized(out) {
                out.writeInt(frame.size)
                out.write(frame)
                out.flush()
            }
        } catch (e: Exception) {
            close(); throw ConnectionClosed(e.message ?: "schrijffout")
        }
    }

    override suspend fun receive(): ByteArray = withContext(Dispatchers.IO) {
        if (closed) throw ConnectionClosed()
        try {
            val n = inp.readInt()
            if (n < 0 || n > MAX_FRAME) throw ConnectionClosed("ongeldig frame ($n bytes)")
            ByteArray(n).also { inp.readFully(it) }
        } catch (e: EOFException) {
            close(); throw ConnectionClosed()
        } catch (e: ConnectionClosed) {
            close(); throw e
        } catch (e: Exception) {
            close(); throw ConnectionClosed(e.message ?: "leesfout")
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { onClose() }
    }
}

/** Twee in-memory verbonden uiteinden; voor tests en simulaties. */
class MemoryPipe private constructor(
    override val description: String,
    private val incoming: Channel<ByteArray>,
    private val outgoing: Channel<ByteArray>,
) : Connection {
    override suspend fun send(frame: ByteArray) {
        try {
            outgoing.send(frame)
        } catch (e: Exception) {
            throw ConnectionClosed()
        }
    }

    override suspend fun receive(): ByteArray =
        incoming.receiveCatching().getOrNull() ?: throw ConnectionClosed()

    override fun close() {
        incoming.close(); outgoing.close()
    }

    companion object {
        fun pair(a: String = "a", b: String = "b"): Pair<Connection, Connection> {
            val ab = Channel<ByteArray>(Channel.UNLIMITED)
            val ba = Channel<ByteArray>(Channel.UNLIMITED)
            return MemoryPipe(a, ba, ab) to MemoryPipe(b, ab, ba)
        }
    }
}
